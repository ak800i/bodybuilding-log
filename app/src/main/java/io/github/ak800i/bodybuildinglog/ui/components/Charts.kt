package io.github.ak800i.bodybuildinglog.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle as JTextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

data class ChartPoint(val x: Double, val y: Double, val label: String)

private fun niceStep(range: Double, ticks: Int): Double {
    if (range <= 0) return 1.0
    val raw = range / ticks
    val mag = 10.0.pow(floor(log10(raw)))
    val n = raw / mag
    val nice = when {
        n <= 1 -> 1.0
        n <= 2 -> 2.0
        n <= 2.5 -> 2.5
        n <= 5 -> 5.0
        else -> 10.0
    }
    return nice * mag
}

private data class Axis(val min: Double, val max: Double, val step: Double)

private fun axisFor(values: List<Double>, includeZero: Boolean): Axis {
    var lo = values.minOrNull() ?: 0.0
    var hi = values.maxOrNull() ?: 1.0
    if (includeZero) lo = min(lo, 0.0)
    if (hi == lo) {
        hi += if (hi == 0.0) 1.0 else abs(hi) * 0.1
        lo -= if (includeZero) 0.0 else abs(lo) * 0.1
    }
    val step = niceStep(hi - lo, 4)
    return Axis(floor(lo / step) * step, ceil(hi / step) * step, step)
}

/**
 * Line chart with axis labels and touch selection: tap or drag to read a point.
 * [xIsTime] spreads points by their x value; otherwise they are evenly spaced.
 */
