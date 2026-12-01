package com.mpcs.audit.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CompassCalibration
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mpcs.audit.core.ui.R
import com.mpcs.audit.core.ui.theme.AuditPalette

/**
 * Unified Japanese 3-Color visual metadata (Ai-iro structure + Shu-iro focal accent)
 * with step numbers (1..10), icons, and bilingual action pointers for every workspace section.
 */
data class WorkspaceVisualStyle(
    val stepNumber: Int,
    val shortLabelRes: Int,
    val pointerRes: Int,
    val phaseRes: Int,
    val accentColor: Color,
    val tintColor: Color,
    val icon: ImageVector,
    val nextSection: WorkspaceSection?,
)

fun WorkspaceSection.visualStyle(): WorkspaceVisualStyle = when (this) {
    WorkspaceSection.OPENING -> WorkspaceVisualStyle(
        stepNumber = 1,
        shortLabelRes = R.string.short_sec_opening,
        pointerRes = R.string.pointer_opening,
        phaseRes = R.string.phase_setup,
        accentColor = AuditPalette.PrimaryBlue,
        tintColor = AuditPalette.IndigoTint,
        icon = Icons.Default.AccountBalanceWallet,
        nextSection = WorkspaceSection.MILK,
    )
    WorkspaceSection.MILK -> WorkspaceVisualStyle(
        stepNumber = 2,
        shortLabelRes = R.string.short_sec_milk,
        pointerRes = R.string.pointer_milk,
        phaseRes = R.string.phase_transactions,
        accentColor = AuditPalette.PrimaryBlue,
        tintColor = AuditPalette.IndigoTint,
        icon = Icons.Default.LocalDrink,
        nextSection = WorkspaceSection.DAYBOOK,
    )
    WorkspaceSection.DAYBOOK -> WorkspaceVisualStyle(
        stepNumber = 3,
        shortLabelRes = R.string.short_sec_daybook,
        pointerRes = R.string.pointer_daybook,
        phaseRes = R.string.phase_transactions,
        accentColor = AuditPalette.PrimaryBlue,
        tintColor = AuditPalette.IndigoTint,
        icon = Icons.Default.MenuBook,
        nextSection = WorkspaceSection.BANK,
    )
    WorkspaceSection.BANK -> WorkspaceVisualStyle(
        stepNumber = 4,
        shortLabelRes = R.string.short_sec_bank,
        pointerRes = R.string.pointer_bank,
        phaseRes = R.string.phase_transactions,
        accentColor = AuditPalette.PrimaryBlue,
        tintColor = AuditPalette.IndigoTint,
        icon = Icons.Default.AccountBalance,
        nextSection = WorkspaceSection.UNION,
    )
    WorkspaceSection.UNION -> WorkspaceVisualStyle(
        stepNumber = 5,
        shortLabelRes = R.string.short_sec_union,
        pointerRes = R.string.pointer_union,
        phaseRes = R.string.phase_transactions,
        accentColor = AuditPalette.PrimaryBlue,
        tintColor = AuditPalette.IndigoTint,
        icon = Icons.Default.SyncAlt,
        nextSection = WorkspaceSection.SCHEDULES,
    )
    WorkspaceSection.SCHEDULES -> WorkspaceVisualStyle(
        stepNumber = 6,
        shortLabelRes = R.string.short_sec_schedules,
        pointerRes = R.string.pointer_schedules,
        phaseRes = R.string.phase_schedules,
        accentColor = AuditPalette.PrimaryBlue,
        tintColor = AuditPalette.IndigoTint,
        icon = Icons.Default.TableChart,
        nextSection = WorkspaceSection.STOCK_MANUAL,
    )
    WorkspaceSection.STOCK_MANUAL -> WorkspaceVisualStyle(
        stepNumber = 7,
        shortLabelRes = R.string.short_sec_stock,
        pointerRes = R.string.pointer_stock,
        phaseRes = R.string.phase_schedules,
        accentColor = AuditPalette.PrimaryBlue,
        tintColor = AuditPalette.IndigoTint,
        icon = Icons.Default.Inventory2,
        nextSection = WorkspaceSection.STATEMENTS,
    )
    WorkspaceSection.STATEMENTS -> WorkspaceVisualStyle(
        stepNumber = 8,
        shortLabelRes = R.string.short_sec_statements,
        pointerRes = R.string.pointer_statements,
        phaseRes = R.string.phase_verify_export,
        accentColor = AuditPalette.SecondaryTeal, // Shu-iro focal accent for review/verify/export finish
        tintColor = AuditPalette.TealTint,
        icon = Icons.Default.Assessment,
        nextSection = WorkspaceSection.CHECKS,
    )
    WorkspaceSection.CHECKS -> WorkspaceVisualStyle(
        stepNumber = 9,
        shortLabelRes = R.string.short_sec_checks,
        pointerRes = R.string.pointer_checks,
        phaseRes = R.string.phase_verify_export,
        accentColor = AuditPalette.SecondaryTeal,
        tintColor = AuditPalette.TealTint,
        icon = Icons.Default.VerifiedUser,
        nextSection = WorkspaceSection.REPORT,
    )
    WorkspaceSection.REPORT -> WorkspaceVisualStyle(
        stepNumber = 10,
        shortLabelRes = R.string.short_sec_report,
        pointerRes = R.string.pointer_report,
        phaseRes = R.string.phase_verify_export,
        accentColor = AuditPalette.SecondaryTeal,
        tintColor = AuditPalette.TealTint,
        icon = Icons.Default.PictureAsPdf,
        nextSection = null,
    )
}

