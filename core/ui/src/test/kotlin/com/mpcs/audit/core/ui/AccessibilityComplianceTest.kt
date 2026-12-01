package com.mpcs.audit.core.ui

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.ui.components.AppHowItWorksDialog
import com.mpcs.audit.core.ui.components.AuditBrandLoadingScreen
import com.mpcs.audit.core.ui.components.AuditSectionLoadingContent
import com.mpcs.audit.core.ui.components.AuditWorkspaceScaffold
import com.mpcs.audit.core.ui.components.ScreenHelpTopic
import com.mpcs.audit.core.ui.components.WorkspaceSection
import com.mpcs.audit.core.ui.components.visualStyle
import com.mpcs.audit.core.ui.locale.LocalAppLanguage
import com.mpcs.audit.core.ui.theme.AuditPalette
import com.mpcs.audit.core.ui.theme.MilkAuditTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.pow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AccessibilityComplianceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun linearizeChannel(channel: Float): Double =
        if (channel <= 0.03928f) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)

    private fun relativeLuminance(color: Color): Double =
        0.2126 * linearizeChannel(color.red) +
            0.7152 * linearizeChannel(color.green) +
            0.0722 * linearizeChannel(color.blue)

    private fun contrastRatio(fg: Color, bg: Color): Double {
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(bg)
        val bright = maxOf(l1, l2)
        val dark = minOf(l1, l2)
        return (bright + 0.05) / (dark + 0.05)
    }

    @Test
    fun `palette foreground and background pairs meet WCAG AA 4_5 to 1 contrast`() {
        val pairs = listOf(
            "TableHeaderText on TableHeaderBlue" to (AuditPalette.TableHeaderText to AuditPalette.TableHeaderBlue),
            "White on PrimaryBlue" to (Color.White to AuditPalette.PrimaryBlue),
            "White on SecondaryTeal" to (Color.White to AuditPalette.SecondaryTeal),
            "White on StatusPassGreen" to (Color.White to AuditPalette.StatusPassGreen),
            "White on StatusWarnAmber" to (Color.White to AuditPalette.StatusWarnAmber),
            "White on StatusFailRed" to (Color.White to AuditPalette.StatusFailRed),
            "TextPrimary on SurfaceBackground" to (AuditPalette.TextPrimary to AuditPalette.SurfaceBackground),
            "TextPrimary on CardSurface" to (AuditPalette.TextPrimary to AuditPalette.CardSurface),
            "TextSecondary on SurfaceBackground" to (AuditPalette.TextSecondary to AuditPalette.SurfaceBackground),
            "TextSecondary on CardSurface" to (AuditPalette.TextSecondary to AuditPalette.CardSurface),
            "PrimaryBlue on CardSurface" to (AuditPalette.PrimaryBlue to AuditPalette.CardSurface),
            "StatusPassGreen on CardSurface" to (AuditPalette.StatusPassGreen to AuditPalette.CardSurface),
            "StatusWarnAmber on CardSurface" to (AuditPalette.StatusWarnAmber to AuditPalette.CardSurface),
            "StatusFailRed on CardSurface" to (AuditPalette.StatusFailRed to AuditPalette.CardSurface),
            "White on HeroGradientStart" to (Color.White to AuditPalette.HeroGradientStart),
            "White on HeroGradientMid" to (Color.White to AuditPalette.HeroGradientMid),
            "White on HeroGradientEnd" to (Color.White to AuditPalette.HeroGradientEnd),
            "White on SkyAccent" to (Color.White to AuditPalette.SkyAccent),
            "White on IndigoAccent" to (Color.White to AuditPalette.IndigoAccent),
            "White on PlumAccent" to (Color.White to AuditPalette.PlumAccent),
            "TextPrimary on SkyTint" to (AuditPalette.TextPrimary to AuditPalette.SkyTint),
            "TextPrimary on IndigoTint" to (AuditPalette.TextPrimary to AuditPalette.IndigoTint),
            "TextPrimary on PlumTint" to (AuditPalette.TextPrimary to AuditPalette.PlumTint),
            "TextPrimary on EmeraldTint" to (AuditPalette.TextPrimary to AuditPalette.EmeraldTint),
            "TextPrimary on AmberTint" to (AuditPalette.TextPrimary to AuditPalette.AmberTint),
            "TextPrimary on TealTint" to (AuditPalette.TextPrimary to AuditPalette.TealTint),
            "TextPrimary on RoseTint" to (AuditPalette.TextPrimary to AuditPalette.RoseTint),
            "TextPrimary on WarmCreamSurface" to (AuditPalette.TextPrimary to AuditPalette.WarmCreamSurface),
            "TextPrimary on GoldHighlight" to (AuditPalette.TextPrimary to AuditPalette.GoldHighlight),
            "SkyAccent on SkyTint" to (AuditPalette.SkyAccent to AuditPalette.SkyTint),
            "IndigoAccent on IndigoTint" to (AuditPalette.IndigoAccent to AuditPalette.IndigoTint),
            "PlumAccent on PlumTint" to (AuditPalette.PlumAccent to AuditPalette.PlumTint),
            "StatusPassGreen on EmeraldTint" to (AuditPalette.StatusPassGreen to AuditPalette.EmeraldTint),
            "StatusWarnAmber on AmberTint" to (AuditPalette.StatusWarnAmber to AuditPalette.AmberTint),
            "SecondaryTeal on TealTint" to (AuditPalette.SecondaryTeal to AuditPalette.TealTint),
            "StatusFailRed on RoseTint" to (AuditPalette.StatusFailRed to AuditPalette.RoseTint),
        )
        pairs.forEach { (name, pair) ->
            val ratio = contrastRatio(pair.first, pair.second)
            assertTrue("$name contrast $ratio < 4.5 WCAG AA", ratio >= 4.5)
        }
    }

    @Test
    @Config(qualifiers = "ta-rIN-w360dp-h800dp")
    fun `workspace scaffold has 48dp touch targets 200 percent font scale and Tamil TalkBack help`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        ScreenHelpTopic.entries.forEach { topic ->
            assertTrue(context.getString(topic.titleRes).isNotBlank())
            assertTrue(context.getString(topic.whatToEnterRes).isNotBlank())
            assertTrue(context.getString(topic.whereItPostsRes).isNotBlank())
        }

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 2.0f),
                LocalAppLanguage provides AppLanguage.TA,
            ) {
                MilkAuditTheme {
                    AuditWorkspaceScaffold(
                        title = "வங்கி கணக்கு",
                        societyCode = "TPD 728",
                        yearLabel = "2024-25",
                        isYearLocked = false,
                        appLanguage = AppLanguage.TA,
                        checkStatus = CheckStatus.PASS,
                        isRecalculating = false,
                        activeSection = WorkspaceSection.BANK,
                        onSelectLanguage = {},
                        onNavigateBack = {},
                        onNavigateSection = {},
                        onOpenSettings = {},
                        onBadgeClick = {},
                        onExportClick = {},
                    ) {}
                }
            }
        }

        val helpDescTa = context.getString(R.string.help_btn_desc)
        val settingsDescTa = context.getString(R.string.settings_title)
        val badgeTextTa = context.getString(R.string.badge_all_pass)

        composeRule.onNodeWithContentDescription(helpDescTa).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(settingsDescTa).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(badgeTextTa).assertIsDisplayed()

        val densityPxPerDp = composeRule.density.density
        val minTouchPx = 47.5f * densityPxPerDp
        val clickableNodes = composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)).fetchSemanticsNodes()
        assertTrue(clickableNodes.isNotEmpty())
        clickableNodes.forEach { node ->
            val label = node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
                ?: node.config.getOrNull(SemanticsProperties.Text)?.joinToString()
                ?: "node#${node.id}"
            assertTrue(
                "Control [$label] height ${node.boundsInRoot.height}px < 48dp ($minTouchPx px)",
                node.boundsInRoot.height >= minTouchPx,
            )
            assertTrue(
                "Control [$label] width ${node.boundsInRoot.width}px < 48dp ($minTouchPx px)",
                node.boundsInRoot.width >= minTouchPx,
            )
        }

        composeRule.onNodeWithContentDescription(helpDescTa).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.help_title_bank)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.help_what_to_enter_label)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.help_where_it_posts_label)).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-rIN-w360dp-h800dp")
    fun `workspace scaffold exposes English TalkBack descriptions and help dialog in English mode`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        composeRule.setContent {
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.EN) {
                MilkAuditTheme {
                    AuditWorkspaceScaffold(
                        title = "Bank Account",
                        societyCode = "TPD 728",
                        yearLabel = "2024-25",
                        isYearLocked = false,
                        appLanguage = AppLanguage.EN,
                        checkStatus = CheckStatus.FAIL,
                        isRecalculating = false,
                        activeSection = WorkspaceSection.CHECKS,
                        onSelectLanguage = {},
                        onNavigateBack = {},
                        onNavigateSection = {},
                        onOpenSettings = {},
                        onBadgeClick = {},
                        onExportClick = {},
                    ) {}
                }
            }
        }

        val helpDescEn = context.getString(R.string.help_btn_desc)
        composeRule.onNodeWithContentDescription(helpDescEn).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(context.getString(R.string.badge_blocked)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(helpDescEn).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.help_title_checks)).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ta-rIN-w360dp-h800dp")
    fun `branded loading screens section styles and 5-step walkthrough render cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val styles = WorkspaceSection.entries.map { it.visualStyle() }
        assertTrue(styles.map { it.stepNumber } == (1..WorkspaceSection.entries.size).toList())
        styles.forEach { style ->
            assertTrue(context.getString(style.shortLabelRes).isNotBlank())
            assertTrue(context.getString(style.pointerRes).isNotBlank())
            assertTrue(context.getString(style.phaseRes).isNotBlank())
        }

        var tourDismissed = false
        composeRule.setContent {
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.BILINGUAL) {
                MilkAuditTheme {
                    AuditBrandLoadingScreen()
                    if (!tourDismissed) {
                        AppHowItWorksDialog(onDismiss = { tourDismissed = true })
                    }
                }
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.loading_preparing_workspace)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.how_it_works_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.tour_page_1_title)).assertIsDisplayed()
        repeat(4) {
            composeRule.onNodeWithText(context.getString(R.string.tour_next_btn)).performClick()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithText(context.getString(R.string.tour_page_5_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.tour_done_btn)).performClick()
        composeRule.waitForIdle()
        assertTrue(tourDismissed)
    }

    @Test
    @Config(qualifiers = "en-rIN-w360dp-h800dp")
    fun `section loading content displays localized calculation banner`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        composeRule.setContent {
            CompositionLocalProvider(LocalAppLanguage provides AppLanguage.EN) {
                MilkAuditTheme {
                    AuditSectionLoadingContent(section = WorkspaceSection.MILK)
                }
            }
        }
        composeRule.onNodeWithText(context.getString(R.string.sec_milk_data)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.loading_section_data)).assertIsDisplayed()
    }
}

private fun <T> androidx.compose.ui.semantics.SemanticsConfiguration.getOrNull(
    key: androidx.compose.ui.semantics.SemanticsPropertyKey<T>,
): T? = if (contains(key)) get(key) else null
