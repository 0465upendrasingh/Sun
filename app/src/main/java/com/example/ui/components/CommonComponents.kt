package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingFlat
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.DataFeedStatus
import com.example.domain.IndianMarketConfig
import com.example.domain.MarketQuote
import com.example.domain.SignalType
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.SignalTheme
import java.util.Locale

@Composable
fun signalAccentColor(type: SignalType): Color {
    val c = SignalTheme.colors
    return when (type) {
        SignalType.STRONG_BUY -> c.bullishBright
        SignalType.BUY -> c.bullish
        SignalType.NEUTRAL -> c.amber
        SignalType.SELL -> c.bearish
        SignalType.STRONG_SELL -> c.bearish
    }
}

@Composable
fun signalContainerColor(type: SignalType): Color {
    val c = SignalTheme.colors
    return when (type) {
        SignalType.STRONG_BUY, SignalType.BUY -> c.bullishContainer
        SignalType.NEUTRAL -> c.amberContainer
        SignalType.SELL, SignalType.STRONG_SELL -> c.bearishContainer
    }
}

@Composable
fun SignalBadge(
    signalType: SignalType,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val accent = signalAccentColor(signalType)
    val bg = signalContainerColor(signalType)
    val icon = when {
        signalType.isBullish -> Icons.Rounded.TrendingUp
        signalType.isBearish -> Icons.Rounded.TrendingDown
        else -> Icons.Rounded.TrendingFlat
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 7.dp else 9.dp, vertical = if (compact) 3.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(if (compact) 12.dp else 14.dp)
            )
            Text(
                text = if (compact) signalType.shortLabel else signalType.displayLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = if (compact) 10.sp else 11.sp
                ),
                color = accent
            )
        }
    }
}

@Composable
fun ExchangePill(
    label: String,
    isIndex: Boolean,
    modifier: Modifier = Modifier
) {
    val c = SignalTheme.colors
    val tint = if (isIndex) c.amber else c.cyan
    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
            color = tint,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun LiveStatusPill(
    status: DataFeedStatus,
    pollingIntervalSeconds: Int,
    modifier: Modifier = Modifier
) {
    val c = SignalTheme.colors
    val infinite = rememberInfiniteTransition(label = "live_pulse")
    val pulseAlpha by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse_alpha"
    )

    val (dotColor, label) = when (status) {
        is DataFeedStatus.Live -> c.bullish to if (pollingIntervalSeconds > 0) "NSE/BSE · ${pollingIntervalSeconds}s" else "NSE/BSE LIVE"
        is DataFeedStatus.Syncing -> c.cyan to "SYNCING"
        is DataFeedStatus.Cached -> c.amber to "CACHED"
        is DataFeedStatus.Loading -> c.cyan to "CONNECTING"
        is DataFeedStatus.Error -> c.bearish to "OFFLINE"
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = dotColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(if (status is DataFeedStatus.Live || status is DataFeedStatus.Syncing) pulseAlpha else 1f)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = dotColor
            )
        }
    }
}

@Composable
fun IndexSnapshotChip(
    quote: MarketQuote,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = SignalTheme.colors
    val changeColor = if (quote.isPositive) c.bullish else c.bearish
    val isVix = quote.symbol == "^INDIAVIX"
    val formattedPrice = if (isVix) {
        String.format(Locale.US, "%.2f", quote.price)
    } else {
        IndianMarketConfig.formatInr(quote.price, decimals = 0)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, c.cardBorder),
        modifier = modifier
            .width(148.dp)
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = quote.displaySymbol,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = String.format(Locale.US, "%+.2f%%", quote.changePercent),
                    style = MonoNumericStyle.copy(fontSize = 10.sp),
                    color = changeColor
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formattedPrice,
                    style = MonoNumericStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                MiniSparkline(
                    values = quote.intradayCandles.takeLast(24).map { it.close },
                    isPositive = quote.isPositive,
                    modifier = Modifier.width(34.dp).height(18.dp)
                )
            }
        }
    }
}

@Composable
fun MetricChip(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    val c = SignalTheme.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, c.cardBorder.copy(alpha = 0.6f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun RiskDisclaimerBanner(
    text: String,
    modifier: Modifier = Modifier
) {
    val c = SignalTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = c.amberContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, c.amber.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = c.amber,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val c = SignalTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, c.cardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = c.cyan,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(6.dp))
                androidx.compose.material3.Button(onClick = onAction) {
                    Text(text = actionLabel)
                }
            }
        }
    }
}
