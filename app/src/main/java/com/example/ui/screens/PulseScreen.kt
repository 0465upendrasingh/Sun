package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ai.AiInsightState
import com.example.domain.DataFeedStatus
import com.example.domain.IndianMarketConfig
import com.example.domain.MarketQuote
import com.example.domain.SymbolSearchResult
import com.example.domain.TradingSignal
import com.example.ui.components.AiInsightCard
import com.example.ui.components.ConvictionArc
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ExchangePill
import com.example.ui.components.IndexSnapshotChip
import com.example.ui.components.LiveStatusPill
import com.example.ui.components.MarketBreadthBar
import com.example.ui.components.MiniSparkline
import com.example.ui.components.RiskDisclaimerBanner
import com.example.ui.components.SignalBadge
import com.example.ui.components.SignalPriceLadder
import com.example.ui.components.signalAccentColor
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.SignalTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PulseScreen(
    indicesQuotes: List<MarketQuote>,
    signals: List<TradingSignal>,
    feedStatus: DataFeedStatus,
    pollingIntervalSeconds: Int,
    hasNotificationPermission: Boolean,
    searchQuery: String,
    searchResults: List<SymbolSearchResult>,
    isSearching: Boolean,
    onRefresh: () -> Unit,
    onOpenSymbol: (String) -> Unit,
    onOpenSignalsTab: () -> Unit,
    onOpenAlertsTab: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onAddSymbol: (String, String) -> Unit,
    aiBriefingState: AiInsightState = AiInsightState.Idle,
    onGenerateAiBriefing: () -> Unit = {},
    onAskAiQuestion: (String) -> Unit = {},
    onClearAiBriefing: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val c = SignalTheme.colors
    var showAddSheet by remember { mutableStateOf(false) }

    val bullishCount = remember(signals) { signals.count { it.signalType.isBullish } }
    val neutralCount = remember(signals) { signals.count { !it.signalType.isActionable } }
    val bearishCount = remember(signals) { signals.count { it.signalType.isBearish } }
    val indexSignals = remember(signals) { signals.filter { it.isIndex } }
    val stockSignals = remember(signals) { signals.filter { !it.isIndex } }
    val spotlightSignal = remember(signals) {
        signals.filter { it.signalType.isActionable }.maxByOrNull { it.conviction }
            ?: signals.maxByOrNull { it.conviction }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .align(Alignment.TopCenter)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Bar Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "SignalEdge",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = c.amberContainer
                            ) {
                                Text(
                                    text = "INDIA F&O",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = c.amber,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LiveStatusPill(feedStatus, pollingIntervalSeconds)
                            val updatedText = when (feedStatus) {
                                is DataFeedStatus.Live -> "${formatIstTime(feedStatus.updatedAtMs)} IST"
                                is DataFeedStatus.Cached -> "Saved ${formatIstTime(feedStatus.updatedAtMs)}"
                                is DataFeedStatus.Syncing -> "Updating…"
                                else -> ""
                            }
                            if (updatedText.isNotEmpty()) {
                                Text(
                                    text = updatedText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenAlertsTab,
                            modifier = Modifier.testTag("pulse_alerts_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = "Open Alerts",
                                tint = if (hasNotificationPermission) c.bullish else c.amber
                            )
                        }
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("pulse_refresh_button")
                        ) {
                            if (feedStatus is DataFeedStatus.Syncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = c.cyan
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh NSE/BSE quotes",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                }
            }

            // Status / Offline warning banner if applicable
            if (feedStatus is DataFeedStatus.Cached || feedStatus is DataFeedStatus.Error) {
                item {
                    val msg = if (feedStatus is DataFeedStatus.Cached) feedStatus.message else (feedStatus as DataFeedStatus.Error).message
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.bearishContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, c.bearish.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Retry",
                                style = MaterialTheme.typography.labelLarge,
                                color = c.cyan,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onRefresh() }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Indian Market Indices Strip (NIFTY, BANKNIFTY, SENSEX, FINNIFTY, INDIA VIX)
            if (indicesQuotes.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(indicesQuotes, key = { it.symbol }) { quote ->
                            IndexSnapshotChip(
                                quote = quote,
                                onClick = {
                                    if (IndianMarketConfig.isTradableOptionSymbol(quote.symbol)) {
                                        onOpenSymbol(quote.symbol)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Gemini AI Market Briefing & Quick Q&A
            item {
                AiInsightCard(
                    title = "Gemini AI Market Analyst",
                    subtitle = "Live NSE/BSE F&O briefing & questions",
                    actionLabel = "Generate Market Briefing",
                    state = aiBriefingState,
                    onRunAnalysis = onGenerateAiBriefing,
                    onClear = onClearAiBriefing,
                    enableQuestionBox = true,
                    onAskQuestion = onAskAiQuestion,
                    testTagPrefix = "pulse_ai"
                )
            }

            // Market Regime & Breadth Hero Card
            item {
                val regimeLabel = when {
                    bullishCount > bearishCount + 1 -> "BULLISH MOMENTUM"
                    bearishCount > bullishCount + 1 -> "BEARISH PRESSURE"
                    else -> "MIXED / RANGE-BOUND"
                }
                val regimeColor = when {
                    bullishCount > bearishCount + 1 -> c.bullish
                    bearishCount > bullishCount + 1 -> c.bearish
                    else -> c.amber
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, regimeColor.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        regimeColor.copy(alpha = 0.14f),
                                        MaterialTheme.colorScheme.surface
                                    )
                                )
                            )
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "NSE / BSE F&O REGIME",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = regimeLabel,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = regimeColor
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "${signals.size} tracked",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        MarketBreadthBar(
                            bullishCount = bullishCount,
                            neutralCount = neutralCount,
                            bearishCount = bearishCount
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "$bullishCount Buy CE",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.bullish
                            )
                            Text(
                                text = "$neutralCount Wait",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.amber
                            )
                            Text(
                                text = "$bearishCount Buy PE",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.bearish
                            )
                        }
                    }
                }
            }

            // Loading state when initial fetch is in flight
            if (signals.isEmpty() && feedStatus is DataFeedStatus.Loading) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, c.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(
                                text = "Fetching live NSE/BSE quotes & computing CE/PE levels…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Top Active Signal Spotlight Card
            if (spotlightSignal != null) {
                item {
                    SpotlightSignalCard(
                        signal = spotlightSignal,
                        onOpenDetail = { onOpenSymbol(spotlightSignal.symbol) },
                        onViewAll = onOpenSignalsTab
                    )
                }
            }

            // Empty State
            if (signals.isEmpty() && feedStatus !is DataFeedStatus.Loading) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.ShowChart,
                        title = "No live NSE/BSE quotes",
                        description = "Add an Indian stock or index symbol (e.g. NIFTY, RELIANCE, SBIN) or retry live feed.",
                        actionLabel = "Retry Live Feed",
                        onAction = onRefresh
                    )
                }
            }

            // Indices F&O Section
            if (indexSignals.isNotEmpty()) {
                item {
                    SectionTitleRow(
                        title = "Index Options (F&O)",
                        subtitle = "Weekly & monthly CE/PE"
                    )
                }
                items(indexSignals, key = { it.symbol }) { signal ->
                    WatchlistSignalRowCard(
                        signal = signal,
                        onClick = { onOpenSymbol(signal.symbol) }
                    )
                }
            }

            // Stocks F&O Section
            if (stockSignals.isNotEmpty()) {
                item {
                    SectionTitleRow(
                        title = "NSE Stocks & Options",
                        subtitle = "Buy, Sell & Stop-Loss (₹)"
                    )
                }
                items(stockSignals, key = { it.symbol }) { signal ->
                    WatchlistSignalRowCard(
                        signal = signal,
                        onClick = { onOpenSymbol(signal.symbol) }
                    )
                }
            }

            item {
                RiskDisclaimerBanner(
                    text = "Quantitative NSE/BSE signals & Black-Scholes CE/PE estimates for educational use only — not SEBI-registered advice."
                )
            }
        }

        FloatingActionButton(
            onClick = { showAddSheet = true },
            containerColor = c.bullish,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_ticker_fab")
        ) {
            Icon(imageVector = Icons.Rounded.Add, contentDescription = "Add NSE/BSE Symbol")
        }
    }

    if (showAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            AddTickerBottomSheetContent(
                query = searchQuery,
                results = searchResults,
                isSearching = isSearching,
                onQueryChange = onSearchQueryChange,
                onSelect = { symbol, name ->
                    onAddSymbol(symbol, name)
                    showAddSheet = false
                }
            )
        }
    }
}

