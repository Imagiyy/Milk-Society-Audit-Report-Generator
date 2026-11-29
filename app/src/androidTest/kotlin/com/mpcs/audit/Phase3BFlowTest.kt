package com.mpcs.audit

import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import android.view.inputmethod.InputMethodManager
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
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
class Phase3BFlowTest {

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
        if (args.isEmpty()) composeRule.activity.getString(resId) else composeRule.activity.getString(resId, *args)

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

    private fun enterAndSaveScalar(openingKindName: String, value: String) {
        val cardTag = "scalar_$openingKindName"
        composeRule.onNodeWithTag("scalar_list").performScrollToNode(hasTestTag(cardTag))
        composeRule.onNode(
            hasText(str(UiR.string.milk_amount_label)) and hasSetTextAction() and hasAnyAncestor(hasTestTag(cardTag)),
        ).performTextInput(value)
        composeRule.onNode(
            hasText(str(UiR.string.save)) and hasAnyAncestor(hasTestTag(cardTag)),
        ).performClick()
    }

    @Test
    fun endToEndPhase3B_union_schedules_stockManual_checkCentre_sigInvalidation_and_closedReadOnly() {
        try {
            runFullPhase3BFlow()
        } catch (t: Throwable) {
            runCatching { saveScreenshot("99_phase3b_failure") }
            val tree = runCatching { composeRule.onRoot().printToString() }.getOrElse { it.message }
            throw AssertionError("${t.message}\n--- COMPOSE TREE ---\n$tree", t)
        }
    }

