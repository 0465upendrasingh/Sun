package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ai.AiInsightState
import com.example.domain.IndianMarketConfig
import com.example.domain.NseChainSnapshot
import com.example.domain.NseConnectionStatus
import com.example.domain.OptionChainRow
import com.example.domain.OptionTimeframe
import com.example.domain.StrikeActionType
import com.example.domain.StrikeTradePlan
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.SignalTheme
import java.util.Locale

@Composable
fun strikeActionColor(action: StrikeActionType): Color {
    val c = SignalTheme.colors
    return when (action) {
        StrikeActionType.STRONG_BUY -> c.bullishBright
        StrikeActionType.BUY -> c.bullish
        StrikeActionType.WAIT -> c.amber
        StrikeActionType.SELL_EXIT -> c.bearish
    }
}

@Composable
fun strikeActionBg(action: StrikeActionType): Color {
    val c = SignalTheme.colors
    return when (action) {
        StrikeActionType.STRONG_BUY, StrikeActionType.BUY -> c.bullishContainer
        StrikeActionType.WAIT -> c.amberContainer
        StrikeActionType.SELL_EXIT -> c.bearishContainer
    }
}

@Composable
fun InteractiveOptionChainCard(
    optionChain: List<OptionChainRow>,
    selectedTimeframe: OptionTimeframe,
    isLoading: Boolean,
    selectedPlanKey: String?,
    onSelectTimeframe: (OptionTimeframe) -> Unit,
    onSelectStrikePlan: (StrikeTradePlan) -> Unit,
    nseSnapshot: NseChainSnapshot? = null,
    nseConnectionStatus: NseConnectionStatus = NseConnectionStatus.Idle,
    onRefreshNse: () -> Unit = {},
    onOpenOfficialSite: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val c = SignalTheme.colors
    val expirySummary = nseSnapshot?.expiryDate?.takeIf { it.isNotBlank() }?.let { exp ->
        val lot = optionChain.firstOrNull()?.callPlan?.contract?.lotSize ?: 0
        "NSE Expiry: $exp · Lot $lot"
    } ?: optionChain.firstOrNull()?.callPlan?.contract?.let {
        "${it.expiryLabel} (${it.expiryKind}) · ${it.dteDays} DTE · Lot ${it.lotSize}"
    } ?: "Intraday F&O Chain"

    val sourceBadgeText: String
    val sourceBadgeColor: Color
    val sourceBadgeBg: Color
    when {
        nseSnapshot != null -> {
            sourceBadgeText = "NSE OFFICIAL LIVE"
            sourceBadgeColor = c.bullish
            sourceBadgeBg = c.bullishContainer
        }
        nseConnectionStatus is NseConnectionStatus.Connecting -> {
            sourceBadgeText = "CONNECTING NSE…"
            sourceBadgeColor = c.cyan
            sourceBadgeBg = c.cyanContainer
        }
        else -> {
            sourceBadgeText = "EST. · BS MODEL"
            sourceBadgeColor = c.amber
            sourceBadgeBg = c.amberContainer
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (nseSnapshot != null) c.bullish.copy(alpha = 0.5f) else c.cyan.copy(alpha = 0.42f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Interactive Option Chain",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = expirySummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = c.cyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Tap strike",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.cyan
                    )
                }
            }

            // Live Source Status Strip + Refresh & Official Site Link
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Surface(
                            color = sourceBadgeBg,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = sourceBadgeText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = sourceBadgeColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        val subNote = when {
                            nseSnapshot != null && nseSnapshot.timestampText.isNotBlank() ->
                                nseSnapshot.timestampText
                            nseConnectionStatus is NseConnectionStatus.Fallback ->
                                "Fallback active — tap link for official chain"
                            nseConnectionStatus is NseConnectionStatus.Connecting ->
                                "Performing nseindia.com cookie handshake…"
                            else -> "Enable NSE official sync in Settings"
                        }
                        Text(
                            text = subNote,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onRefreshNse,
                            modifier = Modifier.testTag("option_chain_refresh_nse")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh NSE official option chain",
                                tint = sourceBadgeColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenOfficialSite,
                            modifier = Modifier.testTag("option_chain_open_official")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Open official NSE or BSE option chain website",
                                tint = c.cyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // 5 Min / 10 Min / 15 Min Timeframe Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OptionTimeframe.entries.forEach { tf ->
                    val selected = selectedTimeframe == tf
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectTimeframe(tf) },
                        label = {
                            Text(
                                text = tf.label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = c.bullishContainer,
                            selectedLabelColor = c.bullish
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("option_chain_tf_${tf.shortLabel}")
                    )
                }
            }

            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // Table Header: CALL (CE) | STRIKE | PUT (PE)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CALL (CE)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = c.bullish,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "STRIKE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(86.dp)
                    )
                    Text(
                        text = "PUT (PE)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = c.bearish,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Chain Rows
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                optionChain.forEach { row ->
                    val callKey = "${row.strike}_CE"
                    val putKey = "${row.strike}_PE"
                    OptionChainStrikeRow(
                        row = row,
                        callSelected = selectedPlanKey == callKey,
                        putSelected = selectedPlanKey == putKey,
                        onCallClick = { onSelectStrikePlan(row.callPlan) },
                        onPutClick = { onSelectStrikePlan(row.putPlan) }
                    )
                }
            }

            // Compact Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "● Green = Buy · Amber = Wait · Red = Avoid/Sell",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${selectedTimeframe.shortLabel} signals",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = c.cyan
                )
            }
        }
    }
}

