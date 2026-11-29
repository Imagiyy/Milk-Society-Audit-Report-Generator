package com.mpcs.audit.core.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.ui.components.BilingualLabel
import com.mpcs.audit.core.ui.components.TopBarLanguageToggle
import com.mpcs.audit.core.ui.locale.LocalAppLanguage
import com.mpcs.audit.core.ui.theme.MilkAuditTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BilingualComponentsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun bilingualLabelSwitchesImmediatelyAcrossModes() {
        var lang by mutableStateOf(AppLanguage.BILINGUAL)
        composeRule.setContent {
            MilkAuditTheme {
                CompositionLocalProvider(LocalAppLanguage provides lang) {
                    TopBarLanguageToggle(current = lang, onSelect = { lang = it })
                    BilingualLabel(textEn = "Reserve Fund", textTa = "காப்புநிதி")
                }
            }
        }

        // Bilingual shows both Tamil and English
        composeRule.onNodeWithText("காப்புநிதி").assertIsDisplayed()
        composeRule.onNodeWithText("Reserve Fund").assertIsDisplayed()

        // Switch to English via top bar toggle
        composeRule.onNodeWithText("EN").performClick()
        assertEquals(AppLanguage.EN, lang)
        composeRule.onNodeWithText("Reserve Fund").assertIsDisplayed()
        composeRule.onNodeWithText("காப்புநிதி").assertDoesNotExist()

        // Switch to Tamil via top bar toggle
        composeRule.onNodeWithText("த").performClick()
        assertEquals(AppLanguage.TA, lang)
        composeRule.onNodeWithText("காப்புநிதி").assertIsDisplayed()
        composeRule.onNodeWithText("Reserve Fund").assertDoesNotExist()
    }
}

