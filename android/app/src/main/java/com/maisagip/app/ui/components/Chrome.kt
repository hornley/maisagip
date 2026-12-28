package com.maisagip.app.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.maisagip.app.ui.icons.MaisIcons
import com.maisagip.app.ui.theme.LocalReducedMotion
import com.maisagip.app.ui.theme.MaisTheme
import com.maisagip.app.ui.theme.PillShape
import com.maisagip.app.ui.theme.maisSpring
import com.maisagip.app.ui.theme.maisTween
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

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
    leading: (@Composable () -> Unit)? = null,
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
        leading?.invoke()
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

private data class NavItem(val route: String, val label: String, val icon: ImageVector)

private val NavItems = listOf(
    NavItem("harvest", "Harvest", MaisIcons.Harvest),
    NavItem("camera", "Inspect", MaisIcons.Camera),
    NavItem("history", "History", MaisIcons.History),
)

@Composable
private fun NavIndicator(selectedIndex: Int, count: Int, modifier: Modifier = Modifier) {
    val colors = MaisTheme.colors
    val reduced = LocalReducedMotion.current
    val lead = remember { Animatable(selectedIndex.toFloat()) }
    val trail = remember { Animatable(selectedIndex.toFloat()) }
    LaunchedEffect(selectedIndex, reduced) {
        val target = selectedIndex.toFloat()
        if (reduced) {
            lead.snapTo(target)
            trail.snapTo(target)
        } else {
            launch { lead.animateTo(target, spring(dampingRatio = 0.78f, stiffness = 520f)) }
            launch { trail.animateTo(target, spring(dampingRatio = 0.82f, stiffness = 260f)) }
        }
    }
    Box(
        modifier
            .layout { measurable, constraints ->
                val tab = constraints.maxWidth / count.toFloat()
                val height = constraints.maxHeight
                val from = min(lead.value, trail.value)
                val to = max(lead.value, trail.value)
                val base = min(tab - 4.dp.toPx(), height.toFloat()).coerceAtLeast(0f)
                val width = (base + (to - from) * tab).roundToInt()
                val placeable = measurable.measure(Constraints.fixed(width, height))
                layout(constraints.maxWidth, height) {
                    placeable.placeRelative((from * tab + (tab - base) / 2f).roundToInt(), 0)
                }
            }
            .shadow(elevation = 12.dp, shape = PillShape, ambientColor = colors.kernelDeep, spotColor = colors.kernelDeep)
            .background(colors.kernel)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.32f), Color.Transparent, colors.kernelDeep.copy(alpha = 0.3f))))
            .border(1.dp, Color.White.copy(alpha = 0.45f), PillShape),
    )
}

@Composable
private fun RowScope.NavTab(item: NavItem, selected: Boolean, onClick: () -> Unit) {
    val colors = MaisTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val halo by animateFloatAsState(
        when {
            selected -> 0f
            pressed -> 1f
            hovered -> 0.6f
            else -> 0f
        },
        maisTween(),
        label = "navHalo",
    )
    val scale by animateFloatAsState(
        when {
            pressed -> 0.9f
            hovered && !selected -> 1.06f
            else -> 1f
        },
        maisSpring(dampingRatio = 0.6f),
        label = "navScale",
    )
    val lift by animateDpAsState(if (hovered && !pressed && !selected) (-3).dp else 0.dp, maisSpring(dampingRatio = 0.6f), label = "navLift")
    val iconScale by animateFloatAsState(if (selected) 1.12f else 1f, maisSpring(dampingRatio = 0.45f), label = "navIcon")
    val tint by animateColorAsState(
        when {
            selected -> colors.onKernel
            hovered || pressed -> colors.ink
            else -> colors.inkMuted
        },
        maisTween(),
        label = "navTint",
    )
    val haloColor = colors.ink
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 76.dp)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = if (item.route == "camera") Role.Button else Role.Tab,
                onClick = onClick,
            )
            .semantics { this.selected = selected }
            .drawBehind {
                if (halo > 0f) {
                    val radius = min(size.width - 4.dp.toPx(), size.height) / 2f
                    drawCircle(haloColor.copy(alpha = 0.13f * halo), radius * (0.72f + 0.28f * halo))
                }
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = lift.toPx()
            }
            .padding(vertical = 10.dp),
    ) {
        Icon(
            item.icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .size(26.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
        )
        Text(
            item.label,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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
    val selectedIndex = NavItems.indexOfFirst { it.route == selectedRoute }.coerceAtLeast(0)
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
    ) {
        GlassPane(backdrop, PillShape, Modifier.matchParentSize().padding(vertical = 6.dp))
        Box(Modifier.padding(horizontal = 6.dp)) {
            NavIndicator(selectedIndex, NavItems.size, Modifier.matchParentSize())
            Row(verticalAlignment = Alignment.CenterVertically) {
                NavItems.forEachIndexed { index, item ->
                    NavTab(item, selected = index == selectedIndex) {
                        if (item.route == "camera") onInspect() else onSelect(item.route)
                    }
                }
            }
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
