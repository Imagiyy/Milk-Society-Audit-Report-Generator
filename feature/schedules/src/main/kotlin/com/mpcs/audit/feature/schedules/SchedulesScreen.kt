package com.mpcs.audit.feature.schedules

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mpcs.audit.core.model.assumptions.Sch6BaseProfitMode
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.FixedDeposit
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.Sch6EntryMode
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.Schedule6Row
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.ScheduleRowResult
import com.mpcs.audit.core.model.format.IndianNumberFormatter
import com.mpcs.audit.core.model.types.BasisPoints
import com.mpcs.audit.core.model.types.Money
import com.mpcs.audit.core.ui.R
import com.mpcs.audit.core.ui.components.AuditSectionLoadingContent
import com.mpcs.audit.core.ui.components.AuditWorkspaceScaffold
import com.mpcs.audit.core.ui.components.BilingualLabel
import com.mpcs.audit.core.ui.components.HeadPickerField
import com.mpcs.audit.core.ui.components.MoneyAmountField
import com.mpcs.audit.core.ui.components.PostingTraceSheet
import com.mpcs.audit.core.ui.components.TamilSafeTextField
import com.mpcs.audit.core.ui.components.TraceDialogPayload
import com.mpcs.audit.core.ui.components.WorkspaceSection
import com.mpcs.audit.core.ui.components.scheduleLabelRes
import com.mpcs.audit.core.ui.theme.AuditPalette
import kotlinx.coroutines.launch
import java.util.UUID