@Composable
fun LineChart(
    points: List<ChartPoint>,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    height: Dp = 200.dp,
    xIsTime: Boolean = true,
    includeZero: Boolean = false,
    yFormat: (Double) -> String = { it.toString() },
    xFormat: (Double) -> String = { "" },
    selectedText: (ChartPoint) -> String = { "${it.label}: ${yFormat(it.y)}" },
    highlightMax: Boolean = false,
) {
    val tm = rememberTextMeasurer()
    var selected by remember(points) { mutableStateOf<Int?>(null) }
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val surface = MaterialTheme.colorScheme.surfaceContainerHigh
    val onSurface = MaterialTheme.colorScheme.onSurface
    val labelStyle = TextStyle(fontSize = 10.sp, color = labelColor)

    Column(modifier) {
        val sel = selected?.let { points.getOrNull(it) }
        Box(Modifier.fillMaxWidth().height(22.dp), contentAlignment = Alignment.CenterStart) {
            if (sel != null) {
                Text(
                    selectedText(sel), style = MaterialTheme.typography.labelLarge, color = color,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            } else if (points.isNotEmpty()) {
                Text("Tap the chart for details", style = MaterialTheme.typography.labelSmall, color = labelColor)
            }
        }
        if (points.isEmpty()) {
            EmptyChart(height)
            return@Column
        }
        val axis = remember(points, includeZero) { axisFor(points.map { it.y }, includeZero) }
        val xMin = points.minOf { it.x }
        val xMax = points.maxOf { it.x }
        val maxIndex = if (highlightMax) points.indices.maxByOrNull { points[it].y } else null
        val plot = remember { FloatArray(2) }

        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .pointerInput(points) {
                    detectTapGestures { o -> selected = nearest(o.x, plot[0], plot[1], points, xIsTime, xMin, xMax) }
                }
                .pointerInput(points) {
                    detectDragGestures { change, _ ->
                        selected = nearest(change.position.x, plot[0], plot[1], points, xIsTime, xMin, xMax)
                    }
                },
        ) {
            val left = yLabelWidth(tm, axis, yFormat, labelStyle) + 8.dp.toPx()
            val bottom = 18.dp.toPx()
            val top = 6.dp.toPx()
            val right = 8.dp.toPx()
            val w = size.width - left - right
            plot[0] = left
            plot[1] = w
            val h = size.height - top - bottom
            fun px(i: Int): Float = if (points.size == 1) left + w / 2 else if (xIsTime && xMax > xMin) {
                left + ((points[i].x - xMin) / (xMax - xMin)).toFloat() * w
            } else left + i * w / (points.size - 1)
            fun py(v: Double): Float = top + h - ((v - axis.min) / (axis.max - axis.min)).toFloat() * h

            // grid + y labels
            var v = axis.min
            while (v <= axis.max + axis.step / 2) {
                val y = py(v)
                drawLine(gridColor, Offset(left, y), Offset(left + w, y), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                val layout = tm.measure(yFormat(v), labelStyle)
                drawText(layout, topLeft = Offset(left - layout.size.width - 6.dp.toPx(), y - layout.size.height / 2))
                v += axis.step
            }
            // x labels: first, middle, last
            val labelIdx = when {
                points.size <= 1 -> listOf(0)
                points.size == 2 -> listOf(0, 1)
                else -> listOf(0, points.size / 2, points.size - 1)
            }
            for (i in labelIdx) {
                val layout = tm.measure(xFormat(points[i].x), labelStyle)
                val x = (px(i) - layout.size.width / 2).coerceIn(left, size.width - layout.size.width)
                drawText(layout, topLeft = Offset(x, top + h + 4.dp.toPx()))
            }

            val line = Path()
            points.indices.forEach { i -> if (i == 0) line.moveTo(px(i), py(points[i].y)) else line.lineTo(px(i), py(points[i].y)) }
            if (points.size > 1) {
                val fill = Path().apply {
                    addPath(line)
                    lineTo(px(points.size - 1), top + h)
                    lineTo(px(0), top + h)
                    close()
                }
                drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.32f), color.copy(alpha = 0.02f)), startY = top, endY = top + h))
                drawPath(line, color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            val dotRadius = if (points.size > 60) 0f else 3.dp.toPx()
            points.indices.forEach { i ->
                if (dotRadius > 0f || points.size == 1) drawCircle(color, max(dotRadius, 3.dp.toPx()), Offset(px(i), py(points[i].y)))
            }
            if (maxIndex != null) {
                val c = Offset(px(maxIndex), py(points[maxIndex].y))
                drawCircle(surface, 7.dp.toPx(), c)
                drawCircle(Color(0xFFFFC857), 5.dp.toPx(), c)
            }
            selected?.let { i ->
                val c = Offset(px(i), py(points[i].y))
                drawLine(onSurface.copy(alpha = 0.4f), Offset(c.x, top), Offset(c.x, top + h), 1.dp.toPx())
                drawCircle(surface, 7.dp.toPx(), c)
                drawCircle(color, 5.dp.toPx(), c)
            }
        }
    }
}

private fun DrawScope.yLabelWidth(tm: TextMeasurer, axis: Axis, yFormat: (Double) -> String, style: TextStyle): Float {
    var w = 0
    var v = axis.min
    while (v <= axis.max + axis.step / 2) {
        w = max(w, tm.measure(yFormat(v), style).size.width)
        v += axis.step
    }
    return w.toFloat()
}

private fun nearest(x: Float, left: Float, w: Float, points: List<ChartPoint>, xIsTime: Boolean, xMin: Double, xMax: Double): Int? {
    if (points.isEmpty() || w <= 0f) return null
    val frac = ((x - left) / w).coerceIn(0f, 1f)
    return if (xIsTime && xMax > xMin) {
        val target = xMin + frac * (xMax - xMin)
        points.indices.minByOrNull { abs(points[it].x - target) }
    } else (frac * (points.size - 1)).let { Math.round(it) }.coerceIn(0, points.size - 1)
}

data class Bar(val label: String, val value: Double, val detail: String = label, val color: Color? = null)

