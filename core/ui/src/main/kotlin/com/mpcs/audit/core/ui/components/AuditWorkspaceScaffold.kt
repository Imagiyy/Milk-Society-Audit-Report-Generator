package com.mpcs.audit.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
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

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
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
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cancel))
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                        )
                        if (!moveLangToggleBelowAppBar) {
                            TopBarLanguageToggle(current = appLanguage, onSelect = onSelectLanguage)
                        }
                        ScreenHelpIconButton(topic = ScreenHelpTopic.fromWorkspaceSection(activeSection))
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings_title))
                        }
                    }
                    if (moveLangToggleBelowAppBar) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TopBarLanguageToggle(current = appLanguage, onSelect = onSelectLanguage)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                }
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
                            .width(230.dp)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        WorkspaceSection.entries.forEach { section ->
                            NavigationDrawerItem(
                                selected = activeSection == section,
                                onClick = { onNavigateSection(section) },
                                label = {
                                    Text(
                                        text = stringResource(section.titleRes),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        content()
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    content()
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
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
