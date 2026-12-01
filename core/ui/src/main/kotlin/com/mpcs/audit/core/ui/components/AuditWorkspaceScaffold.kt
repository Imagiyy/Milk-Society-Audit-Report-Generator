package com.mpcs.audit.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.ui.R
import com.mpcs.audit.core.ui.theme.AuditPalette

enum class WorkspaceSection(val titleRes: Int) {
    OPENING(R.string.sec_opening_data),
    MILK(R.string.sec_milk_data),
    DAYBOOK(R.string.sec_daybook),
    BANK(R.string.sec_bank),
    UNION(R.string.sec_union_calc),
    SCHEDULES(R.string.sec_schedules),
    STOCK_MANUAL(R.string.sec_stock_manual),
    STATEMENTS(R.string.sec_statements),
    CHECKS(R.string.sec_checks),
    REPORT(R.string.sec_report),
}

/**
 * Adaptive phone (`< 600dp`) and tablet (`>= 600dp` two-pane) workspace shell shared
 * by all audit-year entry and reporting screens (Sections 2, 3A.6, 6).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuditWorkspaceScaffold(
    title: String,
    societyCode: String,
    yearLabel: String,
    isYearLocked: Boolean,
    appLanguage: AppLanguage,
    checkStatus: CheckStatus,
    isRecalculating: Boolean,
    activeSection: WorkspaceSection?,
    onSelectLanguage: (AppLanguage) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateSection: (WorkspaceSection) -> Unit,
    onOpenSettings: () -> Unit,
    onBadgeClick: () -> Unit,
    onExportClick: () -> Unit,
    snackbarHostState: SnackbarHostState = SnackbarHostState(),
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val config = LocalConfiguration.current
    val isTablet = config.screenWidthDp >= 600
    val moveLangToggleBelowAppBar = !isTablet || LocalDensity.current.fontScale >= 1.5f
    val activeStyle = activeSection?.visualStyle()
    var stepMenuExpanded by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AuditPalette.topBarGradient())
                        .statusBarsPadding(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cancel),
                                tint = Color.White,
                            )
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                        )
                        if (!moveLangToggleBelowAppBar) {
                            TopBarLanguageToggle(
                                current = appLanguage,
                                onSelect = onSelectLanguage,
                                onDarkBackground = true,
                            )
                        }
                        ScreenHelpIconButton(
                            topic = ScreenHelpTopic.fromWorkspaceSection(activeSection),
                            tint = Color.White,
                        )
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = stringResource(R.string.settings_title),
                                tint = Color.White,
                            )
                        }
                    }
                }

                val showPhoneStepBar = !isTablet && activeStyle != null
                if (moveLangToggleBelowAppBar || showPhoneStepBar) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = AuditPalette.SubHeaderSurface,
                    ) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (showPhoneStepBar && activeStyle != null) {
                                Box {
                                    OutlinedButton(
                                        onClick = { stepMenuExpanded = true },
                                        border = BorderStroke(1.dp, activeStyle.accentColor),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = activeStyle.tintColor,
                                            contentColor = activeStyle.accentColor,
                                        ),
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                    ) {
                                        Text(
                                            text = stringResource(
                                                R.string.step_badge_fmt,
                                                activeStyle.stepNumber,
                                                WorkspaceSection.entries.size,
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                        Icon(
                                            imageVector = Icons.Default.ArrowDropDown,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = stepMenuExpanded,
                                        onDismissRequest = { stepMenuExpanded = false },
                                    ) {
                                        WorkspaceSection.entries.forEach { section ->
                                            val itemStyle = section.visualStyle()
                                            val selected = section == activeSection
                                            DropdownMenuItem(
                                                onClick = {
                                                    stepMenuExpanded = false
                                                    onNavigateSection(section)
                                                },
                                                leadingIcon = {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(26.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (selected) itemStyle.accentColor else itemStyle.tintColor,
                                                            ),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        @Suppress("HardcodedText")
                                                        Text(
                                                            text = "${itemStyle.stepNumber}",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = if (selected) Color.White else itemStyle.accentColor,
                                                        )
                                                    }
                                                },
                                                text = {
                                                    Text(
                                                        text = stringResource(section.titleRes),
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (selected) itemStyle.accentColor else AuditPalette.TextPrimary,
                                                    )
                                                },
                                                trailingIcon = if (selected) {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = null,
                                                            tint = itemStyle.accentColor,
                                                        )
                                                    }
                                                } else null,
                                            )
                                        }
                                    }
                                }

                                activeStyle.nextSection?.let { nextSec ->
                                    val nextStyle = nextSec.visualStyle()
                                    OutlinedButton(
                                        onClick = { onNavigateSection(nextSec) },
                                        border = BorderStroke(1.dp, AuditPalette.PrimaryBlue),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = Color.White,
                                            contentColor = AuditPalette.PrimaryBlue,
                                        ),
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                    ) {
                                        Text(
                                            text = stringResource(
                                                R.string.next_step_btn_fmt,
                                                stringResource(nextStyle.shortLabelRes),
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    }
                                }
                            }

                            if (moveLangToggleBelowAppBar) {
                                TopBarLanguageToggle(
                                    current = appLanguage,
                                    onSelect = onSelectLanguage,
                                    onDarkBackground = false,
                                )
                            }
                        }
                    }
                }
                if (activeStyle != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(AuditPalette.SubHeaderSurface)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        WorkspaceSection.entries.forEach { sec ->
                            val st = sec.visualStyle()
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        when {
                                            st.stepNumber == activeStyle.stepNumber -> AuditPalette.SecondaryTeal
                                            st.stepNumber < activeStyle.stepNumber -> AuditPalette.PrimaryBlue
                                            else -> AuditPalette.CardBorderWarm
                                        },
                                    ),
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            }
        },
        bottomBar = {
            PersistentAuditFooter(
                societyCode = societyCode,
                yearLabel = yearLabel,
                checkStatus = checkStatus,
                isRecalculating = isRecalculating,
                onBadgeClick = onBadgeClick,
                onExportClick = onExportClick,
            )
        },
        floatingActionButton = floatingActionButton,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (isYearLocked) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = AuditPalette.StatusWarnAmber,
                ) {
                    Text(
                        text = stringResource(R.string.locked_year_banner),
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            if (isTablet) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .width(248.dp)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .background(AuditPalette.SubHeaderSurface)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        WorkspaceSection.entries.forEach { section ->
                            val itemStyle = section.visualStyle()
                            val selected = activeSection == section
                            NavigationDrawerItem(
                                selected = selected,
                                onClick = { onNavigateSection(section) },
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = itemStyle.tintColor,
                                    selectedTextColor = itemStyle.accentColor,
                                    selectedIconColor = itemStyle.accentColor,
                                    unselectedContainerColor = Color.Transparent,
                                ),
                                icon = {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) itemStyle.accentColor else itemStyle.tintColor,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        @Suppress("HardcodedText")
                                        Text(
                                            text = "${itemStyle.stepNumber}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) Color.White else itemStyle.accentColor,
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = stringResource(section.titleRes),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    )
                                },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.outlineVariant),
                    )
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(
                            modifier = Modifier.widthIn(max = 980.dp).fillMaxSize(),
                        ) {
                            if (activeSection != null && activeStyle != null) {
                                PageGuidePointerStrip(
                                    pointerText = stringResource(activeStyle.pointerRes),
                                    accentColor = activeStyle.accentColor,
                                    containerColor = activeStyle.tintColor,
                                    helpTopic = ScreenHelpTopic.fromWorkspaceSection(activeSection),
                                    stepNumber = activeStyle.stepNumber,
                                    nextStepLabel = activeStyle.nextSection?.let { nextSec ->
                                        stringResource(
                                            R.string.next_step_btn_fmt,
                                            stringResource(nextSec.visualStyle().shortLabelRes),
                                        )
                                    },
                                    onNextStepClick = activeStyle.nextSection?.let { nextSec ->
                                        { onNavigateSection(nextSec) }
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                content()
                            }
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (activeSection != null && activeStyle != null) {
                        PageGuidePointerStrip(
                            pointerText = stringResource(activeStyle.pointerRes),
                            accentColor = activeStyle.accentColor,
                            containerColor = activeStyle.tintColor,
                            helpTopic = ScreenHelpTopic.fromWorkspaceSection(activeSection),
                            stepNumber = activeStyle.stepNumber,
                            nextStepLabel = activeStyle.nextSection?.let { nextSec ->
                                stringResource(
                                    R.string.next_step_btn_fmt,
                                    stringResource(nextSec.visualStyle().shortLabelRes),
                                )
                            },
                            onNextStepClick = activeStyle.nextSection?.let { nextSec ->
                                { onNavigateSection(nextSec) }
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        content()
                    }
                }
            }
        }
    }
}

/**
 * Clickable computed summary card highlighting that the figure is tappable for posting trace.
 */
@Composable
fun ComputedTraceCard(
    titleEn: String,
    titleTa: String,
    formattedAmount: String,
    onClickTrace: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
) {
    val stackVertically = LocalDensity.current.fontScale >= 1.5f && LocalConfiguration.current.screenWidthDp < 500
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClickTrace),
        color = Color.White,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(accentColor),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (stackVertically) {
                    BilingualLabel(
                        textEn = titleEn,
                        textTa = titleTa,
                        language = com.mpcs.audit.core.ui.locale.LocalAppLanguage.current,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = formattedAmount,
                        style = MaterialTheme.typography.titleMedium,
                        color = accentColor,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BilingualLabel(
                            textEn = titleEn,
                            textTa = titleTa,
                            language = com.mpcs.audit.core.ui.locale.LocalAppLanguage.current,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formattedAmount,
                            style = MaterialTheme.typography.titleMedium,
                            color = accentColor,
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.tap_for_trace_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = accentColor,
                )
            }
        }
    }
}
