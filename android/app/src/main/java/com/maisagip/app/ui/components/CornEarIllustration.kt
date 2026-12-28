package com.maisagip.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.maisagip.app.R
import com.maisagip.app.ui.theme.LocalReducedMotion
import com.maisagip.app.ui.theme.MaisTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class EarVariant { Full, Mark, Unknown }

private const val VIEW_W = 120f
private const val VIEW_H = 160f

private fun cobPath() = Path().apply {
    moveTo(60f, 12f)
    cubicTo(80f, 12f, 88f, 50f, 86f, 88f)
    cubicTo(84f, 118f, 72f, 136f, 60f, 142f)
    cubicTo(48f, 136f, 36f, 118f, 34f, 88f)
    cubicTo(32f, 50f, 40f, 12f, 60f, 12f)
    close()
}

private fun leftLeaf() = Path().apply {
    moveTo(60f, 154f)
    cubicTo(30f, 146f, 14f, 110f, 22f, 66f)
    cubicTo(34f, 92f, 44f, 116f, 60f, 154f)
    close()
}

private fun rightLeaf() = Path().apply {
    moveTo(60f, 154f)
    cubicTo(90f, 146f, 106f, 110f, 98f, 66f)
    cubicTo(86f, 92f, 76f, 116f, 60f, 154f)
    close()
}

private fun centerLeaf() = Path().apply {
    moveTo(60f, 156f)
    cubicTo(48f, 140f, 50f, 118f, 56f, 104f)
    cubicTo(62f, 118f, 70f, 136f, 60f, 156f)
    close()
}

private data class KernelCell(val x: Float, val y: Float, val w: Float, val h: Float)

private fun kernelCells(variant: EarVariant): List<KernelCell> {
    val mark = variant == EarVariant.Mark
    val w = if (mark) 10f else 7.2f
    val h = if (mark) 11f else 8.2f
    val columnPitch = if (mark) 12f else 8.6f
    val rowPitch = if (mark) 12.5f else 9.2f
    val cells = mutableListOf<KernelCell>()
    var row = 0
    var y = 136f
    while (y > 8f) {
        val offset = if (row % 2 == 1) columnPitch / 2f else 0f
        var x = 26f + offset
        while (x < 94f) {
            cells += KernelCell(x, y, w, h)
            x += columnPitch
        }
        y -= rowPitch
        row++
    }
    return cells
}

@Composable
fun CornEarIllustration(
    contentDescription: String?,
    modifier: Modifier = Modifier,
    variant: EarVariant = EarVariant.Full,
    popIn: Boolean = false,
    scanning: Boolean = false,
) {
    val colors = MaisTheme.colors
    val reduced = LocalReducedMotion.current
    val cells = remember(variant) { kernelCells(variant) }
    val progress = remember { Animatable(if (popIn && !reduced) 0f else 1f) }
    LaunchedEffect(popIn) {
        if (popIn && !reduced) progress.animateTo(1f, tween(400, easing = LinearEasing))
    }
    val scan = if (scanning && !reduced) {
        val transition = rememberInfiniteTransition(label = "scan")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Reverse),
            label = "scanY",
        )
        value
    } else if (scanning) 0.5f else null
    val semanticsModifier = if (contentDescription != null) {
        Modifier.semantics {
            this.contentDescription = contentDescription
            role = Role.Image
        }
    } else Modifier
    Canvas(modifier.then(semanticsModifier)) {
        val scale = min(size.width / VIEW_W, size.height / VIEW_H)
        val dx = (size.width - VIEW_W * scale) / 2f
        val dy = (size.height - VIEW_H * scale) / 2f
        withTransform({
            translate(dx, dy)
            scale(scale, scale, Offset.Zero)
        }) {
            val cob = cobPath()
            if (variant == EarVariant.Unknown) {
                drawPath(cob, colors.inkMuted, style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)), cap = StrokeCap.Round))
                val mark = Path().apply {
                    moveTo(51f, 64f)
                    cubicTo(51f, 50f, 69f, 50f, 69f, 63f)
                    cubicTo(69f, 73f, 60f, 74f, 60f, 84f)
                }
                drawPath(mark, colors.inkMuted, style = Stroke(width = 6f, cap = StrokeCap.Round))
                drawCircle(colors.inkMuted, radius = 3.6f, center = Offset(60f, 96f))
                drawPath(leftLeaf(), colors.outline)
                drawPath(rightLeaf(), colors.outline)
                return@withTransform
            }
            if (variant == EarVariant.Full) {
                listOf(-8f, 0f, 8f).forEach { lean ->
                    val silk = Path().apply {
                        moveTo(60f, 14f)
                        cubicTo(60f + lean * 0.3f, 6f, 60f + lean, 4f, 60f + lean * 1.4f, 0f)
                    }
                    drawPath(silk, colors.silk, style = Stroke(width = 2f, cap = StrokeCap.Round))
                }
            }
            drawPath(cob, colors.kernelDeep)
            clipPath(cob) {
                val visible = (progress.value * cells.size).toInt()
                cells.forEachIndexed { index, cell ->
                    if (index < visible) {
                        val radius = CornerRadius(cell.w * 0.45f, cell.w * 0.45f)
                        drawRoundRect(colors.kernel, Offset(cell.x, cell.y), Size(cell.w, cell.h), radius)
                        drawRoundRect(
                            Color.White.copy(alpha = 0.28f),
                            Offset(cell.x + cell.w * 0.18f, cell.y + cell.h * 0.14f),
                            Size(cell.w * 0.34f, cell.h * 0.3f),
                            CornerRadius(cell.w * 0.2f, cell.w * 0.2f),
                        )
                    }
                }
                drawRect(
                    Brush.horizontalGradient(
                        0f to colors.kernelDeep.copy(alpha = 0.45f),
                        0.3f to Color.Transparent,
                        0.7f to Color.Transparent,
                        1f to colors.kernelDeep.copy(alpha = 0.45f),
                        startX = 34f,
                        endX = 86f,
                    ),
                    topLeft = Offset(30f, 0f),
                    size = Size(60f, VIEW_H),
                )
            }
            drawPath(leftLeaf(), colors.huskLeaf)
            drawPath(rightLeaf(), colors.huskLeafDeep)
            drawPath(centerLeaf(), colors.husk.copy(alpha = if (colors.isDark) 0.55f else 1f))
            scan?.let { position ->
                val y = 14f + position * 126f
                translate(0f, y) {
                    drawRect(
                        Brush.verticalGradient(listOf(Color.Transparent, colors.scan.copy(alpha = 0.35f)), startY = -16f, endY = 0f),
                        topLeft = Offset(14f, -16f),
                        size = Size(92f, 16f),
                    )
                    drawLine(colors.scan, Offset(14f, 0f), Offset(106f, 0f), strokeWidth = 3f, cap = StrokeCap.Round)
                }
            }
        }
    }
}

@Composable
fun RotatingCornEar(contentDescription: String?, modifier: Modifier = Modifier) {
    val reduced = LocalReducedMotion.current
    val phase = if (reduced) {
        null
    } else {
        rememberInfiniteTransition(label = "cornTurn").animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(6400, easing = LinearEasing), RepeatMode.Restart),
            label = "cornTurnPhase",
        )
    }
    Image(
        painter = painterResource(R.drawable.corn_ear),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier.graphicsLayer {
            val angle = phase?.value ?: 0f
            cameraDistance = 14f * density
            rotationY = 24f * sin(angle)
            rotationZ = 1.5f * sin(angle + 0.8f)
            translationY = -2.dp.toPx() * cos(angle * 2f)
        },
    )
}
