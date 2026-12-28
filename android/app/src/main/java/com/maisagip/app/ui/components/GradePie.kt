package com.maisagip.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.maisagip.app.ui.theme.HeroInk
import com.maisagip.app.ui.theme.LocalReducedMotion
import com.maisagip.app.ui.theme.MaisMotion
import com.maisagip.app.ui.theme.MaisTheme
import com.maisagip.app.ui.theme.PillShape
import com.maisagip.app.ui.theme.maisSpring
import com.maisagip.app.ui.theme.maisTween
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Immutable
data class PieSlice(val kind: GradeKind, val count: Int)

@Stable
class GradePieState {
    var selected by mutableStateOf<GradeKind?>(null)
    var hovered by mutableStateOf<GradeKind?>(null)
    val active: GradeKind? get() = hovered ?: selected

    fun toggle(kind: GradeKind) {
        selected = if (selected == kind) null else kind
    }
}

@Composable
fun rememberGradePieState(): GradePieState = remember { GradePieState() }

fun pieSliceIndexAt(counts: List<Int>, x: Float, y: Float, width: Float, height: Float): Int? {
    val total = counts.sum()
    if (total <= 0) return null
    val dx = x - width / 2f
    val dy = y - height / 2f
    val radius = min(width, height) / 2f
    if (dx * dx + dy * dy > radius * radius) return null
    val angle = ((Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 90.0) % 360.0 + 360.0) % 360.0
    var end = 0.0
    var last: Int? = null
    for (index in counts.indices) {
        val count = counts[index]
        if (count <= 0) continue
        end += count * 360.0 / total
        if (angle < end) return index
        last = index
    }
    return last
}

fun pieMidAngle(counts: List<Int>, index: Int): Double {
    val total = counts.sum()
    if (total <= 0 || index !in counts.indices) return -90.0
    val before = counts.take(index).sumOf { it.coerceAtLeast(0) }
    return -90.0 + (before + counts[index].coerceAtLeast(0) / 2.0) * 360.0 / total
}

fun piePercents(counts: List<Int>): List<Int> = kernelAllocation(counts, 100)

private fun earsLabel(count: Int): String = if (count == 1) "1 ear" else "$count ears"