private val SCHEDULE_LIST = listOf(
    ScheduleId.SCH_1_TRADING_EXPENSES,
    ScheduleId.SCH_2_EC_EXPENSES,
    ScheduleId.SCH_3_MISC_INCOME,
    ScheduleId.SCH_4_SUNDRY_CREDITORS,
    ScheduleId.SCH_5_SUNDRY_DEBTORS,
    ScheduleId.SCH_6_NET_PROFIT_SHARE,
    ScheduleId.SCH_7_RESERVES_FUNDS,
    ScheduleId.SCH_8_FIXED_DEPOSITS,
    ScheduleId.SCH_9_NON_STATUTORY_RESERVES,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchedulesScreen(
    yearId: String,
    appLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateSection: (WorkspaceSection) -> Unit,
    onOpenSettings: () -> Unit,
    onBadgeClick: () -> Unit,
    onExportClick: () -> Unit,
    initialSchedule: ScheduleId? = null,
    viewModel: SchedulesViewModel = hiltViewModel(),
) {
    LaunchedEffect(yearId) { viewModel.bindYear(yearId) }

    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val initialTab = initialSchedule?.let { SCHEDULE_LIST.indexOf(it).takeIf { i -> i >= 0 } } ?: 0
    var selectedScheduleTab by rememberSaveable(yearId) { mutableIntStateOf(initialTab) }
    LaunchedEffect(initialSchedule) {
        initialSchedule?.let { target ->
            val idx = SCHEDULE_LIST.indexOf(target)
            if (idx >= 0) selectedScheduleTab = idx
        }
    }

    var editColBHeadId by rememberSaveable { mutableStateOf<String?>(null) }
    var editColBOpen by rememberSaveable { mutableStateOf(false) }

    var editLfHeadId by rememberSaveable { mutableStateOf<String?>(null) }
    var editLfSchedName by rememberSaveable { mutableStateOf<String?>(null) }
    var editLfInitial by rememberSaveable { mutableStateOf("") }

    var sch6DialogOpen by rememberSaveable { mutableStateOf(false) }
    var editingSch6RowId by rememberSaveable { mutableStateOf<String?>(null) }

    var fdDialogOpen by rememberSaveable { mutableStateOf(false) }
    var editingFdId by rememberSaveable { mutableStateOf<String?>(null) }

    var sch9DialogOpen by rememberSaveable { mutableStateOf(false) }
    var sch9HeadId by rememberSaveable { mutableStateOf<String?>(null) }

    var sch6BaseText by rememberSaveable(yearId) { mutableStateOf("") }
    var sch6BaseInitialized by rememberSaveable(yearId) { mutableStateOf(false) }
    var sch6CapBannerError by rememberSaveable { mutableStateOf<String?>(null) }

    var activeTrace by remember { mutableStateOf<TraceDialogPayload?>(null) }

    val undoLabel = stringResource(R.string.undo)
    val deletedMsg = stringResource(R.string.deleted_entry_msg)
    LaunchedEffect(Unit) {
        viewModel.events.collect { ev ->
            when (ev) {
                is SchedulesEvent.DeletedSchedule6Row -> {
                    val res = snackbarHostState.showSnackbar("$deletedMsg: ${ev.label}", undoLabel, duration = SnackbarDuration.Short)
                    if (res == SnackbarResult.ActionPerformed) viewModel.undoDeleteSchedule6Row()
                }
                is SchedulesEvent.DeletedFd -> {
                    val res = snackbarHostState.showSnackbar("$deletedMsg: ${ev.label}", undoLabel, duration = SnackbarDuration.Short)
                    if (res == SnackbarResult.ActionPerformed) viewModel.undoDeleteFixedDeposit()
                }
                is SchedulesEvent.Error -> {
                    snackbarHostState.showSnackbar(ev.message, duration = SnackbarDuration.Short)
                }
                else -> Unit
            }
        }
    }

    val input = liveState?.input
    val result = liveState?.result
    LaunchedEffect(input?.year?.sch6BaseOverride) {
        if (input != null && !sch6BaseInitialized) {
            sch6BaseText = input.year.sch6BaseOverride?.toBigDecimal()?.toPlainString().orEmpty()
            sch6BaseInitialized = true
        }
    }

    val checkStatus = when {
        result == null -> CheckStatus.WARNING
        result.checkReport.hasBlockingFailures -> CheckStatus.FAIL
        result.checkReport.hasWarnings -> CheckStatus.WARNING
        else -> CheckStatus.PASS
    }

    AuditWorkspaceScaffold(
        title = stringResource(R.string.sec_schedules),
        societyCode = input?.society?.code.orEmpty(),
        yearLabel = input?.year?.label.orEmpty(),
        isYearLocked = input?.year?.isLocked == true,
        appLanguage = appLanguage,
        checkStatus = checkStatus,
        isRecalculating = liveState?.isRecalculating == true,
        activeSection = WorkspaceSection.SCHEDULES,
        onSelectLanguage = onSelectLanguage,
        onNavigateBack = onNavigateBack,
        onNavigateSection = onNavigateSection,
        onOpenSettings = onOpenSettings,
        onBadgeClick = onBadgeClick,
        onExportClick = onExportClick,
        snackbarHostState = snackbarHostState,
    ) {
        if (input == null || result == null) {
            AuditSectionLoadingContent(section = WorkspaceSection.SCHEDULES)
            return@AuditWorkspaceScaffold
        }
        val isLocked = input.year.isLocked
        val activeSchedule = SCHEDULE_LIST[selectedScheduleTab.coerceIn(0, SCHEDULE_LIST.lastIndex)]
        val scheduleResult = result.schedules.getValue(activeSchedule)

        val isSch1To3 = activeSchedule == ScheduleId.SCH_1_TRADING_EXPENSES ||
            activeSchedule == ScheduleId.SCH_2_EC_EXPENSES ||
            activeSchedule == ScheduleId.SCH_3_MISC_INCOME
        val isSch6 = activeSchedule == ScheduleId.SCH_6_NET_PROFIT_SHARE
        val isSch8 = activeSchedule == ScheduleId.SCH_8_FIXED_DEPOSITS
        val isSch9 = activeSchedule == ScheduleId.SCH_9_NON_STATUTORY_RESERVES

        val hScroll = rememberScrollState()

        Column(modifier = Modifier.fillMaxSize()) {
            PrimaryScrollableTabRow(
                selectedTabIndex = selectedScheduleTab,
                edgePadding = 8.dp,
            ) {
                SCHEDULE_LIST.forEachIndexed { idx, _ ->
                    Tab(
                        selected = selectedScheduleTab == idx,
                        onClick = { selectedScheduleTab = idx },
                        text = { Text(text = stringResource(R.string.sch_tab_short, idx + 1)) },
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        text = stringResource(scheduleLabelRes(activeSchedule)),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                // Sch 1-3 quick button for adding/editing Year-End Due (Col B)
                if (isSch1To3) {
                    item {
                        Button(
                            enabled = !isLocked,
                            onClick = {
                                editColBHeadId = input.heads.firstOrNull { it.schedule == activeSchedule }?.id
                                editColBOpen = true
                            },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.sch_add_col_b_due))
                        }
                    }
                }

                // Sch 6 Base Profit + Cap Status + Add Allocation
                if (isSch6) {
                    item {
                        val undividedOb = input.openingBalances
                            .filter { it.kind == OpeningKind.UNDIVIDED_PROFIT_OB }
                            .fold(Money.ZERO) { acc, ob -> acc + ob.amount }
                        val canEditBase = input.year.assumptions.sch6BaseProfitMode == Sch6BaseProfitMode.EDITABLE_DEFAULT_OB
                        val formattedCap = IndianNumberFormatter.formatMoney(undividedOb)
                        val formattedTotalB = IndianNumberFormatter.formatMoney(scheduleResult.totalB)
                        val overCap = scheduleResult.totalB > undividedOb

                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.sch_6_base_profit_title),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = stringResource(R.string.sch_6_undivided_ob_hint, formattedCap),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = stringResource(R.string.sch_6_allocated_vs_cap, formattedTotalB, formattedCap),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (overCap) AuditPalette.StatusFailRed else AuditPalette.StatusPassGreen,
                                )
                                if (canEditBase) {
                                    val parsedBase = if (sch6BaseText.isBlank()) null else Money.parseOrNull(sch6BaseText)
                                    val baseValid = sch6BaseText.isBlank() || (parsedBase != null && !parsedBase.isNegative)
                                    MoneyAmountField(
                                        rawText = sch6BaseText,
                                        onRawTextChange = { if (!isLocked) sch6BaseText = it; sch6CapBannerError = null },
                                        label = stringResource(R.string.sch_6_base_override_label),
                                        enabled = !isLocked,
                                        isError = !baseValid,
                                    )
                                    Button(
                                        enabled = !isLocked && baseValid,
                                        onClick = {
                                            scope.launch {
                                                sch6CapBannerError = viewModel.saveSch6BaseOverrideResult(parsedBase)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(text = stringResource(R.string.save))
                                    }
                                } else {
                                    Text(
                                        text = stringResource(R.string.sch_6_base_locked_note),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                val displayCapMsg = formatSch6CapError(sch6CapBannerError) ?: if (overCap) {
                                    val excess = scheduleResult.totalB - undividedOb
                                    stringResource(
                                        R.string.sch_6_cap_exceeded_msg,
                                        formattedCap,
                                        IndianNumberFormatter.formatMoney(excess),
                                    )
                                } else null
                                if (displayCapMsg != null) {
                                    Text(
                                        text = displayCapMsg,
                                        color = AuditPalette.StatusFailRed,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Button(
                            enabled = !isLocked,
                            onClick = {
                                editingSch6RowId = null
                                sch6DialogOpen = true
                            },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.sch_6_add_row))
                        }
                    }
                }

                // Sch 8 Add Fixed Deposit
                if (isSch8) {
                    item {
                        Button(
                            enabled = !isLocked,
                            onClick = {
                                editingFdId = null
                                fdDialogOpen = true
                            },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.sch_8_add_fd))
                        }
                    }
                }

                // Sch 9 Non-Statutory Reserves Quick Add / Edit
                if (isSch9) {
                    item {
                        Button(
                            enabled = !isLocked,
                            onClick = {
                                sch9HeadId = input.heads.firstOrNull { it.schedule == ScheduleId.SCH_9_NON_STATUTORY_RESERVES }?.id
                                sch9DialogOpen = true
                            },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.sch_9_edit_reserves))
                        }
                    }
                }

                // Tabular Grid Header (#0D3B66 white text)
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(hScroll),
                    ) {
                        Row(
                            modifier = Modifier
                                .background(AuditPalette.TableHeaderBlue)
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TableHeaderCell(stringResource(R.string.sch_col_sl_lf), 76.dp, TextAlign.Start)
                            TableHeaderCell(stringResource(R.string.sch_col_head), 180.dp, TextAlign.Start)
                            TableHeaderCell(stringResource(if (isSch9) R.string.sch_9_col_a else R.string.sch_col_a), 106.dp, TextAlign.End)
                            TableHeaderCell(stringResource(if (isSch9) R.string.sch_9_col_b else R.string.sch_col_b), 106.dp, TextAlign.End)
                            TableHeaderCell(stringResource(R.string.sch_col_apb), 106.dp, TextAlign.End)
                            TableHeaderCell(stringResource(if (isSch9) R.string.sch_9_col_c else R.string.sch_col_c), 106.dp, TextAlign.End)
                            TableHeaderCell(
                                stringResource(
                                    when {
                                        isSch9 -> R.string.sch_9_col_closing
                                        isSch1To3 -> R.string.sch_col_closing_1_3
                                        else -> R.string.sch_col_closing
                                    },
                                ),
                                116.dp,
                                TextAlign.End,
                            )
                            if (!isLocked && (isSch6 || isSch8)) {
                                Box(modifier = Modifier.width(48.dp))
                            }
                        }

                        if (scheduleResult.rows.isEmpty()) {
                            Text(
                                text = stringResource(R.string.sch_empty_rows),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        } else {
                            scheduleResult.rows.forEach { row ->
                                ScheduleGridRow(
                                    row = row,
                                    activeSchedule = activeSchedule,
                                    isSch1To3 = isSch1To3,
                                    isSch6 = isSch6,
                                    isSch8 = isSch8,
                                    isLocked = isLocked,
                                    onEditLf = {
                                        if (!isSch8 && !isLocked) {
                                            editLfHeadId = row.headId
                                            editLfSchedName = activeSchedule.name
                                            editLfInitial = row.lfNumber
                                        }
                                    },
                                    onEditRow = {
                                        if (!isLocked) {
                                            when {
                                                isSch6 -> {
                                                    editingSch6RowId = input.schedule6Rows.firstOrNull { it.headId == row.headId }?.id
                                                    sch6DialogOpen = true
                                                }
                                                isSch8 -> {
                                                    editingFdId = row.headId
                                                    fdDialogOpen = true
                                                }
                                                isSch9 -> {
                                                    sch9HeadId = row.headId
                                                    sch9DialogOpen = true
                                                }
                                            }
                                        }
                                    },
                                    onEditColB = {
                                        if (isSch1To3 && !isLocked) {
                                            editColBHeadId = row.headId
                                            editColBOpen = true
                                        } else if (isSch6 && !isLocked) {
                                            editingSch6RowId = input.schedule6Rows.firstOrNull { it.headId == row.headId }?.id
                                            sch6DialogOpen = true
                                        } else if (isSch9 && !isLocked) {
                                            sch9HeadId = row.headId
                                            sch9DialogOpen = true
                                        } else {
                                            val col = columnBFor(activeSchedule)
                                            activeTrace = TraceDialogPayload(
                                                titleEn = "${row.labelEn} (Col B)",
                                                titleTa = "${row.labelTa} (B)",
                                                totalFormatted = IndianNumberFormatter.formatMoney(row.colB),
                                                lines = viewModel.tracesForScheduleColumn(activeSchedule, row.headId, col, row.tracePostingLineIds),
                                            )
                                        }
                                    },
                                    onClickComputedCell = { colTitleEn, colTitleTa, amt, col ->
                                        activeTrace = TraceDialogPayload(
                                            titleEn = "${row.labelEn} – $colTitleEn",
                                            titleTa = "${row.labelTa} – $colTitleTa",
                                            totalFormatted = IndianNumberFormatter.formatMoney(amt),
                                            lines = viewModel.tracesForScheduleColumn(activeSchedule, row.headId, col, row.tracePostingLineIds),
                                        )
                                    },
                                    onDeleteRow = {
                                        when {
                                            isSch6 -> {
                                                val s6 = input.schedule6Rows.firstOrNull { it.headId == row.headId }
                                                if (s6 != null) viewModel.deleteSchedule6Row(s6.id, row.labelEn)
                                            }
                                            isSch8 -> viewModel.deleteFixedDeposit(row.headId, row.labelEn)
                                        }
                                    },
                                )
                                HorizontalDivider()
                            }

                            // Totals row
                            Row(
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                                    .padding(vertical = 10.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(modifier = Modifier.width(76.dp))
                                Text(
                                    text = stringResource(R.string.sch_total_row),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(180.dp),
                                )
                                TotalAmountCell(scheduleResult.totalA, 106.dp) {
                                    activeTrace = TraceDialogPayload(
                                        titleEn = "${activeSchedule.name} – Total A",
                                        titleTa = "மொத்தம் A",
                                        totalFormatted = IndianNumberFormatter.formatMoney(scheduleResult.totalA),
                                        lines = viewModel.tracesForScheduleColumn(activeSchedule, null, columnAFor(activeSchedule), emptyList()),
                                    )
                                }
                                TotalAmountCell(scheduleResult.totalB, 106.dp) {
                                    activeTrace = TraceDialogPayload(
                                        titleEn = "${activeSchedule.name} – Total B",
                                        titleTa = "மொத்தம் B",
                                        totalFormatted = IndianNumberFormatter.formatMoney(scheduleResult.totalB),
                                        lines = viewModel.tracesForScheduleColumn(activeSchedule, null, columnBFor(activeSchedule), emptyList()),
                                    )
                                }
                                TotalAmountCell(scheduleResult.totalAPlusB, 106.dp) {
                                    activeTrace = TraceDialogPayload(
                                        titleEn = "${activeSchedule.name} – Total (A+B)",
                                        titleTa = "மொத்தம் (A+B)",
                                        totalFormatted = IndianNumberFormatter.formatMoney(scheduleResult.totalAPlusB),
                                        lines = viewModel.tracesForScheduleColumn(activeSchedule, null, null, emptyList()),
                                    )
                                }
                                TotalAmountCell(scheduleResult.totalC, 106.dp) {
                                    activeTrace = TraceDialogPayload(
                                        titleEn = "${activeSchedule.name} – Total C",
                                        titleTa = "மொத்தம் C",
                                        totalFormatted = IndianNumberFormatter.formatMoney(scheduleResult.totalC),
                                        lines = viewModel.tracesForScheduleColumn(activeSchedule, null, columnCFor(activeSchedule), emptyList()),
                                    )
                                }
                                TotalAmountCell(scheduleResult.totalClosingOrTotal, 116.dp) {
                                    activeTrace = TraceDialogPayload(
                                        titleEn = "${activeSchedule.name} – Closing Total",
                                        titleTa = "இறுதி மொத்தம்",
                                        totalFormatted = IndianNumberFormatter.formatMoney(scheduleResult.totalClosingOrTotal),
                                        lines = viewModel.tracesForScheduleColumn(activeSchedule, null, null, emptyList()),
                                    )
                                }
                                if (!isLocked && (isSch6 || isSch8)) {
                                    Box(modifier = Modifier.width(48.dp))
                                }
                            }
                        }
                    }
                }

                // Sch 9 default & manual heads quick-pick list (always shows the 7 default heads even when 0)
                if (isSch9) {
                    val sch9AllHeads = input.heads
                        .filter { it.schedule == ScheduleId.SCH_9_NON_STATUTORY_RESERVES }
                        .sortedWith(compareBy({ it.sortOrder }, { it.nameEn }))
                    val rowsByHead = scheduleResult.rows.associateBy { it.headId }
                    item {
                        Text(
                            text = stringResource(R.string.sch_9_default_heads_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    items(sch9AllHeads, key = { "sch9_head_${it.id}" }) { head ->
                        val row = rowsByHead[head.id]
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isLocked) {
                                    sch9HeadId = head.id
                                    sch9DialogOpen = true
                                },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    BilingualLabel(textEn = head.nameEn, textTa = head.nameTa)
                                    if (row != null) {
                                        Text(
                                            text = "A: ${IndianNumberFormatter.formatMoney(row.colA)} | B: ${IndianNumberFormatter.formatMoney(row.colB)} | C: ${IndianNumberFormatter.formatMoney(row.colC)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Text(
                                    text = IndianNumberFormatter.formatMoney(row?.closingOrTotal ?: Money.ZERO),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Col B Editor for Sch 1–3
        if (editColBOpen && isSch1To3) {
            val candidateHeads = input.heads.filter { it.schedule == activeSchedule }
            val currentMap = input.scheduleInputs
                .filter { it.schedule == activeSchedule && it.column == ScheduleColumn.COL_B_YEAR_END_DUE }
                .associateBy { it.headId }
            ScheduleColBDialog(
                schedule = activeSchedule,
                candidateHeads = candidateHeads,
                initialHeadId = editColBHeadId ?: candidateHeads.firstOrNull()?.id,
                existingAmountForHead = { hid -> currentMap[hid]?.amount ?: Money.ZERO },
                onCreateManualHead = { en, ta, extras, s6 ->
                    viewModel.createManualHead(en, ta, activeSchedule, extras, s6)
                },
                onDismiss = { editColBOpen = false },
                onSave = { hid, amt ->
                    viewModel.saveDueColB(activeSchedule, hid, amt)
                    editColBOpen = false
                },
            )
        }

        // LF Number Editor
        val lfHead = editLfHeadId
        val lfSchedName = editLfSchedName
        if (lfHead != null && lfSchedName != null) {
            LfNumberDialog(
                initialLf = editLfInitial,
                onDismiss = { editLfHeadId = null; editLfSchedName = null },
                onSave = { newLf ->
                    viewModel.saveLfNumber(ScheduleId.valueOf(lfSchedName), lfHead, newLf)
                    editLfHeadId = null
                    editLfSchedName = null
                },
            )
        }

        // Schedule 6 Row Add/Edit Dialog
        if (sch6DialogOpen) {
            val existingRow = input.schedule6Rows.firstOrNull { it.id == editingSch6RowId }
            val sch6Heads = input.heads.filter { it.schedule == ScheduleId.SCH_6_NET_PROFIT_SHARE }
            val sch7Heads = input.heads.filter { it.schedule == ScheduleId.SCH_7_RESERVES_FUNDS }
            Schedule6RowDialog(
                editing = existingRow,
                existingRows = input.schedule6Rows,
                sch6Heads = sch6Heads,
                onCreateManualHead = { en, ta, extras, s6 ->
                    val mergedExtras = if (s6 == Sch6HeadType.RETAINED && ScheduleId.SCH_7_RESERVES_FUNDS !in extras) {
                        extras + ScheduleId.SCH_7_RESERVES_FUNDS
                    } else {
                        extras
                    }
                    viewModel.createManualHead(en, ta, ScheduleId.SCH_6_NET_PROFIT_SHARE, mergedExtras, s6)
                },
                onDismiss = { sch6DialogOpen = false; editingSch6RowId = null },
                onSaveSuspended = { row ->
                    val err = viewModel.saveSchedule6RowResult(row)
                    if (err == null) {
                        sch6DialogOpen = false
                        editingSch6RowId = null
                        sch6CapBannerError = null
                        null
                    } else {
                        err
                    }
                },
            )
        }

        // Schedule 9 Non-Statutory Reserves Dialog
        if (sch9DialogOpen) {
            val candidateHeads = input.heads
                .filter { it.schedule == ScheduleId.SCH_9_NON_STATUTORY_RESERVES }
                .sortedWith(compareBy({ it.sortOrder }, { it.nameEn }))
            val obMap = input.openingBalances
                .filter { it.kind == OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB && it.headId != null }
                .groupBy { it.headId!! }
                .mapValues { (_, l) -> l.fold(Money.ZERO) { acc, ob -> acc + ob.amount } }
            val madeMap = input.scheduleInputs
                .filter { it.schedule == ScheduleId.SCH_9_NON_STATUTORY_RESERVES && it.column == ScheduleColumn.COL_9B_RESERVATION_MADE }
                .groupBy { it.headId }
                .mapValues { (_, l) -> l.fold(Money.ZERO) { acc, i -> acc + i.amount } }
            val relMap = input.scheduleInputs
                .filter { it.schedule == ScheduleId.SCH_9_NON_STATUTORY_RESERVES && it.column == ScheduleColumn.COL_9C_RESERVATION_RELEASED }
                .groupBy { it.headId }
                .mapValues { (_, l) -> l.fold(Money.ZERO) { acc, i -> acc + i.amount } }
            Schedule9RowDialog(
                candidateHeads = candidateHeads,
                initialHeadId = sch9HeadId ?: candidateHeads.firstOrNull()?.id,
                existingObA = { hid -> obMap[hid] ?: Money.ZERO },
                existingMadeB = { hid -> madeMap[hid] ?: Money.ZERO },
                existingReleasedC = { hid -> relMap[hid] ?: Money.ZERO },
                onCreateManualHead = { en, ta, extras, s6 ->
                    viewModel.createManualHead(en, ta, ScheduleId.SCH_9_NON_STATUTORY_RESERVES, extras, s6)
                },
                onDismiss = { sch9DialogOpen = false },
                onSave = { hid, a, b, c ->
                    viewModel.saveSchedule9Row(hid, a, b, c)
                    sch9DialogOpen = false
                },
            )
        }

        // Schedule 8 FD Dialog
        if (fdDialogOpen) {
            val editingFd = input.fixedDeposits.firstOrNull { it.id == editingFdId }
            val fdHead = input.heads.firstOrNull { it.schedule == ScheduleId.SCH_8_FIXED_DEPOSITS }
            Schedule8FdDialog(
                editing = editingFd,
                defaultHeadId = fdHead?.id.orEmpty(),
                onDismiss = { fdDialogOpen = false; editingFdId = null },
                onSave = { fd ->
                    viewModel.saveFixedDeposit(fd)
                    fdDialogOpen = false
                    editingFdId = null
                },
            )
        }

        activeTrace?.let { payload ->
            PostingTraceSheet(payload = payload, onDismiss = { activeTrace = null })
        }
    }
}

@Composable
private fun TableHeaderCell(label: String, width: Dp, align: TextAlign) {
    Text(
        text = label,
        color = AuditPalette.TableHeaderText,
        style = MaterialTheme.typography.labelLarge,
        textAlign = align,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp),
    )
}

@Composable
private fun TotalAmountCell(amount: Money, width: Dp, onClick: () -> Unit) {
    Text(
        text = IndianNumberFormatter.formatMoney(amount),
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.End,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier
            .width(width)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
    )
}

@Composable
private fun ScheduleGridRow(
    row: ScheduleRowResult,
    activeSchedule: ScheduleId,
    isSch1To3: Boolean,
    isSch6: Boolean,
    isSch8: Boolean,
    isLocked: Boolean,
    onEditLf: () -> Unit,
    onEditRow: () -> Unit,
    onEditColB: () -> Unit,
    onClickComputedCell: (String, String, Money, ScheduleColumn?) -> Unit,
    onDeleteRow: () -> Unit,
) {
    Row(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = 8.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        @Suppress("HardcodedText")
        Text(
            text = "${row.slNo} / ${row.lfNumber}",
            style = MaterialTheme.typography.bodyMedium,
            color = if (!isSch8 && !isLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .width(76.dp)
                .clickable(enabled = !isSch8 && !isLocked, onClick = onEditLf)
                .padding(horizontal = 4.dp, vertical = 6.dp),
        )
        Column(
            modifier = Modifier
                .width(180.dp)
                .clickable(enabled = (isSch6 || isSch8) && !isLocked, onClick = onEditRow)
                .padding(horizontal = 4.dp),
        ) {
            BilingualLabel(textEn = row.labelEn, textTa = row.labelTa)
            if (isSch6 && row.sch6HeadType != null) {
                Text(
                    text = stringResource(
                        if (row.sch6HeadType == Sch6HeadType.RETAINED) R.string.sch_6_type_retained else R.string.sch_6_type_payable,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
        RowAmountCell(row.colA, 106.dp, highlightEdit = false) {
            onClickComputedCell("Col A", "A", row.colA, columnAFor(activeSchedule))
        }
        RowAmountCell(row.colB, 106.dp, highlightEdit = (isSch1To3 || isSch6) && !isLocked) {
            onEditColB()
        }
        RowAmountCell(row.colAPlusB, 106.dp, highlightEdit = false) {
            onClickComputedCell("A + B", "A + B", row.colAPlusB, null)
        }
        RowAmountCell(row.colC, 106.dp, highlightEdit = false) {
            onClickComputedCell("Col C", "C", row.colC, columnCFor(activeSchedule))
        }
        RowAmountCell(row.closingOrTotal, 116.dp, highlightEdit = false, isBold = true) {
            onClickComputedCell("Closing", "இறுதி", row.closingOrTotal, null)
        }
        if (!isLocked && (isSch6 || isSch8)) {
            IconButton(onClick = onDeleteRow, modifier = Modifier.width(48.dp)) {
                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
            }
        }
    }
}

@Composable
private fun RowAmountCell(
    amount: Money,
    width: Dp,
    highlightEdit: Boolean,
    isBold: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        color = if (highlightEdit) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent,
        shape = MaterialTheme.shapes.extraSmall,
        modifier = Modifier
            .width(width)
            .clickable(onClick = onClick),
    ) {
        Text(
            text = IndianNumberFormatter.formatMoney(amount),
            textAlign = TextAlign.End,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isBold || highlightEdit) FontWeight.Bold else FontWeight.Normal,
            color = if (amount.isNegative) AuditPalette.StatusFailRed else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun formatSch6CapError(raw: String?): String? {
    if (raw == null) return null
    if (!raw.startsWith("EXCESS:")) return raw
    val parts = raw.split(":")
    val cap = Money(parts.getOrNull(1)?.toLongOrNull() ?: 0L)
    val excess = Money(parts.getOrNull(2)?.toLongOrNull() ?: 0L)
    return stringResource(
        R.string.sch_6_cap_exceeded_msg,
        IndianNumberFormatter.formatMoney(cap),
        IndianNumberFormatter.formatMoney(excess),
    )
}

@Composable
private fun ScheduleColBDialog(
    schedule: ScheduleId,
    candidateHeads: List<Head>,
    initialHeadId: String?,
    existingAmountForHead: (String) -> Money,
    onCreateManualHead: suspend (String, String, List<ScheduleId>, Sch6HeadType?) -> Head?,
    onDismiss: () -> Unit,
    onSave: (String, Money) -> Unit,
) {
    val startHead = initialHeadId ?: candidateHeads.firstOrNull()?.id
    var selectedHeadId by rememberSaveable(schedule.name, initialHeadId) { mutableStateOf(startHead) }
    var amountText by rememberSaveable(schedule.name, initialHeadId) {
        mutableStateOf(
            startHead?.let { existingAmountForHead(it) }?.takeIf { !it.isZero }?.toBigDecimal()?.toPlainString().orEmpty(),
        )
    }
    var showErr by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.sch_edit_col_b_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HeadPickerField(
                    heads = candidateHeads,
                    selectedHeadId = selectedHeadId,
                    onSelectHead = {
                        selectedHeadId = it.id
                        val existing = existingAmountForHead(it.id)
                        amountText = if (existing.isZero) "0.00" else existing.toBigDecimal().toPlainString()
                        showErr = false
                    },
                    onCreateManualHead = { en, ta, extras, s6 ->
                        scope.launch {
                            val created = onCreateManualHead(en, ta, extras, s6)
                            if (created != null) selectedHeadId = created.id
                        }
                    },
                    primarySchedule = schedule,
                )
                MoneyAmountField(
                    rawText = amountText,
                    onRawTextChange = { amountText = it; showErr = false },
                    label = stringResource(R.string.milk_amount_label),
                    isError = showErr,
                )
                if (showErr) {
                    Text(
                        text = stringResource(R.string.amount_invalid_error),
                        color = AuditPalette.StatusFailRed,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val hid = selectedHeadId
                    val amt = if (amountText.isBlank()) Money.ZERO else Money.parseOrNull(amountText)
                    if (hid == null || amt == null || amt.isNegative) {
                        showErr = true
                    } else {
                        onSave(hid, amt)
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

@Composable
private fun LfNumberDialog(
    initialLf: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var lfText by rememberSaveable(initialLf) { mutableStateOf(initialLf) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.sch_edit_lf_title)) },
        text = {
            OutlinedTextField(
                value = lfText,
                onValueChange = { lfText = it },
                label = { Text(text = stringResource(R.string.sch_lf_number_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(onClick = { onSave(lfText) }) {
                Text(text = stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun Schedule6RowDialog(
    editing: Schedule6Row?,
    existingRows: List<Schedule6Row>,
    sch6Heads: List<Head>,
    onCreateManualHead: suspend (String, String, List<ScheduleId>, Sch6HeadType?) -> Head?,
    onDismiss: () -> Unit,
    onSaveSuspended: suspend (Schedule6Row) -> String?,
) {
    val key = editing?.id ?: "new_sch6"
    var selectedHeadId by rememberSaveable(key) {
        mutableStateOf(editing?.headId ?: sch6Heads.firstOrNull()?.id)
    }
    var modeName by rememberSaveable(key) {
        mutableStateOf((editing?.mode ?: Sch6EntryMode.AMOUNT).name)
    }
    val mode = Sch6EntryMode.valueOf(modeName)
    var headTypeName by rememberSaveable(key) {
        val defaultType = editing?.headType
            ?: sch6Heads.firstOrNull { it.id == selectedHeadId }?.retainedOrPayable
            ?: Sch6HeadType.PAYABLE
        mutableStateOf(defaultType.name)
    }
    val headType = Sch6HeadType.valueOf(headTypeName)
    var valueText by rememberSaveable(key) {
        mutableStateOf(
            when (editing?.mode) {
                Sch6EntryMode.AMOUNT -> Money(editing.valueScaled).toBigDecimal().toPlainString()
                Sch6EntryMode.PERCENT -> BasisPoints(editing.valueScaled).toPercentBigDecimal().toPlainString()
                null -> ""
            },
        )
    }
    var errorMsg by rememberSaveable(key) { mutableStateOf<String?>(null) }
    val amountInvalid = stringResource(R.string.amount_invalid_error)
    val percentInvalid = stringResource(R.string.sch_6_percent_invalid)
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(if (editing == null) R.string.sch_6_add_row else R.string.sch_6_edit_row))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HeadPickerField(
                    heads = sch6Heads,
                    selectedHeadId = selectedHeadId,
                    onSelectHead = { h ->
                        selectedHeadId = h.id
                        val existingForHead = existingRows.firstOrNull { it.headId == h.id }
                        if (existingForHead != null) {
                            modeName = existingForHead.mode.name
                            headTypeName = existingForHead.headType.name
                            valueText = if (existingForHead.mode == Sch6EntryMode.AMOUNT) {
                                Money(existingForHead.valueScaled).toBigDecimal().toPlainString()
                            } else {
                                BasisPoints(existingForHead.valueScaled).toPercentBigDecimal().toPlainString()
                            }
                        } else if (h.retainedOrPayable != null) {
                            headTypeName = h.retainedOrPayable!!.name
                        }
                        errorMsg = null
                    },
                    onCreateManualHead = { en, ta, extras, s6 ->
                        scope.launch {
                            val created = onCreateManualHead(en, ta, extras, s6)
                            if (created != null) {
                                selectedHeadId = created.id
                                created.retainedOrPayable?.let { headTypeName = it.name }
                            }
                        }
                    },
                    primarySchedule = ScheduleId.SCH_6_NET_PROFIT_SHARE,
                    availableExtraSchedules = listOf(ScheduleId.SCH_7_RESERVES_FUNDS),
                )

                Row(
                    modifier = Modifier.fillMaxWidth().clickable { modeName = Sch6EntryMode.AMOUNT.name; errorMsg = null },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = mode == Sch6EntryMode.AMOUNT, onClick = { modeName = Sch6EntryMode.AMOUNT.name; errorMsg = null })
                    Text(text = stringResource(R.string.sch_6_mode_amount))
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { modeName = Sch6EntryMode.PERCENT.name; errorMsg = null },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = mode == Sch6EntryMode.PERCENT, onClick = { modeName = Sch6EntryMode.PERCENT.name; errorMsg = null })
                    Text(text = stringResource(R.string.sch_6_mode_percent))
                }

                if (mode == Sch6EntryMode.AMOUNT) {
                    MoneyAmountField(
                        rawText = valueText,
                        onRawTextChange = { valueText = it; errorMsg = null },
                        label = stringResource(R.string.milk_amount_label),
                        isError = errorMsg != null,
                    )
                } else {
                    OutlinedTextField(
                        value = valueText,
                        onValueChange = { valueText = it; errorMsg = null },
                        label = { Text(text = stringResource(R.string.sch_6_percent_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        isError = errorMsg != null,
                    )
                }

                Text(text = stringResource(R.string.sch_6_type_label), style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { headTypeName = Sch6HeadType.RETAINED.name },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = headType == Sch6HeadType.RETAINED, onClick = { headTypeName = Sch6HeadType.RETAINED.name })
                    Text(text = stringResource(R.string.sch_6_type_retained))
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { headTypeName = Sch6HeadType.PAYABLE.name },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = headType == Sch6HeadType.PAYABLE, onClick = { headTypeName = Sch6HeadType.PAYABLE.name })
                    Text(text = stringResource(R.string.sch_6_type_payable))
                }

                val formattedErr = formatSch6CapError(errorMsg)
                if (formattedErr != null) {
                    Text(
                        text = formattedErr,
                        color = AuditPalette.StatusFailRed,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val hid = selectedHeadId ?: return@Button
                    val existingByHead = existingRows.firstOrNull { it.headId == hid }
                    val scaledValue = when (mode) {
                        Sch6EntryMode.AMOUNT -> {
                            val amt = Money.parseOrNull(valueText)
                            if (amt == null || amt.isNegative) {
                                errorMsg = amountInvalid
                                return@Button
                            }
                            amt.paise
                        }
                        Sch6EntryMode.PERCENT -> {
                            val bps = BasisPoints.parsePercentOrNull(valueText)
                            if (bps == null) {
                                errorMsg = percentInvalid
                                return@Button
                            }
                            bps.value
                        }
                    }
                    val row = Schedule6Row(
                        id = editing?.id ?: existingByHead?.id ?: UUID.randomUUID().toString(),
                        yearId = "",
                        headId = hid,
                        mode = mode,
                        valueScaled = scaledValue,
                        headType = headType,
                    )
                    scope.launch {
                        val err = onSaveSuspended(row)
                        if (err != null) errorMsg = err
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

@Composable
private fun Schedule8FdDialog(
    editing: FixedDeposit?,
    defaultHeadId: String,
    onDismiss: () -> Unit,
    onSave: (FixedDeposit) -> Unit,
) {
    val key = editing?.id ?: "new_fd"
    var bankName by rememberSaveable(key) { mutableStateOf(editing?.bankName.orEmpty()) }
    var fdNumber by rememberSaveable(key) { mutableStateOf(editing?.fdNumber.orEmpty()) }
    var obText by rememberSaveable(key) { mutableStateOf(editing?.ob?.toBigDecimal()?.toPlainString() ?: "0.00") }
    var placedText by rememberSaveable(key) { mutableStateOf(editing?.placed?.toBigDecimal()?.toPlainString() ?: "0.00") }
    var maturedText by rememberSaveable(key) { mutableStateOf(editing?.matured?.toBigDecimal()?.toPlainString() ?: "0.00") }
    var showErr by rememberSaveable(key) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(if (editing == null) R.string.sch_8_add_fd else R.string.sch_8_edit_fd))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TamilSafeTextField(
                    value = bankName,
                    onValueChange = { bankName = it; showErr = false },
                    label = stringResource(R.string.fd_bank_name),
                    isError = showErr && bankName.isBlank(),
                )
                OutlinedTextField(
                    value = fdNumber,
                    onValueChange = { fdNumber = it; showErr = false },
                    label = { Text(text = stringResource(R.string.fd_number)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    isError = showErr && fdNumber.isBlank(),
                )
                MoneyAmountField(
                    rawText = obText,
                    onRawTextChange = { obText = it; showErr = false },
                    label = stringResource(R.string.sch_col_a),
                )
                MoneyAmountField(
                    rawText = placedText,
                    onRawTextChange = { placedText = it; showErr = false },
                    label = stringResource(R.string.sch_8_placed_label),
                )
                MoneyAmountField(
                    rawText = maturedText,
                    onRawTextChange = { maturedText = it; showErr = false },
                    label = stringResource(R.string.sch_8_matured_label),
                )
                if (showErr) {
                    Text(
                        text = stringResource(R.string.error_required_field),
                        color = AuditPalette.StatusFailRed,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ob = Money.parseOrNull(obText)
                    val placed = Money.parseOrNull(placedText)
                    val matured = Money.parseOrNull(maturedText)
                    if (bankName.isBlank() || fdNumber.isBlank() || ob == null || placed == null || matured == null ||
                        ob.isNegative || placed.isNegative || matured.isNegative || defaultHeadId.isBlank()
                    ) {
                        showErr = true
                    } else {
                        onSave(
                            FixedDeposit(
                                id = editing?.id ?: UUID.randomUUID().toString(),
                                yearId = "",
                                headId = editing?.headId ?: defaultHeadId,
                                bankName = bankName.trim(),
                                fdNumber = fdNumber.trim(),
                                ob = ob,
                                placed = placed,
                                matured = matured,
                            ),
                        )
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

private fun columnAFor(scheduleId: ScheduleId): ScheduleColumn? = when (scheduleId) {
    ScheduleId.SCH_1_TRADING_EXPENSES, ScheduleId.SCH_2_EC_EXPENSES, ScheduleId.SCH_3_MISC_INCOME -> ScheduleColumn.COL_A_PAID_OR_RECEIVED
    ScheduleId.SCH_4_SUNDRY_CREDITORS -> ScheduleColumn.COL_4A_LAST_YEAR_DUE
    ScheduleId.SCH_5_SUNDRY_DEBTORS -> ScheduleColumn.COL_5A_LAST_YEAR_DUE
    ScheduleId.SCH_6_NET_PROFIT_SHARE -> ScheduleColumn.COL_6A_PAYABLE_OB
    ScheduleId.SCH_7_RESERVES_FUNDS -> ScheduleColumn.COL_7A_OB
    ScheduleId.SCH_8_FIXED_DEPOSITS -> ScheduleColumn.COL_8_OB
    else -> null
}

private fun columnBFor(scheduleId: ScheduleId): ScheduleColumn? = when (scheduleId) {
    ScheduleId.SCH_1_TRADING_EXPENSES, ScheduleId.SCH_2_EC_EXPENSES, ScheduleId.SCH_3_MISC_INCOME -> ScheduleColumn.COL_B_YEAR_END_DUE
    ScheduleId.SCH_4_SUNDRY_CREDITORS -> ScheduleColumn.COL_4B_RECEIVED
    ScheduleId.SCH_5_SUNDRY_DEBTORS -> ScheduleColumn.COL_5B_PAID
    ScheduleId.SCH_6_NET_PROFIT_SHARE -> ScheduleColumn.COL_6B_DIVIDED_PROFIT
    ScheduleId.SCH_7_RESERVES_FUNDS -> ScheduleColumn.COL_7B_TRANSFER_FROM_PROFIT
    ScheduleId.SCH_8_FIXED_DEPOSITS -> ScheduleColumn.COL_8_PLACED
    ScheduleId.SCH_9_NON_STATUTORY_RESERVES -> ScheduleColumn.COL_9B_RESERVATION_MADE
    else -> null
}

private fun columnCFor(scheduleId: ScheduleId): ScheduleColumn? = when (scheduleId) {
    ScheduleId.SCH_1_TRADING_EXPENSES, ScheduleId.SCH_2_EC_EXPENSES, ScheduleId.SCH_3_MISC_INCOME -> ScheduleColumn.COL_C_LAST_YEAR_DUE
    ScheduleId.SCH_4_SUNDRY_CREDITORS -> ScheduleColumn.COL_4C_PAID
    ScheduleId.SCH_5_SUNDRY_DEBTORS -> ScheduleColumn.COL_5C_RECEIVED
    ScheduleId.SCH_6_NET_PROFIT_SHARE -> ScheduleColumn.COL_6C_PAID
    ScheduleId.SCH_7_RESERVES_FUNDS -> ScheduleColumn.COL_7C_UTILISED
    ScheduleId.SCH_8_FIXED_DEPOSITS -> ScheduleColumn.COL_8_MATURED
    ScheduleId.SCH_9_NON_STATUTORY_RESERVES -> ScheduleColumn.COL_9C_RESERVATION_RELEASED
    else -> null
}

@Composable
private fun Schedule9RowDialog(
    candidateHeads: List<Head>,
    initialHeadId: String?,
    existingObA: (String) -> Money,
    existingMadeB: (String) -> Money,
    existingReleasedC: (String) -> Money,
    onCreateManualHead: suspend (String, String, List<ScheduleId>, Sch6HeadType?) -> Head?,
    onDismiss: () -> Unit,
    onSave: (String, Money, Money, Money) -> Unit,
) {
    val startHead = initialHeadId ?: candidateHeads.firstOrNull()?.id
    var selectedHeadId by rememberSaveable(initialHeadId) { mutableStateOf(startHead) }
    var aText by rememberSaveable(initialHeadId) {
        mutableStateOf(startHead?.let(existingObA)?.takeIf { !it.isZero }?.toBigDecimal()?.toPlainString().orEmpty())
    }
    var bText by rememberSaveable(initialHeadId) {
        mutableStateOf(startHead?.let(existingMadeB)?.takeIf { !it.isZero }?.toBigDecimal()?.toPlainString().orEmpty())
    }
    var cText by rememberSaveable(initialHeadId) {
        mutableStateOf(startHead?.let(existingReleasedC)?.takeIf { !it.isZero }?.toBigDecimal()?.toPlainString().orEmpty())
    }
    var showErr by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.sch_9_edit_reserves)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HeadPickerField(
                    heads = candidateHeads,
                    selectedHeadId = selectedHeadId,
                    onSelectHead = {
                        selectedHeadId = it.id
                        aText = existingObA(it.id).takeIf { m -> !m.isZero }?.toBigDecimal()?.toPlainString().orEmpty()
                        bText = existingMadeB(it.id).takeIf { m -> !m.isZero }?.toBigDecimal()?.toPlainString().orEmpty()
                        cText = existingReleasedC(it.id).takeIf { m -> !m.isZero }?.toBigDecimal()?.toPlainString().orEmpty()
                        showErr = false
                    },
                    onCreateManualHead = { en, ta, extras, s6 ->
                        scope.launch {
                            val created = onCreateManualHead(en, ta, extras, s6)
                            if (created != null) {
                                selectedHeadId = created.id
                                aText = ""
                                bText = ""
                                cText = ""
                            }
                        }
                    },
                    primarySchedule = ScheduleId.SCH_9_NON_STATUTORY_RESERVES,
                )
                MoneyAmountField(
                    rawText = aText,
                    onRawTextChange = { aText = it; showErr = false },
                    label = stringResource(R.string.sch_9_opening_a_label),
                    isError = showErr,
                )
                MoneyAmountField(
                    rawText = bText,
                    onRawTextChange = { bText = it; showErr = false },
                    label = stringResource(R.string.sch_9_made_b_label),
                    isError = showErr,
                )
                MoneyAmountField(
                    rawText = cText,
                    onRawTextChange = { cText = it; showErr = false },
                    label = stringResource(R.string.sch_9_released_c_label),
                    isError = showErr,
                )
                if (showErr) {
                    Text(
                        text = stringResource(R.string.amount_invalid_error),
                        color = AuditPalette.StatusFailRed,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val hid = selectedHeadId
                    val a = if (aText.isBlank()) Money.ZERO else Money.parseOrNull(aText)
                    val b = if (bText.isBlank()) Money.ZERO else Money.parseOrNull(bText)
                    val c = if (cText.isBlank()) Money.ZERO else Money.parseOrNull(cText)
                    if (hid == null || a == null || b == null || c == null || a.isNegative || b.isNegative || c.isNegative) {
                        showErr = true
                    } else {
                        onSave(hid, a, b, c)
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

