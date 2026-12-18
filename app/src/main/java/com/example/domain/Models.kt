package com.example.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class Candle(
    val timestampSec: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Long
)

enum class Timeframe(
    val label: String,
    val apiRange: String,
    val apiInterval: String
) {
    FIVE_MIN("5m", "1d", "5m"),
    TEN_MIN("10m", "5d", "5m"), // aggregated into 10m OHLCV candles from real 5m feed
    FIFTEEN_MIN("15m", "5d", "15m"),
    ONE_DAY("1D", "1d", "5m"),
    ONE_MONTH("1M", "1mo", "1h"),
    THREE_MONTH("3M", "3mo", "1d")
}

enum class OptionTimeframe(
    val shortLabel: String,
    val label: String,
    val stopAtrScale: Double,
    val target1AtrScale: Double,
    val target2AtrScale: Double,
    val apiRange: String,
    val apiInterval: String
) {
    MIN_5("5m", "5 Min", 0.55, 0.95, 1.50, "1d", "5m"),
    MIN_10("10m", "10 Min", 0.72, 1.25, 1.95, "5d", "5m"),
    MIN_15("15m", "15 Min", 0.90, 1.55, 2.40, "5d", "15m")
}

data class MarketQuote(
    val symbol: String,
    val companyName: String,
    val price: Double,
    val previousClose: Double,
    val dayHigh: Double,
    val dayLow: Double,
    val volume: Long,
    val marketState: String,
    val currency: String,
    val timestampMs: Long,
    val intradayCandles: List<Candle>,
    val dailyCandles: List<Candle>,
    val isFromCache: Boolean = false
) {
    val displaySymbol: String get() = IndianMarketConfig.displaySymbol(symbol)
    val exchangeBadge: String get() = IndianMarketConfig.exchangeBadge(symbol)
    val isIndex: Boolean get() = IndianMarketConfig.isIndexSymbol(symbol)
    val change: Double get() = price - previousClose
    val changePercent: Double get() = if (previousClose > 0.0) (change / previousClose) * 100.0 else 0.0
    val isPositive: Boolean get() = change >= 0.0
}

enum class SignalType(val displayLabel: String, val shortLabel: String) {
    STRONG_BUY("STRONG BUY CE", "BUY CE+"),
    BUY("BUY CE", "BUY CE"),
    NEUTRAL("HOLD / WAIT", "WAIT"),
    SELL("BUY PE", "BUY PE"),
    STRONG_SELL("STRONG BUY PE", "BUY PE+");

    val isBullish: Boolean get() = this == STRONG_BUY || this == BUY
    val isBearish: Boolean get() = this == STRONG_SELL || this == SELL
    val isActionable: Boolean get() = this != NEUTRAL
}

enum class OptionType(val code: String, val label: String) {
    CALL("CE", "CE (CALL)"),
    PUT("PE", "PE (PUT)")
}

enum class RiskProfile(
    val label: String,
    val description: String,
    val stopAtrMultiplier: Double,
    val target1AtrMultiplier: Double,
    val target2AtrMultiplier: Double,
    val defaultOtmSteps: Int,
    val minConvictionForAction: Int
) {
    CONSERVATIVE(
        label = "Conservative",
        description = "Wider SL, ATM strikes, high-conviction monthly F&O setups",
        stopAtrMultiplier = 1.5,
        target1AtrMultiplier = 2.0,
        target2AtrMultiplier = 3.2,
        defaultOtmSteps = 0,
        minConvictionForAction = 64
    ),
    BALANCED(
        label = "Balanced",
        description = "Standard ATR risk/reward, slight OTM CE/PE, steady entries",
        stopAtrMultiplier = 1.2,
        target1AtrMultiplier = 2.0,
        target2AtrMultiplier = 3.4,
        defaultOtmSteps = 1,
        minConvictionForAction = 56
    ),
    AGGRESSIVE(
        label = "Aggressive",
        description = "Tight SL, momentum OTM strikes, faster intraday triggers",
        stopAtrMultiplier = 0.85,
        target1AtrMultiplier = 1.8,
        target2AtrMultiplier = 3.2,
        defaultOtmSteps = 2,
        minConvictionForAction = 50
    )
}

enum class ThemeMode(val label: String) {
    DARK("Dark Terminal"),
    LIGHT("Light Crisp"),
    SYSTEM("System")
}

