package com.example.data.ai

import android.util.Log
import com.example.domain.IndianMarketConfig
import com.example.domain.MarketQuote
import com.example.domain.OptionTimeframe
import com.example.domain.StrikeTradePlan
import com.example.domain.TradingSignal
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.util.Locale

private const val TAG = "GeminiMarketAnalyst"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface AiInsightState {
    data object Idle : AiInsightState
    data object Loading : AiInsightState
    data class Streaming(val text: String) : AiInsightState
    data class Success(val text: String) : AiInsightState
    data class Error(val message: String) : AiInsightState
}

/**
 * Gemini market research analyst backed by Firebase AI Logic (`Firebase.ai`) and App Check.
 * Uses `gemini-4-hydrogen` (`ThinkingLevel.LOW`) with split-timeout failover to
 * `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) on transient errors only.
 */
class GeminiMarketAnalyst {

    private val analystSystemInstruction = content {
        text(
            "You are a concise, objective quantitative F&O analyst for the Indian stock market " +
                "(NSE/BSE, INR/₹, CE/PE options, IST). Only analyze the numbers provided in the prompt; " +
                "never invent live prices, news, or expiry dates. Keep replies crisp with short bullet points " +
                "(no markdown tables), highlight key risk/stop-loss discipline, theta decay when relevant, " +
                "and remind the trader briefly that this is educational analysis, not SEBI-registered advice."
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = analystSystemInstruction,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW keeps latency crisp.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun streamPrompt(
        prompt: String,
        onState: (AiInsightState) -> Unit
    ) {
        try {
            onState(AiInsightState.Loading)
            val fullText = runWithFallback { model ->
                onState(AiInsightState.Loading)
                val accumulated = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onState(AiInsightState.Streaming(accumulated.toString()))
                    }
                }
                accumulated.toString()
            }
            if (fullText.isNotBlank()) {
                onState(AiInsightState.Success(fullText.trim()))
            } else {
                onState(AiInsightState.Error("Gemini returned an empty response. Please try again."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini streaming timed out after fallback attempt", e)
            onState(AiInsightState.Error("AI analysis timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini analysis failed", e)
            onState(AiInsightState.Error(e.localizedMessage ?: "AI analysis failed. Check connection."))
        }
    }

    fun buildSetupPrompt(
        signal: TradingSignal,
        timeframe: OptionTimeframe,
        hasOfficialNseData: Boolean
    ): String {
        val q = signal.quote
        val opt = signal.primaryContract
        val ind = signal.indicators
        return buildString {
            appendLine("Analyze this live Indian F&O setup concisely (max 150 words):")
            appendLine("Symbol: ${signal.displaySymbol} (${q.companyName}) [${q.exchangeBadge}]")
            appendLine("Spot: ${IndianMarketConfig.formatInr(q.price)} (${fmtPct(q.changePercent)} today), Day Range: ${IndianMarketConfig.formatInr(q.dayLow, 0)}–${IndianMarketConfig.formatInr(q.dayHigh, 0)}")
            appendLine("Timeframe focus: ${timeframe.label}, Data source: ${if (hasOfficialNseData) "NSE Official live chain" else "Yahoo Finance + Black-Scholes estimate"}")
            appendLine("Signal: ${signal.signalType.displayLabel}, Conviction: ${signal.conviction}/100, R:R 1:${fmt2(signal.riskRewardRatio)}")
            appendLine("Spot Plan: Entry ${IndianMarketConfig.formatInr(signal.entryPrice)}, SL ${IndianMarketConfig.formatInr(signal.stopLossPrice)}, T1 ${IndianMarketConfig.formatInr(signal.target1Price)}, T2 ${IndianMarketConfig.formatInr(signal.target2Price)}")
            appendLine("Suggested Option: ${opt.contractTitle} (${opt.expiryKind}, ${opt.dteDays} DTE, Lot ${opt.lotSize}) | Buy ${IndianMarketConfig.formatInr(opt.optionEntry)}, SL ${IndianMarketConfig.formatInr(opt.optionStopLoss)}, T1 ${IndianMarketConfig.formatInr(opt.optionTarget1)}, T2 ${IndianMarketConfig.formatInr(opt.optionTarget2)}")
            appendLine("Greeks & Indicators: Delta ${fmt2(opt.delta)}, Theta ${IndianMarketConfig.formatInr(opt.thetaPerDay, 1)}/day, IV ${fmt1(opt.impliedVolatilityPct)}%, RSI(14) ${fmt1(ind.rsi14)}, MACD hist ${fmt2(ind.macdHistogram)}, EMA9 ${IndianMarketConfig.formatInr(ind.ema9, 1)} vs EMA21 ${IndianMarketConfig.formatInr(ind.ema21, 1)}")
            appendLine("Give: 1) Setup Verdict, 2) Key Execution Levels & SL tip, 3) Main Risk/Theta Note.")
        }
    }

    fun buildStrikePrompt(plan: StrikeTradePlan): String {
        val opt = plan.contract
        return buildString {
            appendLine("Explain this clicked Indian option chain strike trade plan concisely (max 140 words):")
            appendLine("Contract: ${opt.contractTitle} (${opt.expiryKind}, ${opt.dteDays} DTE, Lot ${opt.lotSize})")
            appendLine("Timeframe: ${plan.timeframe.label}, Source: ${if (plan.isOfficialNseQuote) "NSE Official Live LTP" else "Black-Scholes Estimate"}")
            appendLine("Engine Verdict: ${plan.action.badge} — ${plan.action.headline} (Conviction ${plan.conviction}/100)")
            appendLine("Option Levels (₹/unit): Buy ${IndianMarketConfig.formatInr(plan.buyPrice)}, SL ${IndianMarketConfig.formatInr(plan.stopLossPrice)} (-${fmt1(plan.riskPctSl)}%), T1 ${IndianMarketConfig.formatInr(plan.target1Price)} (+${fmt1(plan.gainPctT1)}%), T2 ${IndianMarketConfig.formatInr(plan.target2Price)}")
            appendLine("1 Lot P&L: Capital ${IndianMarketConfig.formatInr(opt.capitalPerLot, 0)}, Profit@T1 +${IndianMarketConfig.formatInr(plan.profitAtTarget1PerLot, 0)}, Loss@SL -${IndianMarketConfig.formatInr(plan.lossAtStopLossPerLot, 0)}, R:R 1:${fmt2(opt.riskRewardRatio)}")
            appendLine("Spot Levels: Spot ${IndianMarketConfig.formatInr(plan.spotEntry, 0)}, SL ${IndianMarketConfig.formatInr(plan.spotStopLoss, 0)}, T1 ${IndianMarketConfig.formatInr(plan.spotTarget1, 0)}, RSI(${plan.timeframe.shortLabel}) ${fmt1(plan.rsi14)}")
            appendLine("Greeks: Delta ${fmt2(opt.delta)}, Theta ${IndianMarketConfig.formatInr(opt.thetaPerDay, 1)}/day, IV ${fmt1(opt.impliedVolatilityPct)}%")
            if (plan.isOfficialNseQuote) {
                appendLine("Live NSE Depth: Bid ${plan.bidPrice?.let { IndianMarketConfig.formatInr(it, 2) } ?: "—"}, Ask ${plan.askPrice?.let { IndianMarketConfig.formatInr(it, 2) } ?: "—"}, OI ${plan.openInterest ?: 0}, Chg OI ${plan.changeInOi ?: 0}, Volume ${plan.tradedVolume ?: 0}")
            }
            appendLine("Tell the trader clearly: whether this strike looks favorable to buy, wait, or avoid on the ${plan.timeframe.shortLabel} chart, how to manage SL/T1, and the biggest risk.")
        }
    }

    fun buildPulseBriefingPrompt(
        indices: List<MarketQuote>,
        signals: List<TradingSignal>
    ): String = buildString {
        appendLine("Give a crisp Indian NSE/BSE F&O market briefing from this live snapshot (max 150 words):")
        if (indices.isNotEmpty()) {
            appendLine("Indices:")
            indices.forEach { q ->
                appendLine("- ${q.displaySymbol}: ${IndianMarketConfig.formatInr(q.price, 1)} (${fmtPct(q.changePercent)})")
            }
        }
        val topSignals = signals.sortedByDescending { it.conviction }.take(6)
        if (topSignals.isNotEmpty()) {
            appendLine("Top Watchlist Signals:")
            topSignals.forEach { s ->
                appendLine("- ${s.displaySymbol}: ${s.signalType.displayLabel} (${s.conviction}%), Spot ${IndianMarketConfig.formatInr(s.entryPrice, 0)}, Option ${s.primaryContract.contractTitle} Buy ${IndianMarketConfig.formatInr(s.primaryContract.optionEntry, 1)} SL ${IndianMarketConfig.formatInr(s.primaryContract.optionStopLoss, 1)} T1 ${IndianMarketConfig.formatInr(s.primaryContract.optionTarget1, 1)}")
            }
        }
        appendLine("Summarize: 1) Overall Market Tone, 2) Top 2 Bullish/Bearish Setups to Watch, 3) Risk Management Note.")
    }

    fun buildQuestionPrompt(
        question: String,
        indices: List<MarketQuote>,
        signals: List<TradingSignal>
    ): String = buildString {
        appendLine("User question about Indian stock/F&O markets: $question")
        if (indices.isNotEmpty()) {
            appendLine("Live Indices Context:")
            indices.take(5).forEach { q ->
                append("${q.displaySymbol} ${IndianMarketConfig.formatInr(q.price, 0)} (${fmtPct(q.changePercent)}); ")
            }
            appendLine()
        }
        if (signals.isNotEmpty()) {
            appendLine("Active Watchlist Context:")
            signals.take(8).forEach { s ->
                append("${s.displaySymbol}:${s.signalType.displayLabel}(${s.conviction}%,Spot ${IndianMarketConfig.formatInr(s.entryPrice, 0)},SL ${IndianMarketConfig.formatInr(s.stopLossPrice, 0)},T1 ${IndianMarketConfig.formatInr(s.target1Price, 0)}); ")
            }
            appendLine()
        }
        appendLine("Answer clearly and concisely (max 150 words) using only these figures when referencing current prices.")
    }

    private fun fmtPct(v: Double): String = String.format(Locale.US, "%+.2f%%", v)
    private fun fmt1(v: Double): String = String.format(Locale.US, "%.1f", v)
    private fun fmt2(v: Double): String = String.format(Locale.US, "%.2f", v)
}
