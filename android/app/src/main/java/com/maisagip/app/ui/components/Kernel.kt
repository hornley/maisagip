package com.maisagip.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.maisagip.app.ui.theme.LocalReducedMotion
import com.maisagip.app.ui.theme.MaisTheme
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max

fun DrawScope.drawKernel(topLeft: Offset, size: Size, color: Color, hollow: Boolean = false, strokeWidth: Float = 0f) {
    val radius = CornerRadius(size.width * 0.45f, size.width * 0.45f)
    if (hollow) {
        val inset = strokeWidth / 2f
        drawRoundRect(color, Offset(topLeft.x + inset, topLeft.y + inset), Size(size.width - strokeWidth, size.height - strokeWidth), radius, style = Stroke(strokeWidth))
    } else {
        drawRoundRect(color, topLeft, size, radius)
    }
}

fun kernelAllocation(counts: List<Int>, slots: Int): List<Int> {
    val total = counts.sum()
    if (total <= 0 || slots <= 0) return counts.map { 0 }
    val exact = counts.map { it.toDouble() * slots / total }
    val result = exact.map { floor(it).toInt() }.toMutableList()
    counts.forEachIndexed { index, count -> if (count > 0 && result[index] == 0) result[index] = 1 }
    var remaining = slots - result.sum()
    val byRemainder = exact.indices.sortedByDescending { exact[it] - floor(exact[it]) }
    var cursor = 0
    while (remaining > 0 && byRemainder.isNotEmpty()) {
        val index = byRemainder[cursor % byRemainder.size]
        if (counts[index] > 0) {
            result[index]++
            remaining--
        }
        cursor++
    }
    while (remaining < 0) {
        val index = result.indices.filter { result[it] > 1 }.maxByOrNull { result[it] } ?: break
        result[index]--
        remaining++
    }
    return result
}

@Composable
fun KernelBar(
    counts: List<Int>,
    modifier: Modifier = Modifier,
    slots: Int = 20,
    kernelHeight: Dp = 18.dp,
    animate: Boolean = true,
    onDark: Boolean = false,
) {
    val colors = MaisTheme.colors
    val reduced = LocalReducedMotion.current
    val allocation = remember(counts, slots) { kernelAllocation(counts, slots) }
    val progress = remember { Animatable(if (animate && !reduced) 0f else 1f) }
    LaunchedEffect(allocation) {
        if (animate && !reduced) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(400, easing = LinearEasing))
        } else {
            progress.snapTo(1f)
        }
    }
    val kinds = GradeOrder.take(counts.size)
    val description = "Grade distribution: " + kinds.mapIndexed { index, kind -> "${kind.longLabel} ${counts[index]}" }.joinToString(", ")
    val empty = if (onDark) colors.onHero.copy(alpha = 0.18f) else colors.outline
    Canvas(
        modifier
            .fillMaxWidth()
            .height(kernelHeight)
            .semantics { contentDescription = description },
    ) {
        val gap = max(2.dp.toPx(), size.width * 0.012f)
        val width = (size.width - gap * (slots - 1)) / slots
        val fills = buildList {
            allocation.forEachIndexed { index, amount -> repeat(amount) { add(kinds[index]) } }
        }
        val visible = (progress.value * slots).toInt()
        for (slot in 0 until slots) {
            val kind = fills.getOrNull(slot)
            val left = slot * (width + gap)
            val topLeft = Offset(left, 0f)
            val kernelSize = Size(width, size.height)
            if (kind == null || slot >= visible) {
                drawKernel(topLeft, kernelSize, empty)
            } else {
                val tone = colors.tone(kind)
                if (kind == GradeKind.Review) {
                    drawKernel(topLeft, kernelSize, empty)
                    drawKernel(topLeft, kernelSize, tone.fill, hollow = true, strokeWidth = 2.dp.toPx())
                } else {
                    drawKernel(topLeft, kernelSize, tone.fill)
                }
            }
        }
    }
}

@Composable
fun KernelProgress(completed: Int, total: Int, modifier: Modifier = Modifier, slots: Int = 20) {
    val colors = MaisTheme.colors
    val ratio = if (total <= 0) 0f else completed.toFloat() / total
    Canvas(
        modifier
            .fillMaxWidth()
            .height(14.dp)
            .semantics { contentDescription = "$completed of $total ears ready" },
    ) {
        val gap = 3.dp.toPx()
        val width = (size.width - gap * (slots - 1)) / slots
        val filled = (ratio * slots).toInt()
        for (slot in 0 until slots) {
            drawKernel(Offset(slot * (width + gap), 0f), Size(width, size.height), if (slot < filled) colors.kernel else colors.outline)
        }
    }
}

@Composable
fun KernelLoader(modifier: Modifier = Modifier, count: Int = 7, color: Color = MaisTheme.colors.kernel, track: Color = MaisTheme.colors.outline) {
    val reduced = LocalReducedMotion.current
    val step = if (reduced) {
        3f
    } else {
        val transition = rememberInfiniteTransition(label = "kernelLoader")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = count + 3f,
            animationSpec = infiniteRepeatable(tween(80 * (count + 3), easing = LinearEasing), RepeatMode.Restart),
            label = "kernelStep",
        )
        value
    }
    Canvas(
        modifier
            .width((count * 14).dp)
            .height(14.dp)
            .semantics { contentDescription = "Working" },
    ) {
        val gap = 4.dp.toPx()
        val width = (size.width - gap * (count - 1)) / count
        for (index in 0 until count) {
            drawKernel(Offset(index * (width + gap), 0f), Size(width, size.height), if (index < step) color else track)
        }
    }
}

@Composable
fun KernelDivider(modifier: Modifier = Modifier) {
    val colors = MaisTheme.colors
    Canvas(modifier.fillMaxWidth().height(8.dp)) {
        val kernel = 6.dp.toPx()
        val gap = 4.dp.toPx()
        val count = ((size.width + gap) / (kernel + gap)).toInt()
        val start = (size.width - (count * kernel + (count - 1) * gap)) / 2f
        val middle = count / 2
        for (index in 0 until count) {
            val color = if (index in (middle - 1)..(middle + 1)) colors.kernel else colors.outline
            drawKernel(Offset(start + index * (kernel + gap), 0f), Size(kernel, size.height), color)
        }
    }
}

@Composable
fun KernelTexture(modifier: Modifier = Modifier, color: Color = MaisTheme.colors.kernel, alpha: Float = 0.18f, reach: Dp = 140.dp) {
    Canvas(modifier) {
        val k = 10.dp.toPx()
        val columnPitch = k * 1.35f
        val rowPitch = k * 1.3f
        val anchor = Offset(size.width, 0f)
        val reachPx = reach.toPx()
        var row = 0
        var y = 0f
        while (y < size.height) {
            val offset = if (row % 2 == 1) columnPitch / 2f else 0f
            var x = size.width - offset - k
            while (x > -k) {
                val distance = hypot(x + k / 2f - anchor.x, y + k / 2f - anchor.y)
                val fade = (1f - distance / reachPx).coerceIn(0f, 1f)
                if (fade > 0f) drawKernel(Offset(x, y), Size(k, k * 1.15f), color.copy(alpha = alpha * fade))
                x -= columnPitch
            }
            y += rowPitch
            row++
        }
    }
}
