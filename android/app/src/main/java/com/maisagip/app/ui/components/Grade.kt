package com.maisagip.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.maisagip.app.ui.icons.MaisIcons
import com.maisagip.app.ui.theme.GradeTone
import com.maisagip.app.ui.theme.HeroInk
import com.maisagip.app.ui.theme.LocalReducedMotion
import com.maisagip.app.ui.theme.MaisColors
import com.maisagip.app.ui.theme.MaisTheme
import com.maisagip.app.ui.theme.PillShape

enum class GradeKind(val shortLabel: String, val longLabel: String) {
    Extra("Extra", "Extra Class"),
    ClassI("Class I", "Class I"),
    ClassII("Class II", "Class II"),
    Reject("Reject", "Reject"),
    Review("Review", "Review needed"),
    NotGradable("Not gradable", "Not gradable"),
    Unknown("Ungraded", "Ungraded"),
}

val GradeOrder = listOf(GradeKind.Extra, GradeKind.ClassI, GradeKind.ClassII, GradeKind.Reject, GradeKind.Review)

fun GradeKind.needsPullOut(): Boolean = this == GradeKind.Reject || this == GradeKind.Review

fun gradeKindOf(gradeKey: String, review: Boolean = false): GradeKind = when {
    review || gradeKey == "Review" -> GradeKind.Review
    gradeKey == "NotGradable" -> GradeKind.NotGradable
    gradeKey == "ExtraClass" -> GradeKind.Extra
    gradeKey == "ClassI" -> GradeKind.ClassI
    gradeKey == "ClassII" -> GradeKind.ClassII
    gradeKey == "Reject" -> GradeKind.Reject
    else -> GradeKind.Unknown
}

fun GradeKind.icon(): ImageVector = when (this) {
    GradeKind.Extra -> MaisIcons.Extra
    GradeKind.ClassI -> MaisIcons.ClassI
    GradeKind.ClassII -> MaisIcons.ClassII
    GradeKind.Reject -> MaisIcons.Reject
    GradeKind.Review -> MaisIcons.Review
    GradeKind.NotGradable -> MaisIcons.Info
    GradeKind.Unknown -> MaisIcons.Unknown
}

fun MaisColors.tone(kind: GradeKind): GradeTone = when (kind) {
    GradeKind.Extra -> extra
    GradeKind.ClassI -> classI
    GradeKind.ClassII -> classII
    GradeKind.Reject -> reject
    GradeKind.Review -> review
    GradeKind.NotGradable -> unknown
    GradeKind.Unknown -> unknown
}

enum class BadgeSize { Hero, Regular, Compact }

@Composable
fun GradeBadge(
    kind: GradeKind,
    modifier: Modifier = Modifier,
    label: String = kind.longLabel,
    size: BadgeSize = BadgeSize.Regular,
    shimmer: Boolean = false,
    settle: Boolean = false,
) {
    val tone = MaisTheme.colors.tone(kind)
    val reduced = LocalReducedMotion.current
    val scale = remember { Animatable(if (settle && !reduced) 0.85f else 1f) }
    LaunchedEffect(settle) {
        if (settle && !reduced) scale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
    }
    val sheen = remember { Animatable(if (shimmer && !reduced) 0f else 1f) }
    LaunchedEffect(shimmer) {
        if (shimmer && !reduced) sheen.animateTo(1f, tween(900, delayMillis = 300, easing = LinearEasing))
    }
    val gold = MaisTheme.colors.kernel
    val shimmerModifier = if (shimmer && !reduced) Modifier.drawWithContent {
        drawContent()
        val progress = sheen.value
        if (progress in 0.001f..0.999f) {
            val area = this.size
            val x = -area.width * 0.5f + progress * area.width * 2f
            drawRect(
                Brush.linearGradient(
                    listOf(Color.Transparent, gold.copy(alpha = 0.55f), Color.White.copy(alpha = 0.6f), gold.copy(alpha = 0.55f), Color.Transparent),
                    start = Offset(x - area.width * 0.4f, 0f),
                    end = Offset(x + area.width * 0.4f, area.height),
                ),
            )
        }
    } else Modifier
    val spoken = "Grade: $label"
    when (size) {
        BadgeSize.Hero -> Surface(
            color = tone.fill,
            contentColor = HeroInk,
            shape = RoundedCornerShape(24.dp),
            modifier = modifier
                .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
                .then(shimmerModifier)
                .clearAndSetSemantics { contentDescription = spoken },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(kind.icon(), contentDescription = null, modifier = Modifier.size(34.dp))
                Text(label, style = MaterialTheme.typography.displayMedium)
            }
        }
        else -> {
            val compact = size == BadgeSize.Compact
            Surface(
                color = tone.container,
                contentColor = tone.ink,
                shape = PillShape,
                modifier = modifier
                    .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
                    .clearAndSetSemantics { contentDescription = spoken },
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = if (compact) 28.dp else 36.dp)
                        .padding(horizontal = if (compact) 10.dp else 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(kind.icon(), contentDescription = null, modifier = Modifier.size(if (compact) 16.dp else 18.dp))
                    Text(label, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun GradeCountLabel(kind: GradeKind, count: Int, onDark: Boolean, modifier: Modifier = Modifier) {
    val colors = MaisTheme.colors
    val tone = colors.tone(kind)
    val iconTint = if (onDark) tone.fill else tone.ink
    val textColor = if (onDark) colors.onHero else colors.ink
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = "${kind.longLabel} $count" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(kind.icon(), contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
        Text("${kind.shortLabel} $count", style = MaterialTheme.typography.labelMedium, color = textColor)
    }
}