/**
 * Editorial Japanese-palette contextual pointer strip ("What to do on this page") with
 * step indicator, collapsible detailed posting guide, and accessible Next Step CTA.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PageGuidePointerStrip(
    pointerText: String,
    accentColor: Color,
    containerColor: Color,
    helpTopic: ScreenHelpTopic,
    modifier: Modifier = Modifier,
    stepNumber: Int? = null,
    totalSteps: Int = WorkspaceSection.entries.size,
    nextStepLabel: String? = null,
    onNextStepClick: (() -> Unit)? = null,
    initiallyExpanded: Boolean = false,
) {
    var expanded by rememberSaveable(helpTopic.name) { mutableStateOf(initiallyExpanded) }
    val toggleDesc = stringResource(if (expanded) R.string.guide_collapse_desc else R.string.guide_expand_desc)
    val pointerColor = AuditPalette.SecondaryTeal // 10% Shu-iro accent focuses user's eye on the pointer

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(pointerColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Lightbulb,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (stepNumber != null) {
                        Text(
                            text = stringResource(R.string.step_pill_fmt, stepNumber, totalSteps),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = pointerColor,
                        )
                    }
                    Text(
                        text = stringResource(R.string.pointer_prefix_fmt, pointerText),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = AuditPalette.TextPrimary,
                    )
                }
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = toggleDesc,
                        tint = accentColor,
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AuditPalette.CardBorderWarm),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.help_what_to_enter_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = AuditPalette.PrimaryBlue,
                        )
                        Text(
                            text = stringResource(helpTopic.whatToEnterRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = AuditPalette.TextPrimary,
                        )
                        Text(
                            text = stringResource(R.string.help_where_it_posts_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = pointerColor,
                        )
                        Text(
                            text = stringResource(helpTopic.whereItPostsRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = AuditPalette.TextPrimary,
                        )
                    }
                }
            }

            if (nextStepLabel != null && onNextStepClick != null) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedButton(
                        onClick = onNextStepClick,
                        border = BorderStroke(1.2.dp, pointerColor),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White,
                            contentColor = pointerColor,
                        ),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Text(
                            text = nextStepLabel,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

private data class TourStepSpec(
    val titleRes: Int,
    val bodyRes: Int,
    val pointerRes: Int,
    val accentColor: Color,
    val tintColor: Color,
    val icon: ImageVector,
)

/**
 * Interactive 5-stage bilingual walkthrough using the Japanese 3-color palette
 * (Ai-iro structure + Shu-iro focal accent on Washi surface).
 */