data class IndicatorSnapshot(
    val ema9: Double,
    val ema21: Double,
    val rsi14: Double,
    val macdLine: Double,
    val macdSignal: Double,
    val macdHistogram: Double,
    val atr14: Double,
    val vwap: Double,
    val historicalVolatility: Double,
    val volumeRatio: Double,
    val ema9Series: List<Double>,
    val ema21Series: List<Double>
)

data class OptionContractSuggestion(
    val symbol: String,
    val optionType: OptionType,
    val strike: Double,
    val expiryLabel: String,
    val expiryIso: String,
    val expiryKind: String,
    val dteDays: Int,
    val lotSize: Int,
    val estimatedPremium: Double,
    val optionEntry: Double,
    val optionStopLoss: Double,
    val optionTarget1: Double,
    val optionTarget2: Double,
    val breakEven: Double,
    val impliedVolatilityPct: Double,
    val delta: Double,
    val gamma: Double,
    val thetaPerDay: Double,
    val vegaPerPct: Double,
    val suggestedLots: Int,
    val maxRiskRupees: Double,
    val riskRewardRatio: Double
) {
    val totalQuantity: Int get() = suggestedLots * lotSize
    val capitalPerLot: Double get() = estimatedPremium * lotSize
    val displaySymbol: String get() = IndianMarketConfig.displaySymbol(symbol)

    val contractTitle: String
        get() {
            val strikeStr = if (strike % 1.0 == 0.0) {
                strike.toInt().toString()
            } else {
                String.format(Locale.US, "%.2f", strike).trimEnd('0').trimEnd('.')
            }
            return "$displaySymbol $strikeStr ${optionType.code} · $expiryLabel"
        }
}

enum class StrikeActionType(val badge: String, val headline: String) {
    STRONG_BUY("STRONG BUY", "Strong Buy Setup"),
    BUY("BUY", "Buy on Entry"),
    WAIT("WAIT", "Wait / Neutral"),
    SELL_EXIT("AVOID / SELL", "Against Trend — Avoid / Exit")
}

data class StrikeTradePlan(
    val contract: OptionContractSuggestion,
    val timeframe: OptionTimeframe,
    val action: StrikeActionType,
    val conviction: Int,
    val buyPrice: Double,
    val stopLossPrice: Double,
    val target1Price: Double,
    val target2Price: Double,
    val spotEntry: Double,
    val spotStopLoss: Double,
    val spotTarget1: Double,
    val spotTarget2: Double,
    val profitAtTarget1PerLot: Double,
    val lossAtStopLossPerLot: Double,
    val gainPctT1: Double,
    val riskPctSl: Double,
    val rsi14: Double,
    val emaBias: String,
    val macdBias: String,
    val vwapBias: String,
    val rationale: String,
    val isOfficialNseQuote: Boolean = false,
    val bidPrice: Double? = null,
    val askPrice: Double? = null,
    val openInterest: Long? = null,
    val changeInOi: Long? = null,
    val tradedVolume: Long? = null
)

data class NseOptionQuote(
    val strike: Double,
    val optionType: OptionType,
    val expiryDate: String,
    val ltp: Double,
    val bid: Double,
    val ask: Double,
    val ivPct: Double,
    val openInterest: Long,
    val changeInOi: Long,
    val volume: Long
)

data class NseChainSnapshot(
    val symbol: String,
    val expiryDate: String,
    val underlyingValue: Double?,
    val timestampText: String,
    val quotesByKey: Map<String, NseOptionQuote>
) {
    fun findLeg(strike: Double, optionType: OptionType): NseOptionQuote? {
        val exactKey = "${strike.toLong()}_${optionType.code}"
        quotesByKey[exactKey]?.let { return it }
        return quotesByKey.values.firstOrNull {
            kotlin.math.abs(it.strike - strike) < 0.25 && it.optionType == optionType
        }
    }
}

sealed class NseConnectionStatus {
    data object Idle : NseConnectionStatus()
    data object Connecting : NseConnectionStatus()
    data class Connected(val message: String, val latencyMs: Long, val timestamp: String) : NseConnectionStatus()
    data class Fallback(val reason: String) : NseConnectionStatus()
}

data class OptionChainRow(
    val strike: Double,
    val isAtm: Boolean,
    val callPlan: StrikeTradePlan,
    val putPlan: StrikeTradePlan
)

