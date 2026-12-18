package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ai.AiInsightState
import com.example.domain.AlertRuleType
import com.example.domain.Candle
import com.example.domain.IndianMarketConfig
import com.example.domain.NseConnectionStatus
import com.example.domain.OptionChainRow
import com.example.domain.OptionContractSuggestion
import com.example.domain.OptionTimeframe
import com.example.domain.OptionType
import com.example.domain.SignalBreakdownItem
import com.example.domain.StrikeTradePlan
import com.example.domain.Timeframe
import com.example.domain.TradingSignal
import com.example.ui.components.AiInsightCard
import com.example.ui.components.ConvictionArc
import com.example.ui.components.ExchangePill
import com.example.ui.components.InteractiveOptionChainCard
import com.example.ui.components.InteractivePriceChart
import com.example.ui.components.MetricChip
import com.example.ui.components.RiskDisclaimerBanner
import com.example.ui.components.SignalBadge
import com.example.ui.components.SignalPriceLadder
import com.example.ui.components.StrikeTradePlanSheetContent
import com.example.ui.components.signalAccentColor
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.SignalTheme
import com.example.ui.viewmodel.DetailUiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TickerDetailScreen(
    signal: TradingSignal,
    detailState: DetailUiState,
    customContract: OptionContractSuggestion,
    optionChain: List<OptionChainRow>,
    onBack: () -> Unit,
    onSelectTimeframe: (Timeframe) -> Unit,
    onSelectOptionTimeframe: (OptionTimeframe) -> Unit,
    onToggleOverlays: () -> Unit,
    onToggleEma: () -> Unit,
    onSelectOptionType: (OptionType) -> Unit,
    onSelectStrikeOffset: (Int) -> Unit,
    onTrackSignal: () -> Unit,
    onTrackStrikePlan: (StrikeTradePlan) -> Unit,
    onCreateQuickAlert: (AlertRuleType, Double) -> Unit,
    onRemoveFromWatchlist: () -> Unit,
    nseConnectionStatus: NseConnectionStatus = NseConnectionStatus.Idle,
    onRefreshNse: () -> Unit = {},
    onOpenOfficialSite: () -> Unit = {},
    detailAiState: AiInsightState = AiInsightState.Idle,
    strikeAiState: AiInsightState = AiInsightState.Idle,
    onAnalyzeDetailWithAi: () -> Unit = {},
    onClearDetailAi: () -> Unit = {},
    onAnalyzeStrikeWithAi: (StrikeTradePlan) -> Unit = {},
    onClearStrikeAi: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val c = SignalTheme.colors
    val quote = signal.quote
    val accent = signalAccentColor(signal.signalType)
    var scrubbedCandle by remember { mutableStateOf<Candle?>(null) }
    var selectedStrikeKey by remember { mutableStateOf<String?>(null) }

    // Keep the selected strike plan dynamically synced if timeframe changes while sheet is open
    val activeStrikePlan: StrikeTradePlan? = remember(selectedStrikeKey, optionChain) {
        val key = selectedStrikeKey ?: return@remember null
        val isCall = key.endsWith("_CE")
        val strikeVal = key.substringBefore("_").toDoubleOrNull() ?: return@remember null
        val row = optionChain.find { kotlin.math.abs(it.strike - strikeVal) < 0.01 } ?: return@remember null
        if (isCall) row.callPlan else row.putPlan
    }

    val displayPrice = scrubbedCandle?.close ?: quote.price
    val displayChangeColor = if (quote.isPositive) c.bullish else c.bearish

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Navigation Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = signal.displaySymbol,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            ExchangePill(quote.exchangeBadge, quote.isIndex)
                        }
                        Text(
                            text = quote.companyName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onRemoveFromWatchlist,
                    modifier = Modifier.testTag("detail_remove_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove from watchlist",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Price & Signal Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = IndianMarketConfig.formatInr(displayPrice),
                        style = MonoNumericStyle.copy(fontSize = 30.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${IndianMarketConfig.formatInr(quote.change, 2, showSign = true)} (${String.format(Locale.US, "%+.2f%%", quote.changePercent)})",
                            style = MonoNumericStyle.copy(fontSize = 13.sp),
                            color = displayChangeColor
                        )
                        SignalBadge(signal.signalType, compact = true)
                    }
                }
                ConvictionArc(
                    conviction = signal.conviction,
                    color = accent,
                    modifier = Modifier.size(60.dp)
                )
            }
        }

        // Interactive Price Chart Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, c.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (detailState.isLoadingChart) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    InteractivePriceChart(
                        candles = detailState.candles,
                        entryPrice = signal.entryPrice,
                        stopLossPrice = signal.stopLossPrice,
                        target1Price = signal.target1Price,
                        target2Price = signal.target2Price,
                        showOverlays = detailState.showOverlays,
                        showEma = detailState.showEma,
                        isPositive = quote.isPositive,
                        onScrubCandle = { scrubbedCandle = it }
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(Timeframe.entries) { tf ->
                            FilterChip(
                                selected = detailState.selectedTimeframe == tf,
                                onClick = { onSelectTimeframe(tf) },
                                label = { Text(tf.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = c.cyanContainer,
                                    selectedLabelColor = c.cyan
                                ),
                                modifier = Modifier.testTag("timeframe_${tf.name.lowercase()}")
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = detailState.showOverlays,
                            onClick = onToggleOverlays,
                            label = { Text("SL / Target") }
                        )
                        FilterChip(
                            selected = detailState.showEma,
                            onClick = onToggleEma,
                            label = { Text("EMA 9/21") }
                        )
                    }
                }
            }
        }

        // Full Interactive Option Chain (5 Min / 10 Min / 15 Min) — Click any strike for Buy / Sell / Target / SL
        item {
            InteractiveOptionChainCard(
                optionChain = optionChain,
                selectedTimeframe = detailState.selectedOptionTimeframe,
                isLoading = detailState.isLoadingOptionChain || detailState.isLoadingNseChain,
                selectedPlanKey = selectedStrikeKey,
                onSelectTimeframe = onSelectOptionTimeframe,
                onSelectStrikePlan = { plan ->
                    onClearStrikeAi()
                    selectedStrikeKey = "${plan.contract.strike}_${plan.contract.optionType.code}"
                },
                nseSnapshot = detailState.nseSnapshot,
                nseConnectionStatus = nseConnectionStatus,
                onRefreshNse = onRefreshNse,
                onOpenOfficialSite = onOpenOfficialSite
            )
        }

        // Gemini AI Setup Analysis Card
        item {
            AiInsightCard(
                title = "Gemini AI Setup Analyst",
                subtitle = "${signal.displaySymbol} · ${detailState.selectedOptionTimeframe.label} verdict & risk notes",
                actionLabel = "Analyze ${signal.displaySymbol} with AI",
                state = detailAiState,
                onRunAnalysis = onAnalyzeDetailWithAi,
                onClear = onClearDetailAi,
                testTagPrefix = "detail_ai"
            )
        }

        // Quick Options Contract Explorer (CE / PE)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, c.cyan.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ATM / OTM Quick Summary (${customContract.expiryKind})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = customContract.contractTitle,
                                style = MonoNumericStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                color = c.cyan
                            )
                        }
                        Text(
                            text = "${customContract.dteDays} DTE · Lot ${customContract.lotSize}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // CE / PE Toggle
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = detailState.selectedOptionType == OptionType.CALL,
                            onClick = { onSelectOptionType(OptionType.CALL) },
                            label = { Text("CE (CALL)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = c.bullishContainer,
                                selectedLabelColor = c.bullish
                            ),
                            modifier = Modifier.testTag("option_type_call")
                        )
                        FilterChip(
                            selected = detailState.selectedOptionType == OptionType.PUT,
                            onClick = { onSelectOptionType(OptionType.PUT) },
                            label = { Text("PE (PUT)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = c.bearishContainer,
                                selectedLabelColor = c.bearish
                            ),
                            modifier = Modifier.testTag("option_type_put")
                        )
                    }

                    // Strike Moneyness Selector
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "ATM", 1 to "+1 OTM", 2 to "+2 OTM").forEach { (step, label) ->
                            FilterChip(
                                selected = detailState.strikeOffsetSteps == step,
                                onClick = { onSelectStrikeOffset(step) },
                                label = { Text(label) }
                            )
                        }
                    }

                    // Option Pricing Levels (₹)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MetricChip("BUY EST", IndianMarketConfig.formatInr(customContract.optionEntry, 1), c.cyan, Modifier.weight(1f))
                        MetricChip("STOP LOSS", IndianMarketConfig.formatInr(customContract.optionStopLoss, 1), c.bearish, Modifier.weight(1f))
                        MetricChip("SELL T1", IndianMarketConfig.formatInr(customContract.optionTarget1, 1), c.bullish, Modifier.weight(1f))
                        MetricChip("SELL T2", IndianMarketConfig.formatInr(customContract.optionTarget2, 1), c.bullishBright, Modifier.weight(1f))
                    }

                    // Greeks Grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MetricChip("DELTA", fmt2(customContract.delta), modifier = Modifier.weight(1f))
                        MetricChip("GAMMA", String.format(Locale.US, "%.4f", customContract.gamma), modifier = Modifier.weight(1f))
                        MetricChip("THETA/DAY", IndianMarketConfig.formatInr(customContract.thetaPerDay, 1), c.bearish, modifier = Modifier.weight(1f))
                        MetricChip("IV EST", "${String.format(Locale.US, "%.0f%%", customContract.impliedVolatilityPct)}", c.amber, modifier = Modifier.weight(1f))
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Break-Even", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    IndianMarketConfig.formatInr(customContract.breakEven, 0),
                                    style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Lots / Qty", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "${customContract.suggestedLots} lot (${customContract.totalQuantity})",
                                    style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.cyan)
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Max Risk (SL)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    IndianMarketConfig.formatInr(customContract.maxRiskRupees, 0),
                                    style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.bearish)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Underlying Spot Key Levels & Actions
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Underlying Spot Trade Plan (₹)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    SignalPriceLadder(
                        entry = signal.entryPrice,
                        stopLoss = signal.stopLossPrice,
                        target1 = signal.target1Price,
                        target2 = signal.target2Price,
                        isBearish = signal.signalType.isBearish,
                        entryLabel = "BUY"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricChip("ATR (14)", IndianMarketConfig.formatInr(signal.indicators.atr14, 1), modifier = Modifier.weight(1f))
                        MetricChip("R:R RATIO", "${String.format(Locale.US, "%.2f", signal.riskRewardRatio)}x", c.bullish, modifier = Modifier.weight(1f))
                        MetricChip(
                            "DAY RANGE",
                            "${IndianMarketConfig.formatInr(quote.dayLow, 0)}–${IndianMarketConfig.formatInr(quote.dayHigh, 0)}",
                            modifier = Modifier.weight(1.3f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onTrackSignal,
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_track_button")
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Track Setup")
                        }
                        OutlinedButton(
                            onClick = {
                                val type = if (signal.signalType.isBearish) AlertRuleType.PRICE_BELOW else AlertRuleType.PRICE_ABOVE
                                onCreateQuickAlert(type, signal.target1Price)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_alert_button")
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = c.cyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Alert T1")
                        }
                    }
                }
            }
        }

        // Indicator Confluence Breakdown
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, c.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Technical Confluence Breakdown",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    signal.breakdown.forEach { item ->
                        BreakdownFactorRow(item)
                    }
                }
            }
        }

        item {
            RiskDisclaimerBanner(
                text = if (detailState.nseSnapshot != null) {
                    "Live LTP, Bid/Ask, IV & OI sourced from nseindia.com. Buy/Sell Targets & Stop-Loss levels are computed from 5m/10m/15m candles and Black-Scholes Greeks (6.8% India rate)."
                } else {
                    "Option Chain uses live NSE/BSE fallback candles with Black-Scholes estimates (India 6.8% risk-free rate) when nseindia.com restricts direct access. Verify broker terminal before trading."
                }
            )
        }
    }

    // Clicked Strike Price Trade Plan Bottom Sheet
    if (activeStrikePlan != null) {
        ModalBottomSheet(
            onDismissRequest = {
                onClearStrikeAi()
                selectedStrikeKey = null
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            StrikeTradePlanSheetContent(
                plan = activeStrikePlan,
                onTrackStrike = {
                    onTrackStrikePlan(activeStrikePlan)
                    onClearStrikeAi()
                    selectedStrikeKey = null
                },
                onCreateTargetAlert = {
                    val type = if (activeStrikePlan.contract.optionType == OptionType.PUT) {
                        AlertRuleType.PRICE_BELOW
                    } else {
                        AlertRuleType.PRICE_ABOVE
                    }
                    onCreateQuickAlert(type, activeStrikePlan.spotTarget1)
                    onClearStrikeAi()
                    selectedStrikeKey = null
                },
                aiState = strikeAiState,
                onAnalyzeWithAi = { onAnalyzeStrikeWithAi(activeStrikePlan) },
                onClearAi = onClearStrikeAi
            )
        }
    }
}

@Composable
private fun BreakdownFactorRow(item: SignalBreakdownItem) {
    val c = SignalTheme.colors
    val color = when {
        item.sentimentScore > 0.15 -> c.bullish
        item.sentimentScore < -0.15 -> c.bearish
        else -> c.amber
    }
    val progress = ((item.sentimentScore + 1.0) / 2.0).toFloat().coerceIn(0.05f, 1f)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = item.valueText,
                style = MonoNumericStyle.copy(fontSize = 12.sp),
                color = color
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(color)
            )
        }
        Text(
            text = item.note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun fmt2(v: Double): String = String.format(Locale.US, "%.2f", v)
