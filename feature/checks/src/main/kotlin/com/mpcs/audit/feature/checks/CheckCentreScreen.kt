package com.mpcs.audit.feature.checks

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mpcs.audit.core.data.usecase.NegativePartyStatus
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.SourceScreen
import com.mpcs.audit.core.model.domain.ValidationCheckItem
import com.mpcs.audit.core.model.format.IndianNumberFormatter
import com.mpcs.audit.core.ui.R
import com.mpcs.audit.core.ui.components.AuditSectionLoadingContent
import com.mpcs.audit.core.ui.components.AuditWorkspaceScaffold
import com.mpcs.audit.core.ui.components.BilingualLabel
import com.mpcs.audit.core.ui.components.TamilSafeTextField
import com.mpcs.audit.core.ui.components.WorkspaceSection
import com.mpcs.audit.core.ui.components.scheduleLabelRes
import com.mpcs.audit.core.ui.theme.AuditPalette
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckCentreScreen(
    yearId: String,
    appLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateSection: (WorkspaceSection) -> Unit,
    onOpenSettings: () -> Unit,
    onBadgeClick: () -> Unit,
    onExportClick: () -> Unit,
    onDeepLink: (SourceScreen, ScheduleId?) -> Unit,
    viewModel: CheckCentreViewModel = hiltViewModel(),
) {
    LaunchedEffect(yearId) { viewModel.bindYear(yearId) }

    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val isTablet = LocalConfiguration.current.screenWidthDp >= 840

    var selectedTab by rememberSaveable(yearId) { mutableIntStateOf(0) } // 0 = Checks, 1 = Neg Party, 2 = Translations
    var editTranslationHeadId by rememberSaveable { mutableStateOf<String?>(null) }

    val confirmedMsg = stringResource(R.string.checks_confirmed_snackbar)
    val clearedMsg = stringResource(R.string.checks_cleared_snackbar)
    val transUpdatedMsg = stringResource(R.string.checks_translation_saved_snackbar)
    val exportReadyMsg = stringResource(R.string.checks_export_ready_msg)

    LaunchedEffect(Unit) {
        viewModel.events.collect { ev ->
            when (ev) {
                is CheckCentreEvent.Error -> {
                    snackbarHostState.showSnackbar(ev.message, duration = SnackbarDuration.Short)
                }
                CheckCentreEvent.NegativePartyConfirmed -> {
                    snackbarHostState.showSnackbar(confirmedMsg, duration = SnackbarDuration.Short)
                }
                CheckCentreEvent.NegativePartyCleared -> {
                    snackbarHostState.showSnackbar(clearedMsg, duration = SnackbarDuration.Short)
                }
                CheckCentreEvent.TranslationUpdated -> {
                    snackbarHostState.showSnackbar(transUpdatedMsg, duration = SnackbarDuration.Short)
                }
            }
        }
    }

    val input = liveState?.input
    val result = liveState?.result
    val checkStatus = when {
        result == null -> CheckStatus.WARNING
        result.checkReport.hasBlockingFailures -> CheckStatus.FAIL
        result.checkReport.hasWarnings -> CheckStatus.WARNING
        else -> CheckStatus.PASS
    }

    AuditWorkspaceScaffold(
        title = stringResource(R.string.sec_checks),
        societyCode = input?.society?.code.orEmpty(),
        yearLabel = input?.year?.label.orEmpty(),
        isYearLocked = input?.year?.isLocked == true,
        appLanguage = appLanguage,
        checkStatus = checkStatus,
        isRecalculating = liveState?.isRecalculating == true,
        activeSection = WorkspaceSection.CHECKS,
        onSelectLanguage = onSelectLanguage,
        onNavigateBack = onNavigateBack,
        onNavigateSection = onNavigateSection,
        onOpenSettings = onOpenSettings,
        onBadgeClick = onBadgeClick,
        onExportClick = {
            if (result?.checkReport?.canExportFinalReport == true) {
                onExportClick()
                scope.launch {
                    snackbarHostState.showSnackbar(exportReadyMsg, duration = SnackbarDuration.Short)
                }
            }
        },
        snackbarHostState = snackbarHostState,
    ) {
        if (input == null || result == null) {
            AuditSectionLoadingContent(section = WorkspaceSection.CHECKS)
            return@AuditWorkspaceScaffold
        }

        val isLocked = input.year.isLocked
        val checkItems = result.checkReport.items
        val canExport = result.checkReport.canExportFinalReport
        val negStatuses = remember(input, result) { viewModel.negativePartyStatuses() }
        val missingHeads = remember(input) { viewModel.missingTranslationHeads() }

        val bannerColor = if (canExport) AuditPalette.StatusPassGreen else AuditPalette.StatusFailRed

        Column(modifier = Modifier.fillMaxSize()) {
            // Top gate banner + final report export state
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = bannerColor.copy(alpha = 0.14f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (canExport) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = bannerColor,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = stringResource(
                            if (canExport) R.string.checks_banner_ready else R.string.checks_banner_blocked,
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = bannerColor,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (isTablet) {
                Row(modifier = Modifier.fillMaxSize()) {
                    ValidationChecksList(
                        items = checkItems,
                        heads = input.heads,
                        appLanguage = appLanguage,
                        onDeepLink = onDeepLink,
                        onJumpToNegParty = { selectedTab = 1 },
                        onJumpToTranslations = { selectedTab = 2 },
                        modifier = Modifier.weight(0.55f).fillMaxHeight(),
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                    LazyColumn(
                        modifier = Modifier.weight(0.45f).fillMaxHeight(),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            Text(
                                text = stringResource(R.string.neg_party_section_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.checks_negative_party_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (negStatuses.isEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.neg_party_none),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            items(negStatuses, key = { "neg_${it.headId}" }) { nps ->
                                NegativePartyCard(
                                    status = nps,
                                    isLocked = isLocked,
                                    onConfirm = { viewModel.confirmNegativeParty(nps.headId, nps.closingBalance) },
                                    onClear = { viewModel.clearNegativePartyConfirmation(nps.headId) },
                                )
                            }
                        }

                        item {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text(
                                text = stringResource(R.string.translation_checklist_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.checks_translations_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (missingHeads.isEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.translation_checklist_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            items(missingHeads, key = { "tr_${it.id}" }) { head ->
                                MissingTranslationCard(
                                    head = head,
                                    isLocked = isLocked,
                                    onEdit = { editTranslationHeadId = head.id },
                                )
                            }
                        }
                    }
                }
            } else {
                PrimaryScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 8.dp) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text(text = stringResource(R.string.checks_tab_validation)) },
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text(text = stringResource(R.string.checks_tab_negative_party)) },
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text(text = stringResource(R.string.checks_tab_translations)) },
                    )
                }

                when (selectedTab) {
                    0 -> ValidationChecksList(
                        items = checkItems,
                        heads = input.heads,
                        appLanguage = appLanguage,
                        onDeepLink = onDeepLink,
                        onJumpToNegParty = { selectedTab = 1 },
                        onJumpToTranslations = { selectedTab = 2 },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                    1 -> NegativePartyTab(
                        statuses = negStatuses,
                        isLocked = isLocked,
                        onConfirm = { hid, bal -> viewModel.confirmNegativeParty(hid, bal) },
                        onClear = { hid -> viewModel.clearNegativePartyConfirmation(hid) },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                    2 -> MissingTranslationsTab(
                        missingHeads = missingHeads,
                        isLocked = isLocked,
                        onEditHead = { editTranslationHeadId = it },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            }
        }

        val editHead = editTranslationHeadId?.let { hid ->
            missingHeads.firstOrNull { it.id == hid } ?: input.heads.firstOrNull { it.id == hid }
        }
        if (editHead != null) {
            TranslationEditDialog(
                head = editHead,
                onDismiss = { editTranslationHeadId = null },
                onSave = { nameEn, nameTa ->
                    viewModel.updateHeadBilingualNames(editHead.id, nameEn, nameTa)
                    editTranslationHeadId = null
                },
            )
        }
    }
}

@Composable
private fun ValidationChecksList(
    items: List<ValidationCheckItem>,
    heads: List<Head>,
    appLanguage: AppLanguage,
    onDeepLink: (SourceScreen, ScheduleId?) -> Unit,
    onJumpToNegParty: () -> Unit,
    onJumpToTranslations: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val headsById = remember(heads) { heads.associateBy { it.id } }
    val sorted = remember(items) {
        items.sortedWith(
            compareBy<ValidationCheckItem> {
                when (it.status) {
                    CheckStatus.FAIL -> 0
                    CheckStatus.WARNING -> 1
                    CheckStatus.PASS -> 2
                }
            },
        )
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(sorted, key = { it.checkId }) { item ->
            ValidationCheckCard(
                item = item,
                headsById = headsById,
                appLanguage = appLanguage,
                onDeepLink = onDeepLink,
                onJumpToNegParty = onJumpToNegParty,
                onJumpToTranslations = onJumpToTranslations,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ValidationCheckCard(
    item: ValidationCheckItem,
    headsById: Map<String, Head>,
    appLanguage: AppLanguage,
    onDeepLink: (SourceScreen, ScheduleId?) -> Unit,
    onJumpToNegParty: () -> Unit,
    onJumpToTranslations: () -> Unit,
) {
    val statusColor = when (item.status) {
        CheckStatus.FAIL -> AuditPalette.StatusFailRed
        CheckStatus.WARNING -> AuditPalette.StatusWarnAmber
        CheckStatus.PASS -> AuditPalette.StatusPassGreen
    }
    val statusIcon = when (item.status) {
        CheckStatus.FAIL -> Icons.Default.Clear
        CheckStatus.WARNING -> Icons.Default.Warning
        CheckStatus.PASS -> Icons.Default.CheckCircle
    }
    val statusTextRes = when (item.status) {
        CheckStatus.PASS -> R.string.check_status_pass
        CheckStatus.FAIL -> R.string.check_status_fail
        CheckStatus.WARNING -> R.string.check_status_warn
    }

    val (destScreen, destSched) = remember(item, headsById) {
        resolveDeepLinkTarget(item, headsById)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = statusColor.copy(alpha = 0.08f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(checkTitleRes(item.checkId)),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    color = statusColor,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(
                        text = stringResource(statusTextRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            // Detailed message in active display mode
            val message = when (appLanguage) {
                AppLanguage.TA -> item.messageTa.ifBlank { item.messageEn }
                AppLanguage.EN -> item.messageEn.ifBlank { item.messageTa }
                AppLanguage.BILINGUAL -> "${item.messageEn}\n${item.messageTa}"
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
            )

            // Difference, Screen, and Head metadata
            if (!item.difference.isZero ||
                (item.checkId != CheckIds.CHK_10_UNMAPPED && item.checkId != CheckIds.CHK_WARN_TRANSLATIONS)
            ) {
                Text(
                    text = stringResource(
                        R.string.check_diff_label,
                        IndianNumberFormatter.formatMoney(item.difference),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = if (item.difference.isZero) MaterialTheme.colorScheme.onSurfaceVariant else statusColor,
                )
            }

            val screenName = stringResource(screenLabel(destScreen))
            Text(
                text = stringResource(R.string.check_screen_label, screenName),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            val headDisplay = when {
                !item.targetHeadNameEn.isNullOrBlank() || !item.targetHeadNameTa.isNullOrBlank() -> {
                    val en = item.targetHeadNameEn.orEmpty()
                    val ta = item.targetHeadNameTa.orEmpty()
                    when (appLanguage) {
                        AppLanguage.TA -> ta.ifBlank { en }
                        AppLanguage.EN -> en.ifBlank { ta }
                        AppLanguage.BILINGUAL -> listOf(en, ta).filter { it.isNotBlank() }.distinct().joinToString(" / ")
                    }
                }
                else -> null
            }
            if (headDisplay != null) {
                Text(
                    text = stringResource(R.string.check_head_label, headDisplay),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Action deep links when failing or warning
            if (item.status != CheckStatus.PASS) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedButton(
                        onClick = { onDeepLink(destScreen, destSched) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.check_go_fix, screenName),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }

                    if (item.requiresConfirmation) {
                        Button(
                            onClick = onJumpToNegParty,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(text = stringResource(R.string.neg_party_confirm_btn))
                        }
                    }

                    if (item.checkId == CheckIds.CHK_WARN_TRANSLATIONS) {
                        OutlinedButton(
                            onClick = onJumpToTranslations,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(text = stringResource(R.string.translation_fix_btn))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NegativePartyTab(
    statuses: List<NegativePartyStatus>,
    isLocked: Boolean,
    onConfirm: (String, com.mpcs.audit.core.model.types.Money) -> Unit,
    onClear: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (statuses.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize().padding(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.checks_no_negative_parties),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.checks_negative_party_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        items(statuses, key = { it.headId }) { nps ->
            NegativePartyCard(
                status = nps,
                isLocked = isLocked,
                onConfirm = { onConfirm(nps.headId, nps.closingBalance) },
                onClear = { onClear(nps.headId) },
            )
        }
    }
}

@Composable
private fun NegativePartyCard(
    status: NegativePartyStatus,
    isLocked: Boolean,
    onConfirm: () -> Unit,
    onClear: () -> Unit,
) {
    val isConfirmed = status.isConfirmedForCurrentAmount
    val wasInvalidated = status.wasInvalidatedByAmountChange
    val borderColor = when {
        isConfirmed -> AuditPalette.StatusPassGreen
        wasInvalidated -> AuditPalette.StatusWarnAmber
        else -> AuditPalette.StatusFailRed
    }
    val formattedAmt = IndianNumberFormatter.formatMoney(status.closingBalance)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = borderColor.copy(alpha = 0.08f)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BilingualLabel(textEn = status.labelEn, textTa = status.labelTa)
            Text(
                text = stringResource(scheduleLabelRes(status.schedule)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.checks_closing_balance_label, formattedAmt),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = if (isConfirmed) AuditPalette.StatusPassGreen else AuditPalette.StatusFailRed,
            )

            if (wasInvalidated) {
                Text(
                    text = stringResource(R.string.neg_party_invalidated, formattedAmt),
                    style = MaterialTheme.typography.bodySmall,
                    color = AuditPalette.StatusWarnAmber,
                    fontWeight = FontWeight.Bold,
                )
            } else if (isConfirmed) {
                Text(
                    text = stringResource(R.string.neg_party_confirmed, formattedAmt),
                    style = MaterialTheme.typography.bodySmall,
                    color = AuditPalette.StatusPassGreen,
                    fontWeight = FontWeight.Bold,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isConfirmed) {
                    Button(
                        enabled = !isLocked,
                        onClick = onConfirm,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = stringResource(R.string.neg_party_confirm_btn))
                    }
                } else {
                    OutlinedButton(
                        enabled = !isLocked,
                        onClick = onClear,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = stringResource(R.string.neg_party_clear_btn))
                    }
                }
            }
        }
    }
}

@Composable
private fun MissingTranslationsTab(
    missingHeads: List<Head>,
    isLocked: Boolean,
    onEditHead: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (missingHeads.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize().padding(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.checks_no_missing_translations),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.checks_translations_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        items(missingHeads, key = { it.id }) { head ->
            MissingTranslationCard(
                head = head,
                isLocked = isLocked,
                onEdit = { onEditHead(head.id) },
            )
        }
    }
}

@Composable
private fun MissingTranslationCard(
    head: Head,
    isLocked: Boolean,
    onEdit: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BilingualLabel(textEn = head.nameEn, textTa = head.nameTa)
                if (head.nameEn.isBlank()) {
                    Text(
                        text = stringResource(R.string.checks_missing_english),
                        style = MaterialTheme.typography.bodySmall,
                        color = AuditPalette.StatusWarnAmber,
                    )
                }
                if (head.nameTa.isBlank()) {
                    Text(
                        text = stringResource(R.string.checks_missing_tamil),
                        style = MaterialTheme.typography.bodySmall,
                        color = AuditPalette.StatusWarnAmber,
                    )
                }
            }
            if (!isLocked) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                }
            }
        }
    }
}

@Composable
private fun TranslationEditDialog(
    head: Head,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var nameEn by rememberSaveable(head.id) { mutableStateOf(head.nameEn) }
    var nameTa by rememberSaveable(head.id) { mutableStateOf(head.nameTa) }
    var showError by rememberSaveable(head.id) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.translation_edit_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TamilSafeTextField(
                    value = nameEn,
                    onValueChange = { nameEn = it; showError = false },
                    label = stringResource(R.string.checks_name_english),
                    isError = showError && nameEn.isBlank() && nameTa.isBlank(),
                )
                TamilSafeTextField(
                    value = nameTa,
                    onValueChange = { nameTa = it; showError = false },
                    label = stringResource(R.string.checks_name_tamil),
                    isError = showError && nameEn.isBlank() && nameTa.isBlank(),
                )
                if (showError) {
                    Text(
                        text = stringResource(R.string.checks_at_least_one_name),
                        color = AuditPalette.StatusFailRed,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (nameEn.isBlank() && nameTa.isBlank()) {
                        showError = true
                    } else {
                        onSave(nameEn.trim(), nameTa.trim())
                    }
                },
            ) {
                Text(text = stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.cancel)) }
        },
    )
}

private object CheckIds {
    const val CHK_1_RC_BALANCE = "CHK_1_RC_BALANCE"
    const val CHK_2_TRADING_PL_BALANCE = "CHK_2_TRADING_PL_BALANCE"
    const val CHK_3_CASH_CB = "CHK_3_CASH_CB"
    const val CHK_4_BANK_CB = "CHK_4_BANK_CB"
    const val CHK_5_UNION_RECEIPT = "CHK_5_UNION_RECEIPT"
    const val CHK_6_BS_BALANCE = "CHK_6_BS_BALANCE"
    const val CHK_7_OPENING_AGREE = "CHK_7_OPENING_AGREE"
    const val CHK_8_SCH6_LIMIT = "CHK_8_SCH6_LIMIT"
    const val CHK_9_NEGATIVE_PARTY = "CHK_9_NEGATIVE_PARTY"
    const val CHK_10_UNMAPPED = "CHK_10_UNMAPPED"
    const val CHK_WARN_TRANSLATIONS = "CHK_WARN_TRANSLATIONS"
}

private fun checkTitleRes(checkId: String): Int = when (checkId) {
    CheckIds.CHK_1_RC_BALANCE -> R.string.chk_rc_balance_title
    CheckIds.CHK_2_TRADING_PL_BALANCE -> R.string.chk_trading_pl_bs_title
    CheckIds.CHK_3_CASH_CB -> R.string.chk_cash_cb_title
    CheckIds.CHK_4_BANK_CB -> R.string.chk_bank_cb_title
    CheckIds.CHK_5_UNION_RECEIPT -> R.string.chk_union_diff_title
    CheckIds.CHK_6_BS_BALANCE -> R.string.chk_bs_balance_title
    CheckIds.CHK_7_OPENING_AGREE -> R.string.chk_opening_agree_title
    CheckIds.CHK_8_SCH6_LIMIT -> R.string.chk_sch6_limit_title
    CheckIds.CHK_9_NEGATIVE_PARTY -> R.string.chk_neg_party_title
    CheckIds.CHK_10_UNMAPPED -> R.string.chk_unmapped_title
    CheckIds.CHK_WARN_TRANSLATIONS -> R.string.chk_warn_translations_title
    else -> R.string.sec_checks
}

private fun resolveDeepLinkTarget(
    item: ValidationCheckItem,
    headsById: Map<String, Head>,
): Pair<SourceScreen, ScheduleId?> = when (item.checkId) {
    // Until Statements screen activates in Phase 4, link R&C / Trading / BS failures to their primary fix screens.
    CheckIds.CHK_1_RC_BALANCE -> SourceScreen.UNION to null
    CheckIds.CHK_2_TRADING_PL_BALANCE -> SourceScreen.SCHEDULES to ScheduleId.SCH_1_TRADING_EXPENSES
    CheckIds.CHK_6_BS_BALANCE -> SourceScreen.STOCK_AND_MANUAL to null
    CheckIds.CHK_8_SCH6_LIMIT -> SourceScreen.SCHEDULES to ScheduleId.SCH_6_NET_PROFIT_SHARE
    CheckIds.CHK_9_NEGATIVE_PARTY -> {
        val sched = item.targetHeadId?.let { headsById[it]?.schedule }
        SourceScreen.SCHEDULES to sched
    }
    else -> item.targetScreen to null
}

private fun screenLabel(screen: SourceScreen): Int = when (screen) {
    SourceScreen.OPENING -> R.string.sec_opening_data
    SourceScreen.MILK -> R.string.sec_milk_data
    SourceScreen.DAYBOOK -> R.string.sec_daybook
    SourceScreen.BANK -> R.string.sec_bank
    SourceScreen.UNION -> R.string.sec_union_calc
    SourceScreen.SCHEDULES -> R.string.sec_schedules
    SourceScreen.STOCK_AND_MANUAL -> R.string.sec_stock_manual
    SourceScreen.STATEMENTS -> R.string.sec_statements
}
