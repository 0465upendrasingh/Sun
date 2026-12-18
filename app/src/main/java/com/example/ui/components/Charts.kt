package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.Candle
import com.example.domain.IndianMarketConfig
import com.example.domain.TechnicalIndicatorEngine
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.SignalTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun MiniSparkline(
    values: List<Double>,
    isPositive: Boolean,
    modifier: Modifier = Modifier
) {
    val signalColors = SignalTheme.colors
    val lineColor = if (isPositive) signalColors.bullish else signalColors.bearish
    val fillTop = lineColor.copy(alpha = 0.28f)
    val fillBottom = lineColor.copy(alpha = 0.0f)

    Canvas(modifier = modifier) {
        if (values.size < 2) {
            drawLine(
                color = lineColor.copy(alpha = 0.4f),
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 2.dp.toPx()
            )
            return@Canvas
        }
        val minVal = values.minOrNull() ?: 0.0
        val maxVal = values.maxOrNull() ?: 1.0
        val range = max(maxVal - minVal, 0.0001)
        val padV = size.height * 0.12f
        val drawH = size.height - padV * 2f

        val linePath = Path()
        val fillPath = Path()
        var lastX = 0f
        var lastY = 0f

        values.forEachIndexed { idx, v ->
            val x = (idx.toFloat() / (values.size - 1).toFloat()) * size.width
            val y = padV + drawH * (1f - ((v - minVal) / range).toFloat())
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            lastX = x
            lastY = y
        }
        fillPath.lineTo(lastX, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(listOf(fillTop, fillBottom))
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawCircle(
            color = lineColor.copy(alpha = 0.35f),
            radius = 4.dp.toPx(),
            center = Offset(lastX, lastY)
        )
        drawCircle(
            color = lineColor,
            radius = 2.dp.toPx(),
            center = Offset(lastX, lastY)
        )
    }
}

@Composable
fun InteractivePriceChart(
    candles: List<Candle>,
    entryPrice: Double,
    stopLossPrice: Double,
    target1Price: Double,
    target2Price: Double,
    showOverlays: Boolean,
    showEma: Boolean,
    isPositive: Boolean,
    modifier: Modifier = Modifier,
    onScrubCandle: (Candle?) -> Unit = {}
) {
    val signalColors = SignalTheme.colors
    val outlineColor = MaterialTheme.colorScheme.outline
    val lineColor = if (isPositive) signalColors.bullish else signalColors.bearish
    var scrubIndex by remember(candles) { mutableStateOf<Int?>(null) }

    val closes = remember(candles) { candles.map { it.close } }
    val ema9 = remember(closes) { TechnicalIndicatorEngine.emaSeries(closes, 9) }
    val ema21 = remember(closes) { TechnicalIndicatorEngine.emaSeries(closes, 21) }

    val bounds = remember(candles, entryPrice, stopLossPrice, target1Price, target2Price, showOverlays) {
        if (candles.isEmpty()) 0.0 to 1.0
        else {
            var lo = candles.minOf { it.low }
            var hi = candles.maxOf { it.high }
            if (showOverlays) {
                lo = min(lo, min(stopLossPrice, min(entryPrice, target1Price)))
                hi = max(hi, max(target1Price, max(entryPrice, stopLossPrice)))
            }
            val pad = max((hi - lo) * 0.12, hi * 0.004)
            (lo - pad) to (hi + pad)
        }
    }

    Column(modifier = modifier) {
        // Active scrub tooltip strip (IST time + INR prices)
        val activeCandle = scrubIndex?.let { candles.getOrNull(it) }
        if (activeCandle != null) {
            val timeFmt = remember {
                SimpleDateFormat("d MMM · HH:mm", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("Asia/Kolkata")
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${timeFmt.format(Date(activeCandle.timestampSec * 1000L))} IST",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "O ${fmtInrShort(activeCandle.open)} · H ${fmtInrShort(activeCandle.high)} · L ${fmtInrShort(activeCandle.low)} · C ${fmtInrShort(activeCandle.close)}",
                        style = MonoNumericStyle.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth().height(230.dp)) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(candles) {
                        detectTapGestures(
                            onPress = { offset ->
                                if (candles.isNotEmpty()) {
                                    val idx = ((offset.x / size.width) * (candles.size - 1))
                                        .roundToInt()
                                        .coerceIn(0, candles.lastIndex)
                                    scrubIndex = idx
                                    onScrubCandle(candles[idx])
                                    tryAwaitRelease()
                                    scrubIndex = null
                                    onScrubCandle(null)
                                }
                            }
                        )
                    }
                    .pointerInput(candles) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                scrubIndex = null
                                onScrubCandle(null)
                            },
                            onDragCancel = {
                                scrubIndex = null
                                onScrubCandle(null)
                            },
                            onHorizontalDrag = { change, _ ->
                                if (candles.isNotEmpty()) {
                                    val idx = ((change.position.x / size.width) * (candles.size - 1))
                                        .roundToInt()
                                        .coerceIn(0, candles.lastIndex)
                                    scrubIndex = idx
                                    onScrubCandle(candles[idx])
                                }
                            }
                        )
                    }
            ) {
                if (candles.size < 2) return@Canvas
                val (minVal, maxVal) = bounds
                val range = max(maxVal - minVal, 0.0001)
                fun yFor(value: Double): Float {
                    return size.height * (1f - ((value - minVal) / range).toFloat())
                }

                // Subtle horizontal grid lines
                for (i in 1..3) {
                    val y = size.height * (i / 4f)
                    drawLine(
                        color = outlineColor.copy(alpha = 0.25f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Overlay Risk/Target Zones
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                if (showOverlays) {
                    val slY = yFor(stopLossPrice).coerceIn(0f, size.height)
                    val t1Y = yFor(target1Price).coerceIn(0f, size.height)
                    val entryY = yFor(entryPrice).coerceIn(0f, size.height)

                    // Subtle profit/loss zone shading
                    drawRect(
                        color = signalColors.bullish.copy(alpha = 0.06f),
                        topLeft = Offset(0f, min(entryY, t1Y)),
                        size = Size(size.width, abs(entryY - t1Y))
                    )
                    drawRect(
                        color = signalColors.bearish.copy(alpha = 0.06f),
                        topLeft = Offset(0f, min(entryY, slY)),
                        size = Size(size.width, abs(entryY - slY))
                    )

                    drawLine(
                        color = signalColors.bullish.copy(alpha = 0.85f),
                        start = Offset(0f, t1Y),
                        end = Offset(size.width, t1Y),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = dashEffect
                    )
                    drawLine(
                        color = signalColors.bearish.copy(alpha = 0.85f),
                        start = Offset(0f, slY),
                        end = Offset(size.width, slY),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = dashEffect
                    )
                    drawLine(
                        color = signalColors.cyan.copy(alpha = 0.65f),
                        start = Offset(0f, entryY),
                        end = Offset(size.width, entryY),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                }

                // Price Area & Line
                val linePath = Path()
                val fillPath = Path()
                var lastX = 0f
                var lastY = 0f
                candles.forEachIndexed { idx, c ->
                    val x = (idx.toFloat() / (candles.size - 1).toFloat()) * size.width
                    val y = yFor(c.close)
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, size.height)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                    lastX = x
                    lastY = y
                }
                fillPath.lineTo(lastX, size.height)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        listOf(lineColor.copy(alpha = 0.24f), lineColor.copy(alpha = 0.0f))
                    )
                )
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Optional EMA 9 & EMA 21
                if (showEma && ema9.size == candles.size) {
                    val ema9Path = Path()
                    val ema21Path = Path()
                    ema9.forEachIndexed { idx, v ->
                        val x = (idx.toFloat() / (candles.size - 1).toFloat()) * size.width
                        val y = yFor(v)
                        if (idx == 0) ema9Path.moveTo(x, y) else ema9Path.lineTo(x, y)
                    }
                    ema21.forEachIndexed { idx, v ->
                        val x = (idx.toFloat() / (candles.size - 1).toFloat()) * size.width
                        val y = yFor(v)
                        if (idx == 0) ema21Path.moveTo(x, y) else ema21Path.lineTo(x, y)
                    }
                    drawPath(
                        path = ema9Path,
                        color = signalColors.cyan.copy(alpha = 0.85f),
                        style = Stroke(width = 1.3.dp.toPx())
                    )
                    drawPath(
                        path = ema21Path,
                        color = signalColors.amber.copy(alpha = 0.85f),
                        style = Stroke(width = 1.3.dp.toPx())
                    )
                }

                // Live endpoint pulse or scrub crosshair
                val sIdx = scrubIndex
                if (sIdx != null) {
                    val cx = (sIdx.toFloat() / (candles.size - 1).toFloat()) * size.width
                    val cy = yFor(candles[sIdx].close)
                    drawLine(
                        color = lineColor.copy(alpha = 0.6f),
                        start = Offset(cx, 0f),
                        end = Offset(cx, size.height),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect
                    )
                    drawCircle(color = lineColor.copy(alpha = 0.3f), radius = 8.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(color = lineColor, radius = 3.5.dp.toPx(), center = Offset(cx, cy))
                } else {
                    drawCircle(color = lineColor.copy(alpha = 0.28f), radius = 6.dp.toPx(), center = Offset(lastX, lastY))
                    drawCircle(color = lineColor, radius = 2.8.dp.toPx(), center = Offset(lastX, lastY))
                }
            }

            // Legend pills floating neatly in top-right if overlays active
            if (showOverlays) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    LevelLegendPill("T1", target1Price, signalColors.bullish)
                    LevelLegendPill("SL", stopLossPrice, signalColors.bearish)
                }
            }
        }

        if (showEma) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EmaLegendDot("EMA 9", signalColors.cyan)
                EmaLegendDot("EMA 21", signalColors.amber)
                if (showOverlays) {
                    EmaLegendDot("T1 Target", signalColors.bullish)
                    EmaLegendDot("Stop Loss", signalColors.bearish)
                }
            }
        }
    }
}