@Composable
fun AppHowItWorksDialog(
    onDismiss: () -> Unit,
) {
    val pages = remember {
        listOf(
            TourStepSpec(
                titleRes = R.string.tour_page_1_title,
                bodyRes = R.string.tour_page_1_body,
                pointerRes = R.string.tour_page_1_pointer,
                accentColor = AuditPalette.PrimaryBlue,
                tintColor = AuditPalette.IndigoTint,
                icon = Icons.Default.AccountBalance,
            ),
            TourStepSpec(
                titleRes = R.string.tour_page_2_title,
                bodyRes = R.string.tour_page_2_body,
                pointerRes = R.string.tour_page_2_pointer,
                accentColor = AuditPalette.PrimaryBlue,
                tintColor = AuditPalette.IndigoTint,
                icon = Icons.Default.AccountBalanceWallet,
            ),
            TourStepSpec(
                titleRes = R.string.tour_page_3_title,
                bodyRes = R.string.tour_page_3_body,
                pointerRes = R.string.tour_page_3_pointer,
                accentColor = AuditPalette.PrimaryBlue,
                tintColor = AuditPalette.IndigoTint,
                icon = Icons.Default.MenuBook,
            ),
            TourStepSpec(
                titleRes = R.string.tour_page_4_title,
                bodyRes = R.string.tour_page_4_body,
                pointerRes = R.string.tour_page_4_pointer,
                accentColor = AuditPalette.SecondaryTeal, // Shu-iro for verification milestone
                tintColor = AuditPalette.TealTint,
                icon = Icons.Default.VerifiedUser,
            ),
            TourStepSpec(
                titleRes = R.string.tour_page_5_title,
                bodyRes = R.string.tour_page_5_body,
                pointerRes = R.string.tour_page_5_pointer,
                accentColor = AuditPalette.SecondaryTeal,
                tintColor = AuditPalette.TealTint,
                icon = Icons.Default.Backup,
            ),
        )
    }

    var pageIndex by remember { mutableIntStateOf(0) }
    val current = pages[pageIndex]

    AlertDialog(
        containerColor = AuditPalette.SurfaceBackground,
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.how_it_works_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = AuditPalette.TableHeaderBlue,
                )
                Text(
                    text = stringResource(R.string.tour_step_indicator, pageIndex + 1, pages.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = AuditPalette.SecondaryTeal,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    pages.forEachIndexed { idx, _ ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    when {
                                        idx == pageIndex -> AuditPalette.SecondaryTeal
                                        idx < pageIndex -> AuditPalette.PrimaryBlue
                                        else -> AuditPalette.CardBorderWarm
                                    },
                                ),
                        )
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = current.tintColor),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, current.accentColor.copy(alpha = 0.25f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(current.accentColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = current.icon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Text(
                            text = stringResource(current.titleRes),
                            style = MaterialTheme.typography.titleMedium,
                            color = AuditPalette.TextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Text(
                    text = stringResource(current.bodyRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AuditPalette.TextPrimary,
                )

                Surface(
                    color = AuditPalette.TealTint,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AuditPalette.SecondaryTeal.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Default.CompassCalibration,
                            contentDescription = null,
                            tint = AuditPalette.SecondaryTeal,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(current.pointerRes),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = AuditPalette.TextPrimary,
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (pageIndex < pages.lastIndex) {
                Button(
                    onClick = { pageIndex++ },
                    colors = ButtonDefaults.buttonColors(containerColor = AuditPalette.SecondaryTeal),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text(text = stringResource(R.string.tour_next_btn))
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            } else {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = AuditPalette.PrimaryBlue),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text(text = stringResource(R.string.tour_done_btn))
                }
            }
        },
        dismissButton = {
            if (pageIndex > 0) {
                TextButton(
                    onClick = { pageIndex-- },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text(text = stringResource(R.string.tour_prev_btn))
                }
            } else {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text(text = stringResource(R.string.close))
                }
            }
        },
    )
}
