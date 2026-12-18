package com.example.domain

import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

object SignalGenerator {

    fun generateSignal(
        quote: MarketQuote,
        riskProfile: RiskProfile,
        capitalPerTrade: Double
    ): TradingSignal {
        val indicators = TechnicalIndicatorEngine.calculateSnapshot(
            intradayCandles = quote.intradayCandles,
            dailyCandles = quote.dailyCandles
        )
        val price = quote.price.coerceAtLeast(0.05)

        // 1. EMA Trend (weight 30%)
        val emaDiffPct = if (indicators.ema21 > 0.0) ((indicators.ema9 - indicators.ema21) / indicators.ema21) * 100.0 else 0.0
        val emaScore = (emaDiffPct / 0.95).coerceIn(-1.0, 1.0)
        val emaNote = when {
            emaDiffPct > 0.30 -> "Bullish EMA 9/21 expansion"
            emaDiffPct < -0.30 -> "Bearish EMA 9/21 breakdown"
            emaDiffPct >= 0 -> "Mild upward trend bias"
            else -> "Mild downward trend bias"
        }

        // 2. RSI Momentum (weight 22%)
        val rsi = indicators.rsi14
        val rsiScore = when {
            rsi < 30.0 -> 0.78 // oversold bounce potential
            rsi < 42.0 -> -0.35 // weak bearish momentum
            rsi in 48.0..65.0 -> ((rsi - 48.0) / 17.0) * 0.70 // healthy bullish momentum
            rsi > 74.0 -> -0.68 // overbought exhaustion risk
            else -> ((rsi - 50.0) / 25.0).coerceIn(-0.4, 0.4)
        }
        val rsiNote = when {
            rsi < 30.0 -> "Oversold rebound zone"
            rsi > 74.0 -> "Overbought pullback watch"
            rsi >= 55.0 -> "Bullish momentum expanding"
            rsi <= 45.0 -> "Bearish pressure active"
            else -> "Balanced mid-range RSI"
        }

        // 3. MACD Histogram (weight 23%)
        val normHist = if (indicators.atr14 > 0.0) indicators.macdHistogram / (indicators.atr14 * 0.20) else 0.0
        val macdScore = normHist.coerceIn(-1.0, 1.0)
        val macdNote = when {
            macdScore > 0.35 -> "Positive momentum surge"
            macdScore < -0.35 -> "Negative histogram widening"
            macdScore >= 0 -> "Histogram turning positive"
            else -> "Histogram softening"
        }

        // 4. Price vs VWAP (weight 15%)
        val vwapDiffPct = if (indicators.vwap > 0.0) ((price - indicators.vwap) / indicators.vwap) * 100.0 else 0.0
        val vwapScore = (vwapDiffPct / 0.75).coerceIn(-1.0, 1.0)
        val vwapNote = if (price >= indicators.vwap) "Holding above intraday VWAP" else "Trading below intraday VWAP"

        // 5. Day Momentum & Volume Confirmation (weight 10%)
        val chgScale = if (quote.isIndex) 1.5 else 2.2
        val chgScore = (quote.changePercent / chgScale).coerceIn(-1.0, 1.0)
        val volBoost = if (indicators.volumeRatio >= 1.3) 1.2 else 0.9
        val flowScore = (chgScore * volBoost).coerceIn(-1.0, 1.0)
        val volNote = if (indicators.volumeRatio >= 1.3) "Elevated volume confirming move" else "Normal participation"

        val composite = (
            emaScore * 0.30 +
                rsiScore * 0.22 +
                macdScore * 0.23 +
                vwapScore * 0.15 +
                flowScore * 0.10
            ).coerceIn(-1.0, 1.0)

        val conviction = (50.0 + abs(composite) * 46.0).roundToInt().coerceIn(25, 96)
        val signalType = classifySignal(composite, conviction, riskProfile.minConvictionForAction)

        // Risk-adjusted underlying Entry / SL / T1 / T2 derived from real ATR(14)
        val minAtrFraction = if (quote.isIndex) 0.005 else 0.008
        val atr = indicators.atr14.coerceAtLeast(price * minAtrFraction)
        val stopDistance = atr * riskProfile.stopAtrMultiplier
        val target1Distance = atr * riskProfile.target1AtrMultiplier
        val target2Distance = atr * riskProfile.target2AtrMultiplier

        val entry = price
        val stopLoss: Double
        val target1: Double
        val target2: Double

        if (signalType.isBearish) {
            stopLoss = round2(entry + stopDistance)
            target1 = round2(max(0.05, entry - target1Distance))
            target2 = round2(max(0.05, entry - target2Distance))
        } else {
            stopLoss = round2(max(0.05, entry - stopDistance))
            target1 = round2(entry + target1Distance)
            target2 = round2(entry + target2Distance)
        }

        val rr = if (stopDistance > 0.0) round2(target1Distance / stopDistance) else 1.5

        val primaryContract = OptionsPricingEngine.buildContractSuggestion(
            symbol = quote.symbol,
            spot = price,
            historicalVol = indicators.historicalVolatility,
            underlyingStopLoss = stopLoss,
            underlyingTarget1 = target1,
            underlyingTarget2 = target2,
            signalType = signalType,
            riskProfile = riskProfile,
            capitalPerTrade = capitalPerTrade
        )

        val breakdown = listOf(
            SignalBreakdownItem(
                label = "EMA 9 / 21",
                valueText = "${IndianMarketConfig.formatInr(indicators.ema9)} / ${IndianMarketConfig.formatInr(indicators.ema21)}",
                sentimentScore = emaScore,
                note = emaNote
            ),
            SignalBreakdownItem(
                label = "RSI (14)",
                valueText = String.format(Locale.US, "%.1f", rsi),
                sentimentScore = rsiScore,
                note = rsiNote
            ),
            SignalBreakdownItem(
                label = "MACD Hist",
                valueText = String.format(Locale.US, "%+.2f", indicators.macdHistogram),
                sentimentScore = macdScore,
                note = macdNote
            ),
            SignalBreakdownItem(
                label = "vs VWAP",
                valueText = String.format(Locale.US, "%+.2f%%", vwapDiffPct),
                sentimentScore = vwapScore,
                note = vwapNote
            ),
            SignalBreakdownItem(
                label = "Vol / Flow",
                valueText = String.format(Locale.US, "%.2fx avg", indicators.volumeRatio),
                sentimentScore = flowScore,
                note = volNote
            )
        )

        val summary = buildSummary(signalType, quote.displaySymbol, indicators, primaryContract)

        return TradingSignal(
            quote = quote,
            signalType = signalType,
            conviction = conviction,
            entryPrice = round2(entry),
            stopLossPrice = stopLoss,
            target1Price = target1,
            target2Price = target2,
            riskRewardRatio = rr,
            indicators = indicators,
            breakdown = breakdown,
            primaryContract = primaryContract,
            summary = summary
        )
    }

