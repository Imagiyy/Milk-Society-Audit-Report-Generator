package com.mpcs.audit.desktop

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.SourceScreen
import com.mpcs.audit.core.model.format.CurrencyStyle
import com.mpcs.audit.core.model.format.IndianNumberFormatter
import com.mpcs.audit.core.model.format.NegativeStyle
import com.mpcs.audit.core.model.types.Money

/**
 * Sanzo Wada Japanese Color Book 3-Color System (60 / 30 / 10):
 *  - 60% Shironeri Washi Paper: #FAF7F0 canvas, #FFFFFF card, #E2DCD0 border, #1B212A Sumi ink
 *  - 30% Ai-iro Deep Indigo:    #1B365D primary, #122643 dark, #E9EFF7 wash
 *  - 10% Shu-iro Vermilion:     #B03F24 focal accent/pointers/CTAs, #FBECE8 wash
 */
object DesktopPalette {
    // 60% Shironeri & Sumi neutrals
    val SkySurface = Color(0xFFFAF7F0)      // Shironeri warm washi canvas
    val SubBarSurface = Color(0xFFF3EFE6)   // Slightly darker washi sub-bar
    val CardSurface = Color(0xFFFFFFFF)
    val BorderSoft = Color(0xFFE2DCD0)
    val TextPrimary = Color(0xFF1B212A)
    val TextSecondary = Color(0xFF4A5462)

    // 30% Ai-iro Japanese Indigo
    val DeepNavy = Color(0xFF1B365D)
    val DeepNavyDark = Color(0xFF122643)
    val DeepNavyMid = Color(0xFF234678)
    val IndigoWash = Color(0xFFE9EFF7)

    // 10% Shu-iro Persimmon-Vermilion focal accent
    val TealAccent = Color(0xFFB03F24)      // Focal accent alias (Shu-iro)
    val EmeraldTint = Color(0xFFFBECE8)     // Soft Shu-iro tint

    // Semantic validation statuses ONLY
    val StatusPassGreen = Color(0xFF1A5E43)
    val StatusPassBg = Color(0xFFE5F3EC)
    val StatusWarnAmber = Color(0xFF8A510A)
    val StatusWarnBg = Color(0xFFFAF1DE)
    val StatusFailRed = Color(0xFFA3262A)
    val StatusFailBg = Color(0xFFFCE8E8)

    val GoldBadge = Color(0xFFD49B35)

    fun splashGradient() = Brush.verticalGradient(
        listOf(DeepNavyDark, DeepNavy, DeepNavyMid)
    )

    fun headerGradient() = Brush.horizontalGradient(
        listOf(DeepNavyDark, DeepNavy, DeepNavyMid)
    )
}

private val DesktopColorScheme = lightColorScheme(
    primary = DesktopPalette.DeepNavy,
    onPrimary = Color.White,
    primaryContainer = DesktopPalette.IndigoWash,
    onPrimaryContainer = DesktopPalette.TextPrimary,
    secondary = DesktopPalette.TealAccent,
    onSecondary = Color.White,
    secondaryContainer = DesktopPalette.EmeraldTint,
    onSecondaryContainer = DesktopPalette.TextPrimary,
    background = DesktopPalette.SkySurface,
    onBackground = DesktopPalette.TextPrimary,
    surface = DesktopPalette.CardSurface,
    onSurface = DesktopPalette.TextPrimary,
    surfaceVariant = DesktopPalette.SubBarSurface,
    onSurfaceVariant = DesktopPalette.TextSecondary,
    outline = Color(0xFF6B7280),
    outlineVariant = DesktopPalette.BorderSoft,
    error = DesktopPalette.StatusFailRed,
    errorContainer = DesktopPalette.StatusFailBg,
)

private val DesktopShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
)

private val NotoFontFamily: FontFamily by lazy {
    runCatching {
        FontFamily(
            Font(resource = "noto_sans_tamil_regular.ttf", weight = FontWeight.Normal),
            Font(resource = "noto_sans_tamil_bold.ttf", weight = FontWeight.Bold),
            Font(resource = "noto_sans_regular.ttf", weight = FontWeight.Normal),
            Font(resource = "noto_sans_bold.ttf", weight = FontWeight.Bold),
        )
    }.getOrDefault(FontFamily.SansSerif)
}

