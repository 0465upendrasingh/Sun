package com.example.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sqrt

object OptionsPricingEngine {

    data class GreeksResult(
        val price: Double,
        val delta: Double,
        val gamma: Double,
        val thetaPerDay: Double,
        val vegaPerPct: Double
    )

    data class ExpiryChoice(
        val label: String,
        val iso: String,
        val kind: String,
        val dteDays: Int
    )

    fun priceOption(
        spot: Double,
        strike: Double,
        timeYears: Double,
        volatility: Double,
        optionType: OptionType,
        riskFreeRate: Double = IndianMarketConfig.RISK_FREE_RATE
    ): GreeksResult {
        val s = max(spot, 0.05)
        val k = max(strike, 0.05)
        val t = max(timeYears, 1.0 / 365.0)
        val sigma = volatility.coerceIn(0.08, 2.2)
        val sqrtT = sqrt(t)

        val d1 = (ln(s / k) + (riskFreeRate + 0.5 * sigma * sigma) * t) / (sigma * sqrtT)
        val d2 = d1 - sigma * sqrtT

        val pdfD1 = normalPdf(d1)
        val discount = exp(-riskFreeRate * t)

        val price: Double
        val delta: Double
        val thetaAnnual: Double

        if (optionType == OptionType.CALL) {
            price = s * normalCdf(d1) - k * discount * normalCdf(d2)
            delta = normalCdf(d1)
            thetaAnnual = -(s * pdfD1 * sigma) / (2.0 * sqrtT) - riskFreeRate * k * discount * normalCdf(d2)
        } else {
            price = k * discount * normalCdf(-d2) - s * normalCdf(-d1)
            delta = normalCdf(d1) - 1.0
            thetaAnnual = -(s * pdfD1 * sigma) / (2.0 * sqrtT) + riskFreeRate * k * discount * normalCdf(-d2)
        }

        val gamma = pdfD1 / (s * sigma * sqrtT)
        val vegaPerPct = (s * pdfD1 * sqrtT) / 100.0

        return GreeksResult(
            price = max(0.50, price),
            delta = delta,
            gamma = gamma,
            thetaPerDay = thetaAnnual / 365.0,
            vegaPerPct = vegaPerPct
        )
    }

    fun strikeStepForPrice(spot: Double, symbol: String = ""): Double {
        return IndianMarketConfig.strikeStepFor(symbol, spot)
    }

    fun atmStrike(spot: Double, symbol: String = ""): Double {
        val step = strikeStepForPrice(spot, symbol)
        return (spot / step).roundToInt() * step
    }

    /**
     * Generates realistic Indian NSE/BSE expiries in IST:
     * - NIFTY (^NSEI): Weekly Tuesdays
     * - SENSEX (^BSESN): Weekly Thursdays
     * - BANKNIFTY / FINNIFTY / Stocks: Monthly last Tuesday
     */
    fun upcomingExpiriesForSymbol(
        symbol: String,
        referenceMs: Long = System.currentTimeMillis()
    ): List<ExpiryChoice> {
        val ist = TimeZone.getTimeZone("Asia/Kolkata")
        val displayFmt = SimpleDateFormat("d MMM", Locale.US).apply { timeZone = ist }
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = ist }

        val targetDayOfWeek = if (IndianMarketConfig.isBseIndex(symbol)) Calendar.THURSDAY else Calendar.TUESDAY
        val results = mutableListOf<ExpiryChoice>()