    private fun classifySignal(composite: Double, conviction: Int, minActionConviction: Int): SignalType {
        return when {
            composite >= 0.42 && conviction >= minActionConviction + 10 -> SignalType.STRONG_BUY
            composite >= 0.14 && conviction >= minActionConviction -> SignalType.BUY
            composite <= -0.42 && conviction >= minActionConviction + 10 -> SignalType.STRONG_SELL
            composite <= -0.14 && conviction >= minActionConviction -> SignalType.SELL
            else -> SignalType.NEUTRAL
        }
    }

    private fun buildSummary(
        type: SignalType,
        displaySymbol: String,
        ind: IndicatorSnapshot,
        contract: OptionContractSuggestion
    ): String = when (type) {
        SignalType.STRONG_BUY -> "Strong bullish confluence on $displaySymbol. Buy ${contract.contractTitle} at ${IndianMarketConfig.formatInr(contract.optionEntry)} with SL ${IndianMarketConfig.formatInr(contract.optionStopLoss)} (${contract.riskRewardRatio}R)."
        SignalType.BUY -> "Upward trend above key EMAs on $displaySymbol. ${contract.contractTitle} Buy ${IndianMarketConfig.formatInr(contract.optionEntry)} / T1 ${IndianMarketConfig.formatInr(contract.optionTarget1)}."
        SignalType.SELL -> "Bearish momentum with RSI ${String.format(Locale.US, "%.0f", ind.rsi14)}. ${contract.contractTitle} Buy ${IndianMarketConfig.formatInr(contract.optionEntry)} / SL ${IndianMarketConfig.formatInr(contract.optionStopLoss)}."
        SignalType.STRONG_SELL -> "Strong downside confluence on $displaySymbol. ${contract.contractTitle} targets ATR breakdown zone (${IndianMarketConfig.formatInr(contract.optionTarget1)})."
        SignalType.NEUTRAL -> "Range-bound signals on $displaySymbol. Wait for clean EMA/VWAP breakout before entering ${contract.optionType.code}."
    }

    private fun round2(v: Double): Double = (v * 100.0).roundToLong() / 100.0
}
