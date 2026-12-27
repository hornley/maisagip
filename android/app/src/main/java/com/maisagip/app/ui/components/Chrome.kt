package com.maisagip.app.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maisagip.app.ui.icons.MaisIcons
import com.maisagip.app.ui.theme.LocalReducedMotion
import com.maisagip.app.ui.theme.MaisMotion
import com.maisagip.app.ui.theme.MaisTheme
import com.maisagip.app.ui.theme.PillShape
import com.maisagip.app.ui.theme.maisTween

@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    container: Color = MaisTheme.colors.surfaceHigh,
    content: Color = MaisTheme.colors.ink,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = container,
        contentColor = if (enabled) content else content.copy(alpha = 0.4f),
        modifier = modifier.size(48.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
fun BrandTopBar(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = MaisTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .heightIn(min = 72.dp)
            .padding(start = if (onBack != null) 12.dp else 20.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (onBack != null) RoundIconButton(MaisIcons.Back, "Back", onBack)
        Column(Modifier.weight(1f)) {
            if (eyebrow != null) {
                Text(eyebrow, style = MaterialTheme.typography.bodyMedium, color = colors.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                title,
                style = if (onBack != null) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                color = colors.ink,
                modifier = Modifier.semantics { heading() },
            )
        }
        actions()
    }
}

private val GlassBlurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Stable
class GlassBackdrop internal constructor(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
}

@Composable
fun rememberGlassBackdrop(): GlassBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdrop(layer) }
}

fun Modifier.glassBackdropSource(backdrop: GlassBackdrop, enabled: Boolean): Modifier =
    if (!enabled || !GlassBlurSupported) {
        this
    } else {
        this
            .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
            .drawWithContent {
                backdrop.layer.record { this@drawWithContent.drawContent() }
                drawLayer(backdrop.layer)
            }
    }

@Composable
private fun <T> maisSpring(): FiniteAnimationSpec<T> =
    if (LocalReducedMotion.current) snap() else spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)

@Composable
private fun GlassPane(backdrop: GlassBackdrop?, shape: Shape, modifier: Modifier = Modifier) {
    val colors = MaisTheme.colors
    val blur = backdrop != null && GlassBlurSupported
    val tint = if (colors.isDark) colors.surfaceHigh else colors.surface
    val tintAlpha = when {
        !blur -> 0.94f
        colors.isDark -> 0.62f
        else -> 0.58f
    }
    val sheen = Color.White.copy(alpha = if (colors.isDark) 0.07f else 0.4f)
    val edge = if (colors.isDark) {
        listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.05f))
    } else {
        listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.3f))
    }
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier.shadow(
            elevation = 20.dp,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.2f),
            spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.55f else 0.24f),
        ),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .onGloballyPositioned { origin = it.positionInRoot() }
                .graphicsLayer {
                    this.shape = shape
                    clip = true
                    if (blur) renderEffect = BlurEffect(26.dp.toPx(), 26.dp.toPx(), TileMode.Clamp)
                }
                .drawBehind {
                    drawRect(colors.background)
                    val source = backdrop?.takeIf { blur }
                    if (source != null) {
                        translate(source.origin.x - origin.x, source.origin.y - origin.y) {
                            drawLayer(source.layer)
                        }
                    }
                },
        )
        Box(
            Modifier
                .matchParentSize()
                .clip(shape)
                .background(tint.copy(alpha = tintAlpha))
                .background(Brush.verticalGradient(listOf(sheen, Color.Transparent)))
                .border(1.dp, Brush.verticalGradient(edge), shape),
        )
    }
}

