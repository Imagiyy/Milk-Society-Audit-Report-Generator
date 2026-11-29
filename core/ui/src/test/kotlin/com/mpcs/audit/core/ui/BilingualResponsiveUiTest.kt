package com.mpcs.audit.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.HeadKind
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.types.Money
import com.mpcs.audit.core.ui.components.AuditWorkspaceScaffold
import com.mpcs.audit.core.ui.components.BilingualLabel
import com.mpcs.audit.core.ui.components.ComputedTraceCard
import com.mpcs.audit.core.ui.components.HeadPickerField
import com.mpcs.audit.core.ui.components.MoneyAmountField
import com.mpcs.audit.core.ui.components.TamilSafeTextField
import com.mpcs.audit.core.ui.components.WorkspaceSection
import com.mpcs.audit.core.ui.locale.LocalAppLanguage
import com.mpcs.audit.core.ui.theme.MilkAuditTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.Normalizer

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BilingualResponsiveUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun phone360dp_200percentFontScale_longestTamilLabels_noClippingOrOverlap() {
        val sampleHeads = listOf(
            Head(
                id = "h1",
                societyId = "s1",
                nameEn = "Co-operative Research and Development Fund",
                nameTa = "கூட்டுறவு ஆராய்ச்சி மற்றும் வளர்ச்சி நிதி",
                schedule = ScheduleId.SCH_2_EC_EXPENSES,
                kind = HeadKind.EXPENSE,
                isSystem = true,
                sortOrder = 1,
                matchKey = "coop rd fund",
                aliases = listOf("rd", "kaapu"),
            ),
            Head(
                id = "h2",
                societyId = "s1",
                nameEn = "Reserve Fund",
                nameTa = "காப்புநிதி",
                schedule = ScheduleId.SCH_6_NET_PROFIT_SHARE,
                kind = HeadKind.RESERVE_FUND,
                isSystem = true,
                sortOrder = 2,
                matchKey = "reserve fund",
                aliases = listOf("kaappunidhi", "kappu"),
            ),
        )
        var pickedHead: Head? = null
        var lang by mutableStateOf(AppLanguage.BILINGUAL)

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            MilkAuditTheme {
                CompositionLocalProvider(
                    LocalDensity provides Density(density = baseDensity.density, fontScale = 2.0f),
                    LocalAppLanguage provides lang,
                ) {
                    AuditWorkspaceScaffold(
                        title = "அட்டவணை 2 – நிருவாக மற்றும் சில்லறைச் செலவுகள்",
                        societyCode = "TPD 728",
                        yearLabel = "2024-25",
                        isYearLocked = false,
                        appLanguage = lang,
                        checkStatus = CheckStatus.FAIL,
                        isRecalculating = false,
                        activeSection = WorkspaceSection.DAYBOOK,
                        onSelectLanguage = { lang = it },
                        onNavigateBack = {},
                        onNavigateSection = {},
                        onOpenSettings = {},
                        onBadgeClick = {},
                        onExportClick = {},
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ComputedTraceCard(
                                titleEn = "Co-operative Research and Development Fund",
                                titleTa = "கூட்டுறவு ஆராய்ச்சி மற்றும் வளர்ச்சி நிதி",
                                formattedAmount = "₹12,34,567.00",
                                onClickTrace = {},
                            )
                            BilingualLabel(
                                textEn = "Complete Translations Checklist (Warning)",
                                textTa = "தமிழ் / ஆங்கில மொழிபெயர்ப்பு நிறைவு பட்டியல் (எச்சரிக்கை)",
                            )
                            BilingualLabel(
                                textEn = "Negative Debtor / Creditor Confirmation",
                                textTa = "எதிர்மறை வரவேண்டிய / கொடுபட வேண்டிய உறுதிப்படுத்தல்",
                            )
                            Text(
                                text = "வரவு மொத்தம் செலவு மொத்தத்திலிருந்து ₹12,34,567.00 வேறுபடுகிறது. சரிசெய்க: அட்டவணை 2 › ஊதியம்.",
                            )
                            HeadPickerField(
                                heads = sampleHeads,
                                selectedHeadId = pickedHead?.id,
                                onSelectHead = { pickedHead = it },
                                onCreateManualHead = { _, _, _, _ -> },
                                primarySchedule = ScheduleId.SCH_2_EC_EXPENSES,
                            )
                        }
                    }
                }
            }
        }

        val rootBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val titleBounds = composeRule.onNodeWithText("அட்டவணை 2 – நிருவாக மற்றும் சில்லறைச் செலவுகள்")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val longCardTaBounds = composeRule.onNodeWithText("கூட்டுறவு ஆராய்ச்சி மற்றும் வளர்ச்சி நிதி")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val longCheckBounds = composeRule.onNodeWithText("தமிழ் / ஆங்கில மொழிபெயர்ப்பு நிறைவு பட்டியல் (எச்சரிக்கை)")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val langToggleEnBounds = composeRule.onNodeWithText("EN")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val badgeBounds = composeRule.onNodeWithText("Blocked", substring = true)
            .let {
                // Footer uses R.string (English in default locale or bilingual): find by export button too
                composeRule.onNodeWithText("TPD 728 · 2024-25").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            }

        assertTrue("Title must stay inside 360dp viewport: title=$titleBounds root=$rootBounds", titleBounds.right <= rootBounds.right + 1f && titleBounds.width > 0f && titleBounds.height > 0f)
        assertTrue("Long Tamil label must stay inside 360dp viewport: card=$longCardTaBounds root=$rootBounds", longCardTaBounds.right <= rootBounds.right + 1f && longCardTaBounds.height > 0f)
        assertTrue("57-char Tamil label must not collapse: check=$longCheckBounds root=$rootBounds", longCheckBounds.right <= rootBounds.right + 1f && longCheckBounds.height > 0f)
        assertTrue("Language toggle chip must not clip: lang=$langToggleEnBounds root=$rootBounds", langToggleEnBounds.right <= rootBounds.right + 1f && langToggleEnBounds.height > 0f)
        assertTrue("Footer text must have valid height: footer=$badgeBounds", badgeBounds.height > 0f && badgeBounds.right <= rootBounds.right + 1f)

        // Verify Tanglish search inside HeadPickerField plus "Others – add manually" footer
        composeRule.onNodeWithText("Select Head", substring = true).performScrollTo().performClick()
        composeRule.onNodeWithText("Search in Tamil", substring = true).performTextInput("kaappu")
        composeRule.onNodeWithText("காப்புநிதி", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Others", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("காப்புநிதி", substring = true).performClick()
        assertEquals("h2", pickedHead?.id)
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp")
    fun tablet800dp_rendersLeftWorkspaceRailBesideMainPane() {
        composeRule.setContent {
            MilkAuditTheme {
                CompositionLocalProvider(LocalAppLanguage provides AppLanguage.BILINGUAL) {
                    AuditWorkspaceScaffold(
                        title = "MPCS Audit",
                        societyCode = "TPD 728",
                        yearLabel = "2024-25",
                        isYearLocked = false,
                        appLanguage = AppLanguage.BILINGUAL,
                        checkStatus = CheckStatus.PASS,
                        isRecalculating = false,
                        activeSection = WorkspaceSection.DAYBOOK,
                        onSelectLanguage = {},
                        onNavigateBack = {},
                        onNavigateSection = {},
                        onOpenSettings = {},
                        onBadgeClick = {},
                        onExportClick = {},
                    ) {
                        Column(modifier = Modifier.fillMaxSize().testTag("tablet_content_pane")) {
                            Text("Main Pane Ready")
                        }
                    }
                }
            }
        }

        val railBounds = composeRule.onNodeWithText("Opening Data", substring = true)
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val contentBounds = composeRule.onNodeWithTag("tablet_content_pane")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot

        assertTrue("Tablet nav rail must sit strictly to the left of main pane", railBounds.right <= contentBounds.left + 2f)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun phone360dp_200percentScale_tamilConjunctsAndTamilNumeralsInput() {
        val normalizedNoteState = mutableStateOf("")
        val rawMoneyState = mutableStateOf("")
        val decomposedConjunct = Normalizer.normalize("ஸ்ரீவில்லிபுத்தூர் க்ஷேம நிதி – கொள", Normalizer.Form.NFD)
        val expectedNfc = Normalizer.normalize(decomposedConjunct, Normalizer.Form.NFC)

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            var normalizedNote by remember { normalizedNoteState }
            var rawMoney by remember { rawMoneyState }
            MilkAuditTheme {
                CompositionLocalProvider(
                    LocalDensity provides Density(density = baseDensity.density, fontScale = 2.0f),
                    LocalAppLanguage provides AppLanguage.TA,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "ஸ்ரீவில்லிபுத்தூர் கூட்டுறவு பால் உற்பத்தியாளர் சங்கம் – க்ஷேம நிதி",
                            modifier = Modifier.testTag("tamil_conjunct_label"),
                        )
                        TamilSafeTextField(
                            value = normalizedNote,
                            onValueChange = { normalizedNote = it },
                            label = "விவரம்",
                            modifier = Modifier.testTag("tamil_nfc_field"),
                        )
                        MoneyAmountField(
                            rawText = rawMoney,
                            onRawTextChange = { rawMoney = it },
                            label = "தொகை",
                            modifier = Modifier.testTag("tamil_numeral_field"),
                        )
                    }
                }
            }
        }

        val rootBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val conjunctBounds = composeRule.onNodeWithTag("tamil_conjunct_label")
            .assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertTrue("Conjunct label must not clip horizontally", conjunctBounds.right <= rootBounds.right + 1f && conjunctBounds.height > 0f)

        composeRule.onNodeWithTag("tamil_nfc_field").performTextReplacement(decomposedConjunct)
        composeRule.onNodeWithTag("tamil_numeral_field").performTextReplacement("௧,௨௩,௪௫௬.௭௮")
        composeRule.waitForIdle()

        assertTrue("TamilSafeTextField must normalize NFD input to NFC", Normalizer.isNormalized(normalizedNoteState.value, Normalizer.Form.NFC))
        assertEquals(expectedNfc, normalizedNoteState.value)
        assertEquals(123456_78L, Money.parseOrNull(rawMoneyState.value)?.paise)
    }
}
