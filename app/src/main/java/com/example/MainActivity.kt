package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.network.NseIndiaClient
import com.example.firebase.configureAppCheck
import com.example.notifications.TradingNotificationManager
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.PulseScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SignalsScreen
import com.example.ui.screens.TickerDetailScreen
import com.example.ui.theme.SignalEdgeTheme
import com.example.ui.theme.SignalTheme
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: MainViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent BEFORE ViewModels, UI, or Firebase calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val app = application as SignalEdgeApp
        val factory = MainViewModel.Factory(
            repository = app.marketRepository,
            preferencesManager = app.preferencesManager,
            notificationManager = app.notificationManager
        )
        viewModel = ViewModelProvider(this, factory)[MainViewModel::class.java]
        handleDeepLink(intent)

        setContent {
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()

            SignalEdgeTheme(themeMode = preferences.themeMode) {
                SignalEdgeRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    override fun onResume() {
        super.onResume()
        if (::viewModel.isInitialized) {
            viewModel.refreshNotificationPermissionState()
        }
    }

    private fun handleDeepLink(intent: Intent?) {
        val symbol = intent?.getStringExtra(TradingNotificationManager.EXTRA_SYMBOL)
        if (!symbol.isNullOrBlank()) {
            viewModel.openSymbolDetail(symbol)
            intent.removeExtra(TradingNotificationManager.EXTRA_SYMBOL)
        }
    }
}

@Composable
private fun SignalEdgeRoot(viewModel: MainViewModel) {
    val c = SignalTheme.colors
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val feedStatus by viewModel.feedStatus.collectAsStateWithLifecycle()
    val indicesQuotes by viewModel.indicesQuotes.collectAsStateWithLifecycle()
    val signals by viewModel.signals.collectAsStateWithLifecycle()
    val filteredSignals by viewModel.filteredSignals.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val selectedInstrumentFilter by viewModel.selectedInstrumentFilter.collectAsStateWithLifecycle()
    val detailState by viewModel.detailState.collectAsStateWithLifecycle()
    val watchlist by viewModel.watchlist.collectAsStateWithLifecycle()
    val alertRules by viewModel.alertRules.collectAsStateWithLifecycle()
    val signalHistory by viewModel.signalHistory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val hasNotificationPermission by viewModel.hasNotificationPermission.collectAsStateWithLifecycle()
    val nseConnectionStatus by viewModel.nseConnectionStatus.collectAsStateWithLifecycle()
    val pulseAiState by viewModel.pulseAiState.collectAsStateWithLifecycle()
    val detailAiState by viewModel.detailAiState.collectAsStateWithLifecycle()
    val strikeAiState by viewModel.strikeAiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val openOfficialUrl: (String) -> Unit = { url ->
        runCatching {
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(browserIntent)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.refreshNotificationPermissionState()
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.refreshNotificationPermissionState()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!isExpanded && detailState == null) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = c.bullish,
                                    selectedTextColor = c.bullish,
                                    indicatorColor = c.bullishContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpanded && detailState == null) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = c.bullish,
                                    selectedTextColor = c.bullish,
                                    indicatorColor = c.bullishContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    val activeDetail = detailState
                    val detailSignal = activeDetail?.let { d ->
                        signals.find { it.symbol == d.symbol } ?: indicesQuotes.find { it.symbol == d.symbol }?.let { idxQuote ->
                            com.example.domain.SignalGenerator.generateSignal(
                                quote = idxQuote,
                                riskProfile = preferences.riskProfile,
                                capitalPerTrade = preferences.capitalPerTrade
                            )
                        }
                    }

                    if (activeDetail != null && detailSignal != null) {
                        val customContract = remember(detailSignal, activeDetail, preferences) {
                            viewModel.buildCustomContractForDetail(detailSignal, activeDetail)
                        }
                        val optionChain = remember(
                            detailSignal,
                            activeDetail.selectedOptionTimeframe,
                            activeDetail.optionChainCandles,
                            activeDetail.nseSnapshot,
                            preferences
                        ) {
                            viewModel.buildOptionChainForDetail(detailSignal, activeDetail)
                        }
                        TickerDetailScreen(
                            signal = detailSignal,
                            detailState = activeDetail,
                            customContract = customContract,
                            optionChain = optionChain,
                            onBack = viewModel::closeSymbolDetail,
                            onSelectTimeframe = viewModel::loadDetailTimeframe,
                            onSelectOptionTimeframe = viewModel::setDetailOptionTimeframe,
                            onToggleOverlays = viewModel::toggleDetailOverlays,
                            onToggleEma = viewModel::toggleDetailEma,
                            onSelectOptionType = viewModel::setDetailOptionType,
                            onSelectStrikeOffset = viewModel::setDetailStrikeOffset,
                            onTrackSignal = { viewModel.trackSignal(detailSignal) },
                            onTrackStrikePlan = viewModel::trackStrikePlan,
                            onCreateQuickAlert = { type, threshold ->
                                viewModel.createAlertRule(detailSignal.symbol, type, threshold)
                            },
                            onRemoveFromWatchlist = { viewModel.removeSymbolFromWatchlist(detailSignal.symbol) },
                            nseConnectionStatus = nseConnectionStatus,
                            onRefreshNse = {
                                viewModel.refreshNseOptionChainForDetail(detailSignal.symbol, userInitiated = true)
                            },
                            onOpenOfficialSite = {
                                openOfficialUrl(NseIndiaClient.officialOptionChainUrl(detailSignal.symbol))
                            },
                            detailAiState = detailAiState,
                            strikeAiState = strikeAiState,
                            onAnalyzeDetailWithAi = {
                                viewModel.analyzeDetailWithAi(detailSignal, activeDetail)
                            },
                            onClearDetailAi = viewModel::clearDetailAiState,
                            onAnalyzeStrikeWithAi = viewModel::analyzeStrikePlanWithAi,
                            onClearStrikeAi = viewModel::clearStrikeAiState
                        )
                    } else {
                        when (selectedTab) {
                            AppTab.PULSE -> PulseScreen(
                                indicesQuotes = indicesQuotes,
                                signals = signals,
                                feedStatus = feedStatus,
                                pollingIntervalSeconds = preferences.pollingIntervalSeconds,
                                hasNotificationPermission = hasNotificationPermission,
                                searchQuery = searchQuery,
                                searchResults = searchResults,
                                isSearching = isSearching,
                                onRefresh = { viewModel.refreshMarketData(isManual = true) },
                                onOpenSymbol = viewModel::openSymbolDetail,
                                onOpenSignalsTab = { viewModel.selectTab(AppTab.SIGNALS) },
                                onOpenAlertsTab = { viewModel.selectTab(AppTab.ALERTS) },
                                onSearchQueryChange = viewModel::onSearchQueryChanged,
                                onAddSymbol = viewModel::addSymbolToWatchlist,
                                aiBriefingState = pulseAiState,
                                onGenerateAiBriefing = viewModel::generatePulseAiBriefing,
                                onAskAiQuestion = viewModel::askPulseAiQuestion,
                                onClearAiBriefing = viewModel::clearPulseAiState
                            )

                            AppTab.SIGNALS -> SignalsScreen(
                                allSignals = signals,
                                filteredSignals = filteredSignals,
                                selectedFilter = selectedFilter,
                                selectedInstrumentFilter = selectedInstrumentFilter,
                                riskProfile = preferences.riskProfile,
                                capitalPerTrade = preferences.capitalPerTrade,
                                onSelectFilter = viewModel::selectFilter,
                                onSelectInstrumentFilter = viewModel::selectInstrumentFilter,
                                onOpenDetail = viewModel::openSymbolDetail,
                                onTrackSignal = viewModel::trackSignal,
                                onQuickAlert = { sig, type, threshold ->
                                    viewModel.createAlertRule(sig.symbol, type, threshold)
                                }
                            )

                            AppTab.ALERTS -> AlertsScreen(
                                preferences = preferences,
                                hasNotificationPermission = hasNotificationPermission,
                                availableSymbols = watchlist.map { it.symbol },
                                alertRules = alertRules,
                                signalHistory = signalHistory,
                                onRequestPermission = requestNotifications,
                                onSendTestAlert = {
                                    if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        requestNotifications()
                                    } else {
                                        viewModel.sendTestAlert()
                                    }
                                },
                                onSignalFlipToggle = viewModel::setSignalFlipAlerts,
                                onSlTargetToggle = viewModel::setStopLossTargetAlerts,
                                onVolatilityToggle = viewModel::setVolatilityAlerts,
                                onPollingIntervalChange = viewModel::setPollingInterval,
                                onCreateRule = viewModel::createAlertRule,
                                onToggleRule = viewModel::toggleAlertRule,
                                onDeleteRule = viewModel::deleteAlertRule,
                                onDeleteHistory = viewModel::deleteHistoryEntry,
                                onClearHistory = viewModel::clearHistory,
                                onOpenSymbol = viewModel::openSymbolDetail
                            )

                            AppTab.SETTINGS -> SettingsScreen(
                                preferences = preferences,
                                watchlist = watchlist,
                                onSelectRiskProfile = viewModel::setRiskProfile,
                                onSelectCapital = viewModel::setCapitalPerTrade,
                                onSelectThemeMode = viewModel::setThemeMode,
                                onRemoveSymbol = viewModel::removeSymbolFromWatchlist,
                                onResetWatchlist = viewModel::resetWatchlist,
                                nseConnectionStatus = nseConnectionStatus,
                                onToggleNseOfficial = viewModel::setNseOfficialEnabled,
                                onTestNseConnection = viewModel::testNseConnection,
                                onOpenNseWebsite = { openOfficialUrl("https://www.nseindia.com/option-chain") }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.PULSE -> if (selected) Icons.Rounded.ShowChart else Icons.Outlined.ShowChart
    AppTab.SIGNALS -> if (selected) Icons.Rounded.AutoGraph else Icons.Outlined.AutoGraph
    AppTab.ALERTS -> if (selected) Icons.Rounded.Notifications else Icons.Outlined.Notifications
    AppTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
}
