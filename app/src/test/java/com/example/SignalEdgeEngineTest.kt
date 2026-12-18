package com.example

import com.example.domain.Candle
import com.example.domain.IndianMarketConfig
import com.example.domain.MarketQuote
import com.example.domain.OptionType
import com.example.domain.OptionsPricingEngine
import com.example.domain.RiskProfile
import com.example.domain.SignalGenerator
import com.example.domain.TechnicalIndicatorEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.exp

class SignalEdgeEngineTest {

    @Test
    fun indianMarketConfig_formatsInrAndResolvesSymbols() {
        assertEquals("₹24,550.50", IndianMarketConfig.formatInr(24550.50))
        assertEquals("₹1,00,000", IndianMarketConfig.formatInr(100000.0, decimals = 0))
        assertEquals("NIFTY", IndianMarketConfig.displaySymbol("^NSEI"))
        assertEquals("BANKNIFTY", IndianMarketConfig.displaySymbol("^NSEBANK"))
        assertEquals("RELIANCE", IndianMarketConfig.displaySymbol("RELIANCE.NS"))
        assertEquals("^NSEI", IndianMarketConfig.normalizeInputSymbol("nifty"))
        assertEquals("SBIN.NS", IndianMarketConfig.normalizeInputSymbol("sbin"))
        assertEquals(65, IndianMarketConfig.lotSizeForSymbol("^NSEI"))
        assertEquals(30, IndianMarketConfig.lotSizeForSymbol("^NSEBANK"))
        assertEquals(20, IndianMarketConfig.lotSizeForSymbol("^BSESN"))
        assertEquals(50.0, IndianMarketConfig.strikeStepFor("^NSEI", 24500.0), 0.001)
        assertEquals(100.0, IndianMarketConfig.strikeStepFor("^NSEBANK", 52000.0), 0.001)
    }

    @Test
    fun technicalIndicators_uptrendProducesBullishRsiAndEma() {
        val closes = (0 until 40).map { 24000.0 + it * 18.0 }
        val ema9 = TechnicalIndicatorEngine.emaSeries(closes, 9).last()
        val ema21 = TechnicalIndicatorEngine.emaSeries(closes, 21).last()
        val rsi = TechnicalIndicatorEngine.rsi(closes, 14)
        val macd = TechnicalIndicatorEngine.macd(closes)

        assertTrue("EMA 9 should lead EMA 21 in uptrend", ema9 > ema21)
        assertTrue("RSI should be high in steady uptrend ($rsi)", rsi > 70.0)
        assertTrue("MACD line should be positive", macd.macdLine > 0.0)
    }

    @Test
    fun blackScholes_satisfiesPutCallParityForNifty() {
        val s = 24500.0
        val k = 24500.0
        val t = 14.0 / 365.0
        val r = IndianMarketConfig.RISK_FREE_RATE
        val vol = 0.14

        val call = OptionsPricingEngine.priceOption(s, k, t, vol, OptionType.CALL, r)
        val put = OptionsPricingEngine.priceOption(s, k, t, vol, OptionType.PUT, r)

        val lhs = call.price - put.price
        val rhs = s - k * exp(-r * t)
        assertTrue("Put-Call parity delta should be tiny: ${abs(lhs - rhs)}", abs(lhs - rhs) < 1.0)
        assertTrue("Call delta between 0 and 1", call.delta in 0.4..0.7)
        assertTrue("Put delta between -1 and 0", put.delta in -0.6..-0.3)
        assertTrue("Theta should be negative", call.thetaPerDay < 0.0)
    }