/** Vertical bar chart; tap a bar to read it. Only some x labels are shown when there are many bars. */
@Composable
fun BarChart(
    bars: List<Bar>,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    height: Dp = 180.dp,
    yFormat: (Double) -> String = { it.toString() },
    selectedText: (Bar) -> String = { "${it.detail}: ${yFormat(it.value)}" },
    highlightLast: Boolean = false,
) {
    val tm = rememberTextMeasurer()
    var selected by remember(bars) { mutableStateOf<Int?>(null) }
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val labelStyle = TextStyle(fontSize = 10.sp, color = labelColor)
    val dim = MaterialTheme.colorScheme.surfaceContainerHighest

    Column(modifier) {
        val sel = selected?.let { bars.getOrNull(it) }
        Box(Modifier.fillMaxWidth().height(22.dp), contentAlignment = Alignment.CenterStart) {
            if (sel != null) Text(selectedText(sel), style = MaterialTheme.typography.labelLarge, color = sel.color ?: color, maxLines = 1)
            else if (bars.isNotEmpty()) Text("Tap a bar for details", style = MaterialTheme.typography.labelSmall, color = labelColor)
        }
        if (bars.isEmpty() || bars.all { it.value == 0.0 }) {
            EmptyChart(height)
            return@Column
        }
        val axis = remember(bars) { axisFor(bars.map { it.value }, includeZero = true) }
        val plotLeft = remember { FloatArray(1) }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .pointerInput(bars) {
                    detectTapGestures { o ->
                        val left = plotLeft[0]
                        val i = (((o.x - left) / (size.width - left)) * bars.size).toInt()
                        selected = i.coerceIn(0, bars.size - 1)
                    }
                },
        ) {
            val left = yLabelWidth(tm, axis, yFormat, labelStyle) + 8.dp.toPx()
            plotLeft[0] = left
            val bottom = 18.dp.toPx()
            val top = 6.dp.toPx()
            val w = size.width - left
            val h = size.height - top - bottom
            fun py(v: Double): Float = top + h - ((v - axis.min) / (axis.max - axis.min)).toFloat() * h
            var v = axis.min
            while (v <= axis.max + axis.step / 2) {
                val y = py(v)
                drawLine(gridColor, Offset(left, y), Offset(size.width, y), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                val layout = tm.measure(yFormat(v), labelStyle)
                drawText(layout, topLeft = Offset(left - layout.size.width - 6.dp.toPx(), y - layout.size.height / 2))
                v += axis.step
            }
            val slot = w / bars.size
            val barW = (slot * 0.68f).coerceAtMost(36.dp.toPx())
            val labelEvery = max(1, ceil(bars.size / 7.0).toInt())
            bars.forEachIndexed { i, b ->
                val cx = left + slot * i + slot / 2
                val y = py(b.value)
                val base = py(0.0)
                val c = when {
                    selected == i -> b.color ?: color
                    highlightLast && i == bars.size - 1 -> (b.color ?: color)
                    selected != null -> (b.color ?: color).copy(alpha = 0.45f)
                    else -> (b.color ?: color).copy(alpha = if (highlightLast) 0.7f else 1f)
                }
                if (b.value == 0.0) {
                    drawRoundRect(dim, Offset(cx - barW / 2, base - 2.dp.toPx()), Size(barW, 2.dp.toPx()), CornerRadius(2f))
                } else {
                    drawRoundRect(c, Offset(cx - barW / 2, min(y, base)), Size(barW, abs(base - y)), CornerRadius(4.dp.toPx()))
                }
                if (i % labelEvery == 0 || i == bars.size - 1 && bars.size <= 7) {
                    val layout = tm.measure(b.label, labelStyle)
                    if (layout.size.width < slot * labelEvery + 4) {
                        drawText(layout, topLeft = Offset((cx - layout.size.width / 2).coerceAtLeast(left), top + h + 4.dp.toPx()))
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyChart(height: Dp = 160.dp) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)),
        contentAlignment = Alignment.Center,
    ) {
        Text("Not enough data yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** GitHub-style consistency heatmap: one column per week (Monday first), most recent week on the right. */
@Composable
fun Heatmap(
    days: Map<LocalDate, Int>,
    weeks: Int,
    today: LocalDate,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val tm = rememberTextMeasurer()
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest
    val labelStyle = TextStyle(fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val todayOutline = MaterialTheme.colorScheme.onSurface
    val lastMonday = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val firstMonday = lastMonday.minusWeeks((weeks - 1).toLong())
    var selected by remember(days, weeks) { mutableStateOf<LocalDate?>(null) }
    Column(modifier) {
        Box(Modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.CenterStart) {
            val s = selected
            Text(
                if (s != null) "${s.dayOfWeek.getDisplayName(JTextStyle.SHORT, Locale.US)}, ${s.dayOfMonth} ${s.month.getDisplayName(JTextStyle.SHORT, Locale.US)} ${s.year}: " +
                    (days[s]?.let { if (it == 1) "1 workout" else "$it workouts" } ?: "rest day")
                else "Tap a day",
                style = MaterialTheme.typography.labelSmall,
                color = if (s != null) color else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cellDp = ((maxWidth - 22.dp) / weeks).coerceAtMost(22.dp)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(cellDp * 7 + 14.dp)
                .pointerInput(days, weeks) {
                    detectTapGestures { o ->
                        val left = 22.dp.toPx()
                        val cell = min((size.width - left) / weeks, (size.height - 14.dp.toPx()) / 7)
                        val col = ((o.x - left) / cell).toInt()
                        val row = ((o.y - 14.dp.toPx()) / cell).toInt()
                        if (col in 0 until weeks && row in 0..6) {
                            val d = firstMonday.plusWeeks(col.toLong()).plusDays(row.toLong())
                            selected = if (d.isAfter(today)) null else d
                        }
                    }
                },
        ) {
            val left = 22.dp.toPx()
            val top = 14.dp.toPx()
            val cell = min((size.width - left) / weeks, (size.height - top) / 7)
            val gap = cell * 0.18f
            listOf(0 to "Mon", 2 to "Wed", 4 to "Fri").forEach { (r, t) ->
                val l = tm.measure(t, labelStyle)
                drawText(l, topLeft = Offset(0f, top + r * cell + (cell - l.size.height) / 2))
            }
            var lastMonth = -1
            for (w in 0 until weeks) {
                val monday = firstMonday.plusWeeks(w.toLong())
                if (monday.monthValue != lastMonth && w < weeks - 1) {
                    lastMonth = monday.monthValue
                    if (w > 0 || monday.dayOfMonth <= 7) {
                        val l = tm.measure(monday.month.getDisplayName(JTextStyle.SHORT, Locale.US), labelStyle)
                        drawText(l, topLeft = Offset(left + w * cell, 0f))
                    }
                }
                for (d in 0..6) {
                    val date = monday.plusDays(d.toLong())
                    if (date.isAfter(today)) continue
                    val n = days[date] ?: 0
                    val c = when (n) {
                        0 -> empty
                        1 -> color.copy(alpha = 0.55f)
                        2 -> color.copy(alpha = 0.8f)
                        else -> color
                    }
                    val o = Offset(left + w * cell + gap / 2, top + d * cell + gap / 2)
                    drawRoundRect(c, o, Size(cell - gap, cell - gap), CornerRadius(3.dp.toPx()))
                    if (date == selected || date == today) {
                        drawRoundRect(
                            if (date == selected) color else todayOutline.copy(alpha = 0.6f), o, Size(cell - gap, cell - gap),
                            CornerRadius(3.dp.toPx()), style = Stroke(1.5.dp.toPx()),
                        )
                    }
                }
            }
        }
        }
    }
}

data class Slice(val label: String, val value: Double, val color: Color, val detail: String = "")

/** Donut chart with a legend. */
@Composable
fun Donut(slices: List<Slice>, modifier: Modifier = Modifier, center: String = "", centerSub: String = "") {
    val total = slices.sumOf { it.value }
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val tm = rememberTextMeasurer()
    val centerStyle = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface)
    val subStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(132.dp)) {
            val stroke = 22.dp.toPx()
            val d = size.minDimension - stroke
            val tl = Offset((size.width - d) / 2, (size.height - d) / 2)
            drawArc(track, 0f, 360f, false, tl, Size(d, d), style = Stroke(stroke))
            if (total > 0) {
                var start = -90f
                slices.forEach { s ->
                    val sweep = (s.value / total * 360).toFloat()
                    drawArc(s.color, start, max(0f, sweep - 1.2f), false, tl, Size(d, d), style = Stroke(stroke))
                    start += sweep
                }
            }
            if (center.isNotEmpty()) {
                val l = tm.measure(center, centerStyle)
                val s = tm.measure(centerSub, subStyle)
                val h = l.size.height + s.size.height
                drawText(l, topLeft = Offset((size.width - l.size.width) / 2, (size.height - h) / 2))
                drawText(s, topLeft = Offset((size.width - s.size.width) / 2, (size.height - h) / 2 + l.size.height))
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            slices.forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(s.color))
                    Spacer(Modifier.width(8.dp))
                    Text(s.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f, fill = false), maxLines = 1)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (total > 0) "${Math.round(s.value / total * 100)}%" else "–",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Horizontal proportional bars with labels; used for rankings and distributions. */
@Composable
fun HBars(items: List<Triple<String, Double, String>>, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.secondary) {
    val maxV = items.maxOfOrNull { it.second }?.takeIf { it > 0 } ?: 1.0
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (label, value, text) ->
            Column {
                Row(Modifier.fillMaxWidth()) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(3.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth((value / maxV).toFloat().coerceIn(0.02f, 1f))
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(color),
                    )
                }
            }
        }
    }
}

/** Tiny trend line for list rows. */
@Composable
fun Sparkline(values: List<Double>, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Canvas(modifier.padding(vertical = 2.dp)) {
        if (values.size < 2) return@Canvas
        val lo = values.min()
        val hi = values.max().let { if (it == lo) lo + 1 else it }
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = i * size.width / (values.size - 1)
            val y = size.height - ((v - lo) / (hi - lo)).toFloat() * size.height
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        val lx = size.width
        val ly = size.height - ((values.last() - lo) / (hi - lo)).toFloat() * size.height
        drawCircle(color, 3.dp.toPx(), Offset(lx, ly))
    }
}

/**
 * Min–max range on a shared axis: a tinted span from [lo] to [hi], a dot per value in [marks]
 * and a solid tick at [mid] (e.g. the average). Rows drawn with the same axis are comparable.
 */
@Composable
fun RangeBar(
    lo: Double,
    hi: Double,
    mid: Double,
    axisLo: Double,
    axisHi: Double,
    modifier: Modifier = Modifier,
    marks: List<Double> = emptyList(),
    color: Color = MaterialTheme.colorScheme.primary,
    height: Dp = 14.dp,
) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(modifier.fillMaxWidth().height(height)) {
        val span = (axisHi - axisLo).takeIf { it > 0 } ?: 1.0
        val r = 3.dp.toPx()
        fun x(v: Double) = (((v - axisLo) / span).toFloat().coerceIn(0f, 1f)) * (size.width - 2 * r) + r
        val cy = size.height / 2
        val bar = size.height * 0.5f
        drawRoundRect(track, Offset(0f, cy - bar / 2), Size(size.width, bar), CornerRadius(bar / 2))
        val x0 = x(lo)
        val x1 = maxOf(x(hi), x0 + 2 * r)
        drawRoundRect(color.copy(alpha = 0.3f), Offset(x0 - r, cy - bar / 2), Size(x1 - x0 + 2 * r, bar), CornerRadius(bar / 2))
        marks.forEach { drawCircle(color.copy(alpha = 0.55f), r * 0.8f, Offset(x(it), cy)) }
        val xm = x(mid)
        drawLine(color, Offset(xm, 0f), Offset(xm, size.height), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
    }
}