@Composable
private fun LevelLegendPill(prefix: String, price: Double, color: Color) {
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = "$prefix ${fmtInrShort(price)}",
            style = MonoNumericStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun EmaLegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(modifier = Modifier.height(6.dp).padding(end = 2.dp)) {
            drawCircle(color = color, radius = 3.dp.toPx())
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ConvictionArc(
    conviction: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 5.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            drawArc(
                color = trackColor,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = 135f,
                sweepAngle = 270f * (conviction.coerceIn(0, 100) / 100f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Text(
            text = "$conviction",
            style = MonoNumericStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
            color = color
        )
    }
}

@Composable
fun SignalPriceLadder(
    entry: Double,
    stopLoss: Double,
    target1: Double,
    target2: Double,
    isBearish: Boolean,
    modifier: Modifier = Modifier,
    entryLabel: String = "BUY"
) {
    val signalColors = SignalTheme.colors
    val minP = minOf(stopLoss, entry, target1, target2)
    val maxP = maxOf(stopLoss, entry, target1, target2)
    val span = max(maxP - minP, 0.01)
    fun frac(v: Double): Float = ((v - minP) / span).toFloat().coerceIn(0f, 1f)

    Column(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxWidth().height(16.dp)) {
            val trackY = size.height / 2f
            val fSl = frac(stopLoss) * size.width
            val fEn = frac(entry) * size.width
            val fT1 = frac(target1) * size.width
            val fT2 = frac(target2) * size.width

            // Base rail
            drawLine(
                color = Color(0xFF334155).copy(alpha = 0.5f),
                start = Offset(0f, trackY),
                end = Offset(size.width, trackY),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Risk segment
            drawLine(
                color = signalColors.bearish.copy(alpha = 0.75f),
                start = Offset(min(fSl, fEn), trackY),
                end = Offset(max(fSl, fEn), trackY),
                strokeWidth = 5.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Reward segment
            drawLine(
                color = signalColors.bullish.copy(alpha = 0.85f),
                start = Offset(min(fEn, fT2), trackY),
                end = Offset(max(fEn, fT2), trackY),
                strokeWidth = 5.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Markers
            drawCircle(color = signalColors.bearish, radius = 4.dp.toPx(), center = Offset(fSl, trackY))
            drawCircle(color = signalColors.bullish, radius = 3.5.dp.toPx(), center = Offset(fT1, trackY))
            drawCircle(color = signalColors.bullishBright, radius = 4.dp.toPx(), center = Offset(fT2, trackY))
            drawCircle(color = Color.White, radius = 5.dp.toPx(), center = Offset(fEn, trackY))
            drawCircle(color = signalColors.cyan, radius = 3.dp.toPx(), center = Offset(fEn, trackY))
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            LadderValueLabel("SL", stopLoss, signalColors.bearish)
            LadderValueLabel(entryLabel, entry, signalColors.cyan)
            LadderValueLabel("SELL T1", target1, signalColors.bullish)
            LadderValueLabel("T2", target2, signalColors.bullishBright)
        }
    }
}

@Composable
private fun LadderValueLabel(tag: String, price: Double, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = tag, style = MaterialTheme.typography.labelSmall, color = color.copy(alpha = 0.85f))
        Text(
            text = fmtInrShort(price),
            style = MonoNumericStyle.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun MarketBreadthBar(
    bullishCount: Int,
    neutralCount: Int,
    bearishCount: Int,
    modifier: Modifier = Modifier
) {
    val signalColors = SignalTheme.colors
    val total = max(1, bullishCount + neutralCount + bearishCount).toFloat()

    Canvas(modifier = modifier.fillMaxWidth().height(8.dp)) {
        val gap = 3.dp.toPx()
        val usable = size.width - gap * 2f
        val bullW = (bullishCount / total) * usable
        val neutW = (neutralCount / total) * usable
        val bearW = (bearishCount / total) * usable

        var x = 0f
        if (bullW > 0f) {
            drawRoundRect(
                color = signalColors.bullish,
                topLeft = Offset(x, 0f),
                size = Size(bullW, size.height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
            )
            x += bullW + gap
        }
        if (neutW > 0f) {
            drawRoundRect(
                color = signalColors.amber,
                topLeft = Offset(x, 0f),
                size = Size(neutW, size.height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
            )
            x += neutW + gap
        }
        if (bearW > 0f) {
            drawRoundRect(
                color = signalColors.bearish,
                topLeft = Offset(x, 0f),
                size = Size(bearW, size.height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
            )
        }
    }
}

private fun fmtInrShort(value: Double): String {
    val decimals = if (value >= 10_000.0) 0 else if (value >= 1_000.0) 1 else 2
    return IndianMarketConfig.formatInr(value, decimals = decimals)
}
