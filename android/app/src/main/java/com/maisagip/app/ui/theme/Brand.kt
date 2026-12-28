package com.maisagip.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.maisagip.app.R

object BrandColors {
    val Landing = Color(0xFF214B21)
    val HeroTop = Color(0xFF8E8E36)
    val HeroBottom = Color(0xFF24481A)
    val OnDark = Color(0xFFFFFFFF)
    val WordmarkOnDark = Color(0xFFE9F2C4)
    val HeroAction = Color(0xFF2F8A22)
    val Paper = Color(0xFFF2F2F2)
    val Ink = Color(0xFF111111)
    val InkMuted = Color(0xFF6B6B6B)
    val WordmarkOnPaper = Color(0xFF4F7F4F)
    val Action = Color(0xFF409A34)
    val Field = Color(0xFFFFFFFF)
    val FieldBorder = Color(0xFFB5B5B5)
    val Soft = Color(0xFFCBD3CB)
    val SoftBorder = Color(0xFF333333)
}

@OptIn(ExperimentalTextApi::class)
private fun cabinetGrotesk(weight: Int) = Font(
    R.font.cabinet_grotesk_variable,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

@OptIn(ExperimentalTextApi::class)
private fun switzer(weight: Int) = Font(
    R.font.switzer_variable,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val CabinetGroteskFamily = FontFamily(cabinetGrotesk(300), cabinetGrotesk(400), cabinetGrotesk(500), cabinetGrotesk(700))
val SwitzerFamily = FontFamily(switzer(400), switzer(500))