    private fun runFullPhase3BFlow() {
        dismissOnboardingIfShown()

        val uniqueCode = "TPD ${System.currentTimeMillis() % 100_000}"

        // Create Society & Audit Year
        composeRule.onNodeWithContentDescription(str(UiR.string.add_society)).performClick()
        waitUntilTextVisible(str(UiR.string.society_code))
        composeRule.onNodeWithText(str(UiR.string.society_code)).performTextInput(uniqueCode)
        composeRule.onNodeWithText(str(UiR.string.society_name_en)).performTextInput("Sri Murugan MPCS")
        composeRule.onNodeWithText(str(UiR.string.society_name_ta)).performTextInput("ஸ்ரீ முருகன் பால் கூட்டுறவு சங்கம்")
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()

        waitUntilTextVisible(uniqueCode)
        composeRule.onNodeWithText(uniqueCode).performClick()

        waitUntilDescVisible(UiR.string.add_audit_year)
        composeRule.onNodeWithContentDescription(str(UiR.string.add_audit_year)).performClick()
        waitUntilTextVisible(str(UiR.string.year_label))
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()
        waitUntilTextVisible(str(UiR.string.open_dashboard))
        composeRule.onAllNodesWithText(str(UiR.string.open_dashboard)).onFirst().performClick()

        // 1. Balanced Opening: Cash O/B = 20,000; Share Capital O/B = 10,000; Undivided Profit O/B = 10,000
        waitUntilTextVisible(str(UiR.string.sec_opening_data))
        composeRule.onNodeWithText(str(UiR.string.sec_opening_data)).performClick()
        waitUntilTextVisible("Cash in hand O/B", substring = true)

        enterAndSaveScalar("CASH_OB", "20000")
        enterAndSaveScalar("SHARE_CAPITAL_OB", "10000")
        enterAndSaveScalar("UNDIVIDED_PROFIT_OB", "10000")

        // Add a custom head missing Tamil via Opening Schedule Dues -> sets up missing-translation warning check
        composeRule.onNodeWithText(str(UiR.string.opening_tab_schedules)).performClick()
        waitUntilTextVisible(str(UiR.string.add_due_entry))
        composeRule.onNodeWithText(str(UiR.string.add_due_entry)).performClick()
        waitUntilTextVisible(str(UiR.string.select_head_label))
        composeRule.onNode(hasText(str(UiR.string.select_head_label)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilTextVisible(str(UiR.string.search_heads_hint))
        composeRule.onNodeWithText(str(UiR.string.search_heads_hint)).performTextInput("Postage")
        val othersLabel = str(UiR.string.glossary_lbl_others_add_manually)
        waitUntilTextVisible(othersLabel, substring = true)
        composeRule.onNodeWithText(othersLabel, substring = true).performClick()
        waitUntilTextVisible(str(UiR.string.add_manual_head_title))
        composeRule.onNodeWithText(str(UiR.string.head_name_en)).performTextInput("Field Postage")
        // Intentionally leave head_name_ta blank -> flagged as missing translation
        composeRule.onNode(
            hasText(str(UiR.string.save)) and
                hasAnyAncestor(isDialog() and hasAnyDescendant(hasText(str(UiR.string.head_name_en)))),
        ).performClick()
        waitUntilTextVisible("Field Postage", substring = true)
        composeRule.onNode(hasText(str(UiR.string.milk_amount_label)) and hasAnyAncestor(isDialog())).performTextInput("0")
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()

        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
        waitUntilTextVisible(str(UiR.string.sec_milk_data))

        // 2. Union Milk Sale = 50,000
        composeRule.onNodeWithText(str(UiR.string.sec_milk_data)).performClick()
        waitUntilTextVisible(str(UiR.string.milk_tab_sales))
        composeRule.onNodeWithText(str(UiR.string.milk_tab_sales)).performClick()
        waitUntilTextVisible(str(UiR.string.add_milk_sale))
        composeRule.onNodeWithText(str(UiR.string.add_milk_sale)).performClick()
        waitUntilTextVisible(str(UiR.string.milk_sale_type_label))
        composeRule.onNode(hasText(str(UiR.string.sale_type_union_cow)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performClick()
        composeRule.onNode(hasText(str(UiR.string.milk_litres_label)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performTextInput("1000")
        composeRule.onNode(hasText(str(UiR.string.milk_amount_label)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performTextInput("50000")
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()

        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
        waitUntilTextVisible(str(UiR.string.sec_bank))

        // 3. Bank Union Credit = 40,000
        composeRule.onNodeWithText(str(UiR.string.sec_bank)).performClick()
        waitUntilTextVisible(str(UiR.string.bank_tab_credits))
        composeRule.onNodeWithText(str(UiR.string.bank_tab_credits)).performClick()
        waitUntilTextVisible(str(UiR.string.add_bank_credit))
        composeRule.onNodeWithText(str(UiR.string.add_bank_credit)).performClick()
        waitUntilTextVisible(str(UiR.string.milk_amount_label))
        composeRule.onNode(hasText(str(UiR.string.milk_amount_label)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performTextInput("40000")
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()

        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
        waitUntilTextVisible(str(UiR.string.sec_union_calc))

        // 4. Union Calculation: check live diff + Go Fix in Bank -> return -> x-of-y split + mid-entry lang switch
        composeRule.onNodeWithText(str(UiR.string.sec_union_calc)).safePerformScrollTo().performClick()
        waitUntilTextVisible(str(UiR.string.union_fix_in_bank))
        composeRule.onNodeWithText(str(UiR.string.union_fix_in_bank)).performClick()
        waitUntilTextVisible(str(UiR.string.bank_tab_credits))
        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
        waitUntilTextVisible(str(UiR.string.union_tab_current_year))

        // Current-Year section: add x-out-of-y split deduction 10,000 (1 out of 2 -> 5,000 member, 5,000 society)
        composeRule.onNodeWithText(str(UiR.string.union_tab_current_year)).performClick()
        waitUntilTextVisible(str(UiR.string.union_add_line))
        composeRule.onNodeWithText(str(UiR.string.union_add_line)).performClick()
        waitUntilTextVisible(str(UiR.string.union_category_label))
        composeRule.onNode(hasText(str(UiR.string.union_category_label)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilTextVisible(str(UiR.string.union_cat_other_split))
        composeRule.onNodeWithText(str(UiR.string.union_cat_other_split)).safePerformScrollTo().performClick()
        waitUntilTextVisible(str(UiR.string.union_split_explain))
        composeRule.onNode(hasText(str(UiR.string.milk_amount_label)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performTextInput("10000")
        composeRule.onNode(hasText(str(UiR.string.union_split_x_label)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performTextInput("1")
        composeRule.onNode(hasText(str(UiR.string.union_split_y_label)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performTextInput("2")
        composeRule.onNode(hasText("5,000.00", substring = true) and hasAnyAncestor(isDialog())).safePerformScrollTo()
        waitUntilTextVisible("5,000.00", substring = true)
        saveScreenshot("14_union_split_dialog")
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()

        // Now Calculated 40,000 == Bank 40,000 -> Go Fix button gone & Difference = 0.00!
        waitUntilTextVisible("₹0.00")
        saveScreenshot("13_union_reconciliation_green")

        // Pending section: test mid-entry language switch retains typed pending amount (without saving 2500 so diff remains 0)
        composeRule.onNodeWithText(str(UiR.string.union_tab_pending)).performClick()
        waitUntilTextVisible(str(UiR.string.union_pending_due_gross))
        val pendingField = composeRule.onNode(hasText(str(UiR.string.union_pending_due_gross)) and hasSetTextAction())
        pendingField.performTextClearance()
        pendingField.performTextInput("2500")
        composeRule.onNodeWithText("EN").performClick()
        composeRule.waitUntil(12_000) {
            runCatching { composeRule.activity.resources.configuration.locales[0].language == "en" }.getOrDefault(false)
        }
        waitUntilTextVisible("2500")
        composeRule.onNodeWithText("த+EN").performClick()
        composeRule.waitUntil(12_000) {
            runCatching { composeRule.activity.resources.configuration.locales[0].language == "ta" }.getOrDefault(false)
        }
        waitUntilTextVisible("2500")

        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
        waitUntilTextVisible(str(UiR.string.sec_schedules))

        // 5. Schedules 1-8: Col B edit, Computed Trace Sheet, Sch 6 cap enforcement, Retained %
        composeRule.onNodeWithText(str(UiR.string.sec_schedules)).safePerformScrollTo().performClick()
        waitUntilTextVisible(str(UiR.string.sch_tab_short, 2))
        composeRule.onNodeWithText(str(UiR.string.sch_tab_short, 2)).performClick()
        waitUntilTextVisible(str(UiR.string.sch_add_col_b_due))
        composeRule.onNodeWithText(str(UiR.string.sch_add_col_b_due)).performClick()
        waitUntilTextVisible(str(UiR.string.sch_edit_col_b_title))
        composeRule.onNode(hasText(str(UiR.string.milk_amount_label)) and hasAnyAncestor(isDialog())).performTextInput("1500")
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()
        waitUntilTextVisible("1,500.00", substring = true)

        // Tap computed cell (5,000.00 Col A from Union split or 6,500.00 total) to open PostingTraceSheet
        composeRule.onAllNodesWithText("5,000.00", substring = true).onFirst().safePerformScrollTo().performClick()
        waitUntilTextVisible(str(UiR.string.how_calculated_title))
        saveScreenshot("15_schedules_trace_sheet")
        composeRule.onNodeWithText(str(UiR.string.close)).performClick()

        // Switch to Sch 6: enforce Undivided Profit O/B cap (10,000) by entering 12,000
        composeRule.onNodeWithText(str(UiR.string.sch_tab_short, 6)).safePerformScrollTo().performClick()
        waitUntilTextVisible(str(UiR.string.sch_6_add_row))
        composeRule.onNodeWithText(str(UiR.string.sch_6_add_row)).performClick()
        waitUntilTextVisible(str(UiR.string.sch_6_mode_amount))
        composeRule.onNode(hasText(str(UiR.string.milk_amount_label)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performTextInput("12000")
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilTextVisible("10,000.00", substring = true)
        saveScreenshot("16_sch6_cap_blocked_dialog")

        // Change to valid 20% Retained allocation
        composeRule.onNode(hasText(str(UiR.string.sch_6_mode_percent)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performClick()
        waitUntilTextVisible(str(UiR.string.sch_6_percent_label))
        val pctNode = composeRule.onNode(hasText(str(UiR.string.sch_6_percent_label)) and hasAnyAncestor(isDialog()))
        pctNode.safePerformScrollTo()
        pctNode.performTextClearance()
        pctNode.performTextInput("20")
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()
        waitUntilTextVisible("2,000.00", substring = true)

        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
        waitUntilTextVisible(str(UiR.string.sec_stock_manual))

        // 6. Stock & Manual Items: Qty x Rate + Manual Items Save
        composeRule.onNodeWithText(str(UiR.string.sec_stock_manual)).safePerformScrollTo().performClick()
        waitUntilTextVisible(str(UiR.string.stock_tab_closing))
        composeRule.onNodeWithText(str(UiR.string.stock_tab_closing)).performClick()
        waitUntilTextVisible(str(UiR.string.stock_add_item))
        composeRule.onNodeWithText(str(UiR.string.stock_add_item)).performClick()
        waitUntilTextVisible(str(UiR.string.stock_qty_label))
        composeRule.onNode(hasText(str(UiR.string.stock_qty_label)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performTextClearance()
        composeRule.onNode(hasText(str(UiR.string.stock_qty_label)) and hasAnyAncestor(isDialog())).performTextInput("5")
        composeRule.onNode(hasText(str(UiR.string.stock_rate_label)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performTextInput("100")
        waitUntilTextVisible("500.00", substring = true)
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()

        composeRule.onNodeWithText(str(UiR.string.stock_tab_manual)).performClick()
        waitUntilTextVisible(str(UiR.string.manual_depreciation_label))
        composeRule.onNodeWithText(str(UiR.string.manual_provisions_label)).safePerformScrollTo().performTextClearance()
        composeRule.onNodeWithText(str(UiR.string.manual_provisions_label)).performTextInput("400")
        composeRule.onNodeWithText(str(UiR.string.save)).safePerformScrollTo().performClick()
        waitUntilTextVisible(str(UiR.string.manual_saved_msg))
        saveScreenshot("17_stock_and_manual")

        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
        waitUntilTextVisible(str(UiR.string.sec_daybook))

        // 7. Create a negative creditor balance (-4,000 on Milk Purchase Payable) in Day Book Part 2
        composeRule.onNodeWithText(str(UiR.string.sec_daybook)).safePerformScrollTo().performClick()
        waitUntilTextVisible(str(UiR.string.daybook_part2_payments))
        composeRule.onNodeWithText(str(UiR.string.daybook_part2_payments)).performClick()
        waitUntilTextVisible(str(UiR.string.add_daybook_payment))
        composeRule.onNodeWithText(str(UiR.string.add_daybook_payment)).performClick()
        waitUntilTextVisible(str(UiR.string.daybook_category_label))
        composeRule.onNode(hasText(str(UiR.string.glossary_sch_1_title)) and hasAnyAncestor(isDialog())).performClick()
        val sch4CatLabel = str(UiR.string.glossary_sch_4_title)
        waitUntilTextVisible(sch4CatLabel)
        composeRule.onNodeWithText(sch4CatLabel).safePerformScrollTo().performClick()
        composeRule.onNode(hasText(str(UiR.string.milk_amount_label)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performTextInput("4000")
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()

        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
        waitUntilTextVisible(str(UiR.string.sec_checks))

        // 8. Check Centre: blocked export -> test deep link -> confirm negative balance -> change amount invalidates -> re-confirm -> complete translation -> all pass
        composeRule.onNodeWithText(str(UiR.string.sec_checks)).safePerformScrollTo().performClick()
        waitUntilTextVisible(str(UiR.string.checks_banner_blocked))
        composeRule.onNodeWithText(str(UiR.string.export_report)).assertIsNotEnabled()
        saveScreenshot("18_check_centre_blocked")

        // Deep-link test from Check #9 failing card -> opens Schedules directly on Schedule 4 tab
        val fixInSch = str(UiR.string.check_go_fix, str(UiR.string.sec_schedules))
        waitUntilTextVisible(fixInSch)
        composeRule.onAllNodesWithText(fixInSch).onFirst().performClick()
        waitUntilTextVisible(str(UiR.string.sch_tab_short, 4))
        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
        waitUntilTextVisible(str(UiR.string.checks_banner_blocked))

        composeRule.onNodeWithText(str(UiR.string.checks_tab_negative_party)).performClick()
        waitUntilTextVisible(str(UiR.string.checks_negative_party_desc))
        waitUntilTextVisible(str(UiR.string.neg_party_confirm_btn))
        composeRule.onAllNodesWithText(str(UiR.string.neg_party_confirm_btn)).onFirst().performClick()
        waitUntilTextVisible(str(UiR.string.checks_banner_ready))
        composeRule.onNodeWithText(str(UiR.string.export_report)).assertIsEnabled()

        // Change negative creditor balance amount by paying 1,000 more -> invalidates signature!
        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
        waitUntilTextVisible(str(UiR.string.sec_daybook))
        composeRule.onNodeWithText(str(UiR.string.sec_daybook)).safePerformScrollTo().performClick()
        waitUntilTextVisible(str(UiR.string.daybook_part2_payments))
        composeRule.onNodeWithText(str(UiR.string.daybook_part2_payments)).performClick()
        waitUntilTextVisible(str(UiR.string.add_daybook_payment))
        composeRule.onNodeWithText(str(UiR.string.add_daybook_payment)).performClick()
        waitUntilTextVisible(str(UiR.string.daybook_category_label))
        composeRule.onNode(hasText(str(UiR.string.glossary_sch_1_title)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilTextVisible(sch4CatLabel)
        composeRule.onAllNodesWithText(sch4CatLabel).onLast().safePerformScrollTo().performClick()
        composeRule.onNode(hasText(str(UiR.string.milk_amount_label)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performTextInput("1000")
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()
        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
        waitUntilTextVisible(str(UiR.string.sec_checks))

        composeRule.onNodeWithText(str(UiR.string.sec_checks)).safePerformScrollTo().performClick()
        waitUntilTextVisible(str(UiR.string.checks_banner_blocked))
        composeRule.onNodeWithText(str(UiR.string.export_report)).assertIsNotEnabled()
        composeRule.onNodeWithText(str(UiR.string.checks_tab_negative_party)).performClick()
        waitUntilTextVisible(str(UiR.string.checks_negative_party_desc))
        waitUntilTextVisible("5,000.00", substring = true)
        saveScreenshot("18b_negative_party_invalidated_by_amount")
        composeRule.onAllNodesWithText(str(UiR.string.neg_party_confirm_btn)).onFirst().performClick()
        waitUntilTextVisible(str(UiR.string.checks_banner_ready))

        // Fix missing Tamil translation in Check Centre
        composeRule.onNodeWithText(str(UiR.string.checks_tab_translations)).performClick()
        waitUntilTextVisible("Field Postage", substring = true)
        composeRule.onNodeWithContentDescription(str(UiR.string.edit)).performClick()
        waitUntilTextVisible(str(UiR.string.checks_name_tamil))
        composeRule.onNode(hasText(str(UiR.string.checks_name_tamil)) and hasAnyAncestor(isDialog())).performTextInput("அஞ்சல் செலவு")
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()
        waitUntilTextVisible(str(UiR.string.checks_no_missing_translations))
        composeRule.onNodeWithText(str(UiR.string.checks_tab_validation)).performClick()
        waitUntilTextVisible(str(UiR.string.checks_banner_ready))
        composeRule.onNodeWithText(str(UiR.string.export_report)).assertIsEnabled()
        saveScreenshot("19_check_centre_ready_all_pass")

        // 9. Lock / Close Year -> verify Closed Years are Read-Only in Screens
        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick() // Check Centre -> Workspace
        waitUntilTextVisible(str(UiR.string.sec_opening_data))
        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick() // Workspace -> Year List
        waitUntilDescVisible(UiR.string.close_year)
        composeRule.onAllNodesWithContentDescription(str(UiR.string.close_year)).onFirst().performClick()
        waitUntilTextVisible(str(UiR.string.status_closed))
        composeRule.onAllNodesWithText(str(UiR.string.open_dashboard)).onFirst().performClick()
        waitUntilTextVisible(str(UiR.string.locked_year_banner))

        // Verify Read-Only in Union
        composeRule.onNodeWithText(str(UiR.string.sec_union_calc)).safePerformScrollTo().performClick()
        waitUntilTextVisible(str(UiR.string.locked_year_banner))
        waitUntilTextVisible(str(UiR.string.union_add_line))
        composeRule.onNodeWithText(str(UiR.string.union_add_line)).assertIsNotEnabled()
        saveScreenshot("20_closed_year_readonly_union")
        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
        waitUntilTextVisible(str(UiR.string.sec_schedules))

        // Verify Read-Only in Schedules
        composeRule.onNodeWithText(str(UiR.string.sec_schedules)).safePerformScrollTo().performClick()
        waitUntilTextVisible(str(UiR.string.locked_year_banner))
        waitUntilTextVisible(str(UiR.string.sch_tab_short, 2))
        composeRule.onNodeWithText(str(UiR.string.sch_tab_short, 2)).performClick()
        waitUntilTextVisible(str(UiR.string.sch_add_col_b_due))
        composeRule.onNodeWithText(str(UiR.string.sch_add_col_b_due)).assertIsNotEnabled()
        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
        waitUntilTextVisible(str(UiR.string.sec_stock_manual))

        // Verify Read-Only in Stock & Manual
        composeRule.onNodeWithText(str(UiR.string.sec_stock_manual)).safePerformScrollTo().performClick()
        waitUntilTextVisible(str(UiR.string.locked_year_banner))
        waitUntilTextVisible(str(UiR.string.stock_add_item))
        composeRule.onNodeWithText(str(UiR.string.stock_add_item)).assertIsNotEnabled()
        composeRule.onNodeWithText(str(UiR.string.stock_tab_manual)).performClick()
        waitUntilTextVisible(str(UiR.string.manual_depreciation_label))
        composeRule.onNodeWithText(str(UiR.string.manual_depreciation_label)).assertIsNotEnabled()
        composeRule.onNodeWithText(str(UiR.string.save)).safePerformScrollTo().assertIsNotEnabled()
    }
}
