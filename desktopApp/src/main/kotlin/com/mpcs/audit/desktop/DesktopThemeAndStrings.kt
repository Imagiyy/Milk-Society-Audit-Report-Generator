package com.mpcs.audit.desktop

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.SourceScreen
import com.mpcs.audit.core.model.format.CurrencyStyle
import com.mpcs.audit.core.model.format.IndianNumberFormatter
import com.mpcs.audit.core.model.format.NegativeStyle
import com.mpcs.audit.core.model.types.Money

object DesktopPalette {
    val DeepNavy = Color(0xFF0D3B66)
    val DeepNavyDark = Color(0xFF0A2E4D)
    val TealAccent = Color(0xFF00897B)
    val EmeraldTint = Color(0xFFE0F2F1)
    val SkySurface = Color(0xFFF3F7FB)
    val CardSurface = Color(0xFFFFFFFF)
    val BorderSoft = Color(0xFFD5E1EC)

    val StatusPassGreen = Color(0xFF1B5E20)
    val StatusPassBg = Color(0xFFE8F5E9)
    val StatusWarnAmber = Color(0xFFE65100)
    val StatusWarnBg = Color(0xFFFFF3E0)
    val StatusFailRed = Color(0xFFB71C1C)
    val StatusFailBg = Color(0xFFFFEBEE)

    val GoldBadge = Color(0xFFF9A825)

    fun splashGradient() = Brush.verticalGradient(
        listOf(DeepNavyDark, DeepNavy, Color(0xFF115E59))
    )

    fun headerGradient() = Brush.horizontalGradient(
        listOf(DeepNavyDark, DeepNavy, Color(0xFF0E5A6A))
    )
}

private val DesktopColorScheme = lightColorScheme(
    primary = DesktopPalette.DeepNavy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4F5),
    onPrimaryContainer = DesktopPalette.DeepNavyDark,
    secondary = DesktopPalette.TealAccent,
    onSecondary = Color.White,
    secondaryContainer = DesktopPalette.EmeraldTint,
    onSecondaryContainer = Color(0xFF004D40),
    background = DesktopPalette.SkySurface,
    onBackground = Color(0xFF10202F),
    surface = DesktopPalette.CardSurface,
    onSurface = Color(0xFF10202F),
    surfaceVariant = Color(0xFFEBF1F7),
    onSurfaceVariant = Color(0xFF455A64),
    error = DesktopPalette.StatusFailRed,
    errorContainer = DesktopPalette.StatusFailBg,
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
        displayLarge = base.displayLarge.copy(fontFamily = ff),
        displayMedium = base.displayMedium.copy(fontFamily = ff),
        headlineLarge = base.headlineLarge.copy(fontFamily = ff),
        headlineMedium = base.headlineMedium.copy(fontFamily = ff),
        headlineSmall = base.headlineSmall.copy(fontFamily = ff),
        titleLarge = base.titleLarge.copy(fontFamily = ff),
        titleMedium = base.titleMedium.copy(fontFamily = ff),
        titleSmall = base.titleSmall.copy(fontFamily = ff),
        bodyLarge = base.bodyLarge.copy(fontFamily = ff),
        bodyMedium = base.bodyMedium.copy(fontFamily = ff),
        bodySmall = base.bodySmall.copy(fontFamily = ff),
        labelLarge = base.labelLarge.copy(fontFamily = ff),
        labelMedium = base.labelMedium.copy(fontFamily = ff),
        labelSmall = base.labelSmall.copy(fontFamily = ff),
    )
}

@Composable
fun DesktopAuditTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DesktopColorScheme,
        typography = DesktopTypography,
        content = content,
    )
}

