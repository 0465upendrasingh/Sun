package com.example.domain

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt

object TechnicalIndicatorEngine {

    fun calculateSnapshot(
        intradayCandles: List<Candle>,
        dailyCandles: List<Candle>
    ): IndicatorSnapshot {
        val analysisCandles = if (intradayCandles.size >= 26) intradayCandles else dailyCandles
        val closes = analysisCandles.map { it.close }
        val dailyCloses = if (dailyCandles.isNotEmpty()) dailyCandles.map { it.close } else closes

        val ema9Series = emaSeries(closes, 9)
        val ema21Series = emaSeries(closes, 21)
        val ema9 = ema9Series.lastOrNull() ?: closes.lastOrNull() ?: 0.0
        val ema21 = ema21Series.lastOrNull() ?: closes.lastOrNull() ?: 0.0

        val rsiValue = rsi(closes, 14)
        val macdResult = macd(closes, 12, 26, 9)

        // Prefer daily ATR for swing/options risk sizing; fall back to intraday scaled up
        val atrSource = if (dailyCandles.size >= 15) dailyCandles else analysisCandles
        val rawAtr = atr(atrSource, 14)
        val lastPrice = closes.lastOrNull() ?: 1.0
        val atr14 = if (rawAtr > 0.0) rawAtr else lastPrice * 0.015

        val vwapValue = vwap(if (intradayCandles.isNotEmpty()) intradayCandles else analysisCandles)
        val hv = historicalVolatility(dailyCloses, 20)
        val volRatio = volumeRatio(if (intradayCandles.size >= 10) intradayCandles else analysisCandles)

        return IndicatorSnapshot(
            ema9 = ema9,
            ema21 = ema21,
            rsi14 = rsiValue,
            macdLine = macdResult.macdLine,
            macdSignal = macdResult.signalLine,
            macdHistogram = macdResult.histogram,
            atr14 = atr14,
            vwap = vwapValue,
            historicalVolatility = hv,
            volumeRatio = volRatio,
            ema9Series = ema9Series,
            ema21Series = ema21Series
        )
    }

    fun emaSeries(values: List<Double>, period: Int): List<Double> {
        if (values.isEmpty() || period <= 0) return emptyList()
        val k = 2.0 / (period + 1.0)
        val out = MutableList(values.size) { 0.0 }
        var prev = values.first()
        out[0] = prev
        for (i in 1 until values.size) {
            prev = values[i] * k + prev * (1.0 - k)
            out[i] = prev
        }
        return out
    }

    fun rsi(closes: List<Double>, period: Int = 14): Double {
        if (closes.size <= period) {
            if (closes.size < 2) return 50.0
            var gains = 0.0
            var losses = 0.0
            for (i in 1 until closes.size) {
                val diff = closes[i] - closes[i - 1]
                if (diff >= 0) gains += diff else losses += -diff
            }
            if (losses == 0.0) return if (gains == 0.0) 50.0 else 100.0
            val rs = gains / losses
            return 100.0 - (100.0 / (1.0 + rs))
        }

        var avgGain = 0.0
        var avgLoss = 0.0
        for (i in 1..period) {
            val diff = closes[i] - closes[i - 1]
            if (diff >= 0) avgGain += diff else avgLoss += -diff
        }
        avgGain /= period
        avgLoss /= period

        for (i in (period + 1) until closes.size) {
            val diff = closes[i] - closes[i - 1]
            val gain = if (diff > 0) diff else 0.0
            val loss = if (diff < 0) -diff else 0.0
            avgGain = ((avgGain * (period - 1)) + gain) / period
            avgLoss = ((avgLoss * (period - 1)) + loss) / period
        }

        if (avgLoss == 0.0) return if (avgGain == 0.0) 50.0 else 100.0
        val rs = avgGain / avgLoss
        return (100.0 - (100.0 / (1.0 + rs))).coerceIn(0.0, 100.0)
    }

    data class MacdResult(val macdLine: Double, val signalLine: Double, val histogram: Double)

    fun macd(
        closes: List<Double>,
        fastPeriod: Int = 12,
        slowPeriod: Int = 26,
        signalPeriod: Int = 9
    ): MacdResult {
        if (closes.size < 3) return MacdResult(0.0, 0.0, 0.0)
        val fast = emaSeries(closes, fastPeriod)
        val slow = emaSeries(closes, slowPeriod)
        val macdLineSeries = fast.zip(slow) { f, s -> f - s }
        val signalSeries = emaSeries(macdLineSeries, signalPeriod)
        val macdLine = macdLineSeries.last()
        val signalLine = signalSeries.last()
        return MacdResult(macdLine, signalLine, macdLine - signalLine)
    }

    fun atr(candles: List<Candle>, period: Int = 14): Double {
        if (candles.isEmpty()) return 0.0
        if (candles.size == 1) return max(0.0, candles[0].high - candles[0].low)

        val trueRanges = mutableListOf<Double>()
        for (i in 1 until candles.size) {
            val current = candles[i]
            val prevClose = candles[i - 1].close
            val tr = max(
                current.high - current.low,
                max(abs(current.high - prevClose), abs(current.low - prevClose))
            )
            trueRanges.add(tr)
        }
        val window = if (trueRanges.size >= period) trueRanges.takeLast(period) else trueRanges
        return window.average()
    }

    fun vwap(candles: List<Candle>): Double {
        if (candles.isEmpty()) return 0.0
        var pvSum = 0.0
        var volSum = 0.0
        for (c in candles) {
            val typical = (c.high + c.low + c.close) / 3.0
            val v = c.volume.toDouble()
            if (v > 0.0) {
                pvSum += typical * v
                volSum += v
            }
        }
        return if (volSum > 0.0) pvSum / volSum else candles.last().close
    }

    fun historicalVolatility(dailyCloses: List<Double>, period: Int = 20): Double {
        if (dailyCloses.size < 5) return 0.28
        val slice = if (dailyCloses.size > period + 1) dailyCloses.takeLast(period + 1) else dailyCloses
        val returns = mutableListOf<Double>()
        for (i in 1 until slice.size) {
            val prev = slice[i - 1]
            val curr = slice[i]
            if (prev > 0.0 && curr > 0.0) {
                returns.add(ln(curr / prev))
            }
        }
        if (returns.size < 3) return 0.28
        val mean = returns.average()
        val variance = returns.map { (it - mean) * (it - mean) }.average()
        val annualized = sqrt(variance) * sqrt(252.0)
        return annualized.coerceIn(0.10, 1.80)
    }

    fun volumeRatio(candles: List<Candle>): Double {
        if (candles.size < 5) return 1.0
        val nonZero = candles.map { it.volume }.filter { it > 0L }
        if (nonZero.size < 4) return 1.0
        val recent = nonZero.takeLast(2).average()
        val baseline = nonZero.dropLast(2).average()
        return if (baseline > 0.0) (recent / baseline).coerceIn(0.2, 6.0) else 1.0
    }

    /**
     * Groups lower-timeframe OHLCV candles (e.g. 5m) into higher buckets (e.g. 10m, 15m).
     */
    fun aggregateCandles(candles: List<Candle>, bucketCount: Int): List<Candle> {
        if (bucketCount <= 1 || candles.size < bucketCount) return candles
        return candles.chunked(bucketCount).map { group ->
            Candle(
                timestampSec = group.first().timestampSec,
                open = group.first().open,
                high = group.maxOf { it.high },
                low = group.minOf { it.low },
                close = group.last().close,
                volume = group.sumOf { it.volume }
            )
        }
    }
}
