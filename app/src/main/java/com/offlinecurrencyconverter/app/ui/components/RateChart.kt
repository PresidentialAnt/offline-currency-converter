package com.offlinecurrencyconverter.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.offlinecurrencyconverter.app.R
import java.text.NumberFormat
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

private val INCREASE_COLOR = Color(0xFF2E7D32)
private val DECREASE_COLOR = Color(0xFFD32F2F)

internal data class RateAxis(val minimum: Double, val maximum: Double, val labels: List<String>)

internal fun rateAxis(minRate: Double, maxRate: Double, locale: Locale): RateAxis {
    val padding = if (minRate == maxRate) (maxRate * 0.01).coerceAtLeast(1e-300) else 0.0
    val lower = (minRate - padding).coerceAtLeast(0.0)
    val upper = (maxRate + padding).coerceAtMost(Double.MAX_VALUE)
    val idealStep = (upper - lower) / 4
    val magnitude = 10.0.pow(floor(log10(idealStep))).coerceAtLeast(Double.MIN_VALUE)
    val step = (listOf(1, 2, 5).firstOrNull { it * magnitude >= idealStep } ?: 10) * magnitude
    val minimum = floor(lower / step) * step
    val maximum = ceil(upper / step) * step
    if (!maximum.isFinite() || maximum <= minimum) {
        val format = DecimalFormat("0.###############E0", DecimalFormatSymbols.getInstance(locale))
        return RateAxis(lower, upper, listOf(format.format(upper), format.format(lower)))
    }
    val intervals = ((maximum - minimum) / step).roundToInt()
    val format = if (step < 1e-8 || maximum >= 1e9) {
        DecimalFormat("0.###############E0", DecimalFormatSymbols.getInstance(locale)).apply {
            maximumFractionDigits = ceil(log10(maximum / step)).toInt().coerceIn(0, 15)
        }
    } else {
        NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = ceil(-log10(step)).toInt().coerceAtLeast(0)
        }
    }
    val labels = (intervals downTo 0).map { format.format(minimum + it * step) }
    return RateAxis(minimum, maximum, labels)
}

@Composable
fun RateChart(
    dataPoints: List<Pair<String, Double>>,
    modifier: Modifier = Modifier,
    interactive: Boolean = true
) {
    if (dataPoints.size < 2) return

    val rates = dataPoints.map { it.second }
    val locale = LocalLocale.current.platformLocale
    val axis = remember(dataPoints, locale) { rateAxis(rates.min(), rates.max(), locale) }
    val range = axis.maximum - axis.minimum
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val textMeasurer = rememberTextMeasurer()
    val labels = axis.labels.map { textMeasurer.measure(it, style = labelStyle, maxLines = 1) }
    val density = LocalDensity.current
    val plotLeft = labels.maxOf { it.size.width } + with(density) { 10.dp.toPx() }
    val labelHeight = labels.maxOf { it.size.height }
    val plotTop = labelHeight / 2f + with(density) { 3.dp.toPx() }
    val chartMinHeight = with(density) {
        maxOf(150.dp, (labelHeight.toDp() + 4.dp) * labels.size)
    }
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val axisColor = MaterialTheme.colorScheme.outline

    val trendColor = if (rates.last() >= rates.first()) INCREASE_COLOR else DECREASE_COLOR

    var selectedIndex by remember(dataPoints) { mutableStateOf<Int?>(null) }
    val inputDateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val outputDateFormat = remember { SimpleDateFormat("MMM dd", Locale.getDefault()) }
    val rateFormat = remember {
        NumberFormat.getNumberInstance(Locale.getDefault()).apply {
            maximumFractionDigits = 4
        }
    }

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartMinHeight)
                .semantics { contentDescription = axis.labels.joinToString(separator = " · ") }
                .pointerInput(dataPoints, interactive, plotLeft) {
                    if (!interactive) return@pointerInput
                    detectTapGestures(
                        onPress = { offset ->
                            val chartWidth = size.width - plotLeft - 8.dp.toPx()
                            if (chartWidth <= 0f || offset.x < plotLeft) return@detectTapGestures
                            val stepX = chartWidth / (dataPoints.size - 1)
                            val index = ((offset.x - plotLeft) / stepX)
                                .roundToInt()
                                .coerceIn(0, dataPoints.size - 1)
                            selectedIndex = index
                            tryAwaitRelease()
                            selectedIndex = null
                        }
                    )
                }
        ) {
            val chartRight = size.width - 8.dp.toPx()
            val chartWidth = chartRight - plotLeft
            val chartHeight = size.height - plotTop * 2
            if (chartWidth <= 0f || chartHeight <= 0f) return@Canvas
            val stepX = chartWidth / (dataPoints.size - 1)

            labels.forEachIndexed { index, label ->
                val y = plotTop + chartHeight * index / labels.lastIndex
                drawLine(
                    color = gridColor,
                    start = Offset(plotLeft, y),
                    end = Offset(chartRight, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                )
                drawLine(axisColor, Offset(plotLeft - 4.dp.toPx(), y), Offset(plotLeft, y), 1.dp.toPx())
                drawText(
                    label,
                    topLeft = Offset(plotLeft - 8.dp.toPx() - label.size.width, y - label.size.height / 2f)
                )
            }
            drawLine(axisColor, Offset(plotLeft, plotTop), Offset(plotLeft, plotTop + chartHeight), 1.dp.toPx())

            fun pointFor(index: Int): Offset {
                val rate = dataPoints[index].second
                val x = plotLeft + index * stepX
                val normalizedRate = ((rate - axis.minimum) / range).toFloat()
                val y = plotTop + chartHeight - (normalizedRate * chartHeight)
                return Offset(x, y)
            }

            // Gradient fill path
            val fillPath = Path()
            val firstPoint = pointFor(0)
            fillPath.moveTo(firstPoint.x, firstPoint.y)
            for (i in 1 until dataPoints.size) {
                val prev = pointFor(i - 1)
                val curr = pointFor(i)
                val controlOffsetX = stepX / 3f
                fillPath.cubicTo(
                    x1 = prev.x + controlOffsetX,
                    y1 = prev.y,
                    x2 = curr.x - controlOffsetX,
                    y2 = curr.y,
                    x3 = curr.x,
                    y3 = curr.y
                )
            }
            fillPath.lineTo(chartRight, plotTop + chartHeight)
            fillPath.lineTo(plotLeft, plotTop + chartHeight)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(trendColor.copy(alpha = 0.25f), Color.Transparent),
                    startY = plotTop,
                    endY = plotTop + chartHeight
                )
            )

            // Line path
            val linePath = Path()
            val first = pointFor(0)
            linePath.moveTo(first.x, first.y)
            for (i in 1 until dataPoints.size) {
                val prev = pointFor(i - 1)
                val curr = pointFor(i)
                val controlOffsetX = stepX / 3f
                linePath.cubicTo(
                    x1 = prev.x + controlOffsetX,
                    y1 = prev.y,
                    x2 = curr.x - controlOffsetX,
                    y2 = curr.y,
                    x3 = curr.x,
                    y3 = curr.y
                )
            }
            drawPath(
                path = linePath,
                color = trendColor,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )

            // Crosshair and selected dot
            val selectedIdx = selectedIndex
            if (selectedIdx != null) {
                val point = pointFor(selectedIdx)
                drawLine(
                    color = trendColor.copy(alpha = 0.5f),
                    start = Offset(point.x, plotTop),
                    end = Offset(point.x, plotTop + chartHeight),
                    strokeWidth = 1.dp.toPx()
                )
                drawCircle(
                    color = trendColor,
                    radius = 5.dp.toPx(),
                    center = point
                )
                drawCircle(
                    color = Color.White,
                    radius = 3.dp.toPx(),
                    center = point
                )
            } else {
                // End dot
                val lastPoint = pointFor(dataPoints.size - 1)
                drawCircle(
                    color = trendColor,
                    radius = 3.dp.toPx(),
                    center = lastPoint
                )
            }
        }

        // Tooltip overlay
        val selectedIdx = selectedIndex
        if (selectedIdx != null && selectedIdx < dataPoints.size) {
            val dateStr = dataPoints[selectedIdx].first
            val rate = dataPoints[selectedIdx].second
            val parsedDate = try { inputDateFormat.parse(dateStr) } catch (_: Exception) { null }
            val displayDate = if (parsedDate != null) outputDateFormat.format(parsedDate) else dateStr

            Column(
                modifier = Modifier
                    .absolutePadding(left = with(density) { plotLeft.toDp() } + 4.dp, top = 4.dp)
                    .align(AbsoluteAlignment.TopLeft)
            ) {
                Text(
                    text = displayDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = rateFormat.format(rate),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = trendColor
                )
            }
        }
    }
}

