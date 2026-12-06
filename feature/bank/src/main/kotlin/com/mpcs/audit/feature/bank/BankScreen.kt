package com.mpcs.audit.feature.bank

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.BankCategory
import com.mpcs.audit.core.model.domain.BankEntry
import com.mpcs.audit.core.model.domain.BankSide
import com.mpcs.audit.core.model.domain.CheckStatus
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
fun BankScreen(
    yearId: String,
    appLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateSection: (WorkspaceSection) -> Unit,
    onOpenSettings: () -> Unit,
    onBadgeClick: () -> Unit,
    onExportClick: () -> Unit,
    viewModel: BankViewModel = hiltViewModel(),
) {
    LaunchedEffect(yearId) { viewModel.bindYear(yearId) }

    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val isTablet = LocalConfiguration.current.screenWidthDp >= 600

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var dialogSideName by rememberSaveable { mutableStateOf<String?>(null) }
    var editingEntryId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedBankHeadId by rememberSaveable { mutableStateOf<String?>(null) }
    var showAddBankDialog by rememberSaveable { mutableStateOf(false) }
    var activeTrace by remember { mutableStateOf<TraceDialogPayload?>(null) }

    val undoLabel = stringResource(R.string.undo)
    val deletedMsg = stringResource(R.string.deleted_entry_msg)
    LaunchedEffect(Unit) {
        viewModel.events.collect { ev ->
            if (ev is BankEvent.Deleted) {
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
        title = stringResource(R.string.sec_bank),
        societyCode = input?.society?.code.orEmpty(),
        yearLabel = input?.year?.label.orEmpty(),
        isYearLocked = input?.year?.isLocked == true,
        appLanguage = appLanguage,
        checkStatus = checkStatus,
        isRecalculating = liveState?.isRecalculating == true,
        activeSection = WorkspaceSection.BANK,
        onSelectLanguage = onSelectLanguage,
        onNavigateBack = onNavigateBack,
        onNavigateSection = onNavigateSection,
        onOpenSettings = onOpenSettings,
        onBadgeClick = onBadgeClick,
        onExportClick = onExportClick,
        snackbarHostState = snackbarHostState,
    ) {
        if (input == null || result == null) {
            AuditSectionLoadingContent(section = WorkspaceSection.BANK)
            return@AuditWorkspaceScaffold
        }
        val isLocked = input.year.isLocked
        val headsById = remember(input.heads) { input.heads.associateBy { it.id } }
        val bankHeads = remember(input.heads) {
            input.heads
                .filter { it.schedule == ScheduleId.BANK_ACCOUNT || it.kind == com.mpcs.audit.core.model.domain.HeadKind.BANK_ACCOUNT }
                .sortedWith(compareBy({ it.sortOrder }, { it.nameEn }))
        }
        val defaultBankHeadId = remember(bankHeads) {
            bankHeads.firstOrNull { it.systemKey == SystemHeadKeys.BANK_PRIMARY }?.id
                ?: bankHeads.firstOrNull()?.id
                ?: "__primary_bank__"
        }
        val activeFilterBankId = selectedBankHeadId?.takeIf { fid -> bankHeads.any { it.id == fid } }
        val autoDebits = remember(input, result, activeFilterBankId) {
            viewModel.autoRows(isDebit = true, bankHeadId = activeFilterBankId)
        }
        val autoCredits = remember(input, result, activeFilterBankId) {
            viewModel.autoRows(isDebit = false, bankHeadId = activeFilterBankId)
        }

        val debitPane: @Composable () -> Unit = {
            val debits = input.bankEntries.filter {
                it.side == BankSide.DEBIT &&
                    (activeFilterBankId == null || (it.bankHeadId ?: defaultBankHeadId) == activeFilterBankId)
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Button(
                        enabled = !isLocked,
                        onClick = { editingEntryId = null; dialogSideName = BankSide.DEBIT.name },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text(text = stringResource(R.string.add_bank_debit))
                    }
                }
                items(debits, key = { it.id }) { item ->
                    val head = headsById[item.headId]
                    val bankHead = headsById[item.bankHeadId ?: defaultBankHeadId]
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable(enabled = !isLocked) {
                            editingEntryId = item.id; dialogSideName = BankSide.DEBIT.name
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = bankCategoryLabel(item.category), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                if (bankHeads.size > 1 && bankHead != null) {
                                    Text(text = "${bankHead.nameEn} / ${bankHead.nameTa}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                BilingualLabel(textEn = head?.nameEn ?: item.headId, textTa = head?.nameTa ?: item.headId)
                            }
                            Text(text = IndianNumberFormatter.formatMoney(item.amount), fontWeight = FontWeight.Bold)
                            if (!isLocked) {
                                IconButton(onClick = { viewModel.deleteEntry(item.id, head?.nameEn ?: "Debit") }) {
                                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                                }
                            }
                        }
                    }
                }
                items(autoDebits, key = { "auto_dr_${it.id}" }) { row ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth().clickable {
                            val traces = viewModel.tracesForIds(row.tracePostingLineIds)
                            activeTrace = TraceDialogPayload(row.headNameEn, row.headNameTa, IndianNumberFormatter.formatMoney(row.amount), traces)
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(text = stringResource(R.string.locked_auto_badge), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                    Text(text = row.sourceScreenLabelEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                BilingualLabel(textEn = row.headNameEn, textTa = row.headNameTa)
                            }
                            Text(text = IndianNumberFormatter.formatMoney(row.amount), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        val creditPane: @Composable () -> Unit = {
            val credits = input.bankEntries.filter {
                it.side == BankSide.CREDIT &&
                    (activeFilterBankId == null || (it.bankHeadId ?: defaultBankHeadId) == activeFilterBankId)
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Button(
                        enabled = !isLocked,
                        onClick = { editingEntryId = null; dialogSideName = BankSide.CREDIT.name },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text(text = stringResource(R.string.add_bank_credit))
                    }
                }
                items(credits, key = { it.id }) { item ->
                    val head = headsById[item.headId]
                    val bankHead = headsById[item.bankHeadId ?: defaultBankHeadId]
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable(enabled = !isLocked) {
                            editingEntryId = item.id; dialogSideName = BankSide.CREDIT.name
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = bankCategoryLabel(item.category), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                if (bankHeads.size > 1 && bankHead != null) {
                                    Text(text = "${bankHead.nameEn} / ${bankHead.nameTa}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                BilingualLabel(textEn = head?.nameEn ?: item.headId, textTa = head?.nameTa ?: item.headId)
                            }
                            Text(text = IndianNumberFormatter.formatMoney(item.amount), fontWeight = FontWeight.Bold)
                            if (!isLocked) {
                                IconButton(onClick = { viewModel.deleteEntry(item.id, head?.nameEn ?: "Credit") }) {
                                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                                }
                            }
                        }
                    }
                }
                items(autoCredits, key = { "auto_cr_${it.id}" }) { row ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth().clickable {
                            val traces = viewModel.tracesForIds(row.tracePostingLineIds)
                            activeTrace = TraceDialogPayload(row.headNameEn, row.headNameTa, IndianNumberFormatter.formatMoney(row.amount), traces)
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(text = stringResource(R.string.locked_auto_badge), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                    Text(text = row.sourceScreenLabelEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                BilingualLabel(textEn = row.headNameEn, textTa = row.headNameTa)
                            }
                            Text(text = IndianNumberFormatter.formatMoney(row.amount), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Bank Account Selector & Add Bank strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = activeFilterBankId == null,
                        onClick = { selectedBankHeadId = null },
                        label = { Text(text = stringResource(R.string.bank_all_accounts), maxLines = 1) },
                    )
                    bankHeads.forEach { bh ->
                        FilterChip(
                            selected = activeFilterBankId == bh.id,
                            onClick = { selectedBankHeadId = bh.id },
                            label = { Text(text = bh.nameEn, maxLines = 1) },
                        )
                    }
                }
                if (!isLocked) {
                    OutlinedButton(onClick = { showAddBankDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text(text = stringResource(R.string.add_bank_account), maxLines = 1)
                    }
                }
            }

            // Live Bank C/B card (either selected Bank or combined across Banks)
            val activeSummary = activeFilterBankId?.let { fid -> result.bankAccounts.firstOrNull { it.bankHeadId == fid } }
            val dispOb = activeSummary?.openingBalance ?: if (activeFilterBankId == null) result.bankOb else Money.ZERO
            val dispCr = activeSummary?.creditsTotal ?: if (activeFilterBankId == null) result.bankCreditsTotal else Money.ZERO
            val dispDr = activeSummary?.debitsTotal ?: if (activeFilterBankId == null) result.bankDebitsTotal else Money.ZERO
            val dispCb = activeSummary?.closingBalance ?: if (activeFilterBankId == null) result.bankCb else Money.ZERO
            val dispBankName = activeFilterBankId?.let { headsById[it]?.nameEn }
            val titlePrefix = if (dispBankName != null) "$dispBankName C/B" else "Bank C/B"
            ComputedTraceCard(
                titleEn = "$titlePrefix = O/B (${IndianNumberFormatter.formatMoney(dispOb)}) + Credits (${IndianNumberFormatter.formatMoney(dispCr)}) - Debits (${IndianNumberFormatter.formatMoney(dispDr)})",
                titleTa = "வங்கி இறுதி இருப்பு = தொடக்கம் + வரவு - பற்று",
                formattedAmount = IndianNumberFormatter.formatMoney(dispCb),
                onClickTrace = {
                    val lines = result.postingLines.filter {
                        (it.targetArea == PostingTargetArea.BANK_DEBIT_TOTAL || it.targetArea == PostingTargetArea.BANK_CREDIT_TOTAL) &&
                            (activeFilterBankId == null || (it.bankHeadId ?: defaultBankHeadId) == activeFilterBankId)
                    }
                    activeTrace = TraceDialogPayload(
                        "Bank Closing Balance",
                        "வங்கி இறுதி இருப்பு",
                        IndianNumberFormatter.formatMoney(dispCb),
                        lines,
                    )
                },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )

            // Live Union Cross-Check Banner
            val union = result.unionReconciliation
            val unionNegligibleAccepted = !union.receiptDifference.isZero &&
                union.receiptDifference.abs() <= Money.ofRupees(5) &&
                result.unionPaymentDifferencePosted == union.receiptDifference
            val unionGreen = union.receiptDifference.isZero || unionNegligibleAccepted
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                color = if (unionGreen) AuditPalette.StatusPassGreen else AuditPalette.StatusFailRed,
                shape = MaterialTheme.shapes.small,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.bank_union_crosscheck_title),
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                        )
                        @Suppress("HardcodedText")
                        Text(
                            text = "${IndianNumberFormatter.formatMoney(union.calculatedUnionReceipt)} vs ${IndianNumberFormatter.formatMoney(union.bankEnteredUnionReceipt)}",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (unionNegligibleAccepted) {
                            Text(
                                text = stringResource(R.string.union_diff_within_5_ok, IndianNumberFormatter.formatMoney(union.receiptDifference.abs())),
                                color = Color.White.copy(alpha = 0.92f),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    Text(
                        text = IndianNumberFormatter.formatMoney(union.receiptDifference),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (isTablet) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) { debitPane() }
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) { creditPane() }
                }
            } else {
                PrimaryTabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text(text = stringResource(R.string.bank_tab_debits)) },
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text(text = stringResource(R.string.bank_tab_credits)) },
                    )
                }
                Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (selectedTab == 0) debitPane() else creditPane()
                }
            }
        }

        dialogSideName?.let { sideName ->
            val side = BankSide.valueOf(sideName)
            val editingEntry = input.bankEntries.firstOrNull { it.id == editingEntryId }
            BankEntryDialog(
                side = side,
                editing = editingEntry,
                allHeads = input.heads,
                bankHeads = bankHeads,
                defaultBankHeadId = activeFilterBankId ?: defaultBankHeadId,
                onDismiss = { dialogSideName = null },
                onCreateManualHead = { en, ta, prim, extras, s6 ->
                    viewModel.createManualHead(en, ta, prim, extras, s6)
                },
                onSave = { cat, hid, sched, col, amt, note, bkHeadId ->
                    viewModel.saveEntry(editingEntry?.id, side, cat, hid, sched, col, amt, note, bkHeadId)
                    dialogSideName = null
                },
            )
        }

        if (showAddBankDialog) {
            var nameEn by rememberSaveable { mutableStateOf("") }
            var nameTa by rememberSaveable { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showAddBankDialog = false },
                title = { Text(text = stringResource(R.string.add_bank_account)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = nameEn,
                            onValueChange = { nameEn = it },
                            label = { Text(text = stringResource(R.string.bank_account_name_en)) },
                            singleLine = true,
                        )
                        TamilSafeTextField(
                            value = nameTa,
                            onValueChange = { nameTa = it },
                            label = stringResource(R.string.bank_account_name_ta),
                        )
                    }
                },
                confirmButton = {
                    Button(
                        enabled = nameEn.isNotBlank() || nameTa.isNotBlank(),
                        onClick = {
                            scope.launch {
                                val created = viewModel.createBankAccount(
                                    nameEn.ifBlank { nameTa }.trim(),
                                    nameTa.ifBlank { nameEn }.trim(),
                                )
                                if (created != null) selectedBankHeadId = created.id
                                showAddBankDialog = false
                            }
                        },
                    ) { Text(text = stringResource(R.string.save)) }
                },
                dismissButton = {
                    TextButton(onClick = { showAddBankDialog = false }) { Text(text = stringResource(R.string.cancel)) }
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
private fun BankEntryDialog(
    side: BankSide,
    editing: BankEntry?,
    allHeads: List<com.mpcs.audit.core.model.domain.Head>,
    bankHeads: List<com.mpcs.audit.core.model.domain.Head>,
    defaultBankHeadId: String,
    onDismiss: () -> Unit,
    onCreateManualHead: suspend (String, String, ScheduleId, List<ScheduleId>, com.mpcs.audit.core.model.domain.Sch6HeadType?) -> com.mpcs.audit.core.model.domain.Head?,
    onSave: (BankCategory, String, ScheduleId?, ScheduleColumn?, Money, String, String?) -> Unit,
) {
    val categories = remember(side) {
        if (side == BankSide.DEBIT) {
            listOf(BankCategory.D_CASH_WITHDRAWN, BankCategory.D_BANK_COMMISSION, BankCategory.D_OTHER)
        } else {
            listOf(
                BankCategory.C_UNION_BILL_PAYMENT,
                BankCategory.C_MISC_INCOME,
                BankCategory.C_PAYMENT_RETURNED_ERROR,
                BankCategory.C_CASH_DEPOSIT,
                BankCategory.C_OTHER,
            )
        }
    }

    var selectedCatName by rememberSaveable(side.name, editing?.id) {
        mutableStateOf((editing?.category ?: categories.first()).name)
    }
    val selectedCat = BankCategory.valueOf(selectedCatName)
    val needsExplicit = selectedCat == BankCategory.D_OTHER ||
        selectedCat == BankCategory.C_OTHER ||
        selectedCat == BankCategory.C_PAYMENT_RETURNED_ERROR

    var customSchedName by rememberSaveable(editing?.id) {
        mutableStateOf((editing?.customTargetSchedule ?: ScheduleId.SCH_2_EC_EXPENSES).name)
    }
    var customColName by rememberSaveable(editing?.id) {
        mutableStateOf((editing?.customTargetColumn ?: ScheduleColumn.COL_A_PAID_OR_RECEIVED).name)
    }

    val activeSchedule = if (needsExplicit) ScheduleId.valueOf(customSchedName) else defaultScheduleForBankCategory(selectedCat)
    val candidateHeads = remember(allHeads, activeSchedule, selectedCat) {
        val sysFilter = when (selectedCat) {
            BankCategory.D_BANK_COMMISSION -> SystemHeadKeys.SCH2_BANK_COMMISSION
            BankCategory.C_UNION_BILL_PAYMENT -> SystemHeadKeys.SCH5_UNION_MILK_SALES
            else -> null
        }
        val list = allHeads.filter { it.schedule == activeSchedule }
        if (sysFilter != null) list.sortedByDescending { it.systemKey == sysFilter } else list
    }

    var selectedHeadId by rememberSaveable(editing?.id) {
        mutableStateOf(editing?.headId ?: candidateHeads.firstOrNull()?.id)
    }
    var amountText by rememberSaveable(editing?.id) {
        mutableStateOf(editing?.amount?.toBigDecimal()?.toPlainString() ?: "")
    }
    var noteText by rememberSaveable(editing?.id) {
        mutableStateOf(editing?.note.orEmpty())
    }
    var selectedBankId by rememberSaveable(editing?.id) {
        mutableStateOf(editing?.bankHeadId ?: defaultBankHeadId)
    }
    var bankExpanded by remember { mutableStateOf(false) }
    var showErr by rememberSaveable { mutableStateOf(false) }
    var catExpanded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(if (side == BankSide.DEBIT) R.string.add_bank_debit else R.string.add_bank_credit))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (bankHeads.isNotEmpty()) {
                    val activeBankObj = bankHeads.firstOrNull { it.id == selectedBankId } ?: bankHeads.first()
                    ExposedDropdownMenuBox(expanded = bankExpanded, onExpandedChange = { bankExpanded = !bankExpanded }) {
                        OutlinedTextField(
                            value = "${activeBankObj.nameEn} (${activeBankObj.nameTa})",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(text = stringResource(R.string.bank_select_label)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(bankExpanded) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                        )
                        ExposedDropdownMenu(expanded = bankExpanded, onDismissRequest = { bankExpanded = false }) {
                            bankHeads.forEach { bh ->
                                DropdownMenuItem(
                                    text = { Text(text = "${bh.nameEn} (${bh.nameTa})") },
                                    onClick = { selectedBankId = bh.id; bankExpanded = false },
                                )
                            }
                        }
                    }
                }
                ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = !catExpanded }) {
                    OutlinedTextField(
                        value = bankCategoryLabel(selectedCat),
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(catExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(text = bankCategoryLabel(cat)) },
                                onClick = {
                                    selectedCatName = cat.name
                                    val sched = defaultScheduleForBankCategory(cat)
                                    selectedHeadId = allHeads.firstOrNull { it.schedule == sched }?.id
                                    catExpanded = false
                                },
                            )
                        }
                    }
                }

                if (needsExplicit) {
                    val mappableTargets = if (selectedCat == BankCategory.C_PAYMENT_RETURNED_ERROR) {
                        listOf(
                            ScheduleId.SCH_1_TRADING_EXPENSES to ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                            ScheduleId.SCH_2_EC_EXPENSES to ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                            ScheduleId.SCH_4_SUNDRY_CREDITORS to ScheduleColumn.COL_4C_PAID,
                            ScheduleId.SCH_5_SUNDRY_DEBTORS to ScheduleColumn.COL_5B_PAID,
                            ScheduleId.SCH_6_NET_PROFIT_SHARE to ScheduleColumn.COL_6C_PAID,
                            ScheduleId.SCH_7_RESERVES_FUNDS to ScheduleColumn.COL_7C_UTILISED,
                            ScheduleId.FIXED_ASSETS to ScheduleColumn.DIRECT_RECEIPT,
                            ScheduleId.FIXED_ASSETS to ScheduleColumn.DIRECT_PAYMENT,
                            ScheduleId.FURNITURES to ScheduleColumn.DIRECT_RECEIPT,
                            ScheduleId.FURNITURES to ScheduleColumn.DIRECT_PAYMENT,
                            ScheduleId.SHARE_INVESTMENTS to ScheduleColumn.DIRECT_RECEIPT,
                            ScheduleId.SHARE_INVESTMENTS to ScheduleColumn.DIRECT_PAYMENT,
                        )
                    } else {
                        listOf(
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
                    }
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
                )

                MoneyAmountField(
                    rawText = amountText,
                    onRawTextChange = { amountText = it; showErr = false },
                    label = stringResource(R.string.milk_amount_label),
                    isError = showErr && Money.parseOrNull(amountText) == null,
                )
                TamilSafeTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = stringResource(R.string.daybook_note_label),
                )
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
                            selectedCat,
                            hid,
                            if (needsExplicit) ScheduleId.valueOf(customSchedName) else null,
                            if (needsExplicit) ScheduleColumn.valueOf(customColName) else null,
                            amt,
                            noteText,
                            selectedBankId,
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

private fun defaultScheduleForBankCategory(cat: BankCategory): ScheduleId = when (cat) {
    BankCategory.D_CASH_WITHDRAWN, BankCategory.C_CASH_DEPOSIT -> ScheduleId.SHARE_CAPITAL
    BankCategory.D_BANK_COMMISSION -> ScheduleId.SCH_2_EC_EXPENSES
    BankCategory.C_UNION_BILL_PAYMENT -> ScheduleId.SCH_5_SUNDRY_DEBTORS
    BankCategory.C_MISC_INCOME -> ScheduleId.SCH_3_MISC_INCOME
    BankCategory.D_OTHER, BankCategory.C_PAYMENT_RETURNED_ERROR -> ScheduleId.SCH_2_EC_EXPENSES
    BankCategory.C_OTHER -> ScheduleId.SCH_3_MISC_INCOME
}

@Composable
private fun bankCategoryLabel(cat: BankCategory): String = when (cat) {
    BankCategory.D_CASH_WITHDRAWN -> stringResource(R.string.glossary_line_cash_withdrawn_bank)
    BankCategory.D_BANK_COMMISSION -> stringResource(R.string.glossary_head_bank_commission)
    BankCategory.D_OTHER -> stringResource(R.string.glossary_lbl_others_add_manually)
    BankCategory.C_UNION_BILL_PAYMENT -> stringResource(R.string.glossary_line_union_bill_payment_received)
    BankCategory.C_MISC_INCOME -> stringResource(R.string.glossary_head_bank_interest)
    BankCategory.C_PAYMENT_RETURNED_ERROR -> stringResource(R.string.glossary_line_payment_returned_error)
    BankCategory.C_CASH_DEPOSIT -> stringResource(R.string.glossary_line_cash_deposited_bank)
    BankCategory.C_OTHER -> stringResource(R.string.glossary_lbl_others_add_manually)
}