@Composable
private fun OptionChainStrikeRow(
    row: OptionChainRow,
    callSelected: Boolean,
    putSelected: Boolean,
    onCallClick: () -> Unit,
    onPutClick: () -> Unit
) {
    val c = SignalTheme.colors
    val rowBg = if (row.isAtm) {
        c.cyanContainer.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.26f)
    }
    val strikeText = if (row.strike % 1.0 == 0.0) {
        row.strike.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", row.strike)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(rowBg),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // CE cell (>= 48.dp touch height)
        OptionChainSideCell(
            plan = row.callPlan,
            isSelected = callSelected,
            isCall = true,
            onClick = onCallClick,
            modifier = Modifier
                .weight(1f)
                .testTag("chain_ce_${strikeText.replace(".", "_")}")
        )

        // Center Strike Column
        Column(
            modifier = Modifier
                .width(86.dp)
                .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = strikeText,
                style = MonoNumericStyle.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (row.isAtm) c.cyan else MaterialTheme.colorScheme.onSurface
            )
            if (row.isAtm) {
                Surface(
                    color = c.cyan.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = "ATM",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = c.cyan,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }

        // PE cell (>= 48.dp touch height)
        OptionChainSideCell(
            plan = row.putPlan,
            isSelected = putSelected,
            isCall = false,
            onClick = onPutClick,
            modifier = Modifier
                .weight(1f)
                .testTag("chain_pe_${strikeText.replace(".", "_")}")
        )
    }
}

