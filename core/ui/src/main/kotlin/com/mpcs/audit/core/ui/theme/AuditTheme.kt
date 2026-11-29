package com.mpcs.audit.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.mpcs.audit.core.ui.R

/**
 * Bundled Noto Sans Tamil + Noto Sans Latin font stack so mixed Tamil+English lines
 * render stacked conjuncts (ஸ்ரீ, க்ஷ) without glyph clipping (Section 3A.6).
 */
val AuditFontFamily = FontFamily(
    Font(R.font.noto_sans_tamil_regular, FontWeight.Normal),
    Font(R.font.noto_sans_tamil_bold, FontWeight.Bold),
    Font(R.font.noto_sans_regular, FontWeight.Normal),
    Font(R.font.noto_sans_bold, FontWeight.Bold),
)

object AuditPalette {
    val TableHeaderBlue = Color(0xFF0D3B66)
    val TableHeaderText = Color(0xFFFFFFFF)
    val PrimaryBlue = Color(0xFF0E4D8B)
    val SecondaryTeal = Color(0xFF0F766E)
    val StatusPassGreen = Color(0xFF15803D)
    val StatusWarnAmber = Color(0xFF92400E)
    val StatusFailRed = Color(0xFFB91C1C)

    // Soft dairy-sky canvas & crisp tinted surfaces (all foreground pairs keep >= 4.5:1 WCAG AA contrast)
    val SurfaceBackground = Color(0xFFF1F6FB)
    val CardSurface = Color(0xFFFFFFFF)
    val TextPrimary = Color(0xFF0F172A)
    val TextSecondary = Color(0xFF475569)

    // Vibrant section & category accents + matching pastel containers
    val SkyAccent = Color(0xFF0369A1)
    val SkyTint = Color(0xFFE0F2FE)
    val IndigoAccent = Color(0xFF3730A3)
    val IndigoTint = Color(0xFFE0E7FF)
    val PlumAccent = Color(0xFF6B21A8)
    val PlumTint = Color(0xFFF3E8FF)
    val EmeraldTint = Color(0xFFDCFCE7)
    val AmberTint = Color(0xFFFEF3C7)
    val TealTint = Color(0xFFCCFBF1)
    val RoseTint = Color(0xFFFFE4E6)
    val WarmCreamSurface = Color(0xFFFFFBEB)
    val GoldHighlight = Color(0xFFF59E0B)
    val GoldTextOnWhite = Color(0xFF92400E)

    val HeroGradientStart = Color(0xFF0A2E4D)
    val HeroGradientMid = Color(0xFF0E5A8A)
    val HeroGradientEnd = Color(0xFF0F766E)

    fun topBarGradient(): Brush = Brush.horizontalGradient(
        colors = listOf(HeroGradientStart, HeroGradientMid, HeroGradientEnd),
    )

    fun splashGradient(): Brush = Brush.verticalGradient(
        colors = listOf(HeroGradientStart, HeroGradientMid, HeroGradientEnd),
    )
}

private val AuditColorScheme = lightColorScheme(
    primary = AuditPalette.PrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = AuditPalette.SkyTint,
    onPrimaryContainer = AuditPalette.TextPrimary,
    secondary = AuditPalette.SecondaryTeal,
    onSecondary = Color.White,
    secondaryContainer = AuditPalette.TealTint,
    onSecondaryContainer = AuditPalette.TextPrimary,
    tertiary = AuditPalette.StatusWarnAmber,
    onTertiary = Color.White,
    tertiaryContainer = AuditPalette.AmberTint,
    onTertiaryContainer = AuditPalette.TextPrimary,
    background = AuditPalette.SurfaceBackground,
    onBackground = AuditPalette.TextPrimary,
    surface = AuditPalette.CardSurface,
    onSurface = AuditPalette.TextPrimary,
    surfaceVariant = Color(0xFFDCE7F3),
    onSurfaceVariant = AuditPalette.TextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7FAFF),
    surfaceContainer = Color(0xFFEDF4FB),
    surfaceContainerHigh = Color(0xFFE3EEF9),
    surfaceContainerHighest = Color(0xFFD7E6F5),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFFCBD5E1),
    error = AuditPalette.StatusFailRed,
    onError = Color.White,
    errorContainer = AuditPalette.RoseTint,
    onErrorContainer = AuditPalette.StatusFailRed,
)

private val AuditShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

/**
 * Uses 1.35x–1.45x line height across styles to avoid clipping Tamil vowel modifiers and conjuncts.
 */
val AuditTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = AuditFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 29.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = AuditFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = AuditFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = AuditFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = AuditFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = AuditFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = AuditFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 18.sp,
    ),
)

@Composable
fun MilkAuditTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AuditColorScheme,
        typography = AuditTypography,
        shapes = AuditShapes,
        content = content,
    )
}