data class SignalBreakdownItem(
    val label: String,
    val valueText: String,
    val sentimentScore: Double, // -1.0 (strongly bearish) to +1.0 (strongly bullish)
    val note: String
)

data class TradingSignal(
    val quote: MarketQuote,
    val signalType: SignalType,
    val conviction: Int, // 0..100
    val entryPrice: Double,
    val stopLossPrice: Double,
    val target1Price: Double,
    val target2Price: Double,
    val riskRewardRatio: Double,
    val indicators: IndicatorSnapshot,
    val breakdown: List<SignalBreakdownItem>,
    val primaryContract: OptionContractSuggestion,
    val summary: String,
    val generatedAtMs: Long = System.currentTimeMillis()
) {
    val symbol: String get() = quote.symbol
    val displaySymbol: String get() = quote.displaySymbol
    val isIndex: Boolean get() = quote.isIndex
    val upsidePct: Double
        get() = if (entryPrice > 0.0) ((target1Price - entryPrice) / entryPrice) * 100.0 else 0.0
    val riskPct: Double
        get() = if (entryPrice > 0.0) kotlin.math.abs((entryPrice - stopLossPrice) / entryPrice) * 100.0 else 0.0
}

enum class AlertRuleType(val label: String, val unitSuffix: String) {
    PRICE_ABOVE("Price Above", "₹"),
    PRICE_BELOW("Price Below", "₹"),
    RSI_ABOVE("RSI Overbought", "RSI"),
    RSI_BELOW("RSI Oversold", "RSI"),
    SIGNAL_BUY("Buy CE Signal", ""),
    SIGNAL_SELL("Buy PE Signal", "")
}

data class AlertRule(
    val id: Long = 0,
    val symbol: String,
    val ruleType: AlertRuleType,
    val threshold: Double,
    val isEnabled: Boolean = true,
    val lastTriggeredMs: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis()
) {
    val displaySymbol: String get() = IndianMarketConfig.displaySymbol(symbol)
}

enum class SignalStatus(val label: String) {
    ACTIVE("ACTIVE"),
    TARGET_1_HIT("T1 HIT"),
    TARGET_2_HIT("T2 HIT"),
    STOPPED_OUT("SL HIT"),
    ALERT_FIRED("ALERT")
}

data class SignalHistoryEntry(
    val id: Long = 0,
    val symbol: String,
    val signalType: String,
    val contractLabel: String,
    val entryPrice: Double,
    val stopLossPrice: Double,
    val target1Price: Double,
    val target2Price: Double,
    val status: SignalStatus,
    val note: String,
    val timestampMs: Long = System.currentTimeMillis()
) {
    val displaySymbol: String get() = IndianMarketConfig.displaySymbol(symbol)

    val formattedTime: String
        get() = SimpleDateFormat("MMM d · HH:mm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }.format(Date(timestampMs)) + " IST"
}

data class SymbolSearchResult(
    val symbol: String,
    val name: String,
    val exchange: String,
    val quoteType: String
) {
    val displaySymbol: String get() = IndianMarketConfig.displaySymbol(symbol)
}

data class UserPreferences(
    val pollingIntervalSeconds: Int = 30, // 0 = manual
    val signalFlipAlertsEnabled: Boolean = true,
    val stopLossTargetAlertsEnabled: Boolean = true,
    val volatilityAlertsEnabled: Boolean = true,
    val nseOfficialEnabled: Boolean = true,
    val riskProfile: RiskProfile = RiskProfile.BALANCED,
    val capitalPerTrade: Double = 50_000.0,
    val themeMode: ThemeMode = ThemeMode.DARK
)

enum class InstrumentFilter(val label: String) {
    ALL("All"),
    INDICES("Indices F&O"),
    STOCKS("Stocks F&O")
}

enum class SignalFilter(val label: String) {
    ALL("All"),
    STRONG_BUY("Strong CE"),
    CALLS("Buy CE"),
    PUTS("Buy PE"),
    STRONG_SELL("Strong PE")
}

sealed class DataFeedStatus {
    data object Loading : DataFeedStatus()
    data class Live(val updatedAtMs: Long) : DataFeedStatus()
    data class Syncing(val lastUpdatedAtMs: Long) : DataFeedStatus()
    data class Cached(val message: String, val updatedAtMs: Long) : DataFeedStatus()
    data class Error(val message: String) : DataFeedStatus()
}
