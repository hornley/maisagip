package com.maisagip.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maisagip.app.ui.components.AccountsNotice
import com.maisagip.app.ui.components.BrandField
import com.maisagip.app.ui.components.BrandLogo
import com.maisagip.app.ui.components.BrandPillButton
import com.maisagip.app.ui.components.BrandWordmark
import com.maisagip.app.ui.preview.MaisPreviews
import com.maisagip.app.ui.preview.PreviewSurface
import com.maisagip.app.ui.theme.BrandColors
import com.maisagip.app.ui.theme.CabinetGroteskFamily
import com.maisagip.app.ui.theme.SwitzerFamily

private val IdentifierKeyboard = KeyboardOptions(
    capitalization = KeyboardCapitalization.None,
    autoCorrectEnabled = false,
    keyboardType = KeyboardType.Email,
    imeAction = ImeAction.Next,
)

private val PasswordKeyboard = KeyboardOptions(
    capitalization = KeyboardCapitalization.None,
    autoCorrectEnabled = false,
    keyboardType = KeyboardType.Password,
    imeAction = ImeAction.Done,
)

private val NameKeyboard = KeyboardOptions(
    capitalization = KeyboardCapitalization.Words,
    keyboardType = KeyboardType.Text,
    imeAction = ImeAction.Next,
)

@Composable
private fun AuthPage(
    verticalArrangement: Arrangement.Vertical,
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(BrandColors.Paper)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val viewport = maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = viewport)
                .padding(horizontal = 33.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = verticalArrangement,
            content = content,
        )
    }
}

@Composable
private fun AuthHeading(text: String) {
    Text(
        text,
        modifier = Modifier.semantics { heading() },
        color = BrandColors.Ink,
        style = TextStyle(fontFamily = CabinetGroteskFamily, fontWeight = FontWeight.Medium, fontSize = 20.sp),
        textAlign = TextAlign.Center,
    )
}

@Composable
fun LoginScreen(onCreateAccount: () -> Unit, onContinueAsGuest: () -> Unit) {
    var identifier by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var notice by rememberSaveable { mutableStateOf(false) }

    AuthPage(Arrangement.SpaceBetween) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(28.dp))
            BrandWordmark(color = BrandColors.WordmarkOnPaper)
            Spacer(Modifier.height(40.dp))
            BrandLogo(height = 98.dp)
            Spacer(Modifier.height(32.dp))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AuthHeading("Log in or Sign up")
            Spacer(Modifier.height(12.dp))
            BrandField(identifier, { identifier = it }, "Email, mobile number or username", keyboardOptions = IdentifierKeyboard)
            Spacer(Modifier.height(8.dp))
            BrandField(
                password,
                { password = it },
                "Password",
                keyboardOptions = PasswordKeyboard,
                keyboardActions = KeyboardActions(onDone = { notice = true }),
                visualTransformation = PasswordVisualTransformation(),
            )
            Spacer(Modifier.height(12.dp))
            BrandPillButton(
                text = "Log in",
                onClick = { notice = true },
                container = BrandColors.Action,
                content = BrandColors.Ink,
            )
            Spacer(Modifier.height(28.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HorizontalDivider(Modifier.weight(1f), thickness = 1.dp, color = BrandColors.Ink)
                Text(
                    "Or",
                    modifier = Modifier.padding(horizontal = 14.dp),
                    color = BrandColors.Ink,
                    style = TextStyle(fontFamily = SwitzerFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp),
                )
                HorizontalDivider(Modifier.weight(1f), thickness = 1.dp, color = BrandColors.Ink)
            }
            Spacer(Modifier.height(24.dp))
            BrandPillButton(
                text = "Create Account",
                onClick = onCreateAccount,
                container = BrandColors.Soft,
                content = BrandColors.Ink,
                border = BorderStroke(1.dp, BrandColors.SoftBorder),
                modifier = Modifier.padding(horizontal = 10.dp),
            )
            Spacer(Modifier.height(28.dp))
        }
    }

    if (notice) {
        AccountsNotice("Log in", onDismiss = { notice = false }, onContinueAsGuest = onContinueAsGuest)
    }
}

@Composable
fun CreateAccountScreen(onContinueAsGuest: () -> Unit) {
    var firstName by rememberSaveable { mutableStateOf("") }
    var lastName by rememberSaveable { mutableStateOf("") }
    var identifier by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var notice by rememberSaveable { mutableStateOf(false) }

    AuthPage(Arrangement.Top) {
        Spacer(Modifier.height(28.dp))
        BrandWordmark(color = BrandColors.WordmarkOnPaper)
        Spacer(Modifier.height(8.dp))
        BrandLogo(height = 98.dp)
        Spacer(Modifier.height(72.dp))
        AuthHeading("Create Account")
        Spacer(Modifier.height(10.dp))
        BrandField(firstName, { firstName = it }, "First Name", keyboardOptions = NameKeyboard)
        Spacer(Modifier.height(8.dp))
        BrandField(lastName, { lastName = it }, "Last Name", keyboardOptions = NameKeyboard)
        Spacer(Modifier.height(8.dp))
        BrandField(identifier, { identifier = it }, "Email, mobile number or username", keyboardOptions = IdentifierKeyboard)
        Spacer(Modifier.height(8.dp))
        BrandField(
            password,
            { password = it },
            "Password",
            keyboardOptions = PasswordKeyboard,
            keyboardActions = KeyboardActions(onDone = { notice = true }),
            visualTransformation = PasswordVisualTransformation(),
        )
        Spacer(Modifier.height(12.dp))
        BrandPillButton(
            text = "Sign up",
            onClick = { notice = true },
            container = BrandColors.Action,
            content = BrandColors.Ink,
        )
        Spacer(Modifier.height(28.dp))
    }

    if (notice) {
        AccountsNotice("Create account", onDismiss = { notice = false }, onContinueAsGuest = onContinueAsGuest)
    }
}

@MaisPreviews
@Composable
private fun LoginPreview() = PreviewSurface { LoginScreen(onCreateAccount = {}, onContinueAsGuest = {}) }

@MaisPreviews
@Composable
private fun CreateAccountPreview() = PreviewSurface { CreateAccountScreen(onContinueAsGuest = {}) }
