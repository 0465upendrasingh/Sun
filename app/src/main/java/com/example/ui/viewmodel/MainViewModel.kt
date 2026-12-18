package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.MarketRepository
import com.example.data.ai.AiInsightState
import com.example.data.ai.GeminiMarketAnalyst
import com.example.data.local.WatchlistSymbolEntity
import com.example.data.prefs.PreferencesManager
import com.example.domain.AlertRule
import com.example.domain.AlertRuleType
import com.example.domain.Candle
import com.example.domain.DataFeedStatus
import com.example.domain.IndianMarketConfig
import com.example.domain.InstrumentFilter
import com.example.data.network.NseIndiaClient
import com.example.domain.MarketQuote
import com.example.domain.NseChainSnapshot
import com.example.domain.NseConnectionStatus
import com.example.domain.OptionChainRow
import com.example.domain.OptionContractSuggestion
import com.example.domain.OptionTimeframe
import com.example.domain.OptionType
import com.example.domain.OptionsPricingEngine
import com.example.domain.RiskProfile
import com.example.domain.SignalFilter
import com.example.domain.SignalGenerator
import com.example.domain.SignalHistoryEntry
import com.example.domain.StrikeTradePlan
import com.example.domain.SymbolSearchResult
import com.example.domain.ThemeMode
import com.example.domain.Timeframe
import com.example.domain.TradingSignal
import com.example.domain.UserPreferences
import com.example.notifications.TradingNotificationManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    PULSE("Pulse"),
    SIGNALS("Signals"),
    ALERTS("Alerts"),
    SETTINGS("Settings")
}

data class DetailUiState(
    val symbol: String,
    val selectedTimeframe: Timeframe = Timeframe.FIVE_MIN,
    val candles: List<Candle> = emptyList(),
    val isLoadingChart: Boolean = false,
    val selectedOptionTimeframe: OptionTimeframe = OptionTimeframe.MIN_5,
    val optionChainCandles: List<Candle> = emptyList(),
    val isLoadingOptionChain: Boolean = false,
    val selectedOptionType: OptionType = OptionType.CALL,
    val strikeOffsetSteps: Int = 1,
    val showOverlays: Boolean = true,
    val showEma: Boolean = true,
    val nseSnapshot: NseChainSnapshot? = null,
    val isLoadingNseChain: Boolean = false
)

