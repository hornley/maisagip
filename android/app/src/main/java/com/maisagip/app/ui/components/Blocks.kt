package com.maisagip.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.maisagip.app.ui.icons.MaisIcons
import com.maisagip.app.ui.theme.KernelShape
import com.maisagip.app.ui.theme.LocalReducedMotion
import com.maisagip.app.ui.theme.MaisTheme
import com.maisagip.app.ui.theme.PillShape
import com.maisagip.app.ui.theme.HuskShape
import com.maisagip.app.ui.theme.enterOnce
import com.maisagip.app.ui.theme.maisTween
import kotlin.random.Random

@Composable
fun isLargeText(): Boolean = LocalDensity.current.fontScale >= 1.5f

@Composable
fun AnimatedCount(value: Int, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    var target by remember { mutableIntStateOf(0) }
    LaunchedEffect(value) { target = value }
    val shown by animateIntAsState(target, maisTween(400), label = "count")
    Text(shown.toString(), style = style, color = color, modifier = modifier.clearAndSetSemantics { contentDescription = value.toString() })
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, eyebrow: Boolean = false) {
    val colors = MaisTheme.colors
    Text(
        if (eyebrow) text.uppercase() else text,
        style = if (eyebrow) MaterialTheme.typography.labelSmall else MaterialTheme.typography.titleLarge,
        color = if (eyebrow) colors.soil else colors.ink,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
fun MaisCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = MaisTheme.colors.surface,
    shape: androidx.compose.ui.graphics.Shape = KernelShape,
    content: @Composable () -> Unit,
) {
    val colors = MaisTheme.colors
    val border = if (colors.isDark || color != colors.surface) null else BorderStroke(1.dp, colors.outline)
    if (onClick != null) {
        Surface(onClick = onClick, color = color, contentColor = colors.ink, shape = shape, border = border, modifier = modifier) { content() }
    } else {
        Surface(color = color, contentColor = colors.ink, shape = shape, border = border, modifier = modifier) { content() }
    }
}

@Composable
fun StatTile(value: Int, kind: GradeKind, modifier: Modifier = Modifier) {
    val colors = MaisTheme.colors
    val tone = colors.tone(kind)
    Surface(
        color = tone.container,
        contentColor = tone.ink,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 14.dp, bottomStart = 14.dp),
        modifier = modifier.clearAndSetSemantics { contentDescription = "${kind.longLabel}: $value" },
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(kind.icon(), contentDescription = null, modifier = Modifier.size(20.dp))
                AnimatedCount(value, MaterialTheme.typography.headlineMedium, tone.ink)
            }
            Text(kind.shortLabel, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
fun <T> SegmentedChips(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ((T) -> ImageVector?)? = null,
) {
    val colors = MaisTheme.colors
    Surface(color = colors.surfaceHigh, shape = PillShape, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEach { option ->
                val isSelected = option == selected
                Surface(
                    onClick = { onSelect(option) },
                    enabled = enabled,
                    shape = PillShape,
                    color = if (isSelected) colors.kernel else Color.Transparent,
                    contentColor = if (isSelected) colors.onKernel else colors.inkMuted,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .semantics {
                            this.selected = isSelected
                            role = Role.RadioButton
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isSelected) Icon(MaisIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        else icon?.invoke(option)?.let { Icon(it, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        Text(label(option), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    illustration: String? = "Corn ear illustration",
    variant: EarVariant = EarVariant.Full,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = MaisTheme.colors
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (variant == EarVariant.Full) {
                RotatingCornEar(illustration, Modifier.size(width = 96.dp, height = 152.dp))
            } else {
                CornEarIllustration(illustration, Modifier.size(width = 96.dp, height = 128.dp), variant = variant)
            }
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = colors.ink, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Text(body, style = MaterialTheme.typography.bodyLarge, color = colors.inkMuted, textAlign = TextAlign.Center)
        action?.invoke()
    }
}

@Composable
fun InfoChip(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, container: Color = MaisTheme.colors.surfaceHigh, content: Color = MaisTheme.colors.ink) {
    Surface(color = container, contentColor = content, shape = PillShape, modifier = modifier) {
        Row(
            modifier = Modifier.heightIn(min = 32.dp).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            icon?.let { Icon(it, contentDescription = null, modifier = Modifier.size(16.dp)) }
            Text(text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
fun ChecklistRow(text: String, modifier: Modifier = Modifier) {
    val colors = MaisTheme.colors
    Row(modifier = modifier.fillMaxWidth().heightIn(min = 40.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(MaisIcons.CheckCircle, contentDescription = null, tint = colors.husk, modifier = Modifier.size(24.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = colors.ink, modifier = Modifier.weight(1f))
    }
}

@Composable
fun BulletRow(text: String, modifier: Modifier = Modifier) {
    val colors = MaisTheme.colors
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Canvas(Modifier.padding(top = 9.dp).size(width = 8.dp, height = 9.dp)) {
            drawKernel(Offset.Zero, size, colors.kernel)
        }
        Text(text, style = MaterialTheme.typography.bodyLarge, color = colors.ink, modifier = Modifier.weight(1f))
    }
}

@Composable
fun RadialGauge(value: Float, label: String, valueText: String, modifier: Modifier = Modifier) {
    val colors = MaisTheme.colors
    val reduced = LocalReducedMotion.current
    val progress = remember { Animatable(if (reduced) value else 0f) }
    LaunchedEffect(value) { if (reduced) progress.snapTo(value) else progress.animateTo(value.coerceIn(0f, 1f), tween(400)) }
    Column(
        modifier = modifier.clearAndSetSemantics { contentDescription = "$label: $valueText" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(104.dp)) {
            Canvas(Modifier.size(104.dp)) {
                val stroke = 12.dp.toPx()
                val inset = stroke / 2f
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(colors.outline, 135f, 270f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(colors.husk, 135f, 270f * progress.value.coerceIn(0f, 1f), false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Text(valueText, style = MaterialTheme.typography.titleLarge, color = colors.ink)
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.inkMuted, textAlign = TextAlign.Center)
    }
}

@Composable
fun LinearGauge(value: Float, label: String, valueText: String, modifier: Modifier = Modifier) {
    val colors = MaisTheme.colors
    val reduced = LocalReducedMotion.current
    val progress = remember { Animatable(if (reduced) value else 0f) }
    LaunchedEffect(value) { if (reduced) progress.snapTo(value) else progress.animateTo(value.coerceIn(0f, 1f), tween(400)) }
    Column(modifier = modifier.clearAndSetSemantics { contentDescription = "$label: $valueText" }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = colors.inkMuted, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.titleMedium, color = colors.ink)
        }
        Canvas(Modifier.fillMaxWidth().height(12.dp)) {
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(colors.outline, cornerRadius = radius)
            val width = size.width * progress.value.coerceIn(0f, 1f)
            if (width > 0f) drawRoundRect(colors.husk, size = Size(width.coerceAtLeast(size.height), size.height), cornerRadius = radius)
        }
    }
}

@Composable
fun MilestoneBanner(earsInBatch: Int, harvestTotal: Int?, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaisTheme.colors
    val milestone = harvestTotal?.let { total ->
        val before = total - earsInBatch
        listOf(10, 25, 50, 100, 250, 500, 1000).lastOrNull { before < it && total >= it }
    }
    MaisCard(color = colors.hero, shape = HuskShape, modifier = modifier.fillMaxWidth().enterOnce(0, 16)) {
        Box {
            KernelTexture(Modifier.matchParentSize(), alpha = 0.22f)
            if (milestone != null) KernelConfetti(Modifier.matchParentSize())
            Row(
                modifier = Modifier.padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CornEarIllustration(null, Modifier.size(width = 36.dp, height = 48.dp), variant = EarVariant.Mark)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Batch done · $earsInBatch ${if (earsInBatch == 1) "ear" else "ears"} graded",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onHero,
                    )
                    if (milestone != null) {
                        Text("$milestone ears this harvest!", style = MaterialTheme.typography.bodyLarge, color = colors.kernel)
                    }
                }
                RoundIconButton(MaisIcons.Close, "Dismiss", onDismiss, container = Color.Transparent, content = colors.onHero)
            }
        }
    }
}

@Composable
fun KernelConfetti(modifier: Modifier = Modifier) {
    val colors = MaisTheme.colors
    if (LocalReducedMotion.current) return
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(900)) }
    val seeds = remember { List(12) { Triple(Random.nextFloat(), Random.nextFloat(), it % 4) } }
    val palette = listOf(colors.kernel, colors.extra.fill, colors.classI.fill, colors.onHero)
    Canvas(modifier) {
        val p = progress.value
        if (p >= 1f) return@Canvas
        seeds.forEach { (sx, sy, colorIndex) ->
            val x = sx * size.width
            val y = size.height * (0.4f + sy * 0.6f) - p * 24.dp.toPx()
            drawKernel(Offset(x, y), Size(6.dp.toPx(), 7.dp.toPx()), palette[colorIndex].copy(alpha = (1f - p).coerceIn(0f, 1f)))
        }
    }
}
