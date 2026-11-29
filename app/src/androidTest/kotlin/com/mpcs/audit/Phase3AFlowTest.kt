package com.mpcs.audit

import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import android.view.inputmethod.InputMethodManager
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.printToString
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mpcs.audit.core.ui.R as UiR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class Phase3AFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun runShell(cmd: String) {
        val pfd: ParcelFileDescriptor = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(cmd)
        ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes() }
    }

    private fun saveScreenshot(name: String) {
        composeRule.runOnUiThread {
            val imm = composeRule.activity.getSystemService(InputMethodManager::class.java)
            imm?.hideSoftInputFromWindow(composeRule.activity.window.decorView.windowToken, 0)
        }
        composeRule.waitForIdle()
        val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val bmp = uiAutomation.takeScreenshot() ?: return
        val dir = File(
            InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null),
            "screenshots",
        ).apply { mkdirs() }
        val localFile = File(dir, "$name.png")
        FileOutputStream(localFile).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bmp.recycle()
        runShell("mkdir -p /data/local/tmp/mpcs_screens")
        runShell("cp ${localFile.absolutePath} /data/local/tmp/mpcs_screens/$name.png")
    }

    private fun str(resId: Int, vararg args: Any): String =
        composeRule.activity.getString(resId, *args)

    private fun waitUntilTextVisible(text: String, substring: Boolean = false, timeoutMillis: Long = 12_000) {
        composeRule.waitUntil(timeoutMillis) {
            runCatching {
                composeRule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
    }

    private fun waitUntilDescVisible(descResId: Int, timeoutMillis: Long = 12_000) {
        composeRule.waitUntil(timeoutMillis) {
            runCatching {
                composeRule.onAllNodesWithContentDescription(str(descResId)).fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
    }

    private fun waitUntilDialogClosed(timeoutMillis: Long = 10_000) {
        composeRule.waitUntil(timeoutMillis) {
            runCatching {
                composeRule.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty()
            }.getOrDefault(false)
        }
        composeRule.waitForIdle()
    }

    private fun dismissOnboardingIfShown() {
        composeRule.waitForIdle()
        val continueText = str(UiR.string.continue_label)
        if (composeRule.onAllNodesWithText(continueText).fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithText(str(UiR.string.lang_bilingual)).performClick()
            composeRule.onNodeWithText(continueText).performClick()
            composeRule.waitUntil(12_000) {
                runCatching { composeRule.activity.resources.configuration.locales[0].language == "ta" }.getOrDefault(false)
            }
            composeRule.waitForIdle()
        }
        waitUntilDescVisible(UiR.string.add_society)
    }

    private fun SemanticsNodeInteraction.safePerformScrollTo(): SemanticsNodeInteraction =
        runCatching { performScrollTo() }.getOrElse { this }

    @Test
    fun endToEndPhase3A_openingMidEntryLanguageSwitch_milk_dayBookAutoAndTrace_bank_andManualHead() {
        try {
            runFullFlow()
        } catch (t: Throwable) {
            runCatching { saveScreenshot("99_failure_screen") }
            val tree = runCatching { composeRule.onRoot().printToString() }.getOrElse { it.message }
            throw AssertionError("${t.message}\n--- COMPOSE TREE ---\n$tree", t)
        }
    }

    private fun runFullFlow() {
        dismissOnboardingIfShown()

        val uniqueCode = "TPD ${System.currentTimeMillis() % 100_000}"

        // 1. Create society with Tamil conjuncts (ஸ்ரீ / க்ஷ) for font shaping inspection
        composeRule.onNodeWithContentDescription(str(UiR.string.add_society)).performClick()
        waitUntilTextVisible(str(UiR.string.society_code))
        composeRule.onNodeWithText(str(UiR.string.society_code)).performTextInput(uniqueCode)
        composeRule.onNodeWithText(str(UiR.string.society_name_en)).performTextInput("Sri Lakshmi MPCS")
        composeRule.onNodeWithText(str(UiR.string.society_name_ta)).performTextInput("ஸ்ரீ லக்ஷ்மி பால் கூட்டுறவு சங்கம்")
        saveScreenshot("01_create_society_dialog")
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()

        waitUntilTextVisible(uniqueCode)
        saveScreenshot("02_society_list_bilingual")
        composeRule.onNodeWithText(uniqueCode).performClick()

        // 2. Create Audit Year 2024-25
        waitUntilDescVisible(UiR.string.add_audit_year)
        composeRule.onNodeWithContentDescription(str(UiR.string.add_audit_year)).performClick()
        waitUntilTextVisible(str(UiR.string.year_label))
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()
        waitUntilTextVisible(str(UiR.string.open_dashboard))
        saveScreenshot("02b_year_list")
        composeRule.onAllNodesWithText(str(UiR.string.open_dashboard)).onFirst().performClick()

        // 3. Year Workspace -> Opening Data
        waitUntilTextVisible(str(UiR.string.sec_opening_data))
        saveScreenshot("03_year_workspace")
        composeRule.onNodeWithText(str(UiR.string.sec_opening_data)).performClick()
        waitUntilTextVisible("Cash in hand O/B", substring = true)

        // Mid-entry test: type Cash O/B = 15000 BEFORE saving, then switch language BILINGUAL(ta) -> EN (Activity recreate) -> BILINGUAL(ta)
        val cashInput = composeRule.onAllNodesWithText(str(UiR.string.milk_amount_label)).onFirst()
        cashInput.performTextInput("15000")
        composeRule.onNodeWithText("EN").performClick()
        composeRule.waitUntil(12_000) {
            runCatching { composeRule.activity.resources.configuration.locales[0].language == "en" }.getOrDefault(false)
        }
        waitUntilTextVisible("Cash in hand O/B", substring = true, timeoutMillis = 12_000)
        waitUntilTextVisible("15000")
        saveScreenshot("04_opening_english_mid_entry_preserved")

        // Switch back to Bilingual (Activity recreate back to ta + bilingual labels)
        composeRule.onNodeWithText("த+EN").performClick()
        composeRule.waitUntil(12_000) {
            runCatching { composeRule.activity.resources.configuration.locales[0].language == "ta" }.getOrDefault(false)
        }
        waitUntilTextVisible("Cash in hand O/B", substring = true, timeoutMillis = 12_000)
        waitUntilTextVisible("15000")
        composeRule.onAllNodesWithText(str(UiR.string.save)).onFirst().performClick()
        waitUntilTextVisible("15,000.00", substring = true)

        // Create a manual bilingual head via Schedule Dues -> HeadPickerField ("Others – add manually")
        composeRule.onNodeWithText(str(UiR.string.opening_tab_schedules)).performClick()
        waitUntilTextVisible(str(UiR.string.add_due_entry))
        composeRule.onNodeWithText(str(UiR.string.add_due_entry)).performClick()
        waitUntilTextVisible(str(UiR.string.select_head_label))
        composeRule.onNode(hasText(str(UiR.string.select_head_label)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilTextVisible(str(UiR.string.search_heads_hint))
        composeRule.onNodeWithText(str(UiR.string.search_heads_hint)).performTextInput("Special")
        val othersLabel = str(UiR.string.glossary_lbl_others_add_manually)
        waitUntilTextVisible(othersLabel, substring = true)
        composeRule.onNodeWithText(othersLabel, substring = true).performClick()
        waitUntilTextVisible(str(UiR.string.add_manual_head_title))
        composeRule.onNodeWithText(str(UiR.string.head_name_en)).performTextInput("Special Audit Fund")
        composeRule.onNodeWithText(str(UiR.string.head_name_ta)).performTextInput("சிறப்பு தணிக்கை நிதி")
        saveScreenshot("05_manual_head_bilingual_dialog")
        composeRule.onNode(
            hasText(str(UiR.string.save)) and
                hasAnyAncestor(isDialog() and hasAnyDescendant(hasText(str(UiR.string.head_name_en)))),
        ).performClick()

        // Complete saving that due entry
        waitUntilTextVisible("சிறப்பு தணிக்கை நிதி", substring = true)
        composeRule.onNode(hasText(str(UiR.string.milk_amount_label)) and hasAnyAncestor(isDialog()))
            .performTextInput("5000")
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()
        waitUntilTextVisible("5,000.00", substring = true)
        saveScreenshot("06_opening_schedule_due_saved")

        // Navigate back to Workspace
        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
        waitUntilTextVisible(str(UiR.string.sec_milk_data))

        // 4. Milk Purchase & Sales
        composeRule.onNodeWithText(str(UiR.string.sec_milk_data)).performClick()
        waitUntilTextVisible(str(UiR.string.add_milk_purchase))
        composeRule.onNodeWithText(str(UiR.string.add_milk_purchase)).performClick()
        waitUntilTextVisible(str(UiR.string.milk_litres_label))
        composeRule.onNodeWithText(str(UiR.string.milk_litres_label)).performTextInput("1000")
        composeRule.onNodeWithText(str(UiR.string.milk_amount_label)).performTextInput("35000")
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()
        waitUntilTextVisible("35,000.00", substring = true)

        // Add Local Milk Sale -> generates locked Day Book receipt row
        composeRule.onNodeWithText(str(UiR.string.milk_tab_sales)).performClick()
        waitUntilTextVisible(str(UiR.string.add_milk_sale))
        composeRule.onNodeWithText(str(UiR.string.add_milk_sale)).performClick()
        waitUntilTextVisible(str(UiR.string.milk_litres_label))
        composeRule.onNodeWithText(str(UiR.string.milk_litres_label)).performTextInput("200")
        composeRule.onNodeWithText(str(UiR.string.milk_amount_label)).performTextInput("9000")
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()
        waitUntilTextVisible("9,000.00", substring = true)
        saveScreenshot("07_milk_sales_local")

        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
        waitUntilTextVisible(str(UiR.string.sec_daybook))

        // 5. Day Book -> verify Locked Auto row + Posting Trace sheet + Payment + Delete & Undo
        composeRule.onNodeWithText(str(UiR.string.sec_daybook)).performClick()
        waitUntilTextVisible(str(UiR.string.daybook_part1_receipts))
        waitUntilTextVisible("Auto from Milk Sales", substring = true)
        saveScreenshot("08_daybook_locked_auto_receipt")

        // Tap Cash C/B computed card for Posting Trace sheet (15,000 O/B + 9,000 Local = 24,000.00)
        waitUntilTextVisible("24,000.00", substring = true)
        composeRule.onAllNodesWithText("24,000.00", substring = true).onFirst().performClick()
        waitUntilTextVisible(str(UiR.string.how_calculated_title))
        android.os.SystemClock.sleep(350)
        saveScreenshot("09_posting_trace_sheet")
        composeRule.onNodeWithText(str(UiR.string.close)).performClick()

        // Part 2 Payment + Delete + Undo
        composeRule.onNodeWithText(str(UiR.string.daybook_part2_payments)).performClick()
        waitUntilTextVisible(str(UiR.string.add_daybook_payment))
        composeRule.onNodeWithText(str(UiR.string.add_daybook_payment)).performClick()
        waitUntilTextVisible(str(UiR.string.milk_amount_label))
        composeRule.onNode(hasText(str(UiR.string.milk_amount_label)) and hasAnyAncestor(isDialog()))
            .safePerformScrollTo()
            .performTextInput("6000")
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog()))
            .assertIsEnabled()
            .performClick()
        waitUntilDialogClosed()
        waitUntilTextVisible("18,000.00", substring = true)

        // Delete payment -> Undo
        composeRule.onAllNodesWithContentDescription(str(UiR.string.delete)).onFirst().performClick()
        waitUntilTextVisible(str(UiR.string.undo))
        composeRule.onNodeWithText(str(UiR.string.undo)).performClick()
        waitUntilTextVisible("18,000.00", substring = true)

        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
        waitUntilTextVisible(str(UiR.string.sec_bank))

        // 6. Bank -> Credit entry + Live Union cross-check
        composeRule.onNodeWithText(str(UiR.string.sec_bank)).performClick()
        waitUntilTextVisible(str(UiR.string.bank_tab_credits))
        composeRule.onNodeWithText(str(UiR.string.bank_tab_credits)).performClick()
        waitUntilTextVisible(str(UiR.string.add_bank_credit))
        composeRule.onNodeWithText(str(UiR.string.add_bank_credit)).performClick()
        waitUntilTextVisible(str(UiR.string.milk_amount_label))
        composeRule.onNode(hasText(str(UiR.string.milk_amount_label)) and hasAnyAncestor(isDialog()))
            .safePerformScrollTo()
            .performTextInput("45000")
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()
        waitUntilTextVisible("45,000.00", substring = true)
        saveScreenshot("10_bank_live_union_crosscheck")
    }
}