@Composable
private fun SectionTitleRow(title: String, subtitle: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SpotlightSignalCard(
    signal: TradingSignal,
    onOpenDetail: () -> Unit,
    onViewAll: () -> Unit
) {
    val c = SignalTheme.colors
    val accent = signalAccentColor(signal.signalType)
    val opt = signal.primaryContract

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetail)
            .testTag("spotlight_signal_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoGraph,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (signal.isIndex) "TOP INDEX OPTIONS SETUP" else "TOP STOCK OPTIONS SETUP",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent
                    )
                }
                SignalBadge(signal.signalType)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = signal.displaySymbol,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        ExchangePill(signal.quote.exchangeBadge, signal.isIndex)
                    }
                    Text(
                        text = opt.contractTitle,
                        style = MonoNumericStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = c.cyan
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Lot ${opt.lotSize} · Spot ${IndianMarketConfig.formatInr(signal.quote.price)} · R:R ${String.format(Locale.US, "%.2f", signal.riskRewardRatio)}x",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ConvictionArc(
                    conviction = signal.conviction,
                    color = accent,
                    modifier = Modifier.size(56.dp)
                )
            }

            // Option Contract Buy / SL / Target Ladder
            SignalPriceLadder(
                entry = opt.optionEntry,
                stopLoss = opt.optionStopLoss,
                target1 = opt.optionTarget1,
                target2 = opt.optionTarget2,
                isBearish = false,
                entryLabel = "BUY ${opt.optionType.code}"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "See all signals",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.cyan,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onViewAll() }
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Analyze Chain & Greeks",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WatchlistSignalRowCard(
    signal: TradingSignal,
    onClick: () -> Unit
) {
    val c = SignalTheme.colors
    val quote = signal.quote
    val opt = signal.primaryContract
    val chgColor = if (quote.isPositive) c.bullish else c.bearish
    val spotDecimals = if (quote.price >= 10_000.0) 0 else 2

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, c.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("watchlist_item_${signal.displaySymbol.lowercase().replace(" ", "_")}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Left: Symbol & Signal Tag
                Column(modifier = Modifier.weight(1.25f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = signal.displaySymbol,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        ExchangePill(quote.exchangeBadge, quote.isIndex)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SignalBadge(signal.signalType, compact = true)
                        Text(
                            text = "RSI ${String.format(Locale.US, "%.0f", signal.indicators.rsi14)}",
                            style = MonoNumericStyle.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Middle: Sparkline
                MiniSparkline(
                    values = quote.intradayCandles.takeLast(32).map { it.close },
                    isPositive = quote.isPositive,
                    modifier = Modifier.width(52.dp).height(28.dp)
                )

                // Right: Spot Price & % Change
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(0.85f)
                ) {
                    Text(
                        text = IndianMarketConfig.formatInr(quote.price, decimals = spotDecimals),
                        style = MonoNumericStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = chgColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = String.format(Locale.US, "%+.2f%%", quote.changePercent),
                            style = MonoNumericStyle.copy(fontSize = 10.sp),
                            color = chgColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Inline Option Contract Buy / SL / Target strip
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${opt.strike.toInt()} ${opt.optionType.code} · ${opt.expiryLabel}",
                        style = MonoNumericStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = c.cyan
                    )
                    Text(
                        text = "Buy ${IndianMarketConfig.formatInr(opt.optionEntry, 1)}",
                        style = MonoNumericStyle.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "SL ${IndianMarketConfig.formatInr(opt.optionStopLoss, 1)}",
                        style = MonoNumericStyle.copy(fontSize = 10.sp),
                        color = c.bearish
                    )
                    Text(
                        text = "T1 ${IndianMarketConfig.formatInr(opt.optionTarget1, 1)}",
                        style = MonoNumericStyle.copy(fontSize = 10.sp),
                        color = c.bullish
                    )
                }
            }
        }
    }
}