enum class DesktopNavRoute(
    val titleEn: String,
    val titleTa: String,
    val guideEn: String,
    val guideTa: String,
) {
    SOCIETIES(
        "Societies & Years",
        "சங்கங்கள் & ஆண்டுகள்",
        "Create a society or import an .msar backup from your phone, then open a financial year.",
        "சங்கத்தை உருவாக்கவும் அல்லது .msar காப்பு கோப்பை இறக்குமதி செய்து நிதி ஆண்டை திறக்கவும்.",
    ),
    OPENING(
        "Opening Balances",
        "தொடக்க இருப்பு",
        "Enter Cash, Bank, Share Capital, Undivided Profit, and last-year Schedule dues.",
        "ரொக்கம், வங்கி, பங்கு மூலதனம், பிரிக்கப்படாத லாபம் மற்றும் கடந்த ஆண்டு நிலுவைகளை உள்ளிடவும்.",
    ),
    MILK(
        "Milk Data",
        "பால் தரவு",
        "Enter annual Milk Purchase and Milk Sales (Local, Union Cow/Buffalo, Staff Free, Other).",
        "ஆண்டு பால் கொள்முதல் மற்றும் விற்பனை (உள்ளூர், ஒன்றியம் பசு/எருமை, இலவசம்) விவரங்களை உள்ளிடவும்.",
    ),
    DAYBOOK(
        "Day Book",
        "நாள் புத்தகம்",
        "Record Cash Receipts & Payments. Every entry automatically posts to its linked Schedule.",
        "ரொக்க வரவு மற்றும் செலவுகளைப் பதிவு செய்யவும். ஒவ்வொரு பதிவும் தொடர்புடைய அட்டவணைக்கு செல்லும்.",
    ),
    BANK(
        "Bank",
        "வங்கி",
        "Record Bank Debits (withdrawals, charges) and Credits (Union bill payments, deposits).",
        "வங்கி பற்று (பணம் எடுத்தல், கட்டணம்) மற்றும் வரவு (ஒன்றிய பில், வைப்பு) பதிவுகளைச் சேர்க்கவும்.",
    ),
    UNION(
        "Union",
        "ஒன்றியம்",
        "Enter Pending Due, Deductions & Additions. Calculated Union Receipt must match Bank Union Credit.",
        "நிலுவை, கழிவுகள் மற்றும் சேர்ப்புகளை உள்ளிடவும். கணக்கிட்ட ஒன்றிய வரவு வங்கி வரவுடன் பொருந்த வேண்டும்.",
    ),
    SCHEDULES(
        "Schedules 1–8",
        "அட்டவணைகள் 1–8",
        "Review computed Schedules 1–8, add year-end dues/adjustments, and configure Schedule 6 profit division.",
        "அட்டவணை 1–8 கணக்கீடுகளைச் சரிபார்க்கவும்; ஆண்டிறுதி நிலுவை மற்றும் அட்டவணை 6 லாபப் பகிர்வை உள்ளிடவும்.",
    ),
    STOCK_MANUAL(
        "Stock & Manual",
        "இருப்பு & கையேடு",
        "Manage Stock items, Fixed Deposits (Sch 8), Depreciation, and Manual Provisions.",
        "சரக்கு இருப்பு, நிரந்தர வைப்பு (அட்டவணை 8), தேய்மானம் மற்றும் ஒதுக்கீடுகளைப் பதிவு செய்யவும்.",
    ),
    STATEMENTS(
        "Statements",
        "அறிக்கைகள்",
        "Inspect R&C, Trading, P&L, and Balance Sheet with Prior vs Current comparatives and posting traces.",
        "வரவு-செலவு, வியாபாரக் கணக்கு, லாப-நஷ்டம் மற்றும் இருப்புநிலைக் குறிப்பை ஒப்பீட்டுடன் பார்க்கவும்.",
    ),
    CHECKS(
        "Check Centre",
        "சரிபார்ப்பு மையம்",
        "All 10 audit checks must pass before closing a year or exporting a Final report.",
        "ஆண்டை மூட அல்லது இறுதி அறிக்கை பெற 10 தணிக்கை சரிபார்ப்புகளும் தேர்ச்சி பெற வேண்டும்.",
    ),
    REPORT(
        "Report & Export",
        "அறிக்கை & ஏற்றுமதி",
        "Export bilingual Tamil/English PDF (Apache FOP) or formula-live Excel (.xlsx) for any scope.",
        "தமிழ்/ஆங்கில PDF அல்லது சூத்திரங்கள் கொண்ட Excel (.xlsx) அறிக்கையை ஏற்றுமதி செய்யவும்.",
    ),
    SETTINGS(
        "Settings & Backup",
        "அமைப்புகள் & காப்பு",
        "Switch language, set App Lock PIN, and export password-protected .msar for phone/PC transfer.",
        "மொழி மாற்றவும், PIN பூட்டு அமைக்கவும், கடவுச்சொல் பாதுகாக்கப்பட்ட .msar காப்பை உருவாக்கவும்.",
    );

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
