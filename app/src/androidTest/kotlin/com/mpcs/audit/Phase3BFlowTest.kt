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
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class Phase3BFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    companion object {
        private val societySeq = AtomicInteger(1)
    }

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

    private fun SemanticsNodeInteraction.safePerformScrollTo(): SemanticsNodeInteraction =
        runCatching { performScrollTo() }.getOrElse { this }

    private fun runWithFailureDiagnostics(screenshotName: String, block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            runCatching { saveScreenshot(screenshotName) }
            val tree = runCatching { composeRule.onRoot().printToString() }.getOrElse { it.message }
            throw AssertionError("${t.message}\n--- COMPOSE TREE ---\n$tree", t)
        }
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

    private fun createSocietyAndOpenWorkspace(prefix: String): String {
        dismissOnboardingIfShown()
        val uniqueCode = "$prefix ${(System.currentTimeMillis() % 100_000) + societySeq.getAndIncrement()}"
        composeRule.onNodeWithContentDescription(str(UiR.string.add_society)).performClick()
        waitUntilTextVisible(str(UiR.string.society_code))
        composeRule.onNodeWithText(str(UiR.string.society_code)).performTextInput(uniqueCode)
        composeRule.onNodeWithText(str(UiR.string.society_name_en)).performTextInput("Sri Murugan MPCS $prefix")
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
        waitUntilTextVisible(str(UiR.string.sec_opening_data))
        return uniqueCode
    }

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

    private fun setupBalancedOpening(customHeadEnMissingTa: String? = null) {
        composeRule.onNodeWithText(str(UiR.string.sec_opening_data)).safePerformScrollTo().performClick()
        waitUntilTextVisible("Cash in hand O/B", substring = true)

        enterAndSaveScalar("CASH_OB", "20000")
        enterAndSaveScalar("SHARE_CAPITAL_OB", "10000")
        enterAndSaveScalar("UNDIVIDED_PROFIT_OB", "10000")

        if (customHeadEnMissingTa != null) {
            composeRule.onNodeWithText(str(UiR.string.opening_tab_schedules)).performClick()
            waitUntilTextVisible(str(UiR.string.add_due_entry))
            composeRule.onNodeWithText(str(UiR.string.add_due_entry)).performClick()
            waitUntilTextVisible(str(UiR.string.select_head_label))
            composeRule.onNode(hasText(str(UiR.string.select_head_label)) and hasAnyAncestor(isDialog())).performClick()
            waitUntilTextVisible(str(UiR.string.search_heads_hint))
            composeRule.onNodeWithText(str(UiR.string.search_heads_hint)).performTextInput(customHeadEnMissingTa)
            val othersLabel = str(UiR.string.glossary_lbl_others_add_manually)
            waitUntilTextVisible(othersLabel, substring = true)
            composeRule.onNodeWithText(othersLabel, substring = true).performClick()
            waitUntilTextVisible(str(UiR.string.add_manual_head_title))
            composeRule.onNodeWithText(str(UiR.string.head_name_en)).performTextInput(customHeadEnMissingTa)
            composeRule.onNode(
                hasText(str(UiR.string.save)) and
                    hasAnyAncestor(isDialog() and hasAnyDescendant(hasText(str(UiR.string.head_name_en)))),
            ).performClick()
            waitUntilTextVisible(customHeadEnMissingTa, substring = true)
            composeRule.onNode(hasText(str(UiR.string.milk_amount_label)) and hasAnyAncestor(isDialog())).performTextInput("0")
            composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
            waitUntilDialogClosed()
        }

        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
        waitUntilTextVisible(str(UiR.string.sec_milk_data))
    }

    private fun addUnionCowMilkSale(litres: String, amount: String) {
        composeRule.onNodeWithText(str(UiR.string.sec_milk_data)).safePerformScrollTo().performClick()
        waitUntilTextVisible(str(UiR.string.milk_tab_sales))
        composeRule.onNodeWithText(str(UiR.string.milk_tab_sales)).performClick()
        waitUntilTextVisible(str(UiR.string.add_milk_sale))
        composeRule.onNodeWithText(str(UiR.string.add_milk_sale)).performClick()
        waitUntilTextVisible(str(UiR.string.milk_sale_type_label))
        composeRule.onNode(hasText(str(UiR.string.sale_type_union_cow)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performClick()
        composeRule.onNode(hasText(str(UiR.string.milk_litres_label)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performTextInput(litres)
        composeRule.onNode(hasText(str(UiR.string.milk_amount_label)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performTextInput(amount)
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()
        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
        waitUntilTextVisible(str(UiR.string.sec_bank))
    }

    private fun addBankUnionCredit(amount: String) {
        composeRule.onNodeWithText(str(UiR.string.sec_bank)).safePerformScrollTo().performClick()
        waitUntilTextVisible(str(UiR.string.bank_tab_credits))
        composeRule.onNodeWithText(str(UiR.string.bank_tab_credits)).performClick()
        waitUntilTextVisible(str(UiR.string.add_bank_credit))
        composeRule.onNodeWithText(str(UiR.string.add_bank_credit)).performClick()
        waitUntilTextVisible(str(UiR.string.milk_amount_label))
        composeRule.onNode(hasText(str(UiR.string.milk_amount_label)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performTextInput(amount)
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()
        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
        waitUntilTextVisible(str(UiR.string.sec_union_calc))
    }

    private fun addUnionCurrentYearSplit(amount: String, x: String, y: String, saveDialogScreenshot: String? = null) {
        composeRule.onNodeWithText(str(UiR.string.union_tab_current_year)).performClick()
        waitUntilTextVisible(str(UiR.string.union_add_line))
        composeRule.onNodeWithText(str(UiR.string.union_add_line)).performClick()
        waitUntilTextVisible(str(UiR.string.union_category_label))
        composeRule.onNode(hasText(str(UiR.string.union_category_label)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilTextVisible(str(UiR.string.union_cat_other_split))
        composeRule.onNodeWithText(str(UiR.string.union_cat_other_split)).safePerformScrollTo().performClick()
        waitUntilTextVisible(str(UiR.string.union_split_explain))
        composeRule.onNode(hasText(str(UiR.string.milk_amount_label)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performTextInput(amount)
        composeRule.onNode(hasText(str(UiR.string.union_split_x_label)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performTextInput(x)
        composeRule.onNode(hasText(str(UiR.string.union_split_y_label)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performTextInput(y)
        composeRule.onNode(hasText("5,000.00", substring = true) and hasAnyAncestor(isDialog())).safePerformScrollTo()
        waitUntilTextVisible("5,000.00", substring = true)
        if (saveDialogScreenshot != null) saveScreenshot(saveDialogScreenshot)
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()
    }

    private fun addDayBookSch4Payment(amount: String, useLastCategoryMatch: Boolean = false) {
        composeRule.onNodeWithText(str(UiR.string.sec_daybook)).safePerformScrollTo().performClick()
        waitUntilTextVisible(str(UiR.string.daybook_part2_payments))
        composeRule.onNodeWithText(str(UiR.string.daybook_part2_payments)).performClick()
        waitUntilTextVisible(str(UiR.string.add_daybook_payment))
        composeRule.onNodeWithText(str(UiR.string.add_daybook_payment)).performClick()
        waitUntilTextVisible(str(UiR.string.daybook_category_label))
        composeRule.onNode(hasText(str(UiR.string.glossary_sch_1_title)) and hasAnyAncestor(isDialog())).performClick()
        val sch4CatLabel = str(UiR.string.glossary_sch_4_title)
        waitUntilTextVisible(sch4CatLabel)
        if (useLastCategoryMatch) {
            composeRule.onAllNodesWithText(sch4CatLabel).onLast().safePerformScrollTo().performClick()
        } else {
            composeRule.onNodeWithText(sch4CatLabel).safePerformScrollTo().performClick()
        }
        composeRule.onNode(hasText(str(UiR.string.milk_amount_label)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performTextInput(amount)
        composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
        waitUntilDialogClosed()
        composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
        waitUntilTextVisible(str(UiR.string.sec_checks))
    }

    @Test
    fun union_goFixInBank_splitEntry_and_languageSwitchPreservesPendingInput() =
        runWithFailureDiagnostics("99_phase3b_union_fail") {
            createSocietyAndOpenWorkspace("UNI")
            addUnionCowMilkSale(litres = "1000", amount = "50000")
            addBankUnionCredit(amount = "40000")

            composeRule.onNodeWithText(str(UiR.string.sec_union_calc)).safePerformScrollTo().performClick()
            waitUntilTextVisible(str(UiR.string.union_fix_in_bank))
            composeRule.onNodeWithText(str(UiR.string.union_fix_in_bank)).performClick()
            waitUntilTextVisible(str(UiR.string.bank_tab_credits))
            composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
            waitUntilTextVisible(str(UiR.string.union_tab_current_year))

            addUnionCurrentYearSplit(amount = "10000", x = "1", y = "2", saveDialogScreenshot = "14_union_split_dialog")

            // Calculated 40,000 == Bank 40,000 -> Difference is ₹0.00
            waitUntilTextVisible("₹0.00")
            saveScreenshot("13_union_reconciliation_green")

            // Switching language mid-entry must preserve pending due input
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
        }

    @Test
    fun schedules_colB_postingTrace_and_sch6CapAndPercent() =
        runWithFailureDiagnostics("99_phase3b_schedules_fail") {
            createSocietyAndOpenWorkspace("SCH")
            setupBalancedOpening()
            addUnionCowMilkSale(litres = "1000", amount = "50000")
            composeRule.onNodeWithText(str(UiR.string.sec_union_calc)).safePerformScrollTo().performClick()
            waitUntilTextVisible(str(UiR.string.union_tab_current_year))
            addUnionCurrentYearSplit(amount = "10000", x = "1", y = "2")
            composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
            waitUntilTextVisible(str(UiR.string.sec_schedules))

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

            composeRule.onAllNodesWithText("5,000.00", substring = true).onFirst().safePerformScrollTo().performClick()
            waitUntilTextVisible(str(UiR.string.how_calculated_title))
            saveScreenshot("15_schedules_trace_sheet")
            composeRule.onNodeWithText(str(UiR.string.close)).performClick()

            composeRule.onNodeWithText(str(UiR.string.sch_tab_short, 6)).safePerformScrollTo().performClick()
            waitUntilTextVisible(str(UiR.string.sch_6_add_row))
            composeRule.onNodeWithText(str(UiR.string.sch_6_add_row)).performClick()
            waitUntilTextVisible(str(UiR.string.sch_6_mode_amount))
            composeRule.onNode(hasText(str(UiR.string.milk_amount_label)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performTextInput("12000")
            composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
            waitUntilTextVisible("10,000.00", substring = true)
            saveScreenshot("16_sch6_cap_blocked_dialog")

            composeRule.onNode(hasText(str(UiR.string.sch_6_mode_percent)) and hasAnyAncestor(isDialog())).safePerformScrollTo().performClick()
            waitUntilTextVisible(str(UiR.string.sch_6_percent_label))
            val pctNode = composeRule.onNode(hasText(str(UiR.string.sch_6_percent_label)) and hasAnyAncestor(isDialog()))
            pctNode.safePerformScrollTo()
            pctNode.performTextClearance()
            pctNode.performTextInput("20")
            composeRule.onNode(hasText(str(UiR.string.save)) and hasAnyAncestor(isDialog())).performClick()
            waitUntilDialogClosed()
            waitUntilTextVisible("2,000.00", substring = true)
        }

    @Test
    fun stockAndManual_qtyTimesRate_and_manualAdjustmentsSave() =
        runWithFailureDiagnostics("99_phase3b_stock_manual_fail") {
            createSocietyAndOpenWorkspace("STK")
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
        }

    @Test
    fun checkCentre_blockedExport_deepLink_confirmationInvalidation_and_missingTranslation() =
        runWithFailureDiagnostics("99_phase3b_checks_fail") {
            createSocietyAndOpenWorkspace("CHK")
            setupBalancedOpening(customHeadEnMissingTa = "Field Postage")
            addDayBookSch4Payment("4000")

            composeRule.onNodeWithText(str(UiR.string.sec_checks)).safePerformScrollTo().performClick()
            waitUntilTextVisible(str(UiR.string.checks_banner_blocked))
            composeRule.onNodeWithText(str(UiR.string.export_report)).assertIsNotEnabled()
            saveScreenshot("18_check_centre_blocked")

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

            // Change negative creditor balance amount -> invalidates confirmation signature
            composeRule.onNodeWithContentDescription(str(UiR.string.cancel)).performClick()
            waitUntilTextVisible(str(UiR.string.sec_daybook))
            addDayBookSch4Payment("1000", useLastCategoryMatch = true)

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
        }

    @Test
    fun closedYear_screensAreReadOnly() =
        runWithFailureDiagnostics("99_phase3b_closed_readonly_fail") {
            createSocietyAndOpenWorkspace("LCK")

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
