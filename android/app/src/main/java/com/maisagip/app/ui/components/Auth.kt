package com.maisagip.app.ui.components

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.maisagip.app.R
import com.maisagip.app.ui.theme.BrandColors
import com.maisagip.app.ui.theme.CabinetGroteskFamily
import com.maisagip.app.ui.theme.PillShape
import com.maisagip.app.ui.theme.SwitzerFamily

val AuthRoutes = setOf("landing", "welcome", "login", "signup")

@Composable
fun AuthSystemBarIcons(route: String) {
    val darkIcons = when (route) {
        "landing", "welcome" -> false
        "login", "signup" -> true
        else -> return
    }
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(view, darkIcons) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previousStatus = controller?.isAppearanceLightStatusBars
        val previousNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = darkIcons
        controller?.isAppearanceLightNavigationBars = darkIcons
        onDispose {
            previousStatus?.let { controller.isAppearanceLightStatusBars = it }
            previousNav?.let { controller.isAppearanceLightNavigationBars = it }
        }
    }
}

@Composable
fun BrandWordmark(
    color: Color,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 20.sp,
    fontWeight: FontWeight = FontWeight.Light,
) {
    Text(
        "MAISAGIP",
        modifier = modifier.semantics { contentDescription = "Maisagip" },
        color = color,
        style = TextStyle(
            fontFamily = CabinetGroteskFamily,
            fontWeight = fontWeight,
            fontSize = fontSize,
            letterSpacing = 0.16.em,
        ),
        maxLines = 1,
    )
}

@Composable
fun BrandLogo(height: Dp, modifier: Modifier = Modifier, onDark: Boolean = false) {
    Image(
        painter = painterResource(if (onDark) R.drawable.app_logo_on_dark else R.drawable.app_logo),
        contentDescription = "Maisagip logo",
        contentScale = ContentScale.Fit,
        modifier = modifier.height(height).aspectRatio(if (onDark) 506f / 540f else 518f / 540f),
    )
}

@Composable
fun BrandPillButton(
    text: String,
    onClick: () -> Unit,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    border: BorderStroke? = null,
) {
    Button(
        onClick = onClick,
        shape = PillShape,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
        border = border,
        elevation = null,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Text(
            text,
            style = TextStyle(
                fontFamily = CabinetGroteskFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 17.sp,
                letterSpacing = 0.02.em,
            ),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun BrandField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val textStyle = TextStyle(fontFamily = SwitzerFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, style = textStyle, maxLines = 1) },
        textStyle = textStyle,
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = BrandColors.Field,
            unfocusedContainerColor = BrandColors.Field,
            focusedBorderColor = BrandColors.Action,
            unfocusedBorderColor = BrandColors.FieldBorder,
            focusedTextColor = BrandColors.Ink,
            unfocusedTextColor = BrandColors.Ink,
            cursorColor = BrandColors.Action,
            focusedPlaceholderColor = BrandColors.InkMuted,
            unfocusedPlaceholderColor = BrandColors.InkMuted,
        ),
        modifier = modifier.fillMaxWidth().semantics { contentDescription = placeholder },
    )
}

@Composable
fun AccountsNotice(action: String, onDismiss: () -> Unit, onContinueAsGuest: () -> Unit) {
    val bodyStyle = TextStyle(fontFamily = SwitzerFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp)
    val actionStyle = TextStyle(fontFamily = CabinetGroteskFamily, fontWeight = FontWeight.Medium, fontSize = 16.sp)
    val actionColors = ButtonDefaults.textButtonColors(contentColor = BrandColors.HeroBottom)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BrandColors.Field,
        titleContentColor = BrandColors.Ink,
        textContentColor = BrandColors.Ink,
        title = {
            Text(
                "$action coming later",
                style = TextStyle(fontFamily = CabinetGroteskFamily, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 28.sp),
            )
        },
        text = {
            Text(
                "Online accounts are not set up yet. Continue as a guest to use Maisagip on this device. Your inspections will stay stored locally.",
                style = bodyStyle,
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss, colors = actionColors) { Text("OK", style = actionStyle) }
        },
        dismissButton = {
            TextButton(onClick = { onDismiss(); onContinueAsGuest() }, colors = actionColors) {
                Text("Continue as guest", style = actionStyle)
            }
        },
    )
}
