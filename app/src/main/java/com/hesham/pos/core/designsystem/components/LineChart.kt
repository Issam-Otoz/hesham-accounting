package com.hesham.pos.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil

/**
 * Simple daily line+area chart (no external charting library in this project) — one value + one
 * x-axis label per day, a handful of y-axis gridlines, a zero baseline so a metric that can go
 * negative (e.g. a loss day) still reads correctly.
 */
@Composable
fun LineChart(
    values: List<Float>,
    xLabels: List<String>,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.primary,
    yAxisLabelFormatter: (Float) -> String = { it.toInt().toString() },
) {
    if (values.isEmpty() || values.size != xLabels.size) return

    val textMeasurer = rememberTextMeasurer()
    val axisTextStyle = TextStyle(fontSize = 10.sp, color = Color.Gray)
    val gridColor = Color(0xFFE5E7EB)

    val maxValue = remember(values) { maxOf(values.max(), 0f) }
    val minValue = remember(values) { minOf(values.min(), 0f) }
    val range = remember(maxValue, minValue) { (maxValue - minValue).takeIf { it > 0f } ?: 1f }

    Box(modifier = modifier.fillMaxWidth().height(180.dp)) {
        Canvas(modifier = Modifier.fillMaxWidth().height(180.dp)) {
            val leftPad = 48.dp.toPx()
            val bottomPad = 20.dp.toPx()
            val chartWidth = size.width - leftPad
            val chartHeight = size.height - bottomPad

            fun yFor(value: Float): Float = chartHeight - ((value - minValue) / range) * chartHeight

            // Y-axis gridlines + labels (5 evenly spaced steps).
            val steps = 4
            for (i in 0..steps) {
                val value = minValue + range * (i / steps.toFloat())
                val y = yFor(value)
                drawLine(gridColor, Offset(leftPad, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                val label = textMeasurer.measure(yAxisLabelFormatter(value), axisTextStyle)
                drawText(label, topLeft = Offset(0f, y - label.size.height / 2))
            }

            // Zero baseline, drawn heavier if the range actually dips below zero.
            if (minValue < 0f) {
                val zeroY = yFor(0f)
                drawLine(Color.Gray, Offset(leftPad, zeroY), Offset(size.width, zeroY), strokeWidth = 1.5.dp.toPx())
            }

            val stepX = if (values.size > 1) chartWidth / (values.size - 1) else 0f
            val points = values.mapIndexed { index, v -> Offset(leftPad + stepX * index, yFor(v)) }

            // Filled area under (or over, for negative dips) the line, relative to the zero baseline.
            val zeroY = yFor(0f)
            val fillPath = androidx.compose.ui.graphics.Path().apply {
                moveTo(points.first().x, zeroY)
                points.forEach { lineTo(it.x, it.y) }
                lineTo(points.last().x, zeroY)
                close()
            }
            drawPath(fillPath, color = lineColor.copy(alpha = 0.15f))

            for (i in 0 until points.size - 1) {
                drawLine(lineColor, points[i], points[i + 1], strokeWidth = 2.dp.toPx())
            }
            points.forEach { drawCircle(lineColor, radius = 3.dp.toPx(), center = it) }

            // X-axis labels: thin out to roughly 6 so they don't overlap on a 20-30 day range.
            val labelStride = ceil(xLabels.size / 6.0).toInt().coerceAtLeast(1)
            xLabels.forEachIndexed { index, label ->
                if (index % labelStride == 0) {
                    val measured = textMeasurer.measure(label, axisTextStyle)
                    val x = (leftPad + stepX * index - measured.size.width / 2).coerceIn(leftPad, size.width - measured.size.width)
                    drawText(measured, topLeft = Offset(x, chartHeight + 4.dp.toPx()))
                }
            }
        }
    }
}

@Composable
fun ChartEmptyState(message: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
        Text(message, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
    }
}
