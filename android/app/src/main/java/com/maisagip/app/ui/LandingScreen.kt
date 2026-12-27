package com.maisagip.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maisagip.app.ui.components.BrandLogo
import com.maisagip.app.ui.components.BrandWordmark
import com.maisagip.app.ui.preview.MaisPreviews
import com.maisagip.app.ui.preview.PreviewSurface
import com.maisagip.app.ui.theme.BrandColors
import kotlinx.coroutines.delay

private const val LANDING_MILLIS = 1600L

@Composable
fun LandingScreen(onFinished: () -> Unit) {
    val finish by rememberUpdatedState(onFinished)
    LaunchedEffect(Unit) {
        delay(LANDING_MILLIS)
        finish()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandColors.Landing)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = BiasAlignment(0f, -0.14f),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BrandLogo(height = 150.dp, onDark = true)
            Spacer(Modifier.height(20.dp))
            BrandWordmark(color = BrandColors.WordmarkOnDark, fontSize = 24.sp, fontWeight = FontWeight.Normal)
        }
    }
}

@MaisPreviews
@Composable
private fun LandingPreview() = PreviewSurface { LandingScreen(onFinished = {}) }