@Composable
fun GradePieChart(
    slices: List<PieSlice>,
    state: GradePieState,
    modifier: Modifier = Modifier,
    gapColor: Color = MaisTheme.colors.hero,
    trackColor: Color = MaisTheme.colors.onHero.copy(alpha = 0.24f),
) {
    if (slices.isEmpty()) return
    val colors = MaisTheme.colors
    val reduced = LocalReducedMotion.current
    val counts = remember(slices) { slices.map { it.count } }
    val total = counts.sum()
    val percents = remember(counts) { piePercents(counts) }
    val fills = slices.map { colors.tone(it.kind).fill }
    val active = state.active?.takeIf { kind -> slices.any { it.kind == kind && it.count > 0 } }
    val activeIndex = slices.indexOfFirst { it.kind == active }

    val reveal = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) reveal.animateTo(1f, tween(800, easing = MaisMotion.Decelerate))
    }
    val fractions = slices.map { slice ->
        key(slice.kind) {
            animateFloatAsState(if (total > 0) slice.count.toFloat() / total else 0f, maisTween(MaisMotion.EMPHASIZED), label = "sliceFraction")
        }
    }
    val lifts = slices.map { slice ->
        key(slice.kind) {
            animateFloatAsState(if (slice.kind == active) 1f else 0f, maisSpring(dampingRatio = 0.6f), label = "sliceLift")
        }
    }
    val dim = animateFloatAsState(if (active != null) 1f else 0f, maisTween(), label = "sliceDim")

    val lastActive = remember { intArrayOf(0) }
    if (activeIndex >= 0) lastActive[0] = activeIndex
    val shownIndex = lastActive[0].coerceIn(slices.indices)
    val anchorTarget = remember(counts, shownIndex) {
        val mid = Math.toRadians(pieMidAngle(counts, shownIndex))
        Offset(0.5f + 0.27f * cos(mid).toFloat(), 0.5f + 0.27f * sin(mid).toFloat())
    }
    val anchor = animateOffsetAsState(anchorTarget, maisSpring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium), label = "tooltipAnchor")
    val tooltip = animateFloatAsState(if (activeIndex >= 0) 1f else 0f, maisSpring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium), label = "tooltip")

    val textMeasurer = rememberTextMeasurer()
    val countStyle = MaterialTheme.typography.labelMedium.copy(color = HeroInk)
    val countLabels = remember(counts, countStyle) { counts.map { textMeasurer.measure(it.toString(), countStyle) } }

    val currentCounts by rememberUpdatedState(counts)
    val currentSlices by rememberUpdatedState(slices)
    val description = if (total <= 0) {
        "Grade distribution: no ears graded yet"
    } else {
        "Grade distribution: " + slices.mapIndexed { index, slice ->
            "${slice.kind.longLabel} ${earsLabel(slice.count)}, ${percents[index]} percent"
        }.joinToString("; ")
    }

    Box(modifier) {
        Canvas(
            Modifier
                .matchParentSize()
                .semantics { contentDescription = description }
                .pointerInput(state) {
                    awaitPointerEventScope {
                        var releaseClears: GradeKind? = null
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: continue
                            val hit = pieSliceIndexAt(
                                currentCounts,
                                change.position.x,
                                change.position.y,
                                size.width.toFloat(),
                                size.height.toFloat(),
                            )?.let { currentSlices.getOrNull(it)?.kind }
                            when (event.type) {
                                PointerEventType.Exit -> state.hovered = null
                                PointerEventType.Press -> {
                                    releaseClears = hit?.takeIf { it == state.selected }
                                    state.selected = hit
                                }
                                PointerEventType.Release -> {
                                    if (releaseClears != null && releaseClears == hit) state.selected = null
                                    releaseClears = null
                                }
                                PointerEventType.Enter, PointerEventType.Move -> {
                                    if (change.pressed) {
                                        if (hit != null && hit != state.selected) {
                                            state.selected = hit
                                            releaseClears = null
                                        }
                                    } else if (change.type != PointerType.Touch) {
                                        state.hovered = hit
                                    }
                                }
                            }
                        }
                    }
                },
        ) {
            val pad = 8.dp.toPx()
            val radius = size.minDimension / 2f - pad
            if (radius <= 0f) return@Canvas
            if (total <= 0) {
                val dash = 6.dp.toPx()
                drawCircle(
                    trackColor,
                    radius - 1.dp.toPx(),
                    style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
                )
                return@Canvas
            }
            val progress = reveal.value
            val starts = FloatArray(slices.size)
            val sweeps = FloatArray(slices.size)
            var cursor = -90f
            for (index in slices.indices) {
                starts[index] = cursor
                sweeps[index] = fractions[index].value * 360f * progress
                cursor += sweeps[index]
            }
            val gap = 2.dp.toPx()
            for (index in slices.indices.sortedBy { lifts[it].value }) {
                val sweep = sweeps[index]
                if (sweep < 0.1f) continue
                val lift = lifts[index].value
                val mid = Math.toRadians((starts[index] + sweep / 2f).toDouble())
                val shift = pad * 0.7f * lift
                val r = radius + pad * 0.3f * lift
                val alpha = (1f - 0.5f * dim.value * (1f - lift)).coerceIn(0f, 1f)
                translate(cos(mid).toFloat() * shift, sin(mid).toFloat() * shift) {
                    if (sweep >= 359.9f) {
                        drawCircle(fills[index], r, alpha = alpha)
                    } else {
                        val topLeft = Offset(center.x - r, center.y - r)
                        val arcSize = Size(r * 2f, r * 2f)
                        drawArc(fills[index], starts[index], sweep, true, topLeft, arcSize, alpha = alpha)
                        drawArc(gapColor, starts[index], sweep, true, topLeft, arcSize, style = Stroke(gap, join = StrokeJoin.Round))
                    }
                    val label = countLabels[index]
                    val single = sweep >= 359.9f
                    val reach = if (single) 0f else r * 0.62f
                    val chord = if (sweep >= 180f) r else 2f * reach * sin(Math.toRadians(sweep / 2.0)).toFloat()
                    if (single || chord >= label.size.width + 4.dp.toPx()) {
                        drawText(
                            label,
                            topLeft = Offset(
                                center.x + cos(mid).toFloat() * reach - label.size.width / 2f,
                                center.y + sin(mid).toFloat() * reach - label.size.height / 2f,
                            ),
                            alpha = alpha * ((progress - 0.6f) / 0.4f).coerceIn(0f, 1f),
                        )
                    }
                }
            }
        }

        val shown = slices[shownIndex]
        val tooltipShape = RoundedCornerShape(14.dp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(Constraints())
                    layout(0, 0) {
                        val width = constraints.maxWidth
                        val height = constraints.maxHeight
                        val point = anchor.value
                        val x = (point.x * width - placeable.width / 2f).coerceAtMost((width - placeable.width).toFloat())
                        val y = (point.y * height - placeable.height - 10.dp.toPx()).coerceAtLeast(-18.dp.toPx())
                        placeable.place(x.roundToInt(), y.roundToInt())
                    }
                }
                .graphicsLayer {
                    val value = tooltip.value
                    alpha = value.coerceIn(0f, 1f)
                    scaleX = 0.85f + 0.15f * value
                    scaleY = 0.85f + 0.15f * value
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
                .shadow(10.dp, tooltipShape)
                .background(if (colors.isDark) colors.surfaceHigh else colors.surface)
                .clearAndSetSemantics {}
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Box(Modifier.size(10.dp).background(fills[shownIndex], CircleShape))
            Column {
                Text(shown.kind.longLabel, style = MaterialTheme.typography.labelMedium, color = colors.ink, maxLines = 1)
                Text(
                    "${percents[shownIndex]}% · ${earsLabel(shown.count)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun GradePieLegend(
    slices: List<PieSlice>,
    state: GradePieState,
    modifier: Modifier = Modifier,
    columns: Int = 1,
    onDark: Boolean = true,
    showCounts: Boolean = false,
) {
    val percents = remember(slices) { piePercents(slices.map { it.count }) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        slices.withIndex().chunked(columns.coerceAtLeast(1)).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { (index, slice) ->
                    LegendItem(slice, percents[index], state, onDark, showCounts, if (columns > 1) Modifier.weight(1f) else Modifier)
                }
            }
        }
    }
}