    @Test
    fun signalGenerator_bullishNiftyGeneratesCallCeLevels() {
        val candles = (0 until 45).map { i ->
            val close = 24200.0 + i * 22.0 + (if (i % 4 == 0) -8.0 else 10.0)
            Candle(
                timestampSec = 1_700_000_000L + i * 300L,
                open = close - 10.0,
                high = close + 18.0,
                low = close - 14.0,
                close = close,
                volume = 1_200_000L + (if (i > 40) 600_000L else 0L)
            )
        }
        val quote = MarketQuote(
            symbol = "^NSEI",
            companyName = "NIFTY 50 Index",
            price = candles.last().close,
            previousClose = candles.first().close,
            dayHigh = candles.maxOf { it.high },
            dayLow = candles.minOf { it.low },
            volume = 60_000_000L,
            marketState = "REGULAR",
            currency = "INR",
            timestampMs = System.currentTimeMillis(),
            intradayCandles = candles,
            dailyCandles = candles
        )

        val signal = SignalGenerator.generateSignal(quote, RiskProfile.BALANCED, 50_000.0)
        assertTrue("Expected bullish signal, got ${signal.signalType}", signal.signalType.isBullish)
        assertTrue("Spot SL must be below entry for CE", signal.stopLossPrice < signal.entryPrice)
        assertTrue("Spot T1 must be above entry for CE", signal.target1Price > signal.entryPrice)
        assertTrue("Option T1 must exceed entry premium", signal.primaryContract.optionTarget1 > signal.primaryContract.optionEntry)
        assertTrue("Option SL must be below entry premium", signal.primaryContract.optionStopLoss < signal.primaryContract.optionEntry)
        assertEquals(OptionType.CALL, signal.primaryContract.optionType)
        assertEquals(65, signal.primaryContract.lotSize)
        assertTrue(signal.primaryContract.contractTitle.contains("CE"))
    }

    @Test
    fun signalGenerator_bearishRelianceGeneratesPutPeLevels() {
        val candles = (0 until 45).map { i ->
            val close = 2950.0 - i * 8.0 + (if (i % 5 == 0) 2.0 else -1.5)
            Candle(
                timestampSec = 1_700_000_000L + i * 300L,
                open = close + 3.5,
                high = close + 7.0,
                low = close - 6.0,
                close = close,
                volume = 900_000L + (if (i > 40) 700_000L else 0L)
            )
        }
        val quote = MarketQuote(
            symbol = "RELIANCE.NS",
            companyName = "Reliance Industries Ltd",
            price = candles.last().close,
            previousClose = candles.first().close,
            dayHigh = candles.maxOf { it.high },
            dayLow = candles.minOf { it.low },
            volume = 12_000_000L,
            marketState = "REGULAR",
            currency = "INR",
            timestampMs = System.currentTimeMillis(),
            intradayCandles = candles,
            dailyCandles = candles
        )

        val signal = SignalGenerator.generateSignal(quote, RiskProfile.AGGRESSIVE, 50_000.0)
        assertTrue("Expected bearish signal, got ${signal.signalType}", signal.signalType.isBearish)
        assertTrue("Spot SL must be above entry for PE", signal.stopLossPrice > signal.entryPrice)
        assertTrue("Spot T1 must be below entry for PE", signal.target1Price < signal.entryPrice)
        assertEquals(OptionType.PUT, signal.primaryContract.optionType)
        assertEquals(250, signal.primaryContract.lotSize)
        assertTrue(signal.primaryContract.contractTitle.contains("PE"))
    }

    @Test
    fun optionChain_generatesValid5m10m15mStrikeTradePlans() {
        val candles5m = (0 until 60).map { i ->
            val close = 24400.0 + i * 8.0 + (if (i % 3 == 0) -3.0 else 4.0)
            Candle(
                timestampSec = 1_700_000_000L + i * 300L,
                open = close - 3.0,
                high = close + 7.0,
                low = close - 5.0,
                close = close,
                volume = 400_000L + i * 5_000L
            )
        }
        val candles10m = TechnicalIndicatorEngine.aggregateCandles(candles5m, 2)
        assertEquals(30, candles10m.size)
        assertEquals(candles5m[0].open, candles10m[0].open, 0.001)
        assertEquals(candles5m[1].close, candles10m[0].close, 0.001)
        assertEquals(candles5m[0].volume + candles5m[1].volume, candles10m[0].volume)

        val quote = MarketQuote(
            symbol = "^NSEI",
            companyName = "NIFTY 50 Index",
            price = candles5m.last().close,
            previousClose = candles5m.first().close,
            dayHigh = candles5m.maxOf { it.high },
            dayLow = candles5m.minOf { it.low },
            volume = 25_000_000L,
            marketState = "REGULAR",
            currency = "INR",
            timestampMs = System.currentTimeMillis(),
            intradayCandles = candles5m,
            dailyCandles = candles5m
        )
        val signal = SignalGenerator.generateSignal(quote, RiskProfile.BALANCED, 50_000.0)

        val chain5m = OptionsPricingEngine.buildOptionChain(
            signal, com.example.domain.OptionTimeframe.MIN_5, candles5m, RiskProfile.BALANCED, 50_000.0
        )
        val chain15m = OptionsPricingEngine.buildOptionChain(
            signal, com.example.domain.OptionTimeframe.MIN_15, candles10m, RiskProfile.BALANCED, 50_000.0
        )

        assertEquals(9, chain5m.size)
        assertEquals(1, chain5m.count { it.isAtm })
        val atm5 = chain5m.first { it.isAtm }
        val atm15 = chain15m.first { it.isAtm }

        assertTrue("SL < Buy < T1 < T2 for CE", atm5.callPlan.stopLossPrice < atm5.callPlan.buyPrice && atm5.callPlan.buyPrice < atm5.callPlan.target1Price && atm5.callPlan.target1Price < atm5.callPlan.target2Price)
        assertTrue("SL < Buy < T1 < T2 for PE", atm5.putPlan.stopLossPrice < atm5.putPlan.buyPrice && atm5.putPlan.buyPrice < atm5.putPlan.target1Price && atm5.putPlan.target1Price < atm5.putPlan.target2Price)
        assertTrue("15m target should generally allow larger range than 5m", atm15.callPlan.target1Price >= atm5.callPlan.target1Price)
    }

