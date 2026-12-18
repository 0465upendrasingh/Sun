package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.AlertRuleType
import com.example.domain.IndianMarketConfig
import com.example.domain.InstrumentFilter
import com.example.domain.RiskProfile
import com.example.domain.SignalFilter
import com.example.domain.TradingSignal
import com.example.ui.components.ConvictionArc
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ExchangePill
import com.example.ui.components.MetricChip
import com.example.ui.components.RiskDisclaimerBanner
import com.example.ui.components.SignalBadge
import com.example.ui.components.SignalPriceLadder
import com.example.ui.components.signalAccentColor
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.SignalTheme
import java.util.Locale

@Composable
fun SignalsScreen(
    allSignals: List<TradingSignal>,
    filteredSignals: List<TradingSignal>,
    selectedFilter: SignalFilter,
    selectedInstrumentFilter: InstrumentFilter,
    riskProfile: RiskProfile,
    capitalPerTrade: Double,
    onSelectFilter: (SignalFilter) -> Unit,
    onSelectInstrumentFilter: (InstrumentFilter) -> Unit,
    onOpenDetail: (String) -> Unit,
    onTrackSignal: (TradingSignal) -> Unit,
    onQuickAlert: (TradingSignal, AlertRuleType, Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = SignalTheme.colors
    val activeCount = allSignals.count { it.signalType.isActionable }
    val avgRR = if (allSignals.isNotEmpty()) allSignals.map { it.riskRewardRatio }.average() else 0.0
    val ceCount = allSignals.count { it.signalType.isBullish }
    val peCount = allSignals.count { it.signalType.isBearish }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "India Options Signals",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${riskProfile.label} · ${IndianMarketConfig.formatInr(capitalPerTrade, 0)} capital / trade · NSE & BSE",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Summary Ribbon
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricChip(
                    label = "ACTIONABLE",
                    value = "$activeCount / ${allSignals.size}",
                    valueColor = c.cyan,
                    modifier = Modifier.weight(1f)
                )
                MetricChip(
                    label = "CE / PE",
                    value = "$ceCount : $peCount",
                    valueColor = if (ceCount >= peCount) c.bullish else c.bearish,
                    modifier = Modifier.weight(1f)
                )
                MetricChip(
                    label = "AVG R:R",
                    value = String.format(Locale.US, "%.2fx", avgRR),
                    valueColor = c.bullish,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Instrument Filter (All / Indices F&O / Stocks F&O)
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(InstrumentFilter.entries) { inst ->
                    FilterChip(
                        selected = selectedInstrumentFilter == inst,
                        onClick = { onSelectInstrumentFilter(inst) },
                        label = { Text(inst.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = c.amberContainer,
                            selectedLabelColor = c.amber
                        ),
                        modifier = Modifier.testTag("instrument_filter_${inst.name.lowercase()}")
                    )
                }
            }
        }

        // Signal Direction Filter Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SignalFilter.entries) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = c.cyanContainer,
                            selectedLabelColor = c.cyan
                        ),
                        modifier = Modifier.testTag("signal_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        item {
            RiskDisclaimerBanner(
                text = "Theoretical Black-Scholes CE/PE premiums, Buy, Sell (T1/T2) & Stop-Loss levels in ₹ from live NSE/BSE prices. Verify live option chain before trading."
            )
        }

        if (filteredSignals.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.FilterList,
                    title = "No matching F&O setups",
                    description = "Try switching the Indices/Stocks or CE/PE filter to see all Indian market signals.",
                    actionLabel = "Show All Signals",
                    onAction = {
                        onSelectInstrumentFilter(InstrumentFilter.ALL)
                        onSelectFilter(SignalFilter.ALL)
                    }
                )
            }
        } else {
            items(filteredSignals, key = { it.symbol }) { signal ->
                SignalBlueprintCard(
                    signal = signal,
                    onOpenDetail = { onOpenDetail(signal.symbol) },
                    onTrack = { onTrackSignal(signal) },
                    onQuickAlert = {
                        val ruleType = if (signal.signalType.isBearish) AlertRuleType.SIGNAL_SELL else AlertRuleType.SIGNAL_BUY
                        onQuickAlert(signal, ruleType, signal.entryPrice)
                    }
                )
            }
        }
    }
}

@Composable
private fun SignalBlueprintCard(
    signal: TradingSignal,
    onOpenDetail: () -> Unit,
    onTrack: () -> Unit,
    onQuickAlert: () -> Unit
) {
    val c = SignalTheme.colors
    val accent = signalAccentColor(signal.signalType)
    val opt = signal.primaryContract

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = if (signal.signalType.isActionable) 0.42f else 0.2f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetail)
            .testTag("signal_card_${signal.displaySymbol.lowercase().replace(" ", "_")}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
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
                            text = signal.displaySymbol,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        ExchangePill(signal.quote.exchangeBadge, signal.isIndex)
                        SignalBadge(signal.signalType, compact = true)
                    }
                    Text(
                        text = "Spot ${IndianMarketConfig.formatInr(signal.quote.price)} (${String.format(Locale.US, "%+.2f%%", signal.quote.changePercent)})",
                        style = MonoNumericStyle.copy(fontSize = 12.sp),
                        color = if (signal.quote.isPositive) c.bullish else c.bearish
                    )
                }
                ConvictionArc(
                    conviction = signal.conviction,
                    color = accent,
                    modifier = Modifier.size(52.dp)
                )
            }

            // Suggested Option Contract Box (CE/PE Buy, SL, Target 1, Target 2, Lot Size)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, c.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = opt.contractTitle,
                            style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            color = c.cyan
                        )
                        Text(
                            text = "${opt.suggestedLots} lot · ${opt.totalQuantity} qty",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        CompactOptStat("BUY ${opt.optionType.code}", IndianMarketConfig.formatInr(opt.optionEntry), c.cyan)
                        CompactOptStat("STOP LOSS", IndianMarketConfig.formatInr(opt.optionStopLoss), c.bearish)
                        CompactOptStat("SELL T1", IndianMarketConfig.formatInr(opt.optionTarget1), c.bullish)
                        CompactOptStat("SELL T2", IndianMarketConfig.formatInr(opt.optionTarget2), c.bullishBright)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Delta ${String.format(Locale.US, "%.2f", opt.delta)} · IV ${String.format(Locale.US, "%.0f%%", opt.impliedVolatilityPct)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Max Risk ${IndianMarketConfig.formatInr(opt.maxRiskRupees, 0)}",
                            style = MonoNumericStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = c.bearish
                        )
                    }
                }
            }

            // Underlying Spot Price Ladder
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Underlying Spot Levels (₹)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SignalPriceLadder(
                    entry = signal.entryPrice,
                    stopLoss = signal.stopLossPrice,
                    target1 = signal.target1Price,
                    target2 = signal.target2Price,
                    isBearish = signal.signalType.isBearish,
                    entryLabel = "SPOT"
                )
            }

            Text(
                text = signal.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onTrack,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.copy(alpha = 0.2f),
                        contentColor = accent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("track_signal_${signal.displaySymbol.lowercase().replace(" ", "_")}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdd,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Track Setup", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onQuickAlert,
                    border = BorderStroke(1.dp, c.cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_alert_${signal.displaySymbol.lowercase().replace(" ", "_")}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = c.cyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Alert Me", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun CompactOptStat(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MonoNumericStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
            color = color
        )
    }
}