@Composable
private fun LegendItem(slice: PieSlice, percent: Int, state: GradePieState, onDark: Boolean, showCount: Boolean, modifier: Modifier = Modifier) {
    val colors = MaisTheme.colors
    val tone = colors.tone(slice.kind)
    val textColor = if (onDark) colors.onHero else colors.ink
    val active = state.active
    val isActive = active == slice.kind
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    LaunchedEffect(hovered) {
        if (hovered && slice.count > 0) state.hovered = slice.kind else if (state.hovered == slice.kind) state.hovered = null
    }
    val highlight by animateFloatAsState(if (isActive) 1f else 0f, maisTween(MaisMotion.QUICK), label = "legendHighlight")
    val fade by animateFloatAsState(if ((active != null && !isActive) || slice.count <= 0) 0.55f else 1f, maisTween(), label = "legendFade")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .heightIn(min = 30.dp)
            .graphicsLayer { alpha = fade }
            .clip(PillShape)
            .drawBehind { drawRect(textColor.copy(alpha = 0.14f * highlight)) }
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = slice.count > 0,
                role = Role.Button,
                onClickLabel = "Highlight in chart",
            ) { state.toggle(slice.kind) }
            .semantics { contentDescription = "${slice.kind.longLabel}: ${earsLabel(slice.count)}, $percent percent" }
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Icon(slice.kind.icon(), contentDescription = null, tint = if (onDark) tone.fill else tone.ink, modifier = Modifier.size(16.dp))
        Text(
            if (showCount) "${slice.kind.shortLabel} ${slice.count}" else slice.kind.shortLabel,
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            maxLines = 1,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}