@Composable
private fun OptionChainSideCell(
    plan: StrikeTradePlan,
    isSelected: Boolean,
    isCall: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = SignalTheme.colors
    val dotColor = strikeActionColor(plan.action)
    val borderColor = if (isSelected) c.cyan else Color.Transparent
    val bgColor = when {
        isSelected -> c.cyanContainer.copy(alpha = 0.55f)
        plan.action == StrikeActionType.STRONG_BUY || plan.action == StrikeActionType.BUY ->
            c.bullishContainer.copy(alpha = 0.35f)
        else -> Color.Transparent
    }

    Surface(
        shape = RoundedCornerShape(9.dp),
        color = bgColor,
        border = BorderStroke(if (isSelected) 1.5.dp else 0.dp, borderColor),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalAlignment = if (isCall) Alignment.Start else Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!isCall) {
                    Text(
                        text = IndianMarketConfig.formatInr(plan.buyPrice, 1),
                        style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = IndianMarketConfig.formatInr(plan.buyPrice, 1),
                        style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Text(
                text = "Δ${String.format(Locale.US, "%.2f", plan.contract.delta)} · ${
                    when (plan.action) {
                        StrikeActionType.STRONG_BUY -> "BUY+"
                        StrikeActionType.BUY -> "BUY"
                        StrikeActionType.WAIT -> "WAIT"
                        StrikeActionType.SELL_EXIT -> "SELL"
                    }
                }",
                style = MonoNumericStyle.copy(fontSize = 9.sp),
                color = dotColor
            )
            plan.openInterest?.takeIf { it > 0L }?.let { oi ->
                Text(
                    text = "OI ${formatCompactOi(oi)}",
                    style = MonoNumericStyle.copy(fontSize = 8.sp),
                    color = c.bullish.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
fun StrikeTradePlanSheetContent(
    plan: StrikeTradePlan,
    onTrackStrike: () -> Unit,
    onCreateTargetAlert: () -> Unit,
    aiState: AiInsightState = AiInsightState.Idle,
    onAnalyzeWithAi: () -> Unit = {},
    onClearAi: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val c = SignalTheme.colors
    val opt = plan.contract
    val actionColor = strikeActionColor(plan.action)
    val actionBg = strikeActionBg(plan.action)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header with Contract & Timeframe Badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = c.cyanContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${plan.timeframe.label.uppercase()} SETUP",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.cyan,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        color = if (plan.isOfficialNseQuote) c.bullishContainer else c.amberContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (plan.isOfficialNseQuote) "NSE OFFICIAL LTP" else "BS ESTIMATE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (plan.isOfficialNseQuote) c.bullish else c.amber,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = "${opt.expiryKind} · ${opt.dteDays} DTE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = opt.contractTitle,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            ConvictionArc(
                conviction = plan.conviction,
                color = actionColor,
                modifier = Modifier.size(50.dp)
            )
        }

        // Prominent Buy / Sell / Wait Verdict Banner
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = actionBg,
            border = BorderStroke(1.5.dp, actionColor.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${plan.action.badge} · ${plan.action.headline.uppercase()}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = actionColor
                )
                Text(
                    text = plan.rationale,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)
                )
            }
        }

        // Core Option Buy / Stop-Loss / Sell Target 1 / Target 2 Cards
        Text(
            text = "Option Premium Prices (per unit in ₹)",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PriceLevelBox(
                label = "BUY PRICE",
                value = IndianMarketConfig.formatInr(plan.buyPrice),
                sub = "Entry",
                color = c.cyan,
                modifier = Modifier.weight(1f)
            )
            PriceLevelBox(
                label = "STOP LOSS",
                value = IndianMarketConfig.formatInr(plan.stopLossPrice),
                sub = "-${String.format(Locale.US, "%.1f%%", plan.riskPctSl)}",
                color = c.bearish,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PriceLevelBox(
                label = "SELL TARGET 1",
                value = IndianMarketConfig.formatInr(plan.target1Price),
                sub = "+${String.format(Locale.US, "%.1f%%", plan.gainPctT1)}",
                color = c.bullish,
                modifier = Modifier.weight(1f)
            )
            PriceLevelBox(
                label = "SELL TARGET 2",
                value = IndianMarketConfig.formatInr(plan.target2Price),
                sub = "Runner",
                color = c.bullishBright,
                modifier = Modifier.weight(1f)
            )
        }

        // Option Price Ladder
        SignalPriceLadder(
            entry = plan.buyPrice,
            stopLoss = plan.stopLossPrice,
            target1 = plan.target1Price,
            target2 = plan.target2Price,
            isBearish = false,
            entryLabel = "BUY ${opt.optionType.code}"
        )

        // Per-Lot P&L & Capital Summary
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, c.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Lot Size", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${opt.lotSize} qty (${opt.suggestedLots} lot est.)", style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("1 Lot Capital Required", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(IndianMarketConfig.formatInr(opt.capitalPerLot, 0), style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c.cyan))
                }
                HorizontalDivider(color = c.cardBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Est. Profit at T1 (1 lot)", style = MaterialTheme.typography.bodySmall, color = c.bullish)
                    Text("+${IndianMarketConfig.formatInr(plan.profitAtTarget1PerLot, 0)}", style = MonoNumericStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.bullish))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Max Loss at SL (1 lot)", style = MaterialTheme.typography.bodySmall, color = c.bearish)
                    Text("-${IndianMarketConfig.formatInr(plan.lossAtStopLossPerLot, 0)}", style = MonoNumericStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = c.bearish))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Risk : Reward", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("1 : ${String.format(Locale.US, "%.2f", opt.riskRewardRatio)}", style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold))
                }
            }
        }

        // Underlying Spot Levels on this Timeframe
        Text(
            text = "Corresponding Spot Levels (${plan.timeframe.shortLabel})",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MetricChip("SPOT", IndianMarketConfig.formatInr(plan.spotEntry, 0), c.cyan, Modifier.weight(1f))
            MetricChip("SPOT SL", IndianMarketConfig.formatInr(plan.spotStopLoss, 0), c.bearish, Modifier.weight(1f))
            MetricChip("SPOT T1", IndianMarketConfig.formatInr(plan.spotTarget1, 0), c.bullish, Modifier.weight(1f))
        }

        // NSE Official Market Depth & Open Interest (shown when official live leg is available)
        if (plan.isOfficialNseQuote) {
            Text(
                text = "NSE Official Market Depth & OI",
                style = MaterialTheme.typography.labelLarge,
                color = c.bullish
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MetricChip(
                    "BID",
                    plan.bidPrice?.takeIf { it > 0.0 }?.let { IndianMarketConfig.formatInr(it, 2) } ?: "—",
                    c.bullish,
                    Modifier.weight(1f)
                )
                MetricChip(
                    "ASK",
                    plan.askPrice?.takeIf { it > 0.0 }?.let { IndianMarketConfig.formatInr(it, 2) } ?: "—",
                    c.bearish,
                    Modifier.weight(1f)
                )
                MetricChip(
                    "OI",
                    plan.openInterest?.let { formatCompactOi(it) } ?: "—",
                    c.cyan,
                    Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val chgOi = plan.changeInOi
                val chgText = when {
                    chgOi == null -> "—"
                    chgOi > 0 -> "+${formatCompactOi(chgOi)}"
                    chgOi < 0 -> "-${formatCompactOi(-chgOi)}"
                    else -> "0"
                }
                MetricChip(
                    "CHG OI",
                    chgText,
                    if ((chgOi ?: 0L) >= 0L) c.bullish else c.bearish,
                    Modifier.weight(1f)
                )
                MetricChip(
                    "VOLUME",
                    plan.tradedVolume?.let { formatCompactOi(it) } ?: "—",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Timeframe Indicators & Greeks
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MetricChip("DELTA", String.format(Locale.US, "%.2f", opt.delta), modifier = Modifier.weight(1f))
            MetricChip("THETA", IndianMarketConfig.formatInr(opt.thetaPerDay, 1), c.bearish, Modifier.weight(1f))
            MetricChip("RSI(${plan.timeframe.shortLabel})", String.format(Locale.US, "%.1f", plan.rsi14), c.amber, Modifier.weight(1f))
            MetricChip(
                if (plan.isOfficialNseQuote) "IV LIVE" else "IV EST",
                "${String.format(Locale.US, "%.1f%%", opt.impliedVolatilityPct)}",
                modifier = Modifier.weight(1f)
            )
        }

        // Gemini AI Strike Verdict
        AiInsightCard(
            title = "Gemini AI Strike Verdict",
            subtitle = "${opt.contractTitle} · ${plan.timeframe.shortLabel} analysis",
            actionLabel = "Explain This Strike with AI",
            state = aiState,
            onRunAnalysis = onAnalyzeWithAi,
            onClear = onClearAi,
            testTagPrefix = "strike_ai"
        )

        // Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onTrackStrike,
                colors = ButtonDefaults.buttonColors(
                    containerColor = actionColor,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("sheet_track_strike_button")
            ) {
                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Track Strike", maxLines = 1)
            }
            OutlinedButton(
                onClick = onCreateTargetAlert,
                modifier = Modifier
                    .weight(1f)
                    .testTag("sheet_alert_strike_button")
            ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = c.cyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Alert Spot T1", maxLines = 1)
            }
        }
    }
}

@Composable
private fun PriceLevelBox(
    label: String,
    value: String,
    sub: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = color
            )
            Text(
                text = value,
                style = MonoNumericStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatCompactOi(value: Long): String {
    val absVal = kotlin.math.abs(value)
    return when {
        absVal >= 10_000_000L -> String.format(Locale.US, "%.2fCr", absVal / 10_000_000.0)
        absVal >= 100_000L -> String.format(Locale.US, "%.1fL", absVal / 100_000.0)
        absVal >= 1_000L -> String.format(Locale.US, "%.1fK", absVal / 1_000.0)
        else -> absVal.toString()
    }
}
