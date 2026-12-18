package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.AlertRule
import com.example.domain.AlertRuleType
import com.example.domain.IndianMarketConfig
import com.example.domain.SignalHistoryEntry
import com.example.domain.SignalStatus
import com.example.domain.UserPreferences
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.SignalTheme
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsScreen(
    preferences: UserPreferences,
    hasNotificationPermission: Boolean,
    availableSymbols: List<String>,
    alertRules: List<AlertRule>,
    signalHistory: List<SignalHistoryEntry>,
    onRequestPermission: () -> Unit,
    onSendTestAlert: () -> Unit,
    onSignalFlipToggle: (Boolean) -> Unit,
    onSlTargetToggle: (Boolean) -> Unit,
    onVolatilityToggle: (Boolean) -> Unit,
    onPollingIntervalChange: (Int) -> Unit,
    onCreateRule: (String, AlertRuleType, Double) -> Unit,
    onToggleRule: (AlertRule, Boolean) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onDeleteHistory: (Long) -> Unit,
    onClearHistory: () -> Unit,
    onOpenSymbol: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = SignalTheme.colors
    var showCreateSheet by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .align(Alignment.TopCenter)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Alerts & Triggers",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Real-time NSE/BSE push alerts for CE/PE flips, stop-loss hits, and targets",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Runtime POST_NOTIFICATIONS prompt card
            if (!hasNotificationPermission) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = c.amberContainer.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, c.amber.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsOff,
                                    contentDescription = null,
                                    tint = c.amber
                                )
                                Column {
                                    Text(
                                        text = "Enable Real-Time Push Alerts",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Allow notifications so SignalEdge can alert you instantly on NIFTY/stock CE/PE buy signals and stop-loss hits.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Button(
                                onClick = onRequestPermission,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = c.amber,
                                    contentColor = MaterialTheme.colorScheme.background
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("enable_notifications_button")
                            ) {
                                Text("Enable Notifications")
                            }
                        }
                    }
                }
            }

            // Push Notification Control Card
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Signal Notification Engine",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedButton(
                                onClick = onSendTestAlert,
                                border = BorderStroke(1.dp, c.bullish.copy(alpha = 0.5f)),
                                modifier = Modifier.testTag("send_test_alert_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Send,
                                    contentDescription = null,
                                    tint = c.bullish,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Test Alert", color = c.bullish)
                            }
                        }

                        AlertToggleRow(
                            title = "CE / PE Signal Flips",
                            subtitle = "Notify when EMA/RSI/MACD consensus flips actionable",
                            checked = preferences.signalFlipAlertsEnabled,
                            onCheckedChange = onSignalFlipToggle,
                            testTag = "toggle_signal_flip_alerts"
                        )
                        AlertToggleRow(
                            title = "Stop-Loss & Target Hits",
                            subtitle = "Alert when tracked setups cross SL, T1, or T2",
                            checked = preferences.stopLossTargetAlertsEnabled,
                            onCheckedChange = onSlTargetToggle,
                            testTag = "toggle_sl_target_alerts"
                        )
                        AlertToggleRow(
                            title = "Volatility Spikes",
                            subtitle = "Index moves ≥2.5% or F&O stock moves ≥3.5%",
                            checked = preferences.volatilityAlertsEnabled,
                            onCheckedChange = onVolatilityToggle,
                            testTag = "toggle_volatility_alerts"
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Live Feed Refresh Interval",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val options = listOf(15 to "15s", 30 to "30s", 60 to "60s", 0 to "Manual")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(options) { (sec, label) ->
                                    FilterChip(
                                        selected = preferences.pollingIntervalSeconds == sec,
                                        onClick = { onPollingIntervalChange(sec) },
                                        label = { Text(label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = c.cyanContainer,
                                            selectedLabelColor = c.cyan
                                        ),
                                        modifier = Modifier.testTag("polling_chip_${sec}s")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Custom Rules Section
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Custom Rules (${alertRules.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(onClick = { showCreateSheet = true }) {
                        Text("+ New Rule")
                    }
                }
            }

            if (alertRules.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.AddAlert,
                        title = "No custom alert rules yet",
                        description = "Create ₹ price level, RSI overbought/oversold, or CE/PE signal alerts for any NSE/BSE symbol.",
                        actionLabel = "Create Alert Rule",
                        onAction = { showCreateSheet = true }
                    )
                }
            } else {
                items(alertRules, key = { it.id }) { rule ->
                    AlertRuleCard(
                        rule = rule,
                        onToggle = { onToggleRule(rule, it) },
                        onDelete = { onDeleteRule(rule.id) },
                        onOpen = { onOpenSymbol(rule.symbol) }
                    )
                }
            }

            // Tracked Signals & Alert History
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Signal & Alert Log",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (signalHistory.isNotEmpty()) {
                        TextButton(onClick = onClearHistory) {
                            Text("Clear", color = c.bearish)
                        }
                    }
                }
            }

            if (signalHistory.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.History,
                        title = "No tracked signals yet",
                        description = "Tap \"Track Setup\" on any Indian options signal to monitor its Buy, Stop-Loss, and Target prices here."
                    )
                }
            } else {
                items(signalHistory, key = { it.id }) { entry ->
                    HistoryEntryCard(
                        entry = entry,
                        onDelete = { onDeleteHistory(entry.id) },
                        onOpen = { onOpenSymbol(entry.symbol) }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateSheet = true },
            containerColor = c.cyan,
            contentColor = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("new_alert_fab")
        ) {
            Icon(imageVector = Icons.Rounded.AddAlert, contentDescription = "New Alert")
        }
    }

    if (showCreateSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCreateSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            CreateAlertRuleSheet(
                symbols = availableSymbols.ifEmpty {
                    listOf("^NSEI", "^NSEBANK", "^BSESN", "RELIANCE.NS", "HDFCBANK.NS")
                },
                onSave = { sym, type, threshold ->
                    onCreateRule(sym, type, threshold)
                    showCreateSheet = false
                }
            )
        }
    }
}