@Composable
private fun RowScope.GlassNavTab(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val colors = MaisTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val engaged = hovered || pressed
    val pillWidth by animateDpAsState(
        when {
            selected -> 60.dp
            engaged -> 52.dp
            else -> 28.dp
        },
        maisSpring(),
        label = "pillWidth",
    )
    val pillColor by animateColorAsState(
        when {
            selected -> colors.kernel
            pressed -> colors.ink.copy(alpha = 0.12f)
            hovered -> colors.ink.copy(alpha = 0.07f)
            else -> colors.ink.copy(alpha = 0f)
        },
        maisTween(MaisMotion.QUICK),
        label = "pillColor",
    )
    val iconScale by animateFloatAsState(
        when {
            pressed -> 0.86f
            hovered && !selected -> 1.14f
            else -> 1f
        },
        maisSpring(),
        label = "iconScale",
    )
    val lift by animateDpAsState(if (hovered && !pressed) (-3).dp else 0.dp, maisSpring(), label = "lift")
    val tint by animateColorAsState(
        when {
            selected -> colors.onKernel
            engaged -> colors.ink
            else -> colors.inkMuted
        },
        maisTween(MaisMotion.QUICK),
        label = "tint",
    )
    val labelColor by animateColorAsState(if (selected || engaged) colors.ink else colors.inkMuted, maisTween(MaisMotion.QUICK), label = "label")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 64.dp)
            .clip(MaterialTheme.shapes.large)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(vertical = 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .graphicsLayer { translationY = lift.toPx() }
                .width(64.dp)
                .height(32.dp),
        ) {
            Box(Modifier.width(pillWidth).height(32.dp).background(pillColor, PillShape))
            Icon(
                icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    },
            )
        }
        Text(
            label,
            style = if (selected) MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.labelMedium,
            color = labelColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun RowScope.GlassInspectButton(onInspect: () -> Unit) {
    val colors = MaisTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        when {
            pressed -> 0.9f
            hovered -> 1.08f
            else -> 1f
        },
        maisSpring(),
        label = "inspectScale",
    )
    val glow by animateFloatAsState(if (hovered || pressed) 1f else 0f, maisTween(), label = "inspectGlow")
    val tilt by animateFloatAsState(if (hovered && !pressed) -12f else 0f, maisSpring(), label = "inspectTilt")
    val raise = 22.dp
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .weight(1f)
            .padding(bottom = 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val shift = raise.roundToPx()
                    layout(placeable.width, placeable.height - shift) { placeable.place(0, -shift) }
                }
                .size(60.dp),
        ) {
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val ring = 1f + 0.3f * glow
                        scaleX = ring
                        scaleY = ring
                        alpha = glow
                    }
                    .background(colors.kernel.copy(alpha = 0.3f), CircleShape),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .shadow(elevation = 10.dp, shape = CircleShape, ambientColor = colors.kernelDeep, spotColor = colors.kernelDeep)
                    .clip(CircleShape)
                    .background(colors.kernel)
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent, colors.kernelDeep.copy(alpha = 0.35f))))
                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                    .hoverable(interaction)
                    .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onInspect),
            ) {
                Icon(
                    MaisIcons.Camera,
                    contentDescription = "Inspect corn",
                    tint = colors.onKernel,
                    modifier = Modifier
                        .size(28.dp)
                        .graphicsLayer { rotationZ = tilt },
                )
            }
        }
        Text("Inspect", style = MaterialTheme.typography.labelMedium, color = colors.ink, maxLines = 1)
    }
}

@Composable
fun BrandNavBar(
    selectedRoute: String,
    onSelect: (String) -> Unit,
    onInspect: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: GlassBackdrop? = null,
) {
    val shape = RoundedCornerShape(32.dp)
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 12.dp),
    ) {
        GlassPane(backdrop, shape, Modifier.matchParentSize())
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            GlassNavTab("Harvest", MaisIcons.Harvest, selectedRoute == "harvest") { onSelect("harvest") }
            GlassInspectButton(onInspect)
            GlassNavTab("History", MaisIcons.History, selectedRoute == "history") { onSelect("history") }
        }
    }
}

@Composable
fun BottomActionBar(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = MaisTheme.colors
    Surface(color = colors.background, modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            content()
        }
    }
}

@Composable
fun VerticalGap(height: Int) = Spacer(Modifier.size(height.dp))

@Composable
fun LightSystemBarIcons() {
    val view = androidx.compose.ui.platform.LocalView.current
    if (view.isInEditMode) return
    androidx.compose.runtime.DisposableEffect(view) {
        val window = (view.context as? android.app.Activity)?.window
        val controller = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        val previousStatus = controller?.isAppearanceLightStatusBars
        val previousNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            previousStatus?.let { controller.isAppearanceLightStatusBars = it }
            previousNav?.let { controller.isAppearanceLightNavigationBars = it }
        }
    }
}
