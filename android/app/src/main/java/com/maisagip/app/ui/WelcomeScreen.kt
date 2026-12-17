package com.maisagip.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.maisagip.app.ui.components.CornEarIllustration
import com.maisagip.app.ui.components.KernelTexture
import com.maisagip.app.ui.components.LightSystemBarIcons
import com.maisagip.app.ui.components.PrimaryButton
import com.maisagip.app.ui.components.QuietButton
import com.maisagip.app.ui.components.SecondaryButton
import com.maisagip.app.ui.components.isLargeText
import com.maisagip.app.ui.preview.MaisPreviews
import com.maisagip.app.ui.preview.PreviewSurface
import com.maisagip.app.ui.theme.LocalReducedMotion
import com.maisagip.app.ui.theme.MaisTheme

@Composable
fun WelcomeScreen(onContinueAsGuest: () -> Unit) {
    var accountAction by remember { mutableStateOf<String?>(null) }
    val colors = MaisTheme.colors
    val reduced = LocalReducedMotion.current
    val copyAlpha = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduced) copyAlpha.animateTo(1f, tween(250, delayMillis = 450)) }
    val large = isLargeText()
    LightSystemBarIcons()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(colors.hero, colors.heroDeep))),
    ) {
        KernelTexture(Modifier.fillMaxWidth().height(260.dp), alpha = 0.2f, reach = 260.dp)
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            val viewport = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = viewport)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("M A I S A G I P", style = MaterialTheme.typography.labelSmall, color = colors.kernel, modifier = Modifier.padding(top = 8.dp))
                CornEarIllustration(
                    contentDescription = "Illustration of a corn ear",
                    modifier = Modifier.size(width = if (large) 120.dp else 180.dp, height = if (large) 160.dp else 240.dp),
                    popIn = true,
                )
                Column(
                    modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = copyAlpha.value },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        "Grade every ear. Keep every record on this phone.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onHero.copy(alpha = 0.82f),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton("Continue as guest", onContinueAsGuest, Modifier.fillMaxWidth())
                    SecondaryButton("Log in", { accountAction = "Log in" }, Modifier.fillMaxWidth(), color = colors.onHero)
                    QuietButton("Create account", { accountAction = "Create account" }, Modifier.fillMaxWidth(), color = colors.onHero)
                }
            }
        }
    }

    accountAction?.let { action ->
        AlertDialog(
            onDismissRequest = { accountAction = null },
            title = { Text("$action coming later") },
            text = { Text("Online accounts are not set up yet. Continue as a guest to use Maisagip on this device. Your inspections will stay stored locally.") },
            confirmButton = {
                TextButton(onClick = { accountAction = null }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { accountAction = null; onContinueAsGuest() }) { Text("Continue as guest") }
            },
        )
    }
}

@MaisPreviews
@Composable
private fun WelcomePreview() = PreviewSurface { WelcomeScreen(onContinueAsGuest = {}) }