private val DesktopTypography: Typography by lazy {
    val base = Typography()
    val ff = NotoFontFamily
    Typography(
        displaySmall = base.displaySmall.copy(fontFamily = ff, lineHeight = 36.sp),
        headlineSmall = base.headlineSmall.copy(fontFamily = ff, lineHeight = 31.sp),
        titleLarge = base.titleLarge.copy(fontFamily = ff, fontSize = 20.sp, lineHeight = 28.sp),
        titleMedium = base.titleMedium.copy(fontFamily = ff, fontSize = 16.sp, lineHeight = 23.sp),
        titleSmall = base.titleSmall.copy(fontFamily = ff, fontSize = 14.sp, lineHeight = 20.sp),
        bodyLarge = base.bodyLarge.copy(fontFamily = ff, fontSize = 15.sp, lineHeight = 22.sp),
        bodyMedium = base.bodyMedium.copy(fontFamily = ff, fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = base.bodySmall.copy(fontFamily = ff, fontSize = 12.sp, lineHeight = 18.sp),
        labelLarge = base.labelLarge.copy(fontFamily = ff, fontSize = 14.sp, lineHeight = 20.sp),
        labelMedium = base.labelMedium.copy(fontFamily = ff, fontSize = 12.sp, lineHeight = 17.sp),
        labelSmall = base.labelSmall.copy(fontFamily = ff, fontSize = 11.sp, lineHeight = 16.sp),
    )
}

@Composable
fun DesktopAuditTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DesktopColorScheme,
        typography = DesktopTypography,
        shapes = DesktopShapes,
        content = content,
    )
}

enum class DesktopNavPhase(val labelEn: String, val labelTa: String) {
    SETUP("1. Setup", "1. தொடக்கம்"),
    LEDGERS("2. Daily Ledgers", "2. அன்றாட ஏடுகள்"),
    SCHEDULES("3. Schedules & Stock", "3. அட்டவணை & சரக்கு"),
    VERIFY("4. Verify & Export", "4. சரிபார்ப்பு & ஏற்றுமதி"),
    SYSTEM("System & Backup", "அமைப்புகள்");

    fun label(lang: AppLanguage): String = bi(labelEn, labelTa, lang)
}

