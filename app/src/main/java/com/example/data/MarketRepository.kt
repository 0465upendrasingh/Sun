package com.example.data

import com.example.data.local.AlertRuleDao
import com.example.data.local.AlertRuleEntity
import com.example.data.local.AppDatabase
import com.example.data.local.CachedQuoteDao
import com.example.data.local.CachedQuoteEntity
import com.example.data.local.SignalHistoryDao
import com.example.data.local.SignalHistoryEntity
import com.example.data.local.WatchlistDao
import com.example.data.local.WatchlistSymbolEntity
import com.example.data.network.YahooChartResult
import com.example.data.network.YahooFinanceClient
import com.example.domain.AlertRule
import com.example.domain.AlertRuleType
import com.example.domain.Candle
import com.example.domain.IndianMarketConfig
import com.example.domain.MarketQuote
import com.example.domain.SignalHistoryEntry
import com.example.domain.SignalStatus
import com.example.domain.SignalType
import com.example.domain.SymbolSearchResult
import com.example.domain.Timeframe
import com.example.domain.TradingSignal
import com.example.domain.UserPreferences
import com.example.notifications.TradingNotificationManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

class MarketRepository(
    private val watchlistDao: WatchlistDao,
    private val cachedQuoteDao: CachedQuoteDao,
    private val signalHistoryDao: SignalHistoryDao,
    private val alertRuleDao: AlertRuleDao,
    private val notificationManager: TradingNotificationManager
) {
    private val lastSignalTypeBySymbol = mutableMapOf<String, SignalType>()
    private val lastVolatilityAlertMs = mutableMapOf<String, Long>()

    val watchlist: Flow<List<WatchlistSymbolEntity>> = watchlistDao.observeWatchlist()

    val signalHistory: Flow<List<SignalHistoryEntry>> = signalHistoryDao.observeHistory().map { list ->
        list.map { it.toDomain() }
    }

    val alertRules: Flow<List<AlertRule>> = alertRuleDao.observeRules().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun ensureDefaultWatchlist() {
        val existing = watchlistDao.getWatchlistOnce()
        val hasOnlyNonIndian = existing.isNotEmpty() && existing.none { isIndianSymbol(it.symbol) }
        if (existing.isEmpty() || hasOnlyNonIndian) {
            watchlistDao.clearAll()
            watchlistDao.insertAllIgnore(AppDatabase.DEFAULT_WATCHLIST)
        }
    }

    suspend fun resetDefaultWatchlist() {
        watchlistDao.clearAll()
        watchlistDao.insertAllIgnore(AppDatabase.DEFAULT_WATCHLIST)
    }

    suspend fun addSymbol(symbol: String, companyName: String) {
        val clean = IndianMarketConfig.normalizeInputSymbol(symbol)
        if (clean.isEmpty() || !isIndianSymbol(clean)) return
        val existing = watchlistDao.getWatchlistOnce()
        if (existing.any { it.symbol == clean }) return
        watchlistDao.insert(
            WatchlistSymbolEntity(
                symbol = clean,
                companyName = companyName.ifBlank { IndianMarketConfig.displaySymbol(clean) },
                sortOrder = existing.size
            )
        )
    }

    suspend fun removeSymbol(symbol: String) {
        watchlistDao.deleteBySymbol(symbol.trim().uppercase(Locale.US))
    }

    suspend fun addAlertRule(symbol: String, ruleType: AlertRuleType, threshold: Double): Long {
        return alertRuleDao.insert(
            AlertRuleEntity(
                symbol = IndianMarketConfig.normalizeInputSymbol(symbol),
                ruleType = ruleType.name,
                threshold = threshold,
                isEnabled = true
            )
        )
    }

    suspend fun toggleAlertRule(id: Long, enabled: Boolean) {
        alertRuleDao.setEnabled(id, enabled)
    }

    suspend fun deleteAlertRule(id: Long) {
        alertRuleDao.deleteById(id)
    }

    suspend fun trackSignal(signal: TradingSignal) {
        val opt = signal.primaryContract
        signalHistoryDao.insert(
            SignalHistoryEntity(
                symbol = signal.symbol,
                signalType = signal.signalType.displayLabel,
                contractLabel = opt.contractTitle,
                entryPrice = opt.optionEntry,
                stopLossPrice = opt.optionStopLoss,
                target1Price = opt.optionTarget1,
                target2Price = opt.optionTarget2,
                status = SignalStatus.ACTIVE.name,
                note = "Spot ${fmt(signal.entryPrice)} · ${opt.suggestedLots} lot(s) (${opt.totalQuantity} qty) · Risk ${IndianMarketConfig.formatInr(opt.maxRiskRupees, 0)}"
            )
        )
    }

    suspend fun trackStrikePlan(plan: com.example.domain.StrikeTradePlan) {
        val opt = plan.contract
        signalHistoryDao.insert(
            SignalHistoryEntity(
                symbol = opt.symbol,
                signalType = "${plan.timeframe.shortLabel} · ${plan.action.badge}",
                contractLabel = opt.contractTitle,
                entryPrice = plan.buyPrice,
                stopLossPrice = plan.stopLossPrice,
                target1Price = plan.target1Price,
                target2Price = plan.target2Price,
                status = SignalStatus.ACTIVE.name,
                note = "${plan.timeframe.label} · Spot ${fmt(plan.spotEntry)} · Lot ${opt.lotSize} · Est T1 +${IndianMarketConfig.formatInr(plan.profitAtTarget1PerLot, 0)}"
            )
        )
    }

    suspend fun deleteHistoryEntry(id: Long) {
        signalHistoryDao.deleteById(id)
    }

    suspend fun clearHistory() {
        signalHistoryDao.clearHistory()
    }

    suspend fun loadCachedQuotes(): List<MarketQuote> = withContext(Dispatchers.IO) {
        cachedQuoteDao.getAllOnce()
            .filter { isIndianSymbol(it.symbol) }
            .map { it.toDomain() }
    }

    suspend fun fetchIndicesQuotes(): List<MarketQuote> = withContext(Dispatchers.IO) {
        val indices = listOf(
            "^NSEI" to "NIFTY 50",
            "^NSEBANK" to "BANK NIFTY",
            "^BSESN" to "BSE SENSEX",
            "^CNXFIN" to "FIN NIFTY",
            "^INDIAVIX" to "India VIX"
        )
        coroutineScope {
            indices.map { (sym, fallbackName) ->
                async {
                    fetchQuoteWithFallback(sym, fallbackName)
                }
            }.awaitAll().filterNotNull()
        }
    }

    suspend fun fetchQuotesForSymbols(
        items: List<WatchlistSymbolEntity>
    ): Result<List<MarketQuote>> = withContext(Dispatchers.IO) {
        val indianItems = items.filter { isIndianSymbol(it.symbol) }
        if (indianItems.isEmpty()) return@withContext Result.success(emptyList())
        val fetched = coroutineScope {
            indianItems.map { item ->
                async {
                    fetchQuoteWithFallback(item.symbol, item.companyName)
                }
            }.awaitAll().filterNotNull()
        }
        if (fetched.isNotEmpty()) {
            cachedQuoteDao.upsertAll(fetched.map { it.toCachedEntity() })
            Result.success(fetched)
        } else {
            val cached = cachedQuoteDao.getAllOnce()
                .filter { entity -> indianItems.any { it.symbol == entity.symbol } }
                .map { it.toDomain() }
            if (cached.isNotEmpty()) {
                Result.success(cached)
            } else {
                Result.failure(Exception("Unable to reach live NSE/BSE feed. Check internet connection."))
            }
        }
    }

    suspend fun fetchChartForTimeframe(
        symbol: String,
        timeframe: Timeframe
    ): List<Candle> = withContext(Dispatchers.IO) {
        val chart = fetchChartRaw(symbol, timeframe.apiRange, timeframe.apiInterval)
        val raw = chart?.let { parseCandles(it) } ?: emptyList()
        if (timeframe == Timeframe.TEN_MIN) {
            com.example.domain.TechnicalIndicatorEngine.aggregateCandles(raw, 2)
        } else {
            raw
        }
    }

    suspend fun fetchCandlesForOptionTimeframe(
        symbol: String,
        timeframe: com.example.domain.OptionTimeframe
    ): List<Candle> = withContext(Dispatchers.IO) {
        val chart = fetchChartRaw(symbol, timeframe.apiRange, timeframe.apiInterval)
        val raw = chart?.let { parseCandles(it) } ?: emptyList()
        if (timeframe == com.example.domain.OptionTimeframe.MIN_10) {
            com.example.domain.TechnicalIndicatorEngine.aggregateCandles(raw, 2)
        } else {
            raw
        }
    }

    /**
     * Attempts to fetch the real official NSE India option chain (LTP, Bid, Ask, IV, OI, Volume).
     * Returns failure transparently if nseindia.com blocks the network request or symbol is BSE/VIX.
     */
    suspend fun fetchNseOptionChain(
        symbol: String
    ): Result<com.example.domain.NseChainSnapshot> = withContext(Dispatchers.IO) {
        val nseSymbol = com.example.data.network.NseIndiaClient.toNseApiSymbol(symbol)
            ?: return@withContext Result.failure(Exception("Not an NSE F&O symbol"))

        suspend fun executeFetch(forceCookieRefresh: Boolean): com.example.data.network.NseOptionChainResponse {
            val cookieOk = com.example.data.network.NseIndiaClient.ensureSessionCookies(forceRefresh = forceCookieRefresh)
            if (!cookieOk) {
                throw Exception("NSE handshake rejected by server")
            }
            return if (com.example.data.network.NseIndiaClient.isNseIndexSymbol(symbol)) {
                com.example.data.network.NseIndiaClient.api.getIndexOptionChain(nseSymbol)
            } else {
                com.example.data.network.NseIndiaClient.api.getEquityOptionChain(nseSymbol)
            }
        }

        val response = runCatching { executeFetch(forceCookieRefresh = false) }
            .recoverCatching { executeFetch(forceCookieRefresh = true) }
            .getOrElse { err ->
                return@withContext Result.failure(
                    Exception(err.message ?: "NSE official API temporarily blocked")
                )
            }

        val records = response.records
        val rows = response.filtered?.data?.takeIf { it.isNotEmpty() }
            ?: records?.data.orEmpty()
        if (rows.isEmpty()) {
            return@withContext Result.failure(Exception("NSE returned empty option chain"))
        }

        val nearestExpiry = records?.expiryDates?.firstOrNull()
            ?: rows.firstOrNull()?.expiryDate
            ?: ""

        val legMap = mutableMapOf<String, com.example.domain.NseOptionQuote>()
        for (row in rows) {
            val strike = row.strikePrice ?: continue
            val exp = row.expiryDate ?: nearestExpiry
            if (nearestExpiry.isNotEmpty() && exp != nearestExpiry) continue

            row.ce?.let { ce ->
                val key = "${strike.toLong()}_CE"
                legMap[key] = com.example.domain.NseOptionQuote(
                    strike = strike,
                    optionType = com.example.domain.OptionType.CALL,
                    expiryDate = exp,
                    ltp = ce.lastPrice ?: 0.0,
                    bid = ce.bidprice ?: 0.0,
                    ask = ce.askPrice ?: 0.0,
                    ivPct = ce.impliedVolatility ?: 0.0,
                    openInterest = ce.openInterest ?: 0L,
                    changeInOi = ce.changeinOpenInterest ?: 0L,
                    volume = ce.totalTradedVolume ?: 0L
                )
            }
            row.pe?.let { pe ->
                val key = "${strike.toLong()}_PE"
                legMap[key] = com.example.domain.NseOptionQuote(
                    strike = strike,
                    optionType = com.example.domain.OptionType.PUT,
                    expiryDate = exp,
                    ltp = pe.lastPrice ?: 0.0,
                    bid = pe.bidprice ?: 0.0,
                    ask = pe.askPrice ?: 0.0,
                    ivPct = pe.impliedVolatility ?: 0.0,
                    openInterest = pe.openInterest ?: 0L,
                    changeInOi = pe.changeinOpenInterest ?: 0L,
                    volume = pe.totalTradedVolume ?: 0L
                )
            }
        }

        if (legMap.isEmpty()) {
            return@withContext Result.failure(Exception("No active strikes in NSE response"))
        }

        Result.success(
            com.example.domain.NseChainSnapshot(
                symbol = symbol,
                expiryDate = nearestExpiry,
                underlyingValue = records?.underlyingValue,
                timestampText = records?.timestamp.orEmpty(),
                quotesByKey = legMap
            )
        )
    }

    suspend fun testNseOfficialConnection(): com.example.domain.NseConnectionStatus = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        try {
            val handshakeOk = com.example.data.network.NseIndiaClient.ensureSessionCookies(forceRefresh = true)
            if (!handshakeOk) {
                return@withContext com.example.domain.NseConnectionStatus.Fallback(
                    "nseindia.com blocked automated connection from this network (using live fallback feed)"
                )
            }
            val indices = com.example.data.network.NseIndiaClient.api.getAllIndices()
            val latency = System.currentTimeMillis() - startMs
            if (!indices.data.isNullOrEmpty()) {
                com.example.domain.NseConnectionStatus.Connected(
                    message = "Connected to NSE Official (${indices.data.size} indices live)",
                    latencyMs = latency,
                    timestamp = indices.timestamp.orEmpty()
                )
            } else {
                com.example.domain.NseConnectionStatus.Fallback(
                    "NSE returned empty data — using live fallback feed"
                )
            }
        } catch (e: Exception) {
            com.example.domain.NseConnectionStatus.Fallback(
                "NSE official access restricted (${e.javaClass.simpleName}) — using live fallback feed"
            )
        }
    }

    /**
     * Strictly filters Yahoo Finance search results to Indian NSE/BSE equities & indices only.
     */
    suspend fun searchSymbols(query: String): List<SymbolSearchResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        val response = runCatching {
            YahooFinanceClient.primaryApi.searchSymbols(trimmed, quotesCount = 20)
        }.recoverCatching {
            YahooFinanceClient.fallbackApi.searchSymbols(trimmed, quotesCount = 20)
        }.getOrNull() ?: return@withContext emptyList()

        response.quotes.orEmpty()
            .filter { q ->
                val sym = q.symbol?.uppercase(Locale.US) ?: return@filter false
                val typeOk = q.quoteType in setOf("EQUITY", "ETF", "INDEX", null)
                typeOk && isIndianSymbol(sym)
            }
            .sortedByDescending { it.symbol?.endsWith(".NS") == true || it.symbol?.startsWith("^NSE") == true }
            .map { q ->
                val sym = q.symbol!!.uppercase(Locale.US)
                SymbolSearchResult(
                    symbol = sym,
                    name = q.longName ?: q.shortName ?: IndianMarketConfig.displaySymbol(sym),
                    exchange = IndianMarketConfig.exchangeBadge(sym),
                    quoteType = q.quoteType ?: "EQUITY"
                )
            }
    }

    suspend fun evaluateAlertsAndHistory(
        signals: List<TradingSignal>,
        prefs: UserPreferences,
        isInitialLoad: Boolean
    ) = withContext(Dispatchers.IO) {
        val signalMap = signals.associateBy { it.symbol }
        val now = System.currentTimeMillis()

        // 1. Signal flips (only notify after initial load to avoid noisy startup spam)
        for (signal in signals) {
            val prev = lastSignalTypeBySymbol[signal.symbol]
            lastSignalTypeBySymbol[signal.symbol] = signal.signalType

            if (!isInitialLoad && prefs.signalFlipAlertsEnabled && prev != null && prev != signal.signalType) {
                if (signal.signalType.isActionable) {
                    val sent = notificationManager.notifySignalFlip(signal)
                    val opt = signal.primaryContract
                    signalHistoryDao.insert(
                        SignalHistoryEntity(
                            symbol = signal.symbol,
                            signalType = signal.signalType.displayLabel,
                            contractLabel = opt.contractTitle,
                            entryPrice = opt.optionEntry,
                            stopLossPrice = opt.optionStopLoss,
                            target1Price = opt.optionTarget1,
                            target2Price = opt.optionTarget2,
                            status = SignalStatus.ALERT_FIRED.name,
                            note = if (sent) "Push sent: flipped from ${prev.shortLabel}" else "Signal flipped from ${prev.shortLabel}"
                        )
                    )
                }
            }

            // 2. Intraday volatility spike (>= 2.5% for indices, >= 3.5% for stocks)
            val volThreshold = if (signal.isIndex) 2.5 else 3.5
            val lastVol = lastVolatilityAlertMs[signal.symbol] ?: 0L
            if (!isInitialLoad && prefs.volatilityAlertsEnabled &&
                abs(signal.quote.changePercent) >= volThreshold && (now - lastVol) > 3_600_000L
            ) {
                lastVolatilityAlertMs[signal.symbol] = now
                val dir = if (signal.quote.changePercent >= 0) "surging" else "dropping"
                val name = signal.displaySymbol
                notificationManager.notifyPriceOrRuleAlert(
                    symbol = signal.symbol,
                    title = "$name Move ${String.format(Locale.US, "%+.2f%%", signal.quote.changePercent)}",
                    body = "$name is $dir at ${fmt(signal.quote.price)}. Check ${signal.primaryContract.contractTitle}."
                )
            }
        }

        // 3. Active tracked signals — check Stop Loss / Target 1 / Target 2 against live spot & option estimate
        val activeEntries = signalHistoryDao.getActiveSignals()
        for (entry in activeEntries) {
            val sig = signalMap[entry.symbol] ?: continue
            val isOptionEntry = entry.contractLabel.contains(" CE ") || entry.contractLabel.contains(" PE ")
            val currentPrice = if (isOptionEntry) sig.primaryContract.optionEntry else sig.quote.price
            val isShortUnderlying = !isOptionEntry && (entry.signalType.contains("PE") || entry.signalType.contains("SELL"))

            val newStatus = if (!isShortUnderlying) {
                when {
                    currentPrice >= entry.target2Price -> SignalStatus.TARGET_2_HIT
                    currentPrice >= entry.target1Price -> SignalStatus.TARGET_1_HIT
                    currentPrice <= entry.stopLossPrice -> SignalStatus.STOPPED_OUT
                    else -> null
                }
            } else {
                when {
                    currentPrice <= entry.target2Price -> SignalStatus.TARGET_2_HIT
                    currentPrice <= entry.target1Price -> SignalStatus.TARGET_1_HIT
                    currentPrice >= entry.stopLossPrice -> SignalStatus.STOPPED_OUT
                    else -> null
                }
            }

            if (newStatus != null) {
                val note = "${newStatus.label} at ${fmt(currentPrice)} (Buy ${fmt(entry.entryPrice)})"
                signalHistoryDao.updateStatus(entry.id, newStatus.name, note)
                if (prefs.stopLossTargetAlertsEnabled) {
                    notificationManager.notifyTargetOrStopHit(
                        symbol = entry.symbol,
                        statusLabel = newStatus.label,
                        body = "${IndianMarketConfig.displaySymbol(entry.symbol)}: $note"
                    )
                }
            }
        }

        // 4. User custom alert rules (15-min cooldown per rule)
        val rules = alertRuleDao.getEnabledRulesOnce()
        for (rule in rules) {
            if ((now - rule.lastTriggeredMs) < 900_000L) continue
            val sig = signalMap[rule.symbol] ?: continue
            val type = runCatching { AlertRuleType.valueOf(rule.ruleType) }.getOrNull() ?: continue

            val triggered = when (type) {
                AlertRuleType.PRICE_ABOVE -> sig.quote.price >= rule.threshold
                AlertRuleType.PRICE_BELOW -> sig.quote.price <= rule.threshold
                AlertRuleType.RSI_ABOVE -> sig.indicators.rsi14 >= rule.threshold
                AlertRuleType.RSI_BELOW -> sig.indicators.rsi14 <= rule.threshold
                AlertRuleType.SIGNAL_BUY -> sig.signalType.isBullish
                AlertRuleType.SIGNAL_SELL -> sig.signalType.isBearish
            }

            if (triggered) {
                alertRuleDao.markTriggered(rule.id, now)
                val name = sig.displaySymbol
                val title = "$name · ${type.label} Triggered"
                val body = when (type) {
                    AlertRuleType.PRICE_ABOVE, AlertRuleType.PRICE_BELOW ->
                        "$name reached ${fmt(sig.quote.price)} (alert ${fmt(rule.threshold)})"
                    AlertRuleType.RSI_ABOVE, AlertRuleType.RSI_BELOW ->
                        "$name RSI(14) is ${String.format(Locale.US, "%.1f", sig.indicators.rsi14)} (alert ${String.format(Locale.US, "%.0f", rule.threshold)})"
                    AlertRuleType.SIGNAL_BUY, AlertRuleType.SIGNAL_SELL ->
                        "${sig.signalType.displayLabel} (${sig.conviction}%) · ${sig.primaryContract.contractTitle}"
                }
                notificationManager.notifyPriceOrRuleAlert(rule.symbol, title, body)
                val opt = sig.primaryContract
                signalHistoryDao.insert(
                    SignalHistoryEntity(
                        symbol = rule.symbol,
                        signalType = type.label,
                        contractLabel = opt.contractTitle,
                        entryPrice = opt.optionEntry,
                        stopLossPrice = opt.optionStopLoss,
                        target1Price = opt.optionTarget1,
                        target2Price = opt.optionTarget2,
                        status = SignalStatus.ALERT_FIRED.name,
                        note = body
                    )
                )
            }
        }
    }

    private fun isIndianSymbol(symbol: String): Boolean {
        val clean = symbol.trim().uppercase(Locale.US)
        return clean.endsWith(".NS") ||
            clean.endsWith(".BO") ||
            IndianMarketConfig.isIndexSymbol(clean)
    }

    private suspend fun fetchQuoteWithFallback(symbol: String, fallbackName: String): MarketQuote? {
        val intraday = fetchChartRaw(symbol, "1d", "5m") ?: return null
        val daily = fetchChartRaw(symbol, "3mo", "1d")

        val meta = intraday.meta ?: daily?.meta ?: return null
        val intradayCandles = parseCandles(intraday)
        val dailyCandles = daily?.let { parseCandles(it) } ?: emptyList()

        val lastPrice = meta.regularMarketPrice
            ?: intradayCandles.lastOrNull()?.close
            ?: dailyCandles.lastOrNull()?.close
            ?: return null

        val prevClose = meta.chartPreviousClose
            ?: meta.previousClose
            ?: dailyCandles.getOrNull(dailyCandles.size - 2)?.close
            ?: lastPrice

        val dayHigh = meta.regularMarketDayHigh
            ?: intradayCandles.maxOfOrNull { it.high }
            ?: lastPrice

        val dayLow = meta.regularMarketDayLow
            ?: intradayCandles.minOfOrNull { it.low }
            ?: lastPrice

        val volume = meta.regularMarketVolume
            ?: intradayCandles.sumOf { it.volume }

        return MarketQuote(
            symbol = (meta.symbol ?: symbol).uppercase(Locale.US),
            companyName = meta.longName ?: meta.shortName ?: fallbackName,
            price = lastPrice,
            previousClose = prevClose,
            dayHigh = dayHigh,
            dayLow = dayLow,
            volume = volume,
            marketState = meta.marketState ?: "REGULAR",
            currency = "INR",
            timestampMs = (meta.regularMarketTime ?: (System.currentTimeMillis() / 1000L)) * 1000L,
            intradayCandles = intradayCandles,
            dailyCandles = dailyCandles,
            isFromCache = false
        )
    }

    private suspend fun fetchChartRaw(symbol: String, range: String, interval: String): YahooChartResult? {
        val primary = runCatching {
            YahooFinanceClient.primaryApi.getChart(symbol, range, interval)
        }.getOrNull()?.chart?.result?.firstOrNull()
        if (primary != null) return primary

        return runCatching {
            YahooFinanceClient.fallbackApi.getChart(symbol, range, interval)
        }.getOrNull()?.chart?.result?.firstOrNull()
    }

    private fun parseCandles(result: YahooChartResult): List<Candle> {
        val timestamps = result.timestamp ?: return emptyList()
        val quote = result.indicators?.quote?.firstOrNull() ?: return emptyList()
        val opens = quote.open.orEmpty()
        val highs = quote.high.orEmpty()
        val lows = quote.low.orEmpty()
        val closes = quote.close.orEmpty()
        val volumes = quote.volume.orEmpty()

        val list = mutableListOf<Candle>()
        for (i in timestamps.indices) {
            val c = closes.getOrNull(i) ?: continue
            val o = opens.getOrNull(i) ?: c
            val h = highs.getOrNull(i) ?: maxOf(o, c)
            val l = lows.getOrNull(i) ?: minOf(o, c)
            val v = volumes.getOrNull(i) ?: 0L
            list.add(Candle(timestamps[i], o, h, l, c, v))
        }
        return list
    }

    private fun serializeCandles(candles: List<Candle>): String {
        if (candles.isEmpty()) return ""
        return candles.takeLast(80).joinToString(";") { c ->
            "${c.timestampSec},${c.open},${c.high},${c.low},${c.close},${c.volume}"
        }
    }

    private fun deserializeCandles(raw: String): List<Candle> {
        if (raw.isBlank()) return emptyList()
        return raw.split(";").mapNotNull { row ->
            val p = row.split(",")
            if (p.size < 6) return@mapNotNull null
            runCatching {
                Candle(
                    timestampSec = p[0].toLong(),
                    open = p[1].toDouble(),
                    high = p[2].toDouble(),
                    low = p[3].toDouble(),
                    close = p[4].toDouble(),
                    volume = p[5].toLong()
                )
            }.getOrNull()
        }
    }

    private fun MarketQuote.toCachedEntity() = CachedQuoteEntity(
        symbol = symbol,
        companyName = companyName,
        price = price,
        previousClose = previousClose,
        dayHigh = dayHigh,
        dayLow = dayLow,
        volume = volume,
        marketState = marketState,
        currency = "INR",
        timestampMs = timestampMs,
        intradayJson = serializeCandles(intradayCandles),
        dailyJson = serializeCandles(dailyCandles)
    )

    private fun CachedQuoteEntity.toDomain() = MarketQuote(
        symbol = symbol,
        companyName = companyName,
        price = price,
        previousClose = previousClose,
        dayHigh = dayHigh,
        dayLow = dayLow,
        volume = volume,
        marketState = marketState,
        currency = "INR",
        timestampMs = timestampMs,
        intradayCandles = deserializeCandles(intradayJson),
        dailyCandles = deserializeCandles(dailyJson),
        isFromCache = true
    )

    private fun SignalHistoryEntity.toDomain() = SignalHistoryEntry(
        id = id,
        symbol = symbol,
        signalType = signalType,
        contractLabel = contractLabel,
        entryPrice = entryPrice,
        stopLossPrice = stopLossPrice,
        target1Price = target1Price,
        target2Price = target2Price,
        status = runCatching { SignalStatus.valueOf(status) }.getOrDefault(SignalStatus.ACTIVE),
        note = note,
        timestampMs = timestampMs
    )

    private fun AlertRuleEntity.toDomain() = AlertRule(
        id = id,
        symbol = symbol,
        ruleType = runCatching { AlertRuleType.valueOf(ruleType) }.getOrDefault(AlertRuleType.PRICE_ABOVE),
        threshold = threshold,
        isEnabled = isEnabled,
        lastTriggeredMs = lastTriggeredMs,
        createdAtMs = createdAtMs
    )

    private fun fmt(v: Double): String = IndianMarketConfig.formatInr(v)
}
