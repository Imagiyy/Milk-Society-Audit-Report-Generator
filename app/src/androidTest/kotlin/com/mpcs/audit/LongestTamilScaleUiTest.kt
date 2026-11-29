package com.mpcs.audit

import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.HeadKind
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.ui.components.AuditWorkspaceScaffold
import com.mpcs.audit.core.ui.components.BilingualLabel
import com.mpcs.audit.core.ui.components.ComputedTraceCard
import com.mpcs.audit.core.ui.components.HeadPickerField
import com.mpcs.audit.core.ui.components.WorkspaceSection
import com.mpcs.audit.core.ui.locale.LocalAppLanguage
import com.mpcs.audit.core.ui.theme.MilkAuditTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class LongestTamilScaleUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun runShell(cmd: String) {
        val pfd: ParcelFileDescriptor = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(cmd)
        ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes() }
    }

    private fun saveScreenshot(name: String) {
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

    @Test
    fun pixel8_360dp_200percentFontScale_longestTamilLabels_noClipping() {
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
                matchKey = "coop rd",
            ),
        )
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            val baseConfig = android.content.res.Configuration(LocalConfiguration.current).apply {
                screenWidthDp = 360
                fontScale = 2.0f
            }
            MilkAuditTheme {
                CompositionLocalProvider(
                    LocalConfiguration provides baseConfig,
                    LocalDensity provides Density(density = baseDensity.density, fontScale = 2.0f),
                    LocalAppLanguage provides AppLanguage.BILINGUAL,
                ) {
                    Box(modifier = Modifier.width(360.dp)) {
                        AuditWorkspaceScaffold(
                            title = "அட்டவணை 2 – நிருவாக மற்றும் சில்லறைச் செலவுகள்",
                            societyCode = "TPD 728",
                            yearLabel = "2024-25",
                            isYearLocked = false,
                            appLanguage = AppLanguage.BILINGUAL,
                            checkStatus = CheckStatus.FAIL,
                            isRecalculating = false,
                            activeSection = WorkspaceSection.DAYBOOK,
                            onSelectLanguage = {},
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
                                HeadPickerField(
                                    heads = sampleHeads,
                                    selectedHeadId = "h1",
                                    onSelectHead = {},
                                    onCreateManualHead = { _, _, _, _ -> },
                                    primarySchedule = ScheduleId.SCH_2_EC_EXPENSES,
                                )
                                Text(
                                    text = "ஸ்ரீ கிருஷ்ணா & லக்ஷ்மி பால் கூட்டுறவு சங்கம் — ₹12,34,567.00",
                                )
                            }
                        }
                    }
                }
            }
        }

        val rootBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val titleBounds = composeRule.onNodeWithText("அட்டவணை 2 – நிருவாக மற்றும் சில்லறைச் செலவுகள்")
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val cardAmountBounds = composeRule.onNodeWithText("₹12,34,567.00")
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot

        assertTrue(titleBounds.right <= rootBounds.right + 2f && titleBounds.height > 0f)
        assertTrue(cardAmountBounds.right <= rootBounds.right + 2f && cardAmountBounds.width > 40f)
        android.os.SystemClock.sleep(250)
        saveScreenshot("11_emulator_360dp_200pct_longest_tamil")
    }

    @Test
    fun pixel8_tablet800dp_rendersNavigationRailBesideMainPane() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            val tabletConfig = android.content.res.Configuration(LocalConfiguration.current).apply {
                screenWidthDp = 840
            }
            MilkAuditTheme {
                CompositionLocalProvider(
                    LocalConfiguration provides tabletConfig,
                    LocalDensity provides Density(density = baseDensity.density * 0.48f, fontScale = 1.0f),
                    LocalAppLanguage provides AppLanguage.BILINGUAL,
                ) {
                    AuditWorkspaceScaffold(
                        title = "அட்டவணை 2 – நிருவாக மற்றும் சில்லறைச் செலவுகள்",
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
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ComputedTraceCard(
                                titleEn = "Day Book Cash C/B",
                                titleTa = "நாள் புத்தகம் இறுதி ரொக்க இருப்பு",
                                formattedAmount = "₹18,000.00",
                                onClickTrace = {},
                            )
                            BilingualLabel(
                                textEn = "Co-operative Research and Development Fund",
                                textTa = "கூட்டுறவு ஆராய்ச்சி மற்றும் வளர்ச்சி நிதி",
                            )
                        }
                    }
                }
            }
        }

        val cardBounds = composeRule.onNodeWithText("₹18,000.00").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("Main pane card must sit to the right of the tablet navigation rail: $cardBounds", cardBounds.left > 200f)
        android.os.SystemClock.sleep(200)
        saveScreenshot("12_emulator_tablet_two_pane")
    }

    @Test
    fun pixel8_360dp_200percentFontScale_phase3BLabelsAndCheckBanner_noClipping() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            val phoneConfig = android.content.res.Configuration(LocalConfiguration.current).apply {
                screenWidthDp = 360
                fontScale = 2.0f
            }
            MilkAuditTheme {
                CompositionLocalProvider(
                    LocalConfiguration provides phoneConfig,
                    LocalDensity provides Density(density = baseDensity.density, fontScale = 2.0f),
                    LocalAppLanguage provides AppLanguage.BILINGUAL,
                ) {
                    Box(modifier = Modifier.width(360.dp)) {
                        AuditWorkspaceScaffold(
                            title = "ஒன்றிய பால் பில் கணக்கீடு மற்றும் சரிபார்ப்பு",
                            societyCode = "TPD 728",
                            yearLabel = "2024-25",
                            isYearLocked = true,
                            appLanguage = AppLanguage.BILINGUAL,
                            checkStatus = CheckStatus.PASS,
                            isRecalculating = false,
                            activeSection = WorkspaceSection.CHECKS,
                            onSelectLanguage = {},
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
                                    titleEn = "Net Current-Year Union Milk Sales Receivable (B)",
                                    titleTa = "நடப்பு ஆண்டு ஒன்றிய பால் விற்பனை நிகர வரவு (B)",
                                    formattedAmount = "₹9,87,654.00",
                                    onClickTrace = {},
                                )
                                BilingualLabel(
                                    textEn = "Co-operative Education Fund (Retained → Sch 7)",
                                    textTa = "கூட்டுறவு கல்வி நிதி (இருப்பு வைத்தது → அட்டவணை 7)",
                                )
                            }
                        }
                    }
                }
            }
        }

        val rootBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val titleBounds = composeRule.onNodeWithText("ஒன்றிய பால் பில் கணக்கீடு மற்றும் சரிபார்ப்பு")
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val amountBounds = composeRule.onNodeWithText("₹9,87,654.00")
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(titleBounds.right <= rootBounds.right + 2f && titleBounds.height > 0f)
        assertTrue(amountBounds.right <= rootBounds.right + 2f && amountBounds.width > 40f)
        android.os.SystemClock.sleep(250)
        saveScreenshot("21_emulator_360dp_200pct_phase3b")
    }

    @Test
    fun pixel8_tablet840dp_phase3BTwoPaneShell_rendersUnionAndSchedulesCleanly() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            val tabletConfig = android.content.res.Configuration(LocalConfiguration.current).apply {
                screenWidthDp = 840
            }
            MilkAuditTheme {
                CompositionLocalProvider(
                    LocalConfiguration provides tabletConfig,
                    LocalDensity provides Density(density = baseDensity.density * 0.48f, fontScale = 1.0f),
                    LocalAppLanguage provides AppLanguage.BILINGUAL,
                ) {
                    AuditWorkspaceScaffold(
                        title = "சரிபார்ப்பு மையம்",
                        societyCode = "TPD 728",
                        yearLabel = "2024-25",
                        isYearLocked = false,
                        appLanguage = AppLanguage.BILINGUAL,
                        checkStatus = CheckStatus.WARNING,
                        isRecalculating = false,
                        activeSection = WorkspaceSection.CHECKS,
                        onSelectLanguage = {},
                        onNavigateBack = {},
                        onNavigateSection = {},
                        onOpenSettings = {},
                        onBadgeClick = {},
                        onExportClick = {},
                    ) {
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ComputedTraceCard(
                                    titleEn = "Union Receipt (A + B - C)",
                                    titleTa = "ஒன்றிய பில் வரவு (A + B - C)",
                                    formattedAmount = "₹4,50,000.00",
                                    onClickTrace = {},
                                )
                                BilingualLabel(
                                    textEn = "Schedule 6 Divided Profit Limit (≤ Undivided Profit O/B)",
                                    textTa = "அட்டவணை 6 பிரித்த இலாப வரம்பு",
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ComputedTraceCard(
                                    titleEn = "Negative Creditor / Debtor Check",
                                    titleTa = "எதிர்மறை இருப்பு உறுதிப்படுத்தல்",
                                    formattedAmount = "(₹4,000.00)",
                                    onClickTrace = {},
                                )
                            }
                        }
                    }
                }
            }
        }

        val leftCardBounds = composeRule.onNodeWithText("₹4,50,000.00").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val rightCardBounds = composeRule.onNodeWithText("(₹4,000.00)").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("Left pane sits right of tablet nav rail: $leftCardBounds", leftCardBounds.left > 200f)
        assertTrue("Right pane sits right of left pane: left=$leftCardBounds right=$rightCardBounds", rightCardBounds.left > leftCardBounds.right - 20f)
        android.os.SystemClock.sleep(200)
        saveScreenshot("22_emulator_tablet_phase3b_two_pane")
    }
}