@Composable
private fun AddTickerBottomSheetContent(
    query: String,
    results: List<SymbolSearchResult>,
    isSearching: Boolean,
    onQueryChange: (String) -> Unit,
    onSelect: (String, String) -> Unit
) {
    val c = SignalTheme.colors
    val normalizedPreview = remember(query) { IndianMarketConfig.normalizeInputSymbol(query) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Add NSE / BSE Stock or Index",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search e.g. TATAMOTORS, SBIN, FINNIFTY") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ticker_search_input")
        )

        if (query.isNotBlank()) {
            Button(
                onClick = { onSelect(normalizedPreview, IndianMarketConfig.displaySymbol(normalizedPreview)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_direct_ticker_button")
            ) {
                Text("Add \"${IndianMarketConfig.displaySymbol(normalizedPreview)}\" ($normalizedPreview)")
            }
        }

        if (isSearching) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (results.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                results.take(6).forEach { res ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(res.symbol, res.name) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = res.displaySymbol,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = res.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = res.exchange,
                                style = MaterialTheme.typography.labelSmall,
                                color = c.cyan
                            )
                        }
                    }
                }
            }
        } else if (query.isBlank()) {
            Text(
                text = "Popular Indian F&O Stocks & Indices",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(IndianMarketConfig.POPULAR_FO_SUGGESTIONS) { (sym, name) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, c.cardBorder),
                        modifier = Modifier.clickable { onSelect(sym, name) }
                    ) {
                        Text(
                            text = "+ ${IndianMarketConfig.displaySymbol(sym)}",
                            style = MonoNumericStyle.copy(fontSize = 12.sp),
                            color = c.bullish,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatIstTime(tsMs: Long): String =
    SimpleDateFormat("HH:mm:ss", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("Asia/Kolkata")
    }.format(Date(tsMs))
