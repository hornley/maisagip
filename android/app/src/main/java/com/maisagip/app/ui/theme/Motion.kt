package com.maisagip.app.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

val LocalReducedMotion = staticCompositionLocalOf { false }

object MaisMotion {
    const val QUICK = 150
    const val STANDARD = 250
    const val EMPHASIZED = 400
    const val STAGGER = 40
    const val STAGGER_LIMIT = 8
    val Standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val Decelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
}

@Composable
fun <T> maisTween(durationMillis: Int = MaisMotion.STANDARD, delayMillis: Int = 0, easing: Easing = MaisMotion.Standard): FiniteAnimationSpec<T> =
    if (LocalReducedMotion.current) snap() else tween(durationMillis, delayMillis, easing)

@Composable
fun <T> maisSpring(dampingRatio: Float = 0.55f, stiffness: Float = Spring.StiffnessMediumLow): FiniteAnimationSpec<T> =
    if (LocalReducedMotion.current) snap() else spring(dampingRatio = dampingRatio, stiffness = stiffness)

fun Modifier.enterOnce(index: Int = 0, offsetDp: Int = 12): Modifier = composed {
    val reduced = LocalReducedMotion.current
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) {
            delay((index.coerceAtMost(MaisMotion.STAGGER_LIMIT) * MaisMotion.STAGGER).toLong())
            progress.animateTo(1f, tween(MaisMotion.STANDARD, easing = MaisMotion.Decelerate))
        }
    }
    val distance = offsetDp.dp
    graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * distance.toPx()
    }
}