@Composable
fun RateChartSummary(
    dataPoints: List<Pair<String, Double>>,
    modifier: Modifier = Modifier
) {
    if (dataPoints.size < 2) return

    val rates = dataPoints.map { it.second }
    val lastRate = rates.last()
    val firstRate = rates.first()
    val change = lastRate - firstRate
    val changePercent = if (firstRate > 0) (change / firstRate) * 100.0 else 0.0
    val trendColor = if (change >= 0) INCREASE_COLOR else DECREASE_COLOR
    val numberFormat = remember {
        NumberFormat.getNumberInstance(Locale.getDefault()).apply {
            maximumFractionDigits = 4
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = numberFormat.format(lastRate),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (change >= 0) "+${String.format(LocalLocale.current.platformLocale, "%.2f", changePercent)}%"
                else String.format(LocalLocale.current.platformLocale, "%.2f", changePercent) + "%",
                style = MaterialTheme.typography.bodySmall,
                color = trendColor,
                fontWeight = FontWeight.SemiBold
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.chart_high),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = numberFormat.format(rates.max()),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.chart_low),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = numberFormat.format(rates.min()),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun RateChartDetail(
    dataPoints: List<Pair<String, Double>>,
    minRate: Double,
    maxRate: Double,
    changePercent: Double,
    modifier: Modifier = Modifier
) {
    val numberFormat = NumberFormat.getNumberInstance(LocalLocale.current.platformLocale).apply {
        maximumFractionDigits = 4
    }
    val trendColor = if (changePercent >= 0) INCREASE_COLOR else DECREASE_COLOR

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        RateChart(
            dataPoints = dataPoints,
            interactive = true,
            modifier = Modifier.fillMaxWidth()
        )

        // X-axis labels (first and last dates)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = dataPoints.firstOrNull()?.first ?: "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = dataPoints.lastOrNull()?.first ?: "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Summary stats row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.chart_high),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = numberFormat.format(maxRate),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.chart_low),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = numberFormat.format(minRate),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.chart_change),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${if (changePercent >= 0) "+" else ""}${String.format(LocalLocale.current.platformLocale, "%.2f", changePercent)}%",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = trendColor
                )
            }
        }
    }
}
