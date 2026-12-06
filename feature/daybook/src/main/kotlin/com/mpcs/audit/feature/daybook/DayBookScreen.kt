package com.mpcs.audit.feature.daybook

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.DayBookCategory
import com.mpcs.audit.core.model.domain.DayBookEntry
import com.mpcs.audit.core.model.domain.DayBookPart
import com.mpcs.audit.core.model.domain.PostingTargetArea
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.format.IndianNumberFormatter
import com.mpcs.audit.core.model.types.Money
import com.mpcs.audit.core.ui.R
import com.mpcs.audit.core.ui.components.AuditSectionLoadingContent
import com.mpcs.audit.core.ui.components.AuditWorkspaceScaffold
import com.mpcs.audit.core.ui.components.BilingualLabel
import com.mpcs.audit.core.ui.components.ComputedTraceCard
import com.mpcs.audit.core.ui.components.HeadPickerField
import com.mpcs.audit.core.ui.components.MoneyAmountField
import com.mpcs.audit.core.ui.components.PostingTraceSheet
import com.mpcs.audit.core.ui.components.TamilSafeTextField
import com.mpcs.audit.core.ui.components.TraceDialogPayload
import com.mpcs.audit.core.ui.components.WorkspaceSection
import com.mpcs.audit.core.ui.components.scheduleLabelRes
import com.mpcs.audit.core.ui.theme.AuditPalette
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayBookScreen(
    yearId: String,
    appLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateSection: (WorkspaceSection) -> Unit,
    onOpenSettings: () -> Unit,
    onBadgeClick: () -> Unit,
    onExportClick: () -> Unit,
    viewModel: DayBookViewModel = hiltViewModel(),
) {
    LaunchedEffect(yearId) { viewModel.bindYear(yearId) }

    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val isTablet = LocalConfiguration.current.screenWidthDp >= 600

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var dialogPartName by rememberSaveable { mutableStateOf<String?>(null) }
    var editingEntryId by rememberSaveable { mutableStateOf<String?>(null) }
    var activeTrace by remember { mutableStateOf<TraceDialogPayload?>(null) }

    val undoLabel = stringResource(R.string.undo)
    val deletedMsg = stringResource(R.string.deleted_entry_msg)
    LaunchedEffect(Unit) {
        viewModel.events.collect { ev ->
            if (ev is DayBookEvent.Deleted) {
                val res = snackbarHostState.showSnackbar(
                    message = "$deletedMsg: ${ev.label}",
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Short,
                )
                if (res == SnackbarResult.ActionPerformed) viewModel.undoDelete()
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
        title = stringResource(R.string.sec_daybook),
        societyCode = input?.society?.code.orEmpty(),
        yearLabel = input?.year?.label.orEmpty(),
        isYearLocked = input?.year?.isLocked == true,
        appLanguage = appLanguage,
        checkStatus = checkStatus,
        isRecalculating = liveState?.isRecalculating == true,
        activeSection = WorkspaceSection.DAYBOOK,
        onSelectLanguage = onSelectLanguage,
        onNavigateBack = onNavigateBack,
        onNavigateSection = onNavigateSection,
        onOpenSettings = onOpenSettings,
        onBadgeClick = onBadgeClick,
        onExportClick = onExportClick,
        snackbarHostState = snackbarHostState,
    ) {
        if (input == null || result == null) {
            AuditSectionLoadingContent(section = WorkspaceSection.DAYBOOK)
            return@AuditWorkspaceScaffold
        }
        val isLocked = input.year.isLocked
        val headsById = remember(input.heads) { input.heads.associateBy { it.id } }

        val part1Pane: @Composable () -> Unit = {
            val manualReceipts = input.dayBookEntries.filter { it.part == DayBookPart.RECEIPT }
            val autoReceipts = viewModel.autoRows(isReceipt = true)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Button(
                        enabled = !isLocked,
                        onClick = { editingEntryId = null; dialogPartName = DayBookPart.RECEIPT.name },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text(text = stringResource(R.string.add_daybook_receipt))
                    }
                }
                items(autoReceipts, key = { it.id }) { auto ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable {
                            activeTrace = TraceDialogPayload(
                                auto.headNameEn,
                                auto.headNameTa,
                                IndianNumberFormatter.formatMoney(auto.amount),
                                viewModel.tracesForIds(auto.tracePostingLineIds),
                            )
                        },
                        colors = CardDefaults.cardColors(containerColor = AuditPalette.IndigoTint),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = stringResource(R.string.locked_auto_badge), tint = AuditPalette.PrimaryBlue)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                BilingualLabel(textEn = auto.sourceScreenLabelEn, textTa = auto.sourceScreenLabelTa, primaryStyle = MaterialTheme.typography.labelMedium)
                                BilingualLabel(textEn = auto.headNameEn, textTa = auto.headNameTa)
                            }
                            Text(text = IndianNumberFormatter.formatMoney(auto.amount), fontWeight = FontWeight.Bold)
                        }
                    }
                }
                items(manualReceipts, key = { it.id }) { item ->
                    val head = headsById[item.headId]
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable(enabled = !isLocked) {
                            editingEntryId = item.id; dialogPartName = DayBookPart.RECEIPT.name
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = categoryLabel(item.category), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                BilingualLabel(textEn = head?.nameEn ?: item.headId, textTa = head?.nameTa ?: item.headId)
                                if (item.note.isNotBlank()) {
                                    Text(text = item.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(text = IndianNumberFormatter.formatMoney(item.amount), fontWeight = FontWeight.Bold)
                            if (!isLocked) {
                                IconButton(onClick = { editingEntryId = item.id; dialogPartName = DayBookPart.RECEIPT.name }) {
                                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                                }
                                IconButton(onClick = { viewModel.deleteEntry(item.id, head?.nameEn ?: "Receipt") }) {
                                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                                }
                            }
                        }
                    }
                }
            }
        }

        val part2Pane: @Composable () -> Unit = {
            val manualPayments = input.dayBookEntries.filter { it.part == DayBookPart.PAYMENT }
            val autoPayments = viewModel.autoRows(isReceipt = false)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Button(
                        enabled = !isLocked,
                        onClick = { editingEntryId = null; dialogPartName = DayBookPart.PAYMENT.name },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text(text = stringResource(R.string.add_daybook_payment))
                    }
                }
                items(autoPayments, key = { it.id }) { auto ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable {
                            activeTrace = TraceDialogPayload(
                                auto.headNameEn,
                                auto.headNameTa,
                                IndianNumberFormatter.formatMoney(auto.amount),
                                viewModel.tracesForIds(auto.tracePostingLineIds),
                            )
                        },
                        colors = CardDefaults.cardColors(containerColor = AuditPalette.AmberTint),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = stringResource(R.string.locked_auto_badge), tint = AuditPalette.StatusWarnAmber)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                BilingualLabel(textEn = auto.sourceScreenLabelEn, textTa = auto.sourceScreenLabelTa, primaryStyle = MaterialTheme.typography.labelMedium)
                                BilingualLabel(textEn = auto.headNameEn, textTa = auto.headNameTa)
                            }
                            Text(text = IndianNumberFormatter.formatMoney(auto.amount), fontWeight = FontWeight.Bold)
                        }
                    }
                }
                items(manualPayments, key = { it.id }) { item ->
                    val head = headsById[item.headId]
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable(enabled = !isLocked) {
                            editingEntryId = item.id; dialogPartName = DayBookPart.PAYMENT.name
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = categoryLabel(item.category), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                BilingualLabel(textEn = head?.nameEn ?: item.headId, textTa = head?.nameTa ?: item.headId)
                                if (item.note.isNotBlank()) {
                                    Text(text = item.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(text = IndianNumberFormatter.formatMoney(item.amount), fontWeight = FontWeight.Bold)
                            if (!isLocked) {
                                IconButton(onClick = { editingEntryId = item.id; dialogPartName = DayBookPart.PAYMENT.name }) {
                                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                                }
                                IconButton(onClick = { viewModel.deleteEntry(item.id, head?.nameEn ?: "Payment") }) {
                                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Live Cash Closing Balance Summary (tappable for Posting Trace)
            ComputedTraceCard(
                titleEn = "Cash C/B = O/B (${IndianNumberFormatter.formatMoney(result.dayBookCashOb)}) + Part 1 (${IndianNumberFormatter.formatMoney(result.dayBookReceiptsTotal)}) - Part 2 (${IndianNumberFormatter.formatMoney(result.dayBookPaymentsTotal)})",
                titleTa = "ரொக்க இறுதி இருப்பு = தொடக்கம் + பகுதி 1 - பகுதி 2",
                formattedAmount = IndianNumberFormatter.formatMoney(result.dayBookCashCb),
                accentColor = AuditPalette.StatusPassGreen,
                onClickTrace = {
                    val lines = result.postingLines.filter {
                        it.targetArea == PostingTargetArea.DAYBOOK_RECEIPT || it.targetArea == PostingTargetArea.DAYBOOK_PAYMENT
                    }
                    activeTrace = TraceDialogPayload(
                        "Day Book Cash C/B",
                        "நாள் புத்தகம் இறுதி ரொக்க இருப்பு",
                        IndianNumberFormatter.formatMoney(result.dayBookCashCb),
                        lines,
                    )
                },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )

            if (isTablet) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) { part1Pane() }
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) { part2Pane() }
                }
            } else {
                PrimaryTabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text(text = stringResource(R.string.daybook_part1_receipts)) },
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text(text = stringResource(R.string.daybook_part2_payments)) },
                    )
                }
                Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (selectedTab == 0) part1Pane() else part2Pane()
                }
            }
        }

        dialogPartName?.let { partName ->
            val part = DayBookPart.valueOf(partName)
            val editingEntry = input.dayBookEntries.firstOrNull { it.id == editingEntryId }
            DayBookEntryDialog(
                part = part,
                editing = editingEntry,
                allHeads = input.heads,
                onDismiss = { dialogPartName = null },
                onCreateManualHead = { en, ta, prim, extras, s6 ->
                    viewModel.createManualHead(en, ta, prim, extras, s6)
                },
                onSave = { cat, hid, sched, col, amt, note ->
                    viewModel.saveEntry(editingEntry?.id, part, cat, hid, sched, col, amt, note)
                    dialogPartName = null
                },
            )
        }

        activeTrace?.let { payload ->
            PostingTraceSheet(payload = payload, onDismiss = { activeTrace = null })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayBookEntryDialog(
    part: DayBookPart,
    editing: DayBookEntry?,
    allHeads: List<com.mpcs.audit.core.model.domain.Head>,
    onDismiss: () -> Unit,
    onCreateManualHead: suspend (String, String, ScheduleId, List<ScheduleId>, com.mpcs.audit.core.model.domain.Sch6HeadType?) -> com.mpcs.audit.core.model.domain.Head?,
    onSave: (DayBookCategory, String, ScheduleId?, ScheduleColumn?, Money, String) -> Unit,
) {
    val categories = remember(part) {
        if (part == DayBookPart.RECEIPT) {
            listOf(
                DayBookCategory.R1A_SHARE_CAPITAL_RECEIVED,
                DayBookCategory.R1B_DIRECT_INCOME_MISC,
                DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED,
                DayBookCategory.R1D_SUNDRY_CREDITOR_RECEIVED,
                DayBookCategory.R1E_BANK_WITHDRAWN,
                DayBookCategory.R1_OTHER,
            )
        } else {
            listOf(
                DayBookCategory.P2A_TRADE_EXPENSE,
                DayBookCategory.P2B_EC_EXPENSE,
                DayBookCategory.P2C_SUNDRY_DEBTOR_PAID,
                DayBookCategory.P2D_SUNDRY_CREDITOR_PAID,
                DayBookCategory.P2F_NET_PROFIT_SHARE_PAID,
                DayBookCategory.P2G_SHARE_CAPITAL_RETURNED,
                DayBookCategory.P2I_FUNDS_UTILISED,
                DayBookCategory.P2J_FIXED_ASSET_PURCHASED,
                DayBookCategory.P2K_BANK_CASH_DEPOSIT,
                DayBookCategory.P2L_FURNITURE_PURCHASED,
                DayBookCategory.P2M_SHARE_INVESTMENT_PAID,
                DayBookCategory.P2_OTHER,
            )
        }
    }
    var selectedCategoryName by rememberSaveable(part.name, editing?.id) {
        mutableStateOf((editing?.category ?: categories.first()).name)
    }
    val selectedCategory = DayBookCategory.valueOf(selectedCategoryName)

    val defaultSchedule = scheduleForDayBookCategory(selectedCategory)
    var otherPreset by rememberSaveable(editing?.id, selectedCategoryName) {
        val initPreset = when {
            editing != null && editing.category == DayBookCategory.P2_OTHER -> when {
                editing.customTargetSchedule == ScheduleId.SCH_1_TRADING_EXPENSES -> "SCH1_OTHER"
                editing.customTargetSchedule == ScheduleId.SCH_2_EC_EXPENSES -> "SCH2_OTHER"
                else -> "CUSTOM"
            }
            editing != null && editing.category == DayBookCategory.R1_OTHER -> when {
                editing.customTargetSchedule == ScheduleId.SCH_3_MISC_INCOME -> "SCH3_OTHER"
                else -> "CUSTOM"
            }
            selectedCategory == DayBookCategory.P2_OTHER -> "SCH1_OTHER"
            selectedCategory == DayBookCategory.R1_OTHER -> "SCH3_OTHER"
            else -> "CUSTOM"
        }
        mutableStateOf(initPreset)
    }
    var customSchedName by rememberSaveable(editing?.id) {
        val initSched = editing?.customTargetSchedule ?: when (selectedCategory) {
            DayBookCategory.P2_OTHER -> ScheduleId.SCH_1_TRADING_EXPENSES
            DayBookCategory.R1_OTHER -> ScheduleId.SCH_3_MISC_INCOME
            else -> ScheduleId.SCH_2_EC_EXPENSES
        }
        mutableStateOf(initSched.name)
    }
    var customColName by rememberSaveable(editing?.id) {
        mutableStateOf((editing?.customTargetColumn ?: ScheduleColumn.COL_A_PAID_OR_RECEIVED).name)
    }

    val isOther = selectedCategory == DayBookCategory.R1_OTHER || selectedCategory == DayBookCategory.P2_OTHER
    val activeSchedule = if (isOther) ScheduleId.valueOf(customSchedName) else defaultSchedule
    val candidateHeads = remember(allHeads, activeSchedule) {
        allHeads.filter { it.schedule == activeSchedule }
    }

    fun findOtherHeadId(sysKey: String, sched: ScheduleId): String? =
        allHeads.firstOrNull { it.systemKey == sysKey }?.id
            ?: allHeads.firstOrNull { it.schedule == sched }?.id

    var selectedHeadId by rememberSaveable(editing?.id) {
        val initHead = editing?.headId ?: when {
            selectedCategory == DayBookCategory.P2_OTHER && otherPreset == "SCH1_OTHER" ->
                findOtherHeadId(SystemHeadKeys.SCH1_OTHER_EXPENSES, ScheduleId.SCH_1_TRADING_EXPENSES)
            selectedCategory == DayBookCategory.P2_OTHER && otherPreset == "SCH2_OTHER" ->
                findOtherHeadId(SystemHeadKeys.SCH2_OTHER_EXPENSES, ScheduleId.SCH_2_EC_EXPENSES)
            selectedCategory == DayBookCategory.R1_OTHER && otherPreset == "SCH3_OTHER" ->
                findOtherHeadId(SystemHeadKeys.SCH3_OTHER_INCOMES, ScheduleId.SCH_3_MISC_INCOME)
            else -> candidateHeads.firstOrNull()?.id
        }
        mutableStateOf(initHead)
    }
    var amountText by rememberSaveable(editing?.id) {
        mutableStateOf(editing?.amount?.toBigDecimal()?.toPlainString() ?: "")
    }
    var noteText by rememberSaveable(editing?.id) {
        mutableStateOf(editing?.note.orEmpty())
    }
    var showErr by rememberSaveable { mutableStateOf(false) }
    var catExpanded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    when {
                        editing != null -> R.string.edit_daybook_entry
                        part == DayBookPart.RECEIPT -> R.string.add_daybook_receipt
                        else -> R.string.add_daybook_payment
                    },
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = stringResource(R.string.daybook_category_label), style = MaterialTheme.typography.labelLarge)
                ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = !catExpanded }) {
                    OutlinedTextField(
                        value = categoryLabel(selectedCategory),
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(catExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(text = categoryLabel(cat)) },
                                onClick = {
                                    selectedCategoryName = cat.name
                                    when (cat) {
                                        DayBookCategory.P2_OTHER -> {
                                            otherPreset = "SCH1_OTHER"
                                            customSchedName = ScheduleId.SCH_1_TRADING_EXPENSES.name
                                            customColName = ScheduleColumn.COL_A_PAID_OR_RECEIVED.name
                                            selectedHeadId = findOtherHeadId(SystemHeadKeys.SCH1_OTHER_EXPENSES, ScheduleId.SCH_1_TRADING_EXPENSES)
                                        }
                                        DayBookCategory.R1_OTHER -> {
                                            otherPreset = "SCH3_OTHER"
                                            customSchedName = ScheduleId.SCH_3_MISC_INCOME.name
                                            customColName = ScheduleColumn.COL_A_PAID_OR_RECEIVED.name
                                            selectedHeadId = findOtherHeadId(SystemHeadKeys.SCH3_OTHER_INCOMES, ScheduleId.SCH_3_MISC_INCOME)
                                        }
                                        else -> {
                                            val sched = scheduleForDayBookCategory(cat)
                                            selectedHeadId = allHeads.firstOrNull { it.schedule == sched }?.id
                                        }
                                    }
                                    catExpanded = false
                                },
                            )
                        }
                    }
                }

                if (isOther) {
                    val headingOptions = if (selectedCategory == DayBookCategory.P2_OTHER) {
                        listOf(
                            "SCH1_OTHER" to stringResource(R.string.daybook_heading_sch1_other),
                            "SCH2_OTHER" to stringResource(R.string.daybook_heading_sch2_other),
                            "CUSTOM" to stringResource(R.string.daybook_heading_custom),
                        )
                    } else {
                        listOf(
                            "SCH3_OTHER" to stringResource(R.string.daybook_heading_sch3_other),
                            "CUSTOM" to stringResource(R.string.daybook_heading_custom),
                        )
                    }
                    var presetExpanded by remember { mutableStateOf(false) }
                    val activeHeadingLabel = headingOptions.firstOrNull { it.first == otherPreset }?.second
                        ?: headingOptions.first().second
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = presetExpanded,
                            onExpandedChange = { presetExpanded = !presetExpanded },
                            modifier = Modifier.weight(1.2f),
                        ) {
                            OutlinedTextField(
                                value = activeHeadingLabel,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(text = stringResource(R.string.daybook_other_heading_label)) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(presetExpanded) },
                                modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                            )
                            ExposedDropdownMenu(expanded = presetExpanded, onDismissRequest = { presetExpanded = false }) {
                                headingOptions.forEach { (key, label) ->
                                    DropdownMenuItem(
                                        text = { Text(text = label) },
                                        onClick = {
                                            otherPreset = key
                                            when (key) {
                                                "SCH1_OTHER" -> {
                                                    customSchedName = ScheduleId.SCH_1_TRADING_EXPENSES.name
                                                    customColName = ScheduleColumn.COL_A_PAID_OR_RECEIVED.name
                                                    selectedHeadId = findOtherHeadId(SystemHeadKeys.SCH1_OTHER_EXPENSES, ScheduleId.SCH_1_TRADING_EXPENSES)
                                                }
                                                "SCH2_OTHER" -> {
                                                    customSchedName = ScheduleId.SCH_2_EC_EXPENSES.name
                                                    customColName = ScheduleColumn.COL_A_PAID_OR_RECEIVED.name
                                                    selectedHeadId = findOtherHeadId(SystemHeadKeys.SCH2_OTHER_EXPENSES, ScheduleId.SCH_2_EC_EXPENSES)
                                                }
                                                "SCH3_OTHER" -> {
                                                    customSchedName = ScheduleId.SCH_3_MISC_INCOME.name
                                                    customColName = ScheduleColumn.COL_A_PAID_OR_RECEIVED.name
                                                    selectedHeadId = findOtherHeadId(SystemHeadKeys.SCH3_OTHER_INCOMES, ScheduleId.SCH_3_MISC_INCOME)
                                                }
                                            }
                                            presetExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                        TamilSafeTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            label = stringResource(R.string.daybook_note_short),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (otherPreset == "CUSTOM") {
                        val mappableTargets = listOf(
                            ScheduleId.SCH_1_TRADING_EXPENSES to ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                            ScheduleId.SCH_2_EC_EXPENSES to ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                            ScheduleId.SCH_3_MISC_INCOME to ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                            ScheduleId.SCH_4_SUNDRY_CREDITORS to ScheduleColumn.COL_4B_RECEIVED,
                            ScheduleId.SCH_4_SUNDRY_CREDITORS to ScheduleColumn.COL_4C_PAID,
                            ScheduleId.SCH_5_SUNDRY_DEBTORS to ScheduleColumn.COL_5B_PAID,
                            ScheduleId.SCH_5_SUNDRY_DEBTORS to ScheduleColumn.COL_5C_RECEIVED,
                            ScheduleId.SCH_6_NET_PROFIT_SHARE to ScheduleColumn.COL_6C_PAID,
                            ScheduleId.SCH_7_RESERVES_FUNDS to ScheduleColumn.COL_7C_UTILISED,
                            ScheduleId.FIXED_ASSETS to ScheduleColumn.DIRECT_RECEIPT,
                            ScheduleId.FIXED_ASSETS to ScheduleColumn.DIRECT_PAYMENT,
                            ScheduleId.FURNITURES to ScheduleColumn.DIRECT_RECEIPT,
                            ScheduleId.FURNITURES to ScheduleColumn.DIRECT_PAYMENT,
                            ScheduleId.SHARE_INVESTMENTS to ScheduleColumn.DIRECT_RECEIPT,
                            ScheduleId.SHARE_INVESTMENTS to ScheduleColumn.DIRECT_PAYMENT,
                        )
                        var targetExpanded by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(expanded = targetExpanded, onExpandedChange = { targetExpanded = !targetExpanded }) {
                            OutlinedTextField(
                                value = "${stringResource(scheduleLabelRes(ScheduleId.valueOf(customSchedName)))} › $customColName",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(text = stringResource(R.string.target_schedule_label)) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(targetExpanded) },
                                modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                            )
                            ExposedDropdownMenu(expanded = targetExpanded, onDismissRequest = { targetExpanded = false }) {
                                mappableTargets.forEach { (s, c) ->
                                    DropdownMenuItem(
                                        text = {
                                            @Suppress("HardcodedText")
                                            Text(text = "${s.name} › ${c.name}")
                                        },
                                        onClick = {
                                            customSchedName = s.name
                                            customColName = c.name
                                            selectedHeadId = allHeads.firstOrNull { it.schedule == s }?.id
                                            targetExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                HeadPickerField(
                    heads = candidateHeads,
                    selectedHeadId = selectedHeadId,
                    onSelectHead = { selectedHeadId = it.id; showErr = false },
                    onCreateManualHead = { en, ta, extras, s6 ->
                        scope.launch {
                            val c = onCreateManualHead(en, ta, activeSchedule, extras, s6)
                            if (c != null) selectedHeadId = c.id
                        }
                    },
                    primarySchedule = activeSchedule,
                    availableExtraSchedules = listOf(
                        ScheduleId.SCH_1_TRADING_EXPENSES,
                        ScheduleId.SCH_2_EC_EXPENSES,
                        ScheduleId.SCH_3_MISC_INCOME,
                        ScheduleId.SCH_4_SUNDRY_CREDITORS,
                        ScheduleId.SCH_5_SUNDRY_DEBTORS,
                    ).filter { it != activeSchedule },
                )

                MoneyAmountField(
                    rawText = amountText,
                    onRawTextChange = { amountText = it; showErr = false },
                    label = stringResource(R.string.milk_amount_label),
                    isError = showErr && Money.parseOrNull(amountText) == null,
                )
                if (!isOther) {
                    TamilSafeTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = stringResource(R.string.daybook_note_label),
                    )
                }
                if (showErr) {
                    Text(text = stringResource(R.string.mapping_required_error), color = AuditPalette.StatusFailRed, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val hid = selectedHeadId
                    val amt = Money.parseOrNull(amountText)
                    if (hid == null || amt == null) {
                        showErr = true
                    } else {
                        onSave(
                            selectedCategory,
                            hid,
                            if (isOther) ScheduleId.valueOf(customSchedName) else null,
                            if (isOther) ScheduleColumn.valueOf(customColName) else null,
                            amt,
                            noteText,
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

private fun scheduleForDayBookCategory(cat: DayBookCategory): ScheduleId = when (cat) {
    DayBookCategory.R1A_SHARE_CAPITAL_RECEIVED, DayBookCategory.P2G_SHARE_CAPITAL_RETURNED -> ScheduleId.SHARE_CAPITAL
    DayBookCategory.R1B_DIRECT_INCOME_MISC -> ScheduleId.SCH_3_MISC_INCOME
    DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED, DayBookCategory.P2C_SUNDRY_DEBTOR_PAID -> ScheduleId.SCH_5_SUNDRY_DEBTORS
    DayBookCategory.R1D_SUNDRY_CREDITOR_RECEIVED, DayBookCategory.P2D_SUNDRY_CREDITOR_PAID -> ScheduleId.SCH_4_SUNDRY_CREDITORS
    DayBookCategory.R1E_BANK_WITHDRAWN, DayBookCategory.P2K_BANK_CASH_DEPOSIT -> ScheduleId.BANK_ACCOUNT
    DayBookCategory.P2A_TRADE_EXPENSE -> ScheduleId.SCH_1_TRADING_EXPENSES
    DayBookCategory.P2B_EC_EXPENSE -> ScheduleId.SCH_2_EC_EXPENSES
    DayBookCategory.P2F_NET_PROFIT_SHARE_PAID -> ScheduleId.SCH_6_NET_PROFIT_SHARE
    DayBookCategory.P2I_FUNDS_UTILISED -> ScheduleId.SCH_7_RESERVES_FUNDS
    DayBookCategory.P2J_FIXED_ASSET_PURCHASED -> ScheduleId.FIXED_ASSETS
    DayBookCategory.P2L_FURNITURE_PURCHASED -> ScheduleId.FURNITURES
    DayBookCategory.P2M_SHARE_INVESTMENT_PAID -> ScheduleId.SHARE_INVESTMENTS
    DayBookCategory.R1_OTHER -> ScheduleId.SCH_3_MISC_INCOME
    DayBookCategory.P2_OTHER -> ScheduleId.SCH_2_EC_EXPENSES
}

@Composable
private fun categoryLabel(cat: DayBookCategory): String = when (cat) {
    DayBookCategory.R1A_SHARE_CAPITAL_RECEIVED -> stringResource(R.string.glossary_head_share_capital)
    DayBookCategory.R1B_DIRECT_INCOME_MISC -> stringResource(R.string.glossary_sch_3_title)
    DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED -> stringResource(R.string.glossary_sch_5_title)
    DayBookCategory.R1D_SUNDRY_CREDITOR_RECEIVED -> stringResource(R.string.glossary_sch_4_title)
    DayBookCategory.R1E_BANK_WITHDRAWN -> stringResource(R.string.bank_withdrawn_cat)
    DayBookCategory.R1_OTHER -> "${stringResource(R.string.glossary_lbl_others_add_manually)} (R1_OTHER)"
    DayBookCategory.P2A_TRADE_EXPENSE -> stringResource(R.string.glossary_sch_1_title)
    DayBookCategory.P2B_EC_EXPENSE -> stringResource(R.string.glossary_sch_2_title)
    DayBookCategory.P2C_SUNDRY_DEBTOR_PAID -> stringResource(R.string.glossary_sch_5_title)
    DayBookCategory.P2D_SUNDRY_CREDITOR_PAID -> stringResource(R.string.glossary_sch_4_title)
    DayBookCategory.P2F_NET_PROFIT_SHARE_PAID -> stringResource(R.string.glossary_sch_6_title)
    DayBookCategory.P2G_SHARE_CAPITAL_RETURNED -> stringResource(R.string.glossary_head_share_capital)
    DayBookCategory.P2I_FUNDS_UTILISED -> stringResource(R.string.glossary_sch_7_title)
    DayBookCategory.P2J_FIXED_ASSET_PURCHASED -> stringResource(R.string.glossary_line_fixed_assets_purchased)
    DayBookCategory.P2K_BANK_CASH_DEPOSIT -> stringResource(R.string.bank_cash_deposit_cat)
    DayBookCategory.P2L_FURNITURE_PURCHASED -> stringResource(R.string.furniture_purchased_cat)
    DayBookCategory.P2M_SHARE_INVESTMENT_PAID -> stringResource(R.string.share_investment_paid_cat)
    DayBookCategory.P2_OTHER -> "${stringResource(R.string.glossary_lbl_others_add_manually)} (P2_OTHER)"
}
