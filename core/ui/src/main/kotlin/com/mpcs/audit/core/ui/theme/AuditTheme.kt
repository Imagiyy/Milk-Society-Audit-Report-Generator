package com.mpcs.audit.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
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

/**
 * Japanese Color Book (Sanzo Wada — *A Dictionary of Color Combinations*) 3-Color System:
 *
 *  1. 60% Ground (Shironeri / Warm Washi Cream): `#FAF7F0`, elevated cards `#FFFFFF`, warm border `#E2DCD0`.
 *  2. 30% Structural Primary (Ai-iro / Deep Japanese Indigo): `#1B365D`, dark Kachi-iro `#122643`, soft wash `#E9EFF7`.
 *  3. 10% Focal Accent & Pointers (Shu-iro / Vermilion-Persimmon): `#B03F24`, soft wash `#FBECE8`.
 *
 * Semantic check statuses use muted traditional pigments (Tokiwa Green `#1A5E43`, Kitsune Amber `#8A510A`, Enji Red `#A3262A`)
 * strictly inside audit validation badges so they never compete with UI hierarchy. Every pair maintains >= 4.5:1 WCAG AA.
 */
object AuditPalette {
    // 1. 60% Shironeri (Warm Washi Paper) & Sumi Ink neutrals
    val SurfaceBackground = Color(0xFFFAF7F0)
    val SubHeaderSurface = Color(0xFFF3EFE6)
    val CardSurface = Color(0xFFFFFFFF)
    val CardBorderWarm = Color(0xFFE2DCD0)
    val TextPrimary = Color(0xFF1B212A)
    val TextSecondary = Color(0xFF4A5462)

    // 2. 30% Ai-iro (Deep Japanese Indigo) structural colors
    val TableHeaderBlue = Color(0xFF122643)
    val TableHeaderText = Color(0xFFFFFFFF)
    val PrimaryBlue = Color(0xFF1B365D)
    val IndigoAccent = Color(0xFF1B365D)
    val IndigoTint = Color(0xFFE9EFF7)
    val SkyAccent = Color(0xFF234678)
    val SkyTint = Color(0xFFE9EFF7)

    // 3. 10% Shu-iro (Persimmon-Vermilion) focal accents & interactive pointers
    val SecondaryTeal = Color(0xFFB03F24)   // Mapped to Shu-iro for strict 3-color harmony
    val TealTint = Color(0xFFFBECE8)
    val PlumAccent = Color(0xFFB03F24)      // Aliased to Shu-iro (no extra rainbow hue)
    val PlumTint = Color(0xFFFBECE8)
    val WarmCreamSurface = Color(0xFFFAF1DE)
    val GoldHighlight = Color(0xFFD49B35)   // Warm Kinari/Ukon highlight (subtle warm brass)
    val GoldTextOnWhite = Color(0xFF8A510A)

    // Semantic validation statuses ONLY (PASS / WARNING / FAIL)
    val StatusPassGreen = Color(0xFF1A5E43)
    val EmeraldTint = Color(0xFFE5F3EC)
    val StatusWarnAmber = Color(0xFF8A510A)
    val AmberTint = Color(0xFFFAF1DE)
    val StatusFailRed = Color(0xFFA3262A)
    val RoseTint = Color(0xFFFCE8E8)

    val HeroGradientStart = Color(0xFF122643)
    val HeroGradientMid = Color(0xFF1B365D)
    val HeroGradientEnd = Color(0xFF234678)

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
    primaryContainer = AuditPalette.IndigoTint,
    onPrimaryContainer = AuditPalette.TextPrimary,
    secondary = AuditPalette.SecondaryTeal, // Shu-iro vermilion-persimmon (10% focal accent)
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
    surfaceVariant = Color(0xFFEDE8DC),
    onSurfaceVariant = AuditPalette.TextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8F4EC),
    surfaceContainer = Color(0xFFF3EFE6),
    surfaceContainerHigh = Color(0xFFECE6DA),
    surfaceContainerHighest = Color(0xFFE5DEC9),
    outline = Color(0xFF6B7280),
    outlineVariant = AuditPalette.CardBorderWarm,
    error = AuditPalette.StatusFailRed,
    onError = Color.White,
    errorContainer = AuditPalette.RoseTint,
    onErrorContainer = AuditPalette.StatusFailRed,
)

private val AuditShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
)

/**
 * Full Material 3 type scale locked to [AuditFontFamily] with generous 1.38x–1.45x line height
 * so Tamil conjuncts and 200% system font scaling never clip.
 */
val AuditTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = AuditFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 36.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = AuditFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 31.sp,
    ),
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
    titleSmall = TextStyle(
        fontFamily = AuditFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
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
    labelSmall = TextStyle(
        fontFamily = AuditFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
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
