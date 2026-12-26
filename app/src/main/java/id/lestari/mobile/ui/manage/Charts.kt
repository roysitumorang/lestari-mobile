package id.lestari.mobile.ui.manage

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import id.lestari.mobile.domain.number

/** A bar for each value, below the line when it is negative. */
@Composable
fun Bars(values: List<Double>, modifier: Modifier = Modifier) {
    val top = maxOf(values.maxOrNull() ?: 0.0, 0.0)
    val range = top - minOf(values.minOrNull() ?: 0.0, 0.0)
    val color = MaterialTheme.colorScheme.primary
    val negative = MaterialTheme.colorScheme.error
    val line = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.fillMaxWidth().height(120.dp)) {
        if (range <= 0) return@Canvas
        val zero = (top / range).toFloat() * size.height
        val step = size.width / values.size
        values.forEachIndexed { i, value ->
            val height = (kotlin.math.abs(value) / range).toFloat() * size.height
            drawRoundRect(if (value < 0) negative else color, Offset(i * step + step * 0.12f, if (value < 0) zero else zero - height), Size(step * 0.76f, height), CornerRadius(4f))
        }
        drawLine(line, Offset(0f, zero), Offset(size.width, zero), 2f)
    }
}

/** A line over the hours of a day, filled below. */
@Composable
fun AreaChart(values: List<Double>, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val top = values.maxOrNull() ?: 0.0
    Canvas(modifier.fillMaxWidth().height(140.dp)) {
        if (values.size < 2 || top <= 0) return@Canvas
        val step = size.width / (values.size - 1)
        fun point(i: Int) = Offset(i * step, size.height - (maxOf(values[i], 0.0) / top).toFloat() * (size.height - 8f))
        val line = Path().apply {
            moveTo(0f, point(0).y)
            for (i in 1 until values.size) lineTo(point(i).x, point(i).y)
        }
        val area = Path().apply {
            addPath(line)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.55f), color.copy(alpha = 0.05f))))
        drawPath(line, color, style = Stroke(4f))
    }
}

private val SLICES = listOf(Color(0xFF0B7A5B), Color(0xFFE3A21A), Color(0xFF2F6DB5), Color(0xFFC4506A), Color(0xFF7A5BB0), Color(0xFF8A9690))

/** Shares of a whole; what comes after the fifth is taken together. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Donut(parts: List<Pair<String, Double>>, others: String, modifier: Modifier = Modifier) {
    val sorted = parts.filter { it.second > 0 }.sortedByDescending { it.second }
    val shown = if (sorted.size <= SLICES.size) sorted else sorted.take(SLICES.size - 1) + (others to sorted.drop(SLICES.size - 1).sumOf { it.second })
    val total = shown.sumOf { it.second }
    if (total <= 0) return
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        Canvas(Modifier.size(180.dp)) {
            val width = size.minDimension * 0.24f
            var start = -90f
            shown.forEachIndexed { i, (_, value) ->
                val angle = (value / total * 360).toFloat()
                drawArc(SLICES[i], start, maxOf(angle - if (shown.size > 1) 1.5f else 0f, 0.5f), false, Offset(width / 2, width / 2), Size(size.width - width, size.height - width), style = Stroke(width))
                start += angle
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            shown.forEachIndexed { i, (name, value) ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp)) { Canvas(Modifier.size(10.dp)) { drawCircle(SLICES[i]) } }
                    Text(name + " " + number(Math.round(value / total * 1000) / 10.0) + "%", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
