package com.maisagip.app.ui.components

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maisagip.app.ui.icons.MaisIcons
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

@Composable
private fun RowScope.NavTab(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val colors = MaisTheme.colors
    val pill by animateColorAsState(if (selected) colors.kernel else Color.Transparent, maisTween(), label = "pill")
    val tint by animateColorAsState(if (selected) colors.onKernel else colors.inkMuted, maisTween(), label = "tint")
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 64.dp)
            .semantics {
                this.selected = selected
                role = Role.Tab
            },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            modifier = Modifier.padding(vertical = 8.dp),
        ) {
            Surface(color = pill, contentColor = tint, shape = PillShape, modifier = Modifier.width(64.dp).heightIn(min = 32.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, modifier = Modifier.padding(4.dp).size(24.dp))
                }
            }
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) colors.ink else colors.inkMuted,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun BrandNavBar(
    selectedRoute: String,
    onSelect: (String) -> Unit,
    onInspect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaisTheme.colors
    Box(modifier.fillMaxWidth()) {
        Surface(
            color = colors.surfaceHigh,
            shadowElevation = if (colors.isDark) 0.dp else 3.dp,
            modifier = Modifier.matchParentSize().padding(top = 16.dp),
        ) {}
        Row(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            NavTab("Harvest", MaisIcons.Harvest, selectedRoute == "harvest") { onSelect("harvest") }
            Column(
                modifier = Modifier.weight(1f).padding(bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    onClick = onInspect,
                    shape = CircleShape,
                    color = colors.kernel,
                    contentColor = colors.onKernel,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .size(64.dp)
                        .semantics { role = Role.Button },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(MaisIcons.Camera, contentDescription = "Inspect corn", modifier = Modifier.size(28.dp))
                    }
                }
                Text("Inspect", style = MaterialTheme.typography.labelMedium, color = colors.ink, maxLines = 1)
            }
            NavTab("History", MaisIcons.History, selectedRoute == "history") { onSelect("history") }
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