        if (IndianMarketConfig.hasWeeklyExpiry(symbol)) {
            val cal = Calendar.getInstance(ist).apply { timeInMillis = referenceMs }
            // Pick expiries at least 2 days away for cleaner theta profile
            cal.add(Calendar.DAY_OF_YEAR, 2)
            while (cal.get(Calendar.DAY_OF_WEEK) != targetDayOfWeek) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            repeat(3) { idx ->
                val dte = max(1, ((cal.timeInMillis - referenceMs) / 86_400_000.0).roundToInt())
                results.add(
                    ExpiryChoice(
                        label = displayFmt.format(cal.time),
                        iso = isoFmt.format(cal.time),
                        kind = if (idx == 0) "Weekly" else "W+${idx}",
                        dteDays = dte
                    )
                )
                cal.add(Calendar.DAY_OF_YEAR, 7)
            }
        } else {
            val baseCal = Calendar.getInstance(ist).apply { timeInMillis = referenceMs }
            var monthOffset = 0
            while (results.size < 3 && monthOffset <= 5) {
                val cal = Calendar.getInstance(ist).apply {
                    timeInMillis = referenceMs
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, monthOffset)
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                }
                while (cal.get(Calendar.DAY_OF_WEEK) != targetDayOfWeek) {
                    cal.add(Calendar.DAY_OF_MONTH, -1)
                }
                val dte = ((cal.timeInMillis - baseCal.timeInMillis) / 86_400_000.0).roundToInt()
                if (dte >= 3) {
                    results.add(
                        ExpiryChoice(
                            label = displayFmt.format(cal.time),
                            iso = isoFmt.format(cal.time),
                            kind = "Monthly",
                            dteDays = dte
                        )
                    )
                }
                monthOffset++
            }
        }
        return results
    }

    fun buildContractSuggestion(
        symbol: String,
        spot: Double,
        historicalVol: Double,
        underlyingStopLoss: Double,
        underlyingTarget1: Double,
        underlyingTarget2: Double,
        signalType: SignalType,
        riskProfile: RiskProfile,
        capitalPerTrade: Double,
        overrideType: OptionType? = null,
        strikeOffsetSteps: Int? = null
    ): OptionContractSuggestion {
        val type = overrideType ?: if (signalType.isBearish) OptionType.PUT else OptionType.CALL
        val step = strikeStepForPrice(spot, symbol)
        val baseAtm = atmStrike(spot, symbol)
        val otmSteps = strikeOffsetSteps ?: riskProfile.defaultOtmSteps
        val strike = if (type == OptionType.CALL) {
            baseAtm + (otmSteps * step)
        } else {
            max(step, baseAtm - (otmSteps * step))
        }

        val expiries = upcomingExpiriesForSymbol(symbol)
        val chosenExpiry = when (riskProfile) {
            RiskProfile.CONSERVATIVE -> expiries.getOrElse(2) { expiries.last() }
            RiskProfile.BALANCED -> expiries.getOrElse(1) { expiries.first() }
            RiskProfile.AGGRESSIVE -> expiries.first()
        }

        val lotSize = IndianMarketConfig.lotSizeForSymbol(symbol, spot)
        // Implied volatility typically trades modestly above realized HV
        val defaultFloor = if (IndianMarketConfig.isIndexSymbol(symbol)) 0.12 else 0.18
        val impliedVol = (historicalVol * 1.12).coerceIn(defaultFloor, 1.65)
        val tYears = chosenExpiry.dteDays / 365.0
        val greeks = priceOption(spot, strike, tYears, impliedVol, type)
        val entryPremium = greeks.price

        val stopMove = abs(spot - underlyingStopLoss)
        val t1Move = abs(underlyingTarget1 - spot)
        val t2Move = abs(underlyingTarget2 - spot)

        val absDelta = abs(greeks.delta).coerceIn(0.18, 0.90)
        // Estimate option premium SL and targets using delta-gamma approximation
        val optionSlRaw = entryPremium - (absDelta * stopMove) - (0.04 * entryPremium)
        val optionStopLoss = optionSlRaw.coerceIn(entryPremium * 0.45, entryPremium * 0.88)

        val optionT1 = max(entryPremium * 1.18, entryPremium + (absDelta * t1Move) + (0.5 * greeks.gamma * t1Move * t1Move))
        val optionT2 = max(optionT1 * 1.25, entryPremium + (absDelta * t2Move) + (0.5 * greeks.gamma * t2Move * t2Move))

        val breakEven = if (type == OptionType.CALL) strike + entryPremium else max(0.05, strike - entryPremium)
        val costPerLot = entryPremium * lotSize
        val suggestedLots = if (costPerLot > 0.0) {
            (capitalPerTrade / costPerLot).toInt().coerceAtLeast(1)
        } else 1

        val riskPerLot = max(50.0, (entryPremium - optionStopLoss) * lotSize)
        val rewardPerLot = max(50.0, (optionT1 - entryPremium) * lotSize)
        val maxRiskRupees = riskPerLot * suggestedLots
        val rr = (rewardPerLot / riskPerLot).coerceIn(0.4, 8.0)

        return OptionContractSuggestion(
            symbol = symbol,
            optionType = type,
            strike = strike,
            expiryLabel = chosenExpiry.label,
            expiryIso = chosenExpiry.iso,
            expiryKind = chosenExpiry.kind,
            dteDays = chosenExpiry.dteDays,
            lotSize = lotSize,
            estimatedPremium = round2(entryPremium),
            optionEntry = round2(entryPremium),
            optionStopLoss = round2(optionStopLoss),
            optionTarget1 = round2(optionT1),
            optionTarget2 = round2(optionT2),
            breakEven = round2(breakEven),
            impliedVolatilityPct = round1(impliedVol * 100.0),
            delta = round2(greeks.delta),
            gamma = round4(greeks.gamma),
            thetaPerDay = round2(greeks.thetaPerDay),
            vegaPerPct = round2(greeks.vegaPerPct),
            suggestedLots = suggestedLots,
            maxRiskRupees = round2(maxRiskRupees),
            riskRewardRatio = round2(rr)
        )
    }

    /**
     * Builds an intraday NSE/BSE Option Chain (ATM +/- strikesAroundAtm) where every CE & PE strike
     * has Buy Price, Sell Targets (T1/T2), Stop-Loss, Action Verdict, and Lot P&L driven by the
     * selected 5m / 10m / 15m timeframe candles & indicators.
     */
    fun buildOptionChain(
        signal: TradingSignal,
        timeframe: OptionTimeframe,
        timeframeCandles: List<Candle>,
        riskProfile: RiskProfile,
        capitalPerTrade: Double,
        strikesAroundAtm: Int = 4,
        nseSnapshot: NseChainSnapshot? = null
    ): List<OptionChainRow> {
        val symbol = signal.symbol
        val spot = nseSnapshot?.underlyingValue?.takeIf { it > 0.0 }
            ?: signal.quote.price.coerceAtLeast(0.05)
        val step = strikeStepForPrice(spot, symbol)
        val atm = atmStrike(spot, symbol)

        val analysisCandles = when {
            timeframeCandles.size >= 15 -> timeframeCandles
            signal.quote.intradayCandles.size >= 15 -> signal.quote.intradayCandles
            else -> signal.quote.dailyCandles
        }
        val tfIndicators = TechnicalIndicatorEngine.calculateSnapshot(
            intradayCandles = analysisCandles,
            dailyCandles = signal.quote.dailyCandles
        )
        val tfAtr = TechnicalIndicatorEngine.atr(analysisCandles, 14)
            .takeIf { it > 0.0 }
            ?: (spot * if (signal.isIndex) 0.0022 else 0.0038)

        // Compute directional consensus on this specific intraday timeframe (5m / 10m / 15m)
        val emaDiffPct = if (tfIndicators.ema21 > 0.0) {
            ((tfIndicators.ema9 - tfIndicators.ema21) / tfIndicators.ema21) * 100.0
        } else 0.0
        val emaScore = (emaDiffPct / 0.45).coerceIn(-1.0, 1.0)
        val rsi = tfIndicators.rsi14
        val rsiScore = when {
            rsi < 30.0 -> 0.72
            rsi > 74.0 -> -0.68
            rsi in 50.0..68.0 -> ((rsi - 50.0) / 18.0) * 0.75
            rsi in 32.0..48.0 -> -((48.0 - rsi) / 16.0) * 0.70
            else -> 0.0
        }
        val macdNorm = if (tfAtr > 0.0) tfIndicators.macdHistogram / (tfAtr * 0.25) else 0.0
        val macdScore = macdNorm.coerceIn(-1.0, 1.0)
        val vwapDiffPct = if (tfIndicators.vwap > 0.0) {
            ((spot - tfIndicators.vwap) / tfIndicators.vwap) * 100.0
        } else 0.0
        val vwapScore = (vwapDiffPct / 0.35).coerceIn(-1.0, 1.0)

        val tfComposite = (
            emaScore * 0.32 +
                rsiScore * 0.24 +
                macdScore * 0.24 +
                vwapScore * 0.20
            ).coerceIn(-1.0, 1.0)

        val tfConviction = (50.0 + abs(tfComposite) * 46.0).roundToInt().coerceIn(30, 96)

        val emaBias = when {
            emaDiffPct > 0.08 -> "Bullish (9 > 21)"
            emaDiffPct < -0.08 -> "Bearish (9 < 21)"
            else -> "Flat Crossover"
        }
        val macdBias = when {
            macdScore > 0.25 -> "Rising Positive"
            macdScore < -0.25 -> "Falling Negative"
            else -> "Neutral"
        }
        val vwapBias = if (spot >= tfIndicators.vwap) "Above VWAP" else "Below VWAP"

        val stopMove = tfAtr * timeframe.stopAtrScale * riskProfile.stopAtrMultiplier
        val t1Move = tfAtr * timeframe.target1AtrScale * (riskProfile.target1AtrMultiplier / 2.0).coerceIn(0.8, 1.4)
        val t2Move = tfAtr * timeframe.target2AtrScale * (riskProfile.target2AtrMultiplier / 3.4).coerceIn(0.85, 1.35)

        val expiries = upcomingExpiriesForSymbol(symbol)
        val fallbackExpiry = when (timeframe) {
            OptionTimeframe.MIN_5 -> expiries.first()
            OptionTimeframe.MIN_10 -> expiries.first()
            OptionTimeframe.MIN_15 -> expiries.getOrElse(if (riskProfile == RiskProfile.CONSERVATIVE) 1 else 0) { expiries.first() }
        }
        val chosenExpiry = if (nseSnapshot != null && nseSnapshot.expiryDate.isNotBlank()) {
            fallbackExpiry.copy(label = nseSnapshot.expiryDate.take(6), iso = nseSnapshot.expiryDate, kind = "NSE Live")
        } else {
            fallbackExpiry
        }
        val lotSize = IndianMarketConfig.lotSizeForSymbol(symbol, spot)
        val defaultFloor = if (IndianMarketConfig.isIndexSymbol(symbol)) 0.12 else 0.18
        val impliedVol = (tfIndicators.historicalVolatility * 1.12).coerceIn(defaultFloor, 1.65)
        val tYears = chosenExpiry.dteDays / 365.0

        val strikes = (-strikesAroundAtm..strikesAroundAtm)
            .map { offset -> max(step, atm + offset * step) }
            .distinct()

        return strikes.map { strike ->
            val callPlan = buildStrikeTradePlan(
                symbol = symbol,
                spot = spot,
                strike = strike,
                optionType = OptionType.CALL,
                expiry = chosenExpiry,
                tYears = tYears,
                impliedVol = impliedVol,
                lotSize = lotSize,
                capitalPerTrade = capitalPerTrade,
                timeframe = timeframe,
                tfComposite = tfComposite,
                tfConviction = tfConviction,
                stopMove = stopMove,
                t1Move = t1Move,
                t2Move = t2Move,
                rsi = rsi,
                emaBias = emaBias,
                macdBias = macdBias,
                vwapBias = vwapBias,
                nseLeg = nseSnapshot?.findLeg(strike, OptionType.CALL)
            )
            val putPlan = buildStrikeTradePlan(
                symbol = symbol,
                spot = spot,
                strike = strike,
                optionType = OptionType.PUT,
                expiry = chosenExpiry,
                tYears = tYears,
                impliedVol = impliedVol,
                lotSize = lotSize,
                capitalPerTrade = capitalPerTrade,
                timeframe = timeframe,
                tfComposite = tfComposite,
                tfConviction = tfConviction,
                stopMove = stopMove,
                t1Move = t1Move,
                t2Move = t2Move,
                rsi = rsi,
                emaBias = emaBias,
                macdBias = macdBias,
                vwapBias = vwapBias,
                nseLeg = nseSnapshot?.findLeg(strike, OptionType.PUT)
            )
            OptionChainRow(
                strike = strike,
                isAtm = abs(strike - atm) < (step * 0.25),
                callPlan = callPlan,
                putPlan = putPlan
            )
        }
    }

    private fun buildStrikeTradePlan(
        symbol: String,
        spot: Double,
        strike: Double,
        optionType: OptionType,
        expiry: ExpiryChoice,
        tYears: Double,
        impliedVol: Double,
        lotSize: Int,
        capitalPerTrade: Double,
        timeframe: OptionTimeframe,
        tfComposite: Double,
        tfConviction: Int,
        stopMove: Double,
        t1Move: Double,
        t2Move: Double,
        rsi: Double,
        emaBias: String,
        macdBias: String,
        vwapBias: String,
        nseLeg: NseOptionQuote? = null
    ): StrikeTradePlan {
        val effectiveIv = nseLeg?.ivPct?.takeIf { it > 1.0 }?.div(100.0)?.coerceIn(0.08, 2.2) ?: impliedVol
        val greeks = priceOption(spot, strike, tYears, effectiveIv, optionType)
        val liveNsePrice = nseLeg?.let { leg ->
            when {
                leg.ltp > 0.0 -> leg.ltp
                leg.bid > 0.0 && leg.ask > 0.0 -> (leg.bid + leg.ask) / 2.0
                else -> 0.0
            }
        } ?: 0.0
        val hasOfficialQuote = liveNsePrice > 0.0
        val entryPremium = if (hasOfficialQuote) liveNsePrice else greeks.price
        val absDelta = abs(greeks.delta).coerceIn(0.10, 0.96)

        // Spot levels for this exact strike direction & intraday timeframe
        val spotSl: Double
        val spotT1: Double
        val spotT2: Double
        if (optionType == OptionType.CALL) {
            spotSl = round2(max(0.05, spot - stopMove))
            spotT1 = round2(spot + t1Move)
            spotT2 = round2(spot + t2Move)
        } else {
            spotSl = round2(spot + stopMove)
            spotT1 = round2(max(0.05, spot - t1Move))
            spotT2 = round2(max(0.05, spot - t2Move))
        }

        // Option premium SL & Sell Targets scaled by Delta + Gamma convexity
        val slDrop = (absDelta * stopMove) + (0.02 * entryPremium)
        val slPrice = round2((entryPremium - slDrop).coerceIn(max(0.25, entryPremium * 0.50), entryPremium * 0.90))
        val t1Gain = (absDelta * t1Move) + (0.5 * greeks.gamma * t1Move * t1Move)
        val t2Gain = (absDelta * t2Move) + (0.5 * greeks.gamma * t2Move * t2Move)
        val t1Price = round2(max(entryPremium * 1.12, entryPremium + t1Gain))
        val t2Price = round2(max(t1Price * 1.18, entryPremium + t2Gain))

        val breakEven = if (optionType == OptionType.CALL) strike + entryPremium else max(0.05, strike - entryPremium)
        val costPerLot = entryPremium * lotSize
        val suggestedLots = if (costPerLot > 0.0) (capitalPerTrade / costPerLot).toInt().coerceAtLeast(1) else 1
        val riskPerUnit = max(0.25, entryPremium - slPrice)
        val rewardPerUnit = max(0.25, t1Price - entryPremium)
        val rr = (rewardPerUnit / riskPerUnit).coerceIn(0.4, 8.0)

        val profitAtT1PerLot = round2((t1Price - entryPremium) * lotSize)
        val lossAtSlPerLot = round2((entryPremium - slPrice) * lotSize)
        val maxRiskRupees = round2(lossAtSlPerLot * suggestedLots)
        val gainPctT1 = round1(((t1Price - entryPremium) / entryPremium) * 100.0)
        val riskPctSl = round1(((entryPremium - slPrice) / entryPremium) * 100.0)

        // Directional alignment check for this option side on chosen timeframe
        val directionalScore = if (optionType == OptionType.CALL) tfComposite else -tfComposite
        val isFarOtmLowDelta = absDelta < 0.22
        val action = when {
            directionalScore >= 0.36 && !isFarOtmLowDelta -> StrikeActionType.STRONG_BUY
            directionalScore >= 0.12 && !isFarOtmLowDelta -> StrikeActionType.BUY
            directionalScore <= -0.18 -> StrikeActionType.SELL_EXIT
            else -> StrikeActionType.WAIT
        }

        val contract = OptionContractSuggestion(
            symbol = symbol,
            optionType = optionType,
            strike = strike,
            expiryLabel = expiry.label,
            expiryIso = expiry.iso,
            expiryKind = expiry.kind,
            dteDays = expiry.dteDays,
            lotSize = lotSize,
            estimatedPremium = round2(entryPremium),
            optionEntry = round2(entryPremium),
            optionStopLoss = slPrice,
            optionTarget1 = t1Price,
            optionTarget2 = t2Price,
            breakEven = round2(breakEven),
            impliedVolatilityPct = round1(effectiveIv * 100.0),
            delta = round2(greeks.delta),
            gamma = round4(greeks.gamma),
            thetaPerDay = round2(greeks.thetaPerDay),
            vegaPerPct = round2(greeks.vegaPerPct),
            suggestedLots = suggestedLots,
            maxRiskRupees = maxRiskRupees,
            riskRewardRatio = round2(rr)
        )

        val srcTag = if (hasOfficialQuote) "Live NSE LTP" else "Estimated premium"
        val rationale = when (action) {
            StrikeActionType.STRONG_BUY ->
                "On the ${timeframe.label} chart, trend (${emaBias.lowercase()}), momentum (${macdBias.lowercase()}), and $vwapBias align strongly for ${contract.optionType.code}. $srcTag ${IndianMarketConfig.formatInr(contract.optionEntry)} — Buy with strict SL ${IndianMarketConfig.formatInr(slPrice)}."
            StrikeActionType.BUY ->
                "${timeframe.label} setup favors ${contract.optionType.code} ($emaBias, $vwapBias). $srcTag ${IndianMarketConfig.formatInr(contract.optionEntry)}, book partial at T1 ${IndianMarketConfig.formatInr(t1Price)}, trail SL to cost."
            StrikeActionType.WAIT ->
                if (isFarOtmLowDelta) {
                    "Far OTM strike has low delta (${String.format(Locale.US, "%.2f", greeks.delta)}) and higher theta drag. Wait for a stronger ${timeframe.label} breakout or choose closer to ATM."
                } else {
                    "${timeframe.label} indicators are range-bound ($emaBias, RSI ${String.format(Locale.US, "%.0f", rsi)}). Wait for clean confirmation before buying ${contract.optionType.code}."
                }
            StrikeActionType.SELL_EXIT ->
                "${timeframe.label} momentum is moving against ${contract.optionType.code} ($emaBias, $vwapBias). Avoid fresh buys; tighten SL to ${IndianMarketConfig.formatInr(slPrice)} or book/exit existing longs."
        }

        return StrikeTradePlan(
            contract = contract,
            timeframe = timeframe,
            action = action,
            conviction = tfConviction,
            buyPrice = round2(entryPremium),
            stopLossPrice = slPrice,
            target1Price = t1Price,
            target2Price = t2Price,
            spotEntry = round2(spot),
            spotStopLoss = spotSl,
            spotTarget1 = spotT1,
            spotTarget2 = spotT2,
            profitAtTarget1PerLot = profitAtT1PerLot,
            lossAtStopLossPerLot = lossAtSlPerLot,
            gainPctT1 = gainPctT1,
            riskPctSl = riskPctSl,
            rsi14 = round1(rsi),
            emaBias = emaBias,
            macdBias = macdBias,
            vwapBias = vwapBias,
            rationale = rationale,
            isOfficialNseQuote = hasOfficialQuote,
            bidPrice = nseLeg?.bid?.takeIf { it > 0.0 },
            askPrice = nseLeg?.ask?.takeIf { it > 0.0 },
            openInterest = nseLeg?.openInterest?.takeIf { it > 0L },
            changeInOi = nseLeg?.changeInOi,
            tradedVolume = nseLeg?.volume?.takeIf { it > 0L }
        )
    }

    private fun normalPdf(x: Double): Double = (1.0 / sqrt(2.0 * PI)) * exp(-0.5 * x * x)

    // Abramowitz & Stegun approximation for standard normal CDF
    private fun normalCdf(x: Double): Double {
        val z = abs(x)
        val t = 1.0 / (1.0 + 0.2316419 * z)
        val poly = t * (0.319381530 + t * (-0.356563782 + t * (1.781477937 + t * (-1.821255978 + t * 1.330274429))))
        val approx = 1.0 - normalPdf(z) * poly
        return if (x >= 0.0) approx else 1.0 - approx
    }

    private fun round1(v: Double): Double = (v * 10.0).roundToLong() / 10.0
    private fun round2(v: Double): Double = (v * 100.0).roundToLong() / 100.0
    private fun round4(v: Double): Double = (v * 10000.0).roundToLong() / 10000.0
}
