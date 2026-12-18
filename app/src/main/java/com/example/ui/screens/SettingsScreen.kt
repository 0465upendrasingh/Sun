package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.WatchlistSymbolEntity
import com.example.domain.IndianMarketConfig
import com.example.domain.NseConnectionStatus
import com.example.domain.RiskProfile
import com.example.domain.ThemeMode
import com.example.domain.UserPreferences
import com.example.ui.components.ExchangePill
import com.example.ui.components.RiskDisclaimerBanner
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.SignalTheme

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    watchlist: List<WatchlistSymbolEntity>,
    onSelectRiskProfile: (RiskProfile) -> Unit,
    onSelectCapital: (Double) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onRemoveSymbol: (String) -> Unit,
    onResetWatchlist: () -> Unit,
    nseConnectionStatus: NseConnectionStatus = NseConnectionStatus.Idle,
    onToggleNseOfficial: (Boolean) -> Unit = {},
    onTestNseConnection: () -> Unit = {},
    onOpenNseWebsite: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val c = SignalTheme.colors
    val capitalOptions = IndianMarketConfig.DEFAULT_CAPITAL_OPTIONS

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Tune NSE official sync, stop-loss multipliers, F&O capital (₹), and theme",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // NSE Official Site Live Connection
        item {
            val isConnecting = nseConnectionStatus is NseConnectionStatus.Connecting
            val statusColor = when (nseConnectionStatus) {
                is NseConnectionStatus.Connected -> c.bullish
                is NseConnectionStatus.Connecting -> c.cyan
                is NseConnectionStatus.Fallback -> c.amber
                is NseConnectionStatus.Idle -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val statusBg = when (nseConnectionStatus) {
                is NseConnectionStatus.Connected -> c.bullishContainer
                is NseConnectionStatus.Connecting -> c.cyanContainer
                is NseConnectionStatus.Fallback -> c.amberContainer
                is NseConnectionStatus.Idle -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            }
            val statusText = when (nseConnectionStatus) {
                is NseConnectionStatus.Connected ->
                    "${nseConnectionStatus.message} · ${nseConnectionStatus.latencyMs} ms" +
                        if (nseConnectionStatus.timestamp.isNotBlank()) "\n${nseConnectionStatus.timestamp}" else ""
                is NseConnectionStatus.Connecting ->
                    "Testing handshake with https://www.nseindia.com/…"
                is NseConnectionStatus.Fallback ->
                    nseConnectionStatus.reason
                is NseConnectionStatus.Idle ->
                    if (preferences.nseOfficialEnabled) "Ready — opens live option chain with nseindia.com handshake"
                    else "Disabled — using Yahoo Finance + Black-Scholes model"
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, c.cyan.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "NSE Official Site Connection",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Fetch live LTP, Bid/Ask, IV & OI directly from nseindia.com (auto-fallback if blocked)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.size(8.dp))
                        Switch(
                            checked = preferences.nseOfficialEnabled,
                            onCheckedChange = onToggleNseOfficial,
                            modifier = Modifier.testTag("toggle_nse_official")
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = statusBg,
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColor,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onTestNseConnection,
                            enabled = !isConnecting,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.cyan,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_nse_connection_button")
                        ) {
                            if (isConnecting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.size(6.dp))
                            Text(if (isConnecting) "Testing…" else "Test Live", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenNseWebsite,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_nse_website_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = c.cyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.size(6.dp))
                            Text("nseindia.com", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Risk Profile
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, c.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Risk & Strategy Profile",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    RiskProfile.entries.forEach { profile ->
                        val selected = preferences.riskProfile == profile
                        Surface(
                            onClick = { onSelectRiskProfile(profile) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) c.bullishContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, if (selected) c.bullish else c.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("risk_profile_${profile.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = profile.label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) c.bullish else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "SL ${profile.stopAtrMultiplier}x ATR · T1 ${profile.target1AtrMultiplier}x",
                                        style = MonoNumericStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = profile.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Capital per trade (INR)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, c.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Capital / Trade (INR)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = IndianMarketConfig.formatInr(preferences.capitalPerTrade, 0),
                            style = MonoNumericStyle.copy(color = c.cyan)
                        )
                    }
                    Text(
                        text = "Used to estimate suggested NSE/BSE F&O lots and maximum ₹ stop-loss risk per trade.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(capitalOptions) { amount ->
                            FilterChip(
                                selected = preferences.capitalPerTrade == amount,
                                onClick = { onSelectCapital(amount) },
                                label = { Text(IndianMarketConfig.formatInr(amount, 0)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = c.cyanContainer,
                                    selectedLabelColor = c.cyan
                                )
                            )
                        }
                    }
                }
            }
        }

        // Theme Mode
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, c.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.themeMode == mode,
                                onClick = { onSelectThemeMode(mode) },
                                label = { Text(mode.label.substringBefore(" ")) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = c.bullishContainer,
                                    selectedLabelColor = c.bullish
                                ),
                                modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // Watchlist Management
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, c.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "NSE / BSE Watchlist (${watchlist.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedButton(onClick = onResetWatchlist) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                            Text("Reset")
                        }
                    }
                    watchlist.forEach { item ->
                        val displaySym = IndianMarketConfig.displaySymbol(item.symbol)
                        val isIdx = IndianMarketConfig.isIndexSymbol(item.symbol)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = displaySym,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    ExchangePill(IndianMarketConfig.exchangeBadge(item.symbol), isIdx)
                                }
                                Text(
                                    text = "${item.companyName} · Lot ${IndianMarketConfig.lotSizeForSymbol(item.symbol)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onRemoveSymbol(item.symbol) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove $displaySym",
                                    tint = c.bearish
                                )
                            }
                        }
                    }
                }
            }
        }

        // Android App Installation Guide
        item {
            val context = androidx.compose.ui.platform.LocalContext.current
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, c.bullish.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Install on Android Phone",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = c.bullish
                    )
                    Text(
                        text = "1. Export or generate the Android APK from your project menu.\n" +
                            "2. Transfer or download the APK onto your Android device.\n" +
                            "3. Tap the APK file, allow \"Install unknown apps\" if prompted, and select Install.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    android.content.Intent.EXTRA_TEXT,
                                    "SignalEdge India F&O — NSE/BSE Stocks & Options Buy/Sell/Stop-Loss Terminal (v${com.example.BuildConfig.VERSION_NAME})."
                                )
                            }
                            context.startActivity(android.content.Intent.createChooser(shareIntent, "Share SignalEdge India"))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("share_app_button")
                    ) {
                        Text("Share App Details (v${com.example.BuildConfig.VERSION_NAME})")
                    }
                }
            }
        }

        item {
            RiskDisclaimerBanner(
                text = "SignalEdge India computes technical indicators and theoretical Black-Scholes CE/PE estimates (6.8% risk-free rate) strictly from NSE/BSE market prices for educational purposes. Not SEBI-registered investment advice."
            )
        }
    }
}
