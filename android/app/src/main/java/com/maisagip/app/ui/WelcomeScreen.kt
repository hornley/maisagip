package com.maisagip.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maisagip.app.ui.components.BrandLogo
import com.maisagip.app.ui.components.BrandPillButton
import com.maisagip.app.ui.components.BrandWordmark
import com.maisagip.app.ui.components.isLargeText
import com.maisagip.app.ui.preview.MaisPreviews
import com.maisagip.app.ui.preview.PreviewSurface
import com.maisagip.app.ui.theme.BrandColors
import com.maisagip.app.ui.theme.SwitzerFamily

@Composable
fun WelcomeScreen(
    onLogin: () -> Unit,
    onCreateAccount: () -> Unit,
    onContinueAsGuest: () -> Unit,
) {
    val large = isLargeText()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BrandColors.HeroTop, BrandColors.HeroBottom))),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            val viewport = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = viewport)
                    .padding(horizontal = 42.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(28.dp))
                    BrandWordmark(color = BrandColors.WordmarkOnDark)
                    Spacer(Modifier.height(if (large) 24.dp else 64.dp))
                    BrandLogo(height = if (large) 96.dp else 156.dp, onDark = true)
                    Spacer(Modifier.height(32.dp))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    BrandPillButton(
                        text = "Log in",
                        onClick = onLogin,
                        container = BrandColors.HeroAction,
                        content = BrandColors.OnDark,
                    )
                    Spacer(Modifier.height(14.dp))
                    BrandPillButton(
                        text = "Continue as guest",
                        onClick = onContinueAsGuest,
                        container = Color.Transparent,
                        content = BrandColors.OnDark,
                        border = BorderStroke(1.dp, BrandColors.OnDark),
                    )
                    Spacer(Modifier.height(28.dp))
                    Text(
                        "Don't have an account?",
                        color = BrandColors.OnDark,
                        style = TextStyle(fontFamily = SwitzerFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    BrandPillButton(
                        text = "Create Account",
                        onClick = onCreateAccount,
                        container = BrandColors.OnDark.copy(alpha = 0.25f),
                        content = BrandColors.OnDark,
                        border = BorderStroke(1.dp, BrandColors.OnDark),
                    )
                    Spacer(Modifier.height(28.dp))
                }
            }
        }
    }
}

@MaisPreviews
@Composable
private fun WelcomePreview() = PreviewSurface {
    WelcomeScreen(onLogin = {}, onCreateAccount = {}, onContinueAsGuest = {})
}