class MainViewModel(
    private val repository: MarketRepository,
    private val preferencesManager: PreferencesManager,
    private val notificationManager: TradingNotificationManager
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesManager.state

    val watchlist: StateFlow<List<WatchlistSymbolEntity>> = repository.watchlist
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val signalHistory: StateFlow<List<SignalHistoryEntry>> = repository.signalHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val alertRules: StateFlow<List<AlertRule>> = repository.alertRules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedTab = MutableStateFlow(AppTab.PULSE)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _feedStatus = MutableStateFlow<DataFeedStatus>(DataFeedStatus.Loading)
    val feedStatus: StateFlow<DataFeedStatus> = _feedStatus.asStateFlow()

    private val _nseConnectionStatus = MutableStateFlow<NseConnectionStatus>(NseConnectionStatus.Idle)
    val nseConnectionStatus: StateFlow<NseConnectionStatus> = _nseConnectionStatus.asStateFlow()

    private val _rawQuotes = MutableStateFlow<List<MarketQuote>>(emptyList())

    private val _indicesQuotes = MutableStateFlow<List<MarketQuote>>(emptyList())
    val indicesQuotes: StateFlow<List<MarketQuote>> = _indicesQuotes.asStateFlow()

    private val _selectedFilter = MutableStateFlow(SignalFilter.ALL)
    val selectedFilter: StateFlow<SignalFilter> = _selectedFilter.asStateFlow()

    private val _selectedInstrumentFilter = MutableStateFlow(InstrumentFilter.ALL)
    val selectedInstrumentFilter: StateFlow<InstrumentFilter> = _selectedInstrumentFilter.asStateFlow()

    private val _detailState = MutableStateFlow<DetailUiState?>(null)
    val detailState: StateFlow<DetailUiState?> = _detailState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<SymbolSearchResult>>(emptyList())
    val searchResults: StateFlow<List<SymbolSearchResult>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _hasNotificationPermission = MutableStateFlow(notificationManager.hasNotificationPermission())
    val hasNotificationPermission: StateFlow<Boolean> = _hasNotificationPermission.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val geminiAnalyst = GeminiMarketAnalyst()

    private val _pulseAiState = MutableStateFlow<AiInsightState>(AiInsightState.Idle)
    val pulseAiState: StateFlow<AiInsightState> = _pulseAiState.asStateFlow()

    private val _detailAiState = MutableStateFlow<AiInsightState>(AiInsightState.Idle)
    val detailAiState: StateFlow<AiInsightState> = _detailAiState.asStateFlow()

    private val _strikeAiState = MutableStateFlow<AiInsightState>(AiInsightState.Idle)
    val strikeAiState: StateFlow<AiInsightState> = _strikeAiState.asStateFlow()

    private var pulseAiJob: Job? = null
    private var detailAiJob: Job? = null
    private var strikeAiJob: Job? = null

    // Reactive derived signals recompute instantly when quotes, risk profile, or capital change
    val signals: StateFlow<List<TradingSignal>> = combine(_rawQuotes, preferences) { quotes, prefs ->
        quotes.map { q ->
            SignalGenerator.generateSignal(
                quote = q,
                riskProfile = prefs.riskProfile,
                capitalPerTrade = prefs.capitalPerTrade
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredSignals: StateFlow<List<TradingSignal>> = combine(
        signals,
        _selectedFilter,
        _selectedInstrumentFilter
    ) { all, filter, instFilter ->
        val byInstrument = when (instFilter) {
            InstrumentFilter.ALL -> all
            InstrumentFilter.INDICES -> all.filter { it.isIndex }
            InstrumentFilter.STOCKS -> all.filter { !it.isIndex }
        }
        when (filter) {
            SignalFilter.ALL -> byInstrument
            SignalFilter.STRONG_BUY -> byInstrument.filter { it.signalType == com.example.domain.SignalType.STRONG_BUY }
            SignalFilter.CALLS -> byInstrument.filter { it.signalType.isBullish }
            SignalFilter.PUTS -> byInstrument.filter { it.signalType.isBearish }
            SignalFilter.STRONG_SELL -> byInstrument.filter { it.signalType == com.example.domain.SignalType.STRONG_SELL }
        }.sortedByDescending { it.conviction }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var pollingJob: Job? = null
    private var searchJob: Job? = null
    private var hasCompletedInitialFetch = false

    init {
        viewModelScope.launch {
            repository.ensureDefaultWatchlist()
            // Warm up from cached quotes immediately so UI never feels empty offline
            val cached = repository.loadCachedQuotes()
            if (cached.isNotEmpty()) {
                _rawQuotes.value = cached
                _feedStatus.value = DataFeedStatus.Cached(
                    message = "Showing saved market quotes while connecting…",
                    updatedAtMs = cached.maxOf { it.timestampMs }
                )
            }
            refreshMarketData(isManual = false)
            startPollingLoop()
        }

        // Restart polling loop whenever polling interval preference changes
        viewModelScope.launch {
            var lastInterval = preferences.value.pollingIntervalSeconds
            preferences.collect { prefs ->
                if (prefs.pollingIntervalSeconds != lastInterval) {
                    lastInterval = prefs.pollingIntervalSeconds
                    startPollingLoop()
                }
            }
        }
    }

    private fun startPollingLoop() {
        pollingJob?.cancel()
        val intervalSec = preferences.value.pollingIntervalSeconds
        if (intervalSec <= 0) return

        pollingJob = viewModelScope.launch {
            while (isActive) {
                delay(intervalSec * 1000L)
                refreshMarketData(isManual = false)
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun selectFilter(filter: SignalFilter) {
        _selectedFilter.value = filter
    }

    fun selectInstrumentFilter(filter: InstrumentFilter) {
        _selectedInstrumentFilter.value = filter
    }

    fun refreshNotificationPermissionState() {
        _hasNotificationPermission.value = notificationManager.hasNotificationPermission()
    }

    fun refreshMarketData(isManual: Boolean = false) {
        viewModelScope.launch {
            val currentStatus = _feedStatus.value
            val lastTime = when (currentStatus) {
                is DataFeedStatus.Live -> currentStatus.updatedAtMs
                is DataFeedStatus.Cached -> currentStatus.updatedAtMs
                else -> 0L
            }
            if (_rawQuotes.value.isNotEmpty()) {
                _feedStatus.value = DataFeedStatus.Syncing(lastTime)
            } else {
                _feedStatus.value = DataFeedStatus.Loading
            }

            repository.ensureDefaultWatchlist()
            val items = repository.watchlist.stateIn(viewModelScope).value
            val indices = repository.fetchIndicesQuotes()
            if (indices.isNotEmpty()) {
                _indicesQuotes.value = indices
            }

            val result = repository.fetchQuotesForSymbols(items)
            result.onSuccess { quotes ->
                _rawQuotes.value = quotes
                val anyCached = quotes.any { it.isFromCache }
                val now = System.currentTimeMillis()
                _feedStatus.value = if (anyCached) {
                    DataFeedStatus.Cached(
                        message = "Live feed temporarily unreachable. Showing last saved prices.",
                        updatedAtMs = quotes.maxOfOrNull { it.timestampMs } ?: now
                    )
                } else {
                    DataFeedStatus.Live(now)
                }

                // Evaluate alerts & signal flips against fresh quotes
                if (!anyCached) {
                    val computedSignals = quotes.map { q ->
                        SignalGenerator.generateSignal(
                            quote = q,
                            riskProfile = preferences.value.riskProfile,
                            capitalPerTrade = preferences.value.capitalPerTrade
                        )
                    }
                    repository.evaluateAlertsAndHistory(
                        signals = computedSignals,
                        prefs = preferences.value,
                        isInitialLoad = !hasCompletedInitialFetch
                    )
                    hasCompletedInitialFetch = true
                }

                // Keep active detail chart & NSE option chain synchronized
                val currentDetail = _detailState.value
                if (currentDetail != null) {
                    if (currentDetail.selectedTimeframe == Timeframe.ONE_DAY || currentDetail.selectedTimeframe == Timeframe.FIVE_MIN) {
                        quotes.find { it.symbol == currentDetail.symbol }?.let { updated ->
                            if (updated.intradayCandles.isNotEmpty()) {
                                _detailState.value = currentDetail.copy(candles = updated.intradayCandles)
                            }
                        }
                    }
                    if (preferences.value.nseOfficialEnabled) {
                        refreshNseOptionChainForDetail(currentDetail.symbol, userInitiated = false)
                    }
                }

                if (isManual) {
                    _snackbarEvents.tryEmit(
                        if (anyCached) "Showing cached NSE/BSE quotes — live feed unavailable"
                        else "Indian market quotes & CE/PE signals updated"
                    )
                }
            }.onFailure { err ->
                _feedStatus.value = DataFeedStatus.Error(err.message ?: "Unable to fetch market data")
                if (isManual) {
                    _snackbarEvents.tryEmit(err.message ?: "Failed to refresh quotes")
                }
            }
        }
    }

    fun openSymbolDetail(symbol: String) {
        val clean = IndianMarketConfig.normalizeInputSymbol(symbol)
        val matchingSignal = signals.value.find { it.symbol == clean }
        val indexQuote = _indicesQuotes.value.find { it.symbol == clean }
        val initialCandles = matchingSignal?.quote?.intradayCandles
            ?: indexQuote?.intradayCandles.orEmpty()
        val initialType = matchingSignal?.primaryContract?.optionType ?: OptionType.CALL
        val initialOffset = preferences.value.riskProfile.defaultOtmSteps

        _detailState.value = DetailUiState(
            symbol = clean,
            selectedTimeframe = Timeframe.FIVE_MIN,
            candles = initialCandles,
            isLoadingChart = initialCandles.isEmpty(),
            selectedOptionTimeframe = OptionTimeframe.MIN_5,
            optionChainCandles = initialCandles,
            isLoadingOptionChain = initialCandles.isEmpty(),
            selectedOptionType = initialType,
            strikeOffsetSteps = initialOffset,
            nseSnapshot = null,
            isLoadingNseChain = preferences.value.nseOfficialEnabled
        )
        clearDetailAiState()
        clearStrikeAiState()
        loadDetailTimeframe(Timeframe.FIVE_MIN)
        if (preferences.value.nseOfficialEnabled) {
            refreshNseOptionChainForDetail(clean, userInitiated = false)
        }
    }

    fun closeSymbolDetail() {
        clearDetailAiState()
        clearStrikeAiState()
        _detailState.value = null
    }

    fun loadDetailTimeframe(timeframe: Timeframe) {
        val current = _detailState.value ?: return
        val syncedOptTf = when (timeframe) {
            Timeframe.FIVE_MIN -> OptionTimeframe.MIN_5
            Timeframe.TEN_MIN -> OptionTimeframe.MIN_10
            Timeframe.FIFTEEN_MIN -> OptionTimeframe.MIN_15
            else -> current.selectedOptionTimeframe
        }
        _detailState.value = current.copy(
            selectedTimeframe = timeframe,
            isLoadingChart = true,
            selectedOptionTimeframe = syncedOptTf
        )
        viewModelScope.launch {
            val candles = repository.fetchChartForTimeframe(current.symbol, timeframe)
            val latest = _detailState.value
            if (latest != null && latest.symbol == current.symbol && latest.selectedTimeframe == timeframe) {
                val fallback = if (timeframe in setOf(Timeframe.FIVE_MIN, Timeframe.TEN_MIN, Timeframe.FIFTEEN_MIN, Timeframe.ONE_DAY)) {
                    signals.value.find { it.symbol == current.symbol }?.quote?.intradayCandles
                        ?: _indicesQuotes.value.find { it.symbol == current.symbol }?.intradayCandles.orEmpty()
                } else {
                    signals.value.find { it.symbol == current.symbol }?.quote?.dailyCandles
                        ?: _indicesQuotes.value.find { it.symbol == current.symbol }?.dailyCandles.orEmpty()
                }
                val resolved = candles.ifEmpty { fallback }
                val shouldUpdateChain = timeframe in setOf(Timeframe.FIVE_MIN, Timeframe.TEN_MIN, Timeframe.FIFTEEN_MIN)
                _detailState.value = latest.copy(
                    candles = resolved,
                    isLoadingChart = false,
                    optionChainCandles = if (shouldUpdateChain) resolved else latest.optionChainCandles,
                    isLoadingOptionChain = if (shouldUpdateChain) false else latest.isLoadingOptionChain
                )
            }
        }
    }

    fun setDetailOptionTimeframe(timeframe: OptionTimeframe) {
        val current = _detailState.value ?: return
        val chartTf = when (timeframe) {
            OptionTimeframe.MIN_5 -> Timeframe.FIVE_MIN
            OptionTimeframe.MIN_10 -> Timeframe.TEN_MIN
            OptionTimeframe.MIN_15 -> Timeframe.FIFTEEN_MIN
        }
        _detailState.value = current.copy(
            selectedOptionTimeframe = timeframe,
            isLoadingOptionChain = true,
            selectedTimeframe = chartTf,
            isLoadingChart = true
        )
        viewModelScope.launch {
            val candles = repository.fetchCandlesForOptionTimeframe(current.symbol, timeframe)
            val latest = _detailState.value
            if (latest != null && latest.symbol == current.symbol && latest.selectedOptionTimeframe == timeframe) {
                val fallback = signals.value.find { it.symbol == current.symbol }?.quote?.intradayCandles
                    ?: _indicesQuotes.value.find { it.symbol == current.symbol }?.intradayCandles.orEmpty()
                val resolved = candles.ifEmpty { fallback }
                _detailState.value = latest.copy(
                    optionChainCandles = resolved,
                    isLoadingOptionChain = false,
                    candles = resolved,
                    isLoadingChart = false
                )
            }
        }
    }

    fun refreshNseOptionChainForDetail(symbol: String, userInitiated: Boolean = false) {
        if (!preferences.value.nseOfficialEnabled) {
            val latest = _detailState.value
            if (latest != null && latest.symbol == symbol) {
                _detailState.value = latest.copy(nseSnapshot = null, isLoadingNseChain = false)
            }
            _nseConnectionStatus.value = NseConnectionStatus.Idle
            return
        }
        val nseSymbol = NseIndiaClient.toNseApiSymbol(symbol)
        if (nseSymbol == null) {
            val latest = _detailState.value
            if (latest != null && latest.symbol == symbol) {
                _detailState.value = latest.copy(nseSnapshot = null, isLoadingNseChain = false)
            }
            val msg = "BSE Sensex & VIX use fallback model (nseindia.com covers NSE F&O only)"
            _nseConnectionStatus.value = NseConnectionStatus.Fallback(msg)
            if (userInitiated) _snackbarEvents.tryEmit(msg)
            return
        }

        val current = _detailState.value
        if (current != null && current.symbol == symbol) {
            _detailState.value = current.copy(isLoadingNseChain = true)
        }
        _nseConnectionStatus.value = NseConnectionStatus.Connecting

        viewModelScope.launch {
            val startedMs = System.currentTimeMillis()
            val result = repository.fetchNseOptionChain(symbol)
            val latencyMs = System.currentTimeMillis() - startedMs
            val latest = _detailState.value
            result.onSuccess { snapshot ->
                if (latest != null && latest.symbol == symbol) {
                    _detailState.value = latest.copy(
                        nseSnapshot = snapshot,
                        isLoadingNseChain = false
                    )
                }
                _nseConnectionStatus.value = NseConnectionStatus.Connected(
                    message = "Live NSE Official ($nseSymbol · ${snapshot.quotesByKey.size} legs)",
                    latencyMs = latencyMs,
                    timestamp = snapshot.timestampText
                )
                if (userInitiated) {
                    _snackbarEvents.tryEmit("Live NSE option chain updated for $nseSymbol")
                }
            }.onFailure { err ->
                val reason = err.message ?: "nseindia.com unreachable — using BS model estimate"
                if (latest != null && latest.symbol == symbol) {
                    _detailState.value = latest.copy(
                        nseSnapshot = null,
                        isLoadingNseChain = false
                    )
                }
                _nseConnectionStatus.value = NseConnectionStatus.Fallback(reason)
                if (userInitiated) {
                    _snackbarEvents.tryEmit("NSE blocked/unreachable — showing BS estimate")
                }
            }
        }
    }

    fun buildOptionChainForDetail(signal: TradingSignal, detail: DetailUiState): List<OptionChainRow> {
        return OptionsPricingEngine.buildOptionChain(
            signal = signal,
            timeframe = detail.selectedOptionTimeframe,
            timeframeCandles = detail.optionChainCandles,
            riskProfile = preferences.value.riskProfile,
            capitalPerTrade = preferences.value.capitalPerTrade,
            nseSnapshot = detail.nseSnapshot
        )
    }

    fun trackStrikePlan(plan: StrikeTradePlan) {
        viewModelScope.launch {
            repository.trackStrikePlan(plan)
            _snackbarEvents.tryEmit(
                "Tracking ${plan.contract.contractTitle} (${plan.timeframe.shortLabel}) · Buy ${IndianMarketConfig.formatInr(plan.buyPrice)}"
            )
        }
    }

    fun toggleDetailOverlays() {
        _detailState.value = _detailState.value?.let { it.copy(showOverlays = !it.showOverlays) }
    }

    fun toggleDetailEma() {
        _detailState.value = _detailState.value?.let { it.copy(showEma = !it.showEma) }
    }

    fun setDetailOptionType(type: OptionType) {
        _detailState.value = _detailState.value?.copy(selectedOptionType = type)
    }

    fun setDetailStrikeOffset(steps: Int) {
        _detailState.value = _detailState.value?.copy(strikeOffsetSteps = steps.coerceIn(0, 3))
    }

    fun buildCustomContractForDetail(signal: TradingSignal, detail: DetailUiState): OptionContractSuggestion {
        return OptionsPricingEngine.buildContractSuggestion(
            symbol = signal.symbol,
            spot = signal.quote.price,
            historicalVol = signal.indicators.historicalVolatility,
            underlyingStopLoss = signal.stopLossPrice,
            underlyingTarget1 = signal.target1Price,
            underlyingTarget2 = signal.target2Price,
            signalType = signal.signalType,
            riskProfile = preferences.value.riskProfile,
            capitalPerTrade = preferences.value.capitalPerTrade,
            overrideType = detail.selectedOptionType,
            strikeOffsetSteps = detail.strikeOffsetSteps
        )
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        if (query.trim().length < 1) {
            _searchResults.value = emptyList()
            _isSearching.value = false
            return
        }
        searchJob = viewModelScope.launch {
            _isSearching.value = true
            delay(320)
            _searchResults.value = repository.searchSymbols(query)
            _isSearching.value = false
        }
    }

    fun addSymbolToWatchlist(symbol: String, name: String) {
        viewModelScope.launch {
            val normalized = IndianMarketConfig.normalizeInputSymbol(symbol)
            repository.addSymbol(normalized, name)
            _searchQuery.value = ""
            _searchResults.value = emptyList()
            _snackbarEvents.tryEmit("Added ${IndianMarketConfig.displaySymbol(normalized)} to NSE/BSE watchlist")
            refreshMarketData(isManual = false)
        }
    }

    fun removeSymbolFromWatchlist(symbol: String) {
        viewModelScope.launch {
            repository.removeSymbol(symbol)
            _rawQuotes.value = _rawQuotes.value.filterNot { it.symbol == symbol }
            if (_detailState.value?.symbol == symbol) {
                _detailState.value = null
            }
            _snackbarEvents.tryEmit("Removed ${IndianMarketConfig.displaySymbol(symbol)} from watchlist")
        }
    }

    fun resetWatchlist() {
        viewModelScope.launch {
            repository.resetDefaultWatchlist()
            _snackbarEvents.tryEmit("Watchlist reset to Indian F&O defaults")
            refreshMarketData(isManual = false)
        }
    }

    fun trackSignal(signal: TradingSignal) {
        viewModelScope.launch {
            repository.trackSignal(signal)
            _snackbarEvents.tryEmit("Tracking ${signal.primaryContract.contractTitle} for SL/Target alerts")
        }
    }

    fun createAlertRule(symbol: String, ruleType: AlertRuleType, threshold: Double) {
        viewModelScope.launch {
            val normalized = IndianMarketConfig.normalizeInputSymbol(symbol)
            repository.addAlertRule(normalized, ruleType, threshold)
            _snackbarEvents.tryEmit("Alert created for ${IndianMarketConfig.displaySymbol(normalized)}")
        }
    }

    fun toggleAlertRule(rule: AlertRule, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleAlertRule(rule.id, enabled)
        }
    }

    fun deleteAlertRule(id: Long) {
        viewModelScope.launch {
            repository.deleteAlertRule(id)
            _snackbarEvents.tryEmit("Alert rule deleted")
        }
    }

    fun deleteHistoryEntry(id: Long) {
        viewModelScope.launch {
            repository.deleteHistoryEntry(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _snackbarEvents.tryEmit("Signal history cleared")
        }
    }

    fun sendTestAlert() {
        refreshNotificationPermissionState()
        val topSignal = signals.value.maxByOrNull { it.conviction }
        val sent = notificationManager.sendTestNotification(topSignal)
        if (sent) {
            _snackbarEvents.tryEmit("Test push notification sent!")
        } else {
            _snackbarEvents.tryEmit("Enable notification permission to receive push alerts")
        }
    }

    fun setPollingInterval(seconds: Int) {
        preferencesManager.updatePollingInterval(seconds)
    }

    fun setSignalFlipAlerts(enabled: Boolean) {
        preferencesManager.setSignalFlipAlerts(enabled)
    }

    fun setStopLossTargetAlerts(enabled: Boolean) {
        preferencesManager.setStopLossTargetAlerts(enabled)
    }

    fun setVolatilityAlerts(enabled: Boolean) {
        preferencesManager.setVolatilityAlerts(enabled)
    }

    fun setRiskProfile(profile: RiskProfile) {
        preferencesManager.setRiskProfile(profile)
        _snackbarEvents.tryEmit("Risk profile set to ${profile.label}")
    }

    fun setCapitalPerTrade(amount: Double) {
        preferencesManager.setCapitalPerTrade(amount)
    }

    fun setThemeMode(mode: ThemeMode) {
        preferencesManager.setThemeMode(mode)
    }

    fun setNseOfficialEnabled(enabled: Boolean) {
        preferencesManager.setNseOfficialEnabled(enabled)
        val active = _detailState.value
        if (enabled) {
            _snackbarEvents.tryEmit("NSE official option chain sync enabled")
            if (active != null) {
                refreshNseOptionChainForDetail(active.symbol, userInitiated = false)
            }
        } else {
            _nseConnectionStatus.value = NseConnectionStatus.Idle
            if (active != null) {
                _detailState.value = active.copy(nseSnapshot = null, isLoadingNseChain = false)
            }
            _snackbarEvents.tryEmit("Switched to Yahoo Finance + Black-Scholes model")
        }
    }

    fun testNseConnection() {
        _nseConnectionStatus.value = NseConnectionStatus.Connecting
        viewModelScope.launch {
            val status = repository.testNseOfficialConnection()
            _nseConnectionStatus.value = status
            when (status) {
                is NseConnectionStatus.Connected ->
                    _snackbarEvents.tryEmit("${status.message} (${status.latencyMs} ms)")
                is NseConnectionStatus.Fallback ->
                    _snackbarEvents.tryEmit(status.reason)
                else -> Unit
            }
        }
    }

    fun generatePulseAiBriefing() {
        pulseAiJob?.cancel()
        val prompt = geminiAnalyst.buildPulseBriefingPrompt(
            indices = _indicesQuotes.value,
            signals = signals.value
        )
        pulseAiJob = viewModelScope.launch {
            geminiAnalyst.streamPrompt(prompt) { state ->
                _pulseAiState.value = state
            }
        }
    }

    fun askPulseAiQuestion(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return
        pulseAiJob?.cancel()
        val prompt = geminiAnalyst.buildQuestionPrompt(
            question = trimmed,
            indices = _indicesQuotes.value,
            signals = signals.value
        )
        pulseAiJob = viewModelScope.launch {
            geminiAnalyst.streamPrompt(prompt) { state ->
                _pulseAiState.value = state
            }
        }
    }

    fun clearPulseAiState() {
        pulseAiJob?.cancel()
        _pulseAiState.value = AiInsightState.Idle
    }

    fun analyzeDetailWithAi(signal: TradingSignal, detail: DetailUiState) {
        detailAiJob?.cancel()
        val prompt = geminiAnalyst.buildSetupPrompt(
            signal = signal,
            timeframe = detail.selectedOptionTimeframe,
            hasOfficialNseData = detail.nseSnapshot != null
        )
        detailAiJob = viewModelScope.launch {
            geminiAnalyst.streamPrompt(prompt) { state ->
                _detailAiState.value = state
            }
        }
    }

    fun clearDetailAiState() {
        detailAiJob?.cancel()
        _detailAiState.value = AiInsightState.Idle
    }

    fun analyzeStrikePlanWithAi(plan: StrikeTradePlan) {
        strikeAiJob?.cancel()
        val prompt = geminiAnalyst.buildStrikePrompt(plan)
        strikeAiJob = viewModelScope.launch {
            geminiAnalyst.streamPrompt(prompt) { state ->
                _strikeAiState.value = state
            }
        }
    }

    fun clearStrikeAiState() {
        strikeAiJob?.cancel()
        _strikeAiState.value = AiInsightState.Idle
    }

    class Factory(
        private val repository: MarketRepository,
        private val preferencesManager: PreferencesManager,
        private val notificationManager: TradingNotificationManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository, preferencesManager, notificationManager) as T
        }
    }
}
