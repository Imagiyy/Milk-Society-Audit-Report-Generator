package com.mpcs.audit.core.ui.locale

import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.compositionLocalOf
import androidx.core.os.LocaleListCompat
import com.mpcs.audit.core.model.bilingual.AppLanguage
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val LocalAppLanguage = compositionLocalOf { AppLanguage.EN }

object AppLocaleManager {

    fun applyAppLanguage(language: AppLanguage) {
        val tag = when (language) {
            AppLanguage.TA -> "ta"
            AppLanguage.EN -> "en"
            AppLanguage.BILINGUAL -> "ta"
        }
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }

    fun defaultLanguageFromSystem(): AppLanguage {
        val sysLang = Locale.getDefault().language
        return if (sysLang.equals("ta", ignoreCase = true)) AppLanguage.TA else AppLanguage.EN
    }

    fun localizedContext(context: Context, languageTag: String): Context {
        val locale = Locale.forLanguageTag(languageTag)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }

    fun formatDateSpelled(isoDate: String, language: AppLanguage): String {
        val date = runCatching { LocalDate.parse(isoDate) }.getOrNull() ?: return isoDate
        val locale = when (language) {
            AppLanguage.TA, AppLanguage.BILINGUAL -> Locale.forLanguageTag("ta-IN")
            AppLanguage.EN -> Locale.ENGLISH
        }
        return date.format(DateTimeFormatter.ofPattern("dd MMMM yyyy", locale))
    }
}