enum class DesktopNavRoute(
    val stepIndex: Int,
    val phase: DesktopNavPhase,
    val titleEn: String,
    val titleTa: String,
    val guideEn: String,
    val guideTa: String,
    val postsToEn: String,
    val postsToTa: String,
) {
    SOCIETIES(
        1, DesktopNavPhase.SETUP,
        "Societies & Years", "சங்கங்கள் & ஆண்டுகள்",
        "Create a society once or import a .msar backup from Android, then select or create an Audit Year.",
        "சங்கத்தை உருவாக்கவும் அல்லது Android .msar காப்பை ஏற்றவும்; பின் நிதி ஆண்டைத் தேர்ந்தெடுக்கவும்.",
        "Unlocks the active society and financial year across all screens; Closed years carry forward prior Balance Sheet lines.",
        "செயலில் உள்ள சங்கம் மற்றும் ஆண்டை திறக்கும்; மூடிய ஆண்டுகள் அடுத்த ஆண்டிற்கு முன்னெடுத்துச் செல்லப்படும்.",
    ),
    OPENING(
        2, DesktopNavPhase.SETUP,
        "Opening Balances", "தொடக்க இருப்பு",
        "Enter Cash, Bank, Share Capital, Undivided Profit/Loss, and Schedule Opening Balances.",
        "ரொக்கம், வங்கி, பங்கு மூலதனம், பிரிக்கப்படாத லாபம் மற்றும் அட்டவணை தொடக்க இருப்புகளை உள்ளிடவும்.",
        "Drives Opening Cash in R&C/Day Book, Opening Bank, Col A of Schedules 4–7, and Check #1 Opening Balance check.",
        "வரவு-செலவு தொடக்க ரொக்கம், வங்கி, அட்டவணை 4–7 நெடுவரிசை A மற்றும் சரிபார்ப்பு #1-க்கு செல்லும்.",
    ),
    MILK(
        3, DesktopNavPhase.LEDGERS,
        "Milk Data", "பால் தரவு",
        "Record annual Milk Purchases and Milk Sales (Local, Union Cow/Buffalo, Staff Free, Other).",
        "ஆண்டு பால் கொள்முதல் மற்றும் விற்பனை (உள்ளூர், ஒன்றியம், இலவசம்) விவரங்களைப் பதிவு செய்யவும்.",
        "Purchases flow to Trading & Sch 4 Creditors; Local Sales auto-post to Cash Day Book; Union Sales flow to Union Section 2.",
        "கொள்முதல் வியாபாரக் கணக்கிற்கும், உள்ளூர் விற்பனை நாள் புத்தகத்திற்கும், ஒன்றிய விற்பனை ஒன்றியப் பிரிவிற்கும் செல்லும்.",
    ),
    DAYBOOK(
        4, DesktopNavPhase.LEDGERS,
        "Day Book", "நாள் புத்தகம்",
        "Enter Cash Receipts and Payments. Press Enter or click Save to add entries quickly.",
        "ரொக்க வரவு மற்றும் செலவுகளை உள்ளிடவும். Enter அழுத்தி உடனடியாக சேமிக்கலாம்.",
        "Posts simultaneously to R&C Receipts/Charges and the corresponding Schedule columns (Sch 1A, 2A, 3A, 4B/C, 5B/C, 6C, 7C).",
        "வரவு-செலவு அறிக்கைக்கும் தொடர்புடைய அட்டவணைகளுக்கும் (1A, 2A, 3A, 4B/C, 5B/C, 6C, 7C) தானாக பதிவாகும்.",
    ),
    BANK(
        5, DesktopNavPhase.LEDGERS,
        "Bank", "வங்கி",
        "Record Bank Debits (withdrawals, charges) and Credits (Union bill receipts, cash deposits).",
        "வங்கி பற்று (பணம் எடுத்தல், கட்டணம்) மற்றும் வரவு (ஒன்றிய பில் வரவு, வைப்பு) பதிவுகளைச் சேர்க்கவும்.",
        "Contra Cash Withdrawals/Deposits sync automatically with Cash Day Book; Union Bill Credit reconciles Check #5.",
        "பணம் எடுப்பு/வைப்பு ரொக்க ஏட்டுடன் பொருந்தும்; ஒன்றிய பில் வரவு சரிபார்ப்பு #5-உடன் ஒப்பிடப்படும்.",
    ),
    UNION(
        6, DesktopNavPhase.LEDGERS,
        "Union", "ஒன்றியம்",
        "Enter year-end Union Pending Due plus Deductions and Additions to verify Net Union Receipt.",
        "ஆண்டிறுதி ஒன்றிய நிலுவை, கழிவுகள் & சேர்ப்புகளை உள்ளிட்டு நிகர ஒன்றிய வரவைச் சரிபார்க்கவும்.",
        "Reconciles A + B − C = Calculated Union Receipt against Bank Union Credit and posts settled deductions to Schedules.",
        "A + B − C கணக்கீடு வங்கி ஒன்றிய வரவுடன் ஒப்பிடப்பட்டு கழிவுகள் தொடர்புடைய அட்டவணைகளுக்குச் செல்லும்.",
    ),
    SCHEDULES(
        7, DesktopNavPhase.SCHEDULES,
        "Schedules 1–8", "அட்டவணைகள் 1–8",
        "Inspect computed Schedules 1–8, add year-end dues/adjustments (Col B/C), or create custom heads.",
        "அட்டவணைகள் 1–8 கணக்கீடுகளைச் சரிபார்க்கவும்; ஆண்டிறுதி நிலுவை (B/C) அல்லது புதிய தலைப்பைச் சேர்க்கவும்.",
        "Feeds Trading Account (Sch 1, Sch 3), Profit & Loss (Sch 2, Sch 3), and Balance Sheet Assets/Liabilities (Sch 4–8).",
        "வியாபாரக் கணக்கு (1, 3), லாப-நட்டம் (2, 3), மற்றும் இருப்புநிலைக் குறிப்பிற்கு (4–8) நேரடியாகச் செல்லும்.",
    ),
    STOCK_MANUAL(
        8, DesktopNavPhase.SCHEDULES,
        "Stock & Manual", "இருப்பு & கையேடு",
        "Enter Closing/Opening Stock, Fixed Deposits (Sch 8), Depreciation, and Manual Provisions.",
        "சரக்கு இருப்பு, நிரந்தர வைப்பு (FD), தேய்மானம் மற்றும் கையேடு ஒதுக்கீடுகளைப் பதிவு செய்யவும்.",
        "Stock feeds Trading Account & BS Assets; Depreciation/Provisions adjust P&L and BS Liabilities.",
        "சரக்கு இருப்பு வியாபாரக் கணக்கிற்கும், தேய்மானம்/ஒதுக்கீடு லாப-நட்டம் & இருப்புநிலைக்கும் செல்லும்.",
    ),
    STATEMENTS(
        9, DesktopNavPhase.VERIFY,
        "Statements", "அறிக்கைகள்",
        "Compare Prior vs Current year across R&C, Trading Account, Profit & Loss, and Balance Sheet.",
        "வரவு-செலவு, வியாபாரக் கணக்கு, லாப-நட்டம் மற்றும் இருப்புநிலை ஆகியவற்றை ஒப்பீட்டுடன் சரிபார்க்கவும்.",
        "Read-only live views computed by the exact Kotlin engine shared with Android.",
        "Android செயலி பயன்படுத்தும் அதே Kotlin கணக்கீட்டு இயந்திரத்தால் நேரடியாக உருவாக்கப்பட்டது.",
    ),
    CHECKS(
        10, DesktopNavPhase.VERIFY,
        "Check Centre", "சரிபார்ப்பு மையம்",
        "All blocking checks must show PASS before closing the year or exporting a Final report.",
        "ஆண்டை மூட அல்லது இறுதி அறிக்கை ஏற்றுமதி செய்ய அனைத்து தணிக்கை சரிபார்ப்புகளும் PASS ஆக வேண்டும்.",
        "Click 'Go Fix →' next to any FAIL/WARNING check to jump directly to its source screen.",
        "எந்தவொரு FAIL/WARNING வரிக்கும் அருகிலுள்ள 'Go Fix →' மூலம் மூலத் திரைக்கு உடனே செல்லலாம்.",
    ),
    REPORT(
        11, DesktopNavPhase.VERIFY,
        "Report & Export", "அறிக்கை & ஏற்றுமதி",
        "Generate Tamil/English/Bilingual vector PDF (Apache FOP) or formula-live Excel (.xlsx).",
        "தமிழ்/ஆங்கில/இருமொழி PDF அல்லது சூத்திரங்கள் கொண்ட Excel (.xlsx) அறிக்கையை ஏற்றுமதி செய்யவும்.",
        "Final watermark-free PDF/XLSX unlocks once blocking checks pass; Draft watermark mode is available anytime.",
        "சரிபார்ப்பு தேர்ச்சி பெற்றதும் DRAFT நீங்கிய இறுதி PDF/XLSX தயாராகும்.",
    ),
    SETTINGS(
        12, DesktopNavPhase.SYSTEM,
        "Settings & Backup", "அமைப்புகள் & காப்பு",
        "Switch App Language, enable Tamil numerals, configure App Lock PIN, and export portable .msar.",
        "மொழி மாற்றவும், தமிழ் எண்கள், PIN பூட்டு அமைக்கவும், மற்றும் .msar காப்புப் பிரதியை உருவாக்கவும்.",
        "Password-protected .msar backups transfer seamlessly between Windows Desktop and Android phones.",
        "கடவுச்சொல் கொண்ட .msar கோப்புகள் Windows மற்றும் Android இடையே எளிதாகப் பரிமாறப்படும்.",
    );

    fun nextRoute(): DesktopNavRoute? = entries.getOrNull(ordinal + 1)

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.EN -> titleEn
        AppLanguage.TA -> titleTa
        AppLanguage.BILINGUAL -> "$titleEn / $titleTa"
    }

    fun guide(lang: AppLanguage): String = when (lang) {
        AppLanguage.EN -> guideEn
        AppLanguage.TA -> guideTa
        AppLanguage.BILINGUAL -> "$guideEn\n$guideTa"
    }

    fun postsTo(lang: AppLanguage): String = when (lang) {
        AppLanguage.EN -> postsToEn
        AppLanguage.TA -> postsToTa
        AppLanguage.BILINGUAL -> "$postsToEn\n$postsToTa"
    }

    companion object {
        fun fromSourceScreen(screen: SourceScreen): DesktopNavRoute = when (screen) {
            SourceScreen.OPENING -> OPENING
            SourceScreen.MILK -> MILK
            SourceScreen.DAYBOOK -> DAYBOOK
            SourceScreen.BANK -> BANK
            SourceScreen.UNION -> UNION
            SourceScreen.SCHEDULES -> SCHEDULES
            SourceScreen.STOCK_AND_MANUAL -> STOCK_MANUAL
            SourceScreen.STATEMENTS -> STATEMENTS
        }
    }
}

fun bi(en: String, ta: String, lang: AppLanguage): String = when (lang) {
    AppLanguage.EN -> en
    AppLanguage.TA -> ta
    AppLanguage.BILINGUAL -> "$en / $ta"
}

fun fmtMoney(
    money: Money,
    currencyStyle: CurrencyStyle = CurrencyStyle.SYMBOL,
    negativeStyle: NegativeStyle = NegativeStyle.BRACKETS,
    showTamilNumerals: Boolean = false,
): String = IndianNumberFormatter.formatMoney(
    money = money,
    currencyStyle = currencyStyle,
    negativeStyle = negativeStyle,
    showTamilNumerals = showTamilNumerals,
)
