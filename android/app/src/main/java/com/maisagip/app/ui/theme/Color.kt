package com.maisagip.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

val ExtraFill = Color(0xFF3EAE48)
val ClassIFill = Color(0xFFAFCC32)
val ClassIIFill = Color(0xFFFFB300)
val RejectFill = Color(0xFFE53935)
val ReviewFill = Color(0xFFFFB300)
val UnknownFill = Color(0xFF8B8B8B)
val HeroInk = Color(0xFF1E2A14)

@Immutable
data class GradeTone(val fill: Color, val container: Color, val ink: Color)

@Immutable
data class MaisColors(
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val hero: Color,
    val heroDeep: Color,
    val onHero: Color,
    val ink: Color,
    val inkMuted: Color,
    val outline: Color,
    val kernel: Color,
    val kernelDeep: Color,
    val onKernel: Color,
    val kernelSoft: Color,
    val husk: Color,
    val onHusk: Color,
    val huskLeaf: Color,
    val huskLeafDeep: Color,
    val soil: Color,
    val silk: Color,
    val scan: Color,
    val error: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val extra: GradeTone,
    val classI: GradeTone,
    val classII: GradeTone,
    val reject: GradeTone,
    val review: GradeTone,
    val unknown: GradeTone,
    val isDark: Boolean,
)

val LightMaisColors = MaisColors(
    background = Color(0xFFFBF6E9),
    surface = Color(0xFFFFFDF7),
    surfaceHigh = Color(0xFFF3ECD8),
    hero = Color(0xFF1F3A24),
    heroDeep = Color(0xFF132017),
    onHero = Color(0xFFFBF6E9),
    ink = Color(0xFF1E2A14),
    inkMuted = Color(0xFF4D5743),
    outline = Color(0xFFD9CFB2),
    kernel = Color(0xFFF2B705),
    kernelDeep = Color(0xFFC98F00),
    onKernel = Color(0xFF1E2A14),
    kernelSoft = Color(0xFFFCE9A8),
    husk = Color(0xFF2F6B3A),
    onHusk = Color(0xFFFFFFFF),
    huskLeaf = Color(0xFF5FA35A),
    huskLeafDeep = Color(0xFF3C7A3E),
    soil = Color(0xFF7A4E2D),
    silk = Color(0xFFE9D9A6),
    scan = Color(0xFFB8F07A),
    error = Color(0xFFB42318),
    errorContainer = Color(0xFFFDDAD6),
    onErrorContainer = Color(0xFF9E1C12),
    extra = GradeTone(ExtraFill, Color(0xFFDDF2DA), Color(0xFF1F6B2A)),
    classI = GradeTone(ClassIFill, Color(0xFFEEF5C8), Color(0xFF4D5A00)),
    classII = GradeTone(ClassIIFill, Color(0xFFFFEBC2), Color(0xFF8A4B00)),
    reject = GradeTone(RejectFill, Color(0xFFFDDAD6), Color(0xFF9E1C12)),
    review = GradeTone(ReviewFill, Color(0xFFFFE6B8), Color(0xFF7A3E00)),
    unknown = GradeTone(UnknownFill, Color(0xFFF3ECD8), Color(0xFF4D5743)),
    isDark = false,
)

val DarkMaisColors = MaisColors(
    background = Color(0xFF0E1510),
    surface = Color(0xFF16211A),
    surfaceHigh = Color(0xFF1E2B22),
    hero = Color(0xFF132017),
    heroDeep = Color(0xFF0A110C),
    onHero = Color(0xFFF3EEDC),
    ink = Color(0xFFF3EEDC),
    inkMuted = Color(0xFFB8BFA8),
    outline = Color(0xFF34443A),
    kernel = Color(0xFFF5C542),
    kernelDeep = Color(0xFFC99A1E),
    onKernel = Color(0xFF1A1405),
    kernelSoft = Color(0xFF3A3010),
    husk = Color(0xFF8FCB8F),
    onHusk = Color(0xFF0E1510),
    huskLeaf = Color(0xFF5FA35A),
    huskLeafDeep = Color(0xFF3C7A3E),
    soil = Color(0xFFD9A77C),
    silk = Color(0xFF6B5A2E),
    scan = Color(0xFFB8F07A),
    error = Color(0xFFFF8A80),
    errorContainer = Color(0xFF5A1410),
    onErrorContainer = Color(0xFFFFD3CE),
    extra = GradeTone(ExtraFill, Color(0xFF163A20), Color(0xFFBFEFC6)),
    classI = GradeTone(ClassIFill, Color(0xFF33390A), Color(0xFFE8F5A8)),
    classII = GradeTone(ClassIIFill, Color(0xFF40300A), Color(0xFFFFE0A3)),
    reject = GradeTone(RejectFill, Color(0xFF5A1410), Color(0xFFFFD3CE)),
    review = GradeTone(ReviewFill, Color(0xFF3F2A08), Color(0xFFFFD9A0)),
    unknown = GradeTone(UnknownFill, Color(0xFF1E2B22), Color(0xFFB8BFA8)),
    isDark = true,
)