    @Test
    fun optionChain_mergesLiveNseOfficialQuoteAndOi() {
        val candles5m = (0 until 45).map { i ->
            val close = 24450.0 + i * 2.0
            Candle(
                timestampSec = 1_700_000_000L + i * 300L,
                open = close - 1.5,
                high = close + 4.0,
                low = close - 3.0,
                close = close,
                volume = 350_000L
            )
        }
        val quote = MarketQuote(
            symbol = "^NSEI",
            companyName = "NIFTY 50 Index",
            price = 24500.0,
            previousClose = 24450.0,
            dayHigh = 24540.0,
            dayLow = 24430.0,
            volume = 20_000_000L,
            marketState = "REGULAR",
            currency = "INR",
            timestampMs = System.currentTimeMillis(),
            intradayCandles = candles5m,
            dailyCandles = candles5m
        )
        val signal = SignalGenerator.generateSignal(quote, RiskProfile.BALANCED, 50_000.0)

        val liveCe = com.example.domain.NseOptionQuote(
            strike = 24500.0,
            optionType = OptionType.CALL,
            expiryDate = "29-Apr-2025",
            ltp = 182.45,
            bid = 182.10,
            ask = 182.75,
            ivPct = 14.8,
            openInterest = 1_450_000L,
            changeInOi = 125_000L,
            volume = 3_200_000L
        )
        val snapshot = com.example.domain.NseChainSnapshot(
            symbol = "^NSEI",
            expiryDate = "29-Apr-2025",
            underlyingValue = 24502.3,
            timestampText = "29-Apr-2025 14:25:10 IST",
            quotesByKey = mapOf("24500_CE" to liveCe)
        )

        val chain = OptionsPricingEngine.buildOptionChain(
            signal = signal,
            timeframe = com.example.domain.OptionTimeframe.MIN_5,
            timeframeCandles = candles5m,
            riskProfile = RiskProfile.BALANCED,
            capitalPerTrade = 50_000.0,
            nseSnapshot = snapshot
        )
        val atm = chain.first { it.isAtm }
        assertTrue("ATM call should be flagged as official NSE quote", atm.callPlan.isOfficialNseQuote)
        assertEquals(182.45, atm.callPlan.buyPrice, 0.01)
        assertEquals(182.10, atm.callPlan.bidPrice ?: 0.0, 0.01)
        assertEquals(182.75, atm.callPlan.askPrice ?: 0.0, 0.01)
        assertEquals(1_450_000L, atm.callPlan.openInterest)
        assertEquals(125_000L, atm.callPlan.changeInOi)
        assertEquals(3_200_000L, atm.callPlan.tradedVolume)
        assertEquals(14.8, atm.callPlan.contract.impliedVolatilityPct, 0.01)
        assertTrue("SL < Buy < T1 < T2 for official NSE CE", atm.callPlan.stopLossPrice < atm.callPlan.buyPrice && atm.callPlan.buyPrice < atm.callPlan.target1Price && atm.callPlan.target1Price < atm.callPlan.target2Price)
    }
}