@Composable
private fun AlertToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun AlertRuleCard(
    rule: AlertRule,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onOpen: () -> Unit
) {
    val c = SignalTheme.colors
    val detailText = when (rule.ruleType) {
        AlertRuleType.PRICE_ABOVE, AlertRuleType.PRICE_BELOW ->
            "${rule.ruleType.label} ${IndianMarketConfig.formatInr(rule.threshold)}"
        AlertRuleType.RSI_ABOVE, AlertRuleType.RSI_BELOW ->
            "${rule.ruleType.label} ${String.format(Locale.US, "%.0f", rule.threshold)}"
        AlertRuleType.SIGNAL_BUY, AlertRuleType.SIGNAL_SELL ->
            rule.ruleType.label
    }

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, c.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = if (rule.isEnabled) c.cyan else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rule.displaySymbol,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = detailText,
                    style = MonoNumericStyle.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = rule.isEnabled, onCheckedChange = onToggle)
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete alert",
                    tint = c.bearish
                )
            }
        }
    }
}

@Composable
private fun HistoryEntryCard(
    entry: SignalHistoryEntry,
    onDelete: () -> Unit,
    onOpen: () -> Unit
) {
    val c = SignalTheme.colors
    val statusColor = when (entry.status) {
        SignalStatus.ACTIVE -> c.cyan
        SignalStatus.TARGET_1_HIT, SignalStatus.TARGET_2_HIT -> c.bullish
        SignalStatus.STOPPED_OUT -> c.bearish
        SignalStatus.ALERT_FIRED -> c.amber
    }

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = entry.displaySymbol,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = statusColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = entry.status.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = entry.signalType,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove entry",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = entry.contractLabel,
                style = MonoNumericStyle.copy(fontSize = 12.sp),
                color = c.cyan
            )
            Text(
                text = "Buy ${fmt(entry.entryPrice)} · SL ${fmt(entry.stopLossPrice)} · T1 ${fmt(entry.target1Price)}",
                style = MonoNumericStyle.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = entry.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = entry.formattedTime,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CreateAlertRuleSheet(
    symbols: List<String>,
    onSave: (String, AlertRuleType, Double) -> Unit
) {
    val c = SignalTheme.colors
    var selectedSymbol by remember { mutableStateOf(symbols.first()) }
    var selectedType by remember { mutableStateOf(AlertRuleType.PRICE_ABOVE) }
    var thresholdText by remember { mutableStateOf("") }

    val needsThreshold = selectedType != AlertRuleType.SIGNAL_BUY && selectedType != AlertRuleType.SIGNAL_SELL

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Create Alert Rule",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        Text(
            text = "NSE / BSE Symbol",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(symbols) { sym ->
                FilterChip(
                    selected = selectedSymbol == sym,
                    onClick = { selectedSymbol = sym },
                    label = { Text(IndianMarketConfig.displaySymbol(sym)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = c.bullishContainer,
                        selectedLabelColor = c.bullish
                    )
                )
            }
        }

        Text(
            text = "Condition",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AlertRuleType.entries) { type ->
                FilterChip(
                    selected = selectedType == type,
                    onClick = { selectedType = type },
                    label = { Text(type.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = c.cyanContainer,
                        selectedLabelColor = c.cyan
                    )
                )
            }
        }

        if (needsThreshold) {
            val hint = when (selectedType) {
                AlertRuleType.PRICE_ABOVE, AlertRuleType.PRICE_BELOW -> "Target price in ₹ (e.g. 24800)"
                else -> "RSI value 1–99 (e.g. 70 or 30)"
            }
            OutlinedTextField(
                value = thresholdText,
                onValueChange = { thresholdText = it },
                label = { Text(hint) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("alert_threshold_input")
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = {
                val parsed = if (needsThreshold) {
                    thresholdText.toDoubleOrNull() ?: return@Button
                } else 0.0
                onSave(selectedSymbol, selectedType, parsed)
            },
            enabled = !needsThreshold || (thresholdText.toDoubleOrNull() != null && (thresholdText.toDoubleOrNull() ?: 0.0) > 0.0),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("save_alert_rule_button")
        ) {
            Text("Save Alert Rule")
        }
    }
}

private fun fmt(v: Double): String = IndianMarketConfig.formatInr(v)
