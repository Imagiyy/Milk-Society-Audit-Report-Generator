package com.mpcs.audit.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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

object AuditPalette {
    val TableHeaderBlue = Color(0xFF0D3B66)
    val TableHeaderText = Color(0xFFFFFFFF)
    val PrimaryBlue = Color(0xFF155E75)
    val SecondaryTeal = Color(0xFF0F766E)
    val StatusPassGreen = Color(0xFF15803D)
    val StatusWarnAmber = Color(0xFF92400E)
    val StatusFailRed = Color(0xFFB91C1C)
    val SurfaceBackground = Color(0xFFF8FAFC)
    val CardSurface = Color(0xFFFFFFFF)
    val TextPrimary = Color(0xFF0F172A)
    val TextSecondary = Color(0xFF475569)
}

private val AuditColorScheme = lightColorScheme(
    primary = AuditPalette.PrimaryBlue,
    onPrimary = Color.White,
    secondary = AuditPalette.SecondaryTeal,
    onSecondary = Color.White,
    background = AuditPalette.SurfaceBackground,
    onBackground = AuditPalette.TextPrimary,
    surface = AuditPalette.CardSurface,
    onSurface = AuditPalette.TextPrimary,
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = AuditPalette.TextSecondary,
    error = AuditPalette.StatusFailRed,
    onError = Color.White,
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
        content = content,
    )
}

