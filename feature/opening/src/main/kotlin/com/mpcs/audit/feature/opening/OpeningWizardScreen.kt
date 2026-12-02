package com.mpcs.audit.feature.opening

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mpcs.audit.core.data.usecase.UnmatchedOldHead
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.OpeningKind
import com.mpcs.audit.core.model.domain.PriorStatementType
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.format.IndianNumberFormatter
import com.mpcs.audit.core.model.types.Money
import com.mpcs.audit.core.ui.R
import com.mpcs.audit.core.ui.components.AddManualHeadDialog
import com.mpcs.audit.core.ui.components.AuditSectionLoadingContent
import com.mpcs.audit.core.ui.components.AuditWorkspaceScaffold
import com.mpcs.audit.core.ui.components.BilingualLabel
import com.mpcs.audit.core.ui.components.HeadPickerField
import com.mpcs.audit.core.ui.components.MoneyAmountField
import com.mpcs.audit.core.ui.components.TamilSafeTextField
import com.mpcs.audit.core.ui.components.WorkspaceSection
import com.mpcs.audit.core.ui.components.scheduleLabelRes
import com.mpcs.audit.core.ui.locale.LocalAppLanguage
import com.mpcs.audit.core.ui.theme.AuditPalette
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpeningWizardScreen(
    yearId: String,
    appLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateSection: (WorkspaceSection) -> Unit,
    onOpenSettings: () -> Unit,
    onBadgeClick: () -> Unit,
    onExportClick: () -> Unit,
    viewModel: OpeningViewModel = hiltViewModel(),
) {
    LaunchedEffect(yearId) {
        viewModel.bindYear(yearId)
    }

    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val otherYears by viewModel.otherYearsInSociety.collectAsStateWithLifecycle()
    val unmatchedHeads by viewModel.unmatchedHeads.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val importResultTemplate = stringResource(R.string.import_result_msg)
    val undoLabel = stringResource(R.string.undo)
    val deletedMsg = stringResource(R.string.deleted_entry_msg)

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is OpeningEvent.Imported -> {
                    snackbarHostState.showSnackbar(String.format(importResultTemplate, event.matched, event.unmatched))
                    if (event.unmatched > 0) selectedTab = 3
                }
                is OpeningEvent.DeletedOpening -> {
                    val res = snackbarHostState.showSnackbar(
                        message = "$deletedMsg: ${event.label}",
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Short,
                    )
                    if (res == SnackbarResult.ActionPerformed) viewModel.undoLastDelete()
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
        title = stringResource(R.string.sec_opening_data),
        societyCode = input?.society?.code.orEmpty(),
        yearLabel = input?.year?.label.orEmpty(),
        isYearLocked = input?.year?.isLocked == true,
        appLanguage = appLanguage,
        checkStatus = checkStatus,
        isRecalculating = liveState?.isRecalculating == true,
        activeSection = WorkspaceSection.OPENING,
        onSelectLanguage = onSelectLanguage,
        onNavigateBack = onNavigateBack,
        onNavigateSection = onNavigateSection,
        onOpenSettings = onOpenSettings,
        onBadgeClick = onBadgeClick,
        onExportClick = onExportClick,
        snackbarHostState = snackbarHostState,
    ) {
        if (input == null) {
            AuditSectionLoadingContent(section = WorkspaceSection.OPENING)
            return@AuditWorkspaceScaffold
        }

        val isLocked = input.year.isLocked
        val openingAssets = computeOpeningAssetsTotal(input)
        val openingLiabilities = computeOpeningLiabilitiesTotal(input)
        val obDiff = openingLiabilities - openingAssets

        Column(modifier = Modifier.fillMaxSize()) {
            // Opening Balance Agreement Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = if (obDiff.isZero) AuditPalette.StatusPassGreen else AuditPalette.StatusWarnAmber,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (obDiff.isZero) {
                            stringResource(R.string.opening_balanced_ok)
                        } else {
                            stringResource(R.string.opening_imbalance_warning, IndianNumberFormatter.formatMoney(obDiff.abs()))
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    @Suppress("HardcodedText")
                    Text(
                        text = "${IndianNumberFormatter.formatMoney(openingAssets)} / ${IndianNumberFormatter.formatMoney(openingLiabilities)}",
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            PrimaryScrollableTabRow(selectedTabIndex = selectedTab) {
                listOf(
                    R.string.opening_tab_scalars,
                    R.string.opening_tab_schedules,
                    R.string.opening_tab_prior,
                    R.string.opening_tab_map_old,
                ).forEachIndexed { idx, resId ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(text = stringResource(resId)) },
                    )
                }
            }

            when (selectedTab) {
                0 -> ScalarAndStockOpeningTab(
                    input = input,
                    isLocked = isLocked,
                    onSaveScalar = { kind, raw, note -> viewModel.saveScalar(kind, raw, note) },
                    onSaveHeadQuickDue = { id, kind, headId, amt, note ->
                        viewModel.saveHeadOpening(id, kind, headId, amt, note)
                    },
                    onAddStock = { headId, en, ta, qty, rate, value ->
                        viewModel.saveOpeningStock(headId, en, ta, qty, rate, value)
                    },
                    onDeleteStock = { id, label -> viewModel.deleteOpeningStock(id, label) },
                    onAddFd = { bank, fdNo, ob -> viewModel.saveOpeningFd(bank, fdNo, ob) },
                    onDeleteFd = { id, label -> viewModel.deleteOpeningFd(id, label) },
                    onCreateManualHead = { en, ta, prim, extra, s6 ->
                        viewModel.createManualHead(en, ta, prim, extra, s6)
                    },
                )
                1 -> ScheduleDuesOpeningTab(
                    input = input,
                    isLocked = isLocked,
                    onSaveHeadDue = { id, kind, headId, amt, note ->
                        viewModel.saveHeadOpening(id, kind, headId, amt, note)
                    },
                    onSaveOtherDue = { id, kind, schedule, note, amt ->
                        viewModel.saveOtherScheduleOpening(id, kind, schedule, note, amt)
                    },
                    onDeleteHeadDue = { id, label -> viewModel.deleteHeadOpening(id, label) },
                )
                2 -> PriorYearComparativeTab(
                    input = input,
                    otherYears = otherYears.filter { it.id != input.year.id },
                    isLocked = isLocked,
                    onImportYear = { srcId -> viewModel.importFromPreviousYear(srcId) },
                    onAddPriorLine = { t, en, ta, amt -> viewModel.savePriorStatementLine(t, en, ta, amt) },
                    onDeletePriorLine = { id -> viewModel.deletePriorStatementLine(id) },
                )
                3 -> OldHeadMappingTab(
                    unmatched = unmatchedHeads,
                    heads = input.heads,
                    isLocked = isLocked,
                    onMapExisting = { u, targetId -> viewModel.mapOldHeadToExisting(u, targetId) },
                    onCreateNew = { u, en, ta -> viewModel.createAndMapOldHead(u, en, ta) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScalarAndStockOpeningTab(
    input: com.mpcs.audit.core.model.domain.AuditInput,
    isLocked: Boolean,
    onSaveScalar: (OpeningKind, String, String) -> Unit,
    onSaveHeadQuickDue: (id: String?, kind: OpeningKind, headId: String, amount: Money, note: String) -> Unit,
    onAddStock: (headId: String, en: String, ta: String, qtyScaled: Long, rate: Money, value: Money) -> Unit,
    onDeleteStock: (String, String) -> Unit,
    onAddFd: (bank: String, fdNo: String, ob: Money) -> Unit,
    onDeleteFd: (String, String) -> Unit,
    onCreateManualHead: suspend (String, String, ScheduleId, List<ScheduleId>, com.mpcs.audit.core.model.domain.Sch6HeadType?) -> com.mpcs.audit.core.model.domain.Head?,
) {
    val scalarItems = listOf(
        Triple(OpeningKind.CASH_OB, "Cash in hand O/B", "கைரொக்கம் தொடக்க இருப்பு"),
        Triple(OpeningKind.BANK_OB, "Cash at bank O/B", "வங்கி ரொக்கம் தொடக்க இருப்பு"),
        Triple(OpeningKind.SHARE_CAPITAL_OB, "Share Capital O/B", "பங்கு மூலதனம் தொடக்க இருப்பு"),
        Triple(OpeningKind.FIXED_ASSETS_OB, "Fixed Assets (net) O/B", "நிரந்தர சொத்துக்கள் (நிகர) தொடக்க இருப்பு"),
        Triple(OpeningKind.UNDIVIDED_PROFIT_OB, "Undivided Profit O/B", "பிரிக்கப்படாத இலாபம் தொடக்க இருப்பு"),
        Triple(OpeningKind.PROVISIONS_OB, "Provisions O/B", "ஒதுக்கீடுகள் தொடக்க இருப்பு"),
        Triple(OpeningKind.OTHER_LIABILITIES_OB, "Other Liabilities O/B", "பிற பொறுப்புகள் தொடக்க இருப்பு"),
        Triple(OpeningKind.ACCUMULATED_LOSS_OB, "Accumulated Loss O/B", "திரண்ட நட்டம் தொடக்க இருப்பு"),
    )
    var showAddStock by rememberSaveable { mutableStateOf(false) }
    var showAddFd by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val unionHead = remember(input.heads) {
        input.heads.firstOrNull { it.systemKey == SystemHeadKeys.SCH5_UNION_MILK_SALES }
    }
    val milkCreditorHead = remember(input.heads) {
        input.heads.firstOrNull { it.systemKey == SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("scalar_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(scalarItems, key = { it.first.name }) { (kind, en, ta) ->
            val currentOb = input.openingBalances.firstOrNull { it.kind == kind && it.headId == null }
            val currentVal = currentOb?.amount?.toBigDecimal()?.toPlainString() ?: ""
            val currentNote = currentOb?.note.orEmpty()
            var draftText by rememberSaveable(kind.name, currentVal) { mutableStateOf(currentVal) }
            var subMode by rememberSaveable(kind.name, currentNote) {
                mutableStateOf(if (currentNote.isNotBlank()) "OTHER" else "STD")
            }
            var noteText by rememberSaveable(kind.name, currentNote) { mutableStateOf(currentNote) }
            var subExpanded by remember { mutableStateOf(false) }
            val subLabel = if (subMode == "OTHER") {
                stringResource(R.string.opening_subheading_other)
            } else {
                stringResource(R.string.opening_subheading_standard)
            }
            Card(modifier = Modifier.fillMaxWidth().testTag("scalar_${kind.name}")) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BilingualLabel(textEn = en, textTa = ta, language = LocalAppLanguage.current)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = subExpanded,
                            onExpandedChange = { if (!isLocked) subExpanded = !subExpanded },
                            modifier = Modifier.weight(1f),
                        ) {
                            OutlinedTextField(
                                value = subLabel,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(text = stringResource(R.string.opening_subheading_label)) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(subExpanded) },
                                modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                            )
                            ExposedDropdownMenu(expanded = subExpanded, onDismissRequest = { subExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.opening_subheading_standard)) },
                                    onClick = { subMode = "STD"; noteText = ""; subExpanded = false },
                                )
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.opening_subheading_other)) },
                                    onClick = { subMode = "OTHER"; subExpanded = false },
                                )
                            }
                        }
                        TamilSafeTextField(
                            value = noteText,
                            onValueChange = { if (!isLocked) noteText = it },
                            label = stringResource(R.string.opening_notes_label),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MoneyAmountField(
                            rawText = draftText,
                            onRawTextChange = { if (!isLocked) draftText = it },
                            label = stringResource(R.string.milk_amount_label),
                            enabled = !isLocked,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            enabled = !isLocked && (draftText.isBlank() || Money.parseOrNull(draftText) != null),
                            onClick = { onSaveScalar(kind, draftText, noteText) },
                        ) {
                            Text(text = stringResource(R.string.save))
                        }
                    }
                }
            }
        }

        if (unionHead != null) {
            item(key = "quick_union_net_a") {
                val existing = input.openingBalances.firstOrNull {
                    it.kind == OpeningKind.SCH5_DEBTOR_OB && it.headId == unionHead.id
                }
                val initAmt = existing?.amount?.toBigDecimal()?.toPlainString() ?: ""
                val initNote = existing?.note.orEmpty()
                var amtDraft by rememberSaveable("quick_union_a", initAmt) { mutableStateOf(initAmt) }
                var noteDraft by rememberSaveable("quick_union_note", initNote) { mutableStateOf(initNote) }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${stringResource(R.string.opening_union_net_receivable_a)} · ${stringResource(R.string.glossary_sch_5_title)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MoneyAmountField(
                                rawText = amtDraft,
                                onRawTextChange = { if (!isLocked) amtDraft = it },
                                label = stringResource(R.string.milk_amount_label),
                                enabled = !isLocked,
                                modifier = Modifier.weight(1f),
                            )
                            TamilSafeTextField(
                                value = noteDraft,
                                onValueChange = { if (!isLocked) noteDraft = it },
                                label = stringResource(R.string.opening_notes_label),
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                enabled = !isLocked && Money.parseOrNull(amtDraft) != null,
                                onClick = {
                                    val m = Money.parseOrNull(amtDraft) ?: return@Button
                                    onSaveHeadQuickDue(existing?.id, OpeningKind.SCH5_DEBTOR_OB, unionHead.id, m, noteDraft)
                                },
                            ) {
                                Text(text = stringResource(R.string.save))
                            }
                        }
                    }
                }
            }
        }

        if (milkCreditorHead != null) {
            item(key = "quick_milk_net_payable_a") {
                val existing = input.openingBalances.firstOrNull {
                    it.kind == OpeningKind.SCH4_CREDITOR_OB && it.headId == milkCreditorHead.id
                }
                val initAmt = existing?.amount?.toBigDecimal()?.toPlainString() ?: ""
                val initNote = existing?.note.orEmpty()
                var amtDraft by rememberSaveable("quick_milk_a", initAmt) { mutableStateOf(initAmt) }
                var noteDraft by rememberSaveable("quick_milk_note", initNote) { mutableStateOf(initNote) }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${stringResource(R.string.opening_milk_net_payable_a)} · ${stringResource(R.string.glossary_sch_4_title)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MoneyAmountField(
                                rawText = amtDraft,
                                onRawTextChange = { if (!isLocked) amtDraft = it },
                                label = stringResource(R.string.milk_amount_label),
                                enabled = !isLocked,
                                modifier = Modifier.weight(1f),
                            )
                            TamilSafeTextField(
                                value = noteDraft,
                                onValueChange = { if (!isLocked) noteDraft = it },
                                label = stringResource(R.string.opening_notes_label),
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                enabled = !isLocked && Money.parseOrNull(amtDraft) != null,
                                onClick = {
                                    val m = Money.parseOrNull(amtDraft) ?: return@Button
                                    onSaveHeadQuickDue(existing?.id, OpeningKind.SCH4_CREDITOR_OB, milkCreditorHead.id, m, noteDraft)
                                },
                            ) {
                                Text(text = stringResource(R.string.save))
                            }
                        }
                    }
                }
            }
        }

        // Opening Stock section
        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = stringResource(R.string.opening_stock_section), style = MaterialTheme.typography.titleMedium)
                OutlinedButton(enabled = !isLocked, onClick = { showAddStock = true }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(text = stringResource(R.string.add_opening_stock))
                }
            }
        }
        items(input.stockItems.filter { it.isOpening }, key = { it.id }) { st ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BilingualLabel(textEn = st.nameEn, textTa = st.nameTa, modifier = Modifier.weight(1f))
                    Text(
                        text = IndianNumberFormatter.formatMoney(st.value),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    if (!isLocked) {
                        IconButton(onClick = { onDeleteStock(st.id, st.nameEn) }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                        }
                    }
                }
            }
        }

        // Opening Fixed Deposits section
        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = stringResource(R.string.opening_fd_section), style = MaterialTheme.typography.titleMedium)
                OutlinedButton(enabled = !isLocked, onClick = { showAddFd = true }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(text = stringResource(R.string.add_opening_fd))
                }
            }
        }
        items(input.fixedDeposits, key = { it.id }) { fd ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        @Suppress("HardcodedText")
                        Text(text = "${fd.bankName} · ${fd.fdNumber}", style = MaterialTheme.typography.bodyLarge)
                    }
                    Text(
                        text = IndianNumberFormatter.formatMoney(fd.ob),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    if (!isLocked) {
                        IconButton(onClick = { onDeleteFd(fd.id, fd.fdNumber) }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                        }
                    }
                }
            }
        }
    }

    if (showAddStock) {
        val stockHeads = input.heads.filter { it.schedule == ScheduleId.SCH_5_SUNDRY_DEBTORS }
        var selectedHeadId by rememberSaveable { mutableStateOf(stockHeads.firstOrNull()?.id) }
        var qtyText by rememberSaveable { mutableStateOf("1.00") }
        var rateText by rememberSaveable { mutableStateOf("") }
        var valueText by rememberSaveable { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddStock = false },
            title = { Text(text = stringResource(R.string.add_opening_stock)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeadPickerField(
                        heads = stockHeads,
                        selectedHeadId = selectedHeadId,
                        onSelectHead = { selectedHeadId = it.id },
                        onCreateManualHead = { en, ta, extras, s6 ->
                            scope.launch {
                                val created = onCreateManualHead(en, ta, ScheduleId.SCH_5_SUNDRY_DEBTORS, extras, s6)
                                if (created != null) selectedHeadId = created.id
                            }
                        },
                        primarySchedule = ScheduleId.SCH_5_SUNDRY_DEBTORS,
                    )
                    MoneyAmountField(rawText = qtyText, onRawTextChange = { qtyText = it }, label = stringResource(R.string.stock_qty_label))
                    MoneyAmountField(rawText = rateText, onRawTextChange = {
                        rateText = it
                        val q = Money.parseOrNull(qtyText)?.paise
                        val r = Money.parseOrNull(it)?.paise
                        if (q != null && r != null) {
                            valueText = Money((q * r) / 100L).toBigDecimal().toPlainString()
                        }
                    }, label = stringResource(R.string.stock_rate_label))
                    MoneyAmountField(rawText = valueText, onRawTextChange = { valueText = it }, label = stringResource(R.string.milk_amount_label))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val hid = selectedHeadId ?: return@Button
                        val h = stockHeads.firstOrNull { it.id == hid } ?: return@Button
                        val qty = Money.parseOrNull(qtyText)?.paise ?: 0L
                        val rate = Money.parseOrNull(rateText) ?: Money.ZERO
                        val value = Money.parseOrNull(valueText) ?: return@Button
                        onAddStock(hid, h.nameEn, h.nameTa, qty, rate, value)
                        showAddStock = false
                    },
                ) {
                    Text(text = stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddStock = false }) {
                    Text(text = stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showAddFd) {
        var bank by rememberSaveable { mutableStateOf("") }
        var fdNo by rememberSaveable { mutableStateOf("") }
        var obText by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddFd = false },
            title = { Text(text = stringResource(R.string.add_opening_fd)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TamilSafeTextField(value = bank, onValueChange = { bank = it }, label = stringResource(R.string.fd_bank_name))
                    TamilSafeTextField(value = fdNo, onValueChange = { fdNo = it }, label = stringResource(R.string.fd_number))
                    MoneyAmountField(rawText = obText, onRawTextChange = { obText = it }, label = stringResource(R.string.milk_amount_label))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val m = Money.parseOrNull(obText) ?: return@Button
                        if (bank.isNotBlank() && fdNo.isNotBlank()) {
                            onAddFd(bank, fdNo, m)
                            showAddFd = false
                        }
                    },
                ) {
                    Text(text = stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddFd = false }) {
                    Text(text = stringResource(R.string.cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleDuesOpeningTab(
    input: com.mpcs.audit.core.model.domain.AuditInput,
    isLocked: Boolean,
    onSaveHeadDue: (id: String?, kind: OpeningKind, headId: String, amount: Money, note: String) -> Unit,
    onSaveOtherDue: (id: String?, kind: OpeningKind, schedule: ScheduleId, note: String, amount: Money) -> Unit,
    onDeleteHeadDue: (String, String) -> Unit,
) {
    val kindToSchedule = remember {
        listOf(
            OpeningKind.SCH1_LAST_YEAR_DUE_C to ScheduleId.SCH_1_TRADING_EXPENSES,
            OpeningKind.SCH2_LAST_YEAR_DUE_C to ScheduleId.SCH_2_EC_EXPENSES,
            OpeningKind.SCH3_LAST_YEAR_DUE_C to ScheduleId.SCH_3_MISC_INCOME,
            OpeningKind.SCH4_CREDITOR_OB to ScheduleId.SCH_4_SUNDRY_CREDITORS,
            OpeningKind.SCH5_DEBTOR_OB to ScheduleId.SCH_5_SUNDRY_DEBTORS,
            OpeningKind.SCH6_PAYABLE_OB to ScheduleId.SCH_6_NET_PROFIT_SHARE,
            OpeningKind.SCH7_RESERVE_OB to ScheduleId.SCH_7_RESERVES_FUNDS,
        )
    }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedKindIdx by rememberSaveable { mutableIntStateOf(3) } // default Sch 4 Creditors
    var selectedHeadId by rememberSaveable { mutableStateOf<String?>(null) }
    var isOtherSelected by rememberSaveable { mutableStateOf(false) }
    var noteText by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var showErr by rememberSaveable { mutableStateOf(false) }
    val headsById = remember(input.heads) { input.heads.associateBy { it.id } }
    val netReceivableALabel = stringResource(R.string.opening_union_net_receivable_a)
    val netPayableALabel = stringResource(R.string.opening_milk_net_payable_a)
    val otherLabel = stringResource(R.string.opening_subheading_other)
    val appLang = LocalAppLanguage.current

    fun subHeadLabel(head: com.mpcs.audit.core.model.domain.Head): String = when (head.systemKey) {
        SystemHeadKeys.SCH5_UNION_MILK_SALES -> netReceivableALabel
        SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE -> netPayableALabel
        else -> if (appLang == AppLanguage.TA) {
            head.nameTa.ifBlank { head.nameEn }
        } else {
            head.nameEn.ifBlank { head.nameTa }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Button(
                enabled = !isLocked,
                onClick = {
                    editingId = null
                    selectedHeadId = null
                    isOtherSelected = false
                    noteText = ""
                    amountText = ""
                    showErr = false
                    showAddDialog = true
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text(text = stringResource(R.string.add_due_entry))
            }
        }
        val headOpenings = input.openingBalances.filter { it.headId != null }
        items(headOpenings, key = { it.id }) { ob ->
            val head = headsById[ob.headId]
            val specialLabel = when (head?.systemKey) {
                SystemHeadKeys.SCH5_UNION_MILK_SALES -> netReceivableALabel
                SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE -> netPayableALabel
                else -> null
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(scheduleLabelRes(head?.schedule ?: ScheduleId.SCH_4_SUNDRY_CREDITORS)),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (specialLabel != null) {
                            Text(
                                text = specialLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        BilingualLabel(
                            textEn = head?.nameEn ?: ob.headId.orEmpty(),
                            textTa = head?.nameTa ?: ob.headId.orEmpty(),
                        )
                        if (ob.note.isNotBlank()) {
                            Text(
                                text = ob.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text(
                        text = IndianNumberFormatter.formatMoney(ob.amount),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    if (!isLocked) {
                        IconButton(
                            onClick = {
                                val kIdx = kindToSchedule.indexOfFirst { it.first == ob.kind }.takeIf { it >= 0 } ?: 3
                                editingId = ob.id
                                selectedKindIdx = kIdx
                                selectedHeadId = ob.headId
                                isOtherSelected = false
                                noteText = ob.note
                                amountText = ob.amount.toBigDecimal().toPlainString()
                                showErr = false
                                showAddDialog = true
                            },
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                        }
                        IconButton(onClick = { onDeleteHeadDue(ob.id, head?.nameEn ?: ob.kind.name) }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        val (curKind, curSchedule) = kindToSchedule[selectedKindIdx]
        val scheduleHeads = remember(input.heads, curSchedule) {
            input.heads.filter { it.schedule == curSchedule }
        }
        val activeHead = scheduleHeads.firstOrNull { it.id == selectedHeadId }
        val activeSubHeadDisplay = when {
            isOtherSelected -> otherLabel
            activeHead != null -> subHeadLabel(activeHead)
            else -> scheduleHeads.firstOrNull()?.let { subHeadLabel(it) } ?: otherLabel
        }
        LaunchedEffect(curSchedule, showAddDialog) {
            if (!isOtherSelected && (selectedHeadId == null || scheduleHeads.none { it.id == selectedHeadId })) {
                selectedHeadId = scheduleHeads.firstOrNull()?.id
            }
        }
        var kindExpanded by remember { mutableStateOf(false) }
        var subHeadExpanded by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = {
                Text(
                    text = stringResource(
                        if (editingId != null) R.string.edit_due_entry else R.string.add_due_entry,
                    ),
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ExposedDropdownMenuBox(expanded = kindExpanded, onExpandedChange = { kindExpanded = !kindExpanded }) {
                        OutlinedTextField(
                            value = stringResource(scheduleLabelRes(curSchedule)),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(text = stringResource(R.string.opening_heading_label)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(kindExpanded) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                        )
                        ExposedDropdownMenu(expanded = kindExpanded, onDismissRequest = { kindExpanded = false }) {
                            kindToSchedule.forEachIndexed { idx, (_, sched) ->
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(scheduleLabelRes(sched))) },
                                    onClick = {
                                        selectedKindIdx = idx
                                        isOtherSelected = false
                                        val headsForNew = input.heads.filter { it.schedule == sched }
                                        selectedHeadId = headsForNew.firstOrNull()?.id
                                        kindExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = subHeadExpanded,
                            onExpandedChange = { subHeadExpanded = !subHeadExpanded },
                            modifier = Modifier.weight(1.25f),
                        ) {
                            OutlinedTextField(
                                value = activeSubHeadDisplay,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(text = stringResource(R.string.opening_subheading_label)) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(subHeadExpanded) },
                                modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                            )
                            ExposedDropdownMenu(expanded = subHeadExpanded, onDismissRequest = { subHeadExpanded = false }) {
                                scheduleHeads.forEach { head ->
                                    DropdownMenuItem(
                                        text = { Text(text = subHeadLabel(head)) },
                                        onClick = {
                                            isOtherSelected = false
                                            selectedHeadId = head.id
                                            showErr = false
                                            subHeadExpanded = false
                                        },
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(text = otherLabel, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) },
                                    onClick = {
                                        isOtherSelected = true
                                        selectedHeadId = null
                                        showErr = false
                                        subHeadExpanded = false
                                    },
                                )
                            }
                        }
                        TamilSafeTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            label = stringResource(R.string.opening_notes_label),
                            modifier = Modifier.weight(1f),
                        )
                    }

                    MoneyAmountField(
                        rawText = amountText,
                        onRawTextChange = { amountText = it; showErr = false },
                        label = stringResource(R.string.milk_amount_label),
                        isError = showErr && Money.parseOrNull(amountText) == null,
                    )
                    if (showErr && !isOtherSelected && selectedHeadId == null) {
                        Text(
                            text = stringResource(R.string.mapping_required_error),
                            color = AuditPalette.StatusFailRed,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = Money.parseOrNull(amountText)
                        if (amt == null || (!isOtherSelected && selectedHeadId == null)) {
                            showErr = true
                        } else if (isOtherSelected) {
                            onSaveOtherDue(editingId, curKind, curSchedule, noteText, amt)
                            showAddDialog = false
                        } else {
                            onSaveHeadDue(editingId, curKind, selectedHeadId!!, amt, noteText)
                            showAddDialog = false
                        }
                    },
                ) {
                    Text(text = stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(text = stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun PriorYearComparativeTab(
    input: com.mpcs.audit.core.model.domain.AuditInput,
    otherYears: List<com.mpcs.audit.core.model.domain.AuditYear>,
    isLocked: Boolean,
    onImportYear: (String) -> Unit,
    onAddPriorLine: (PriorStatementType, String, String, Money) -> Unit,
    onDeletePriorLine: (String) -> Unit,
) {
    var showAddLine by rememberSaveable { mutableStateOf(false) }
    var selectedType by rememberSaveable { mutableStateOf(PriorStatementType.BS_LIABILITIES) }
    var labelEn by rememberSaveable { mutableStateOf("") }
    var labelTa by rememberSaveable { mutableStateOf("") }
    var amtText by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (otherYears.isNotEmpty()) {
            items(otherYears, key = { it.id }) { prev ->
                Button(
                    enabled = !isLocked,
                    onClick = { onImportYear(prev.id) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.import_from_prev_year, prev.label))
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = stringResource(R.string.prior_statement_lines), style = MaterialTheme.typography.titleMedium)
                OutlinedButton(enabled = !isLocked, onClick = { showAddLine = true }) {
                    Text(text = stringResource(R.string.add_prior_line))
                }
            }
        }
        items(input.priorYearStatements, key = { it.id }) { line ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        @Suppress("HardcodedText")
                        Text(text = line.statementType.name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        BilingualLabel(textEn = line.labelEn, textTa = line.labelTa)
                    }
                    Text(text = IndianNumberFormatter.formatMoney(line.amount), fontWeight = FontWeight.Bold)
                    if (!isLocked) {
                        IconButton(onClick = { onDeletePriorLine(line.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                        }
                    }
                }
            }
        }
    }

    if (showAddLine) {
        AlertDialog(
            onDismissRequest = { showAddLine = false },
            title = { Text(text = stringResource(R.string.add_prior_line)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PriorStatementType.entries.forEach { t ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.RadioButton(selected = selectedType == t, onClick = { selectedType = t })
                            @Suppress("HardcodedText")
                            Text(text = t.name, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    TamilSafeTextField(value = labelEn, onValueChange = { labelEn = it }, label = stringResource(R.string.head_name_en))
                    TamilSafeTextField(value = labelTa, onValueChange = { labelTa = it }, label = stringResource(R.string.head_name_ta))
                    MoneyAmountField(rawText = amtText, onRawTextChange = { amtText = it }, label = stringResource(R.string.milk_amount_label))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val m = Money.parseOrNull(amtText) ?: return@Button
                        if (labelEn.isNotBlank() || labelTa.isNotBlank()) {
                            onAddPriorLine(selectedType, labelEn, labelTa, m)
                            showAddLine = false
                        }
                    },
                ) {
                    Text(text = stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddLine = false }) {
                    Text(text = stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun OldHeadMappingTab(
    unmatched: List<UnmatchedOldHead>,
    heads: List<com.mpcs.audit.core.model.domain.Head>,
    isLocked: Boolean,
    onMapExisting: (UnmatchedOldHead, String) -> Unit,
    onCreateNew: (UnmatchedOldHead, String, String) -> Unit,
) {
    var activeItem by remember { mutableStateOf<UnmatchedOldHead?>(null) }
    var showCreateFor by remember { mutableStateOf<UnmatchedOldHead?>(null) }

    if (unmatched.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = stringResource(R.string.unmatched_old_heads_empty), style = MaterialTheme.typography.bodyLarge)
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(unmatched, key = { "${it.sourceMatchKey}_${it.openingKind.name}" }) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(scheduleLabelRes(item.targetSchedule)),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        BilingualLabel(textEn = item.labelEn, textTa = item.labelTa)
                        Text(text = IndianNumberFormatter.formatMoney(item.amount), fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(enabled = !isLocked, onClick = { activeItem = item }) {
                                Text(text = stringResource(R.string.map_to_existing_head))
                            }
                            OutlinedButton(enabled = !isLocked, onClick = { showCreateFor = item }) {
                                Text(text = stringResource(R.string.create_as_new_head))
                            }
                        }
                    }
                }
            }
        }
    }

    activeItem?.let { item ->
        val scheduleHeads = heads.filter { it.schedule == item.targetSchedule }
        var chosenId by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { activeItem = null },
            title = { Text(text = stringResource(R.string.map_to_existing_head)) },
            text = {
                HeadPickerField(
                    heads = scheduleHeads,
                    selectedHeadId = chosenId,
                    onSelectHead = { chosenId = it.id },
                    onCreateManualHead = { en, ta, _, _ ->
                        onCreateNew(item, en, ta)
                        activeItem = null
                    },
                    primarySchedule = item.targetSchedule,
                )
            },
            confirmButton = {
                Button(
                    enabled = chosenId != null,
                    onClick = {
                        chosenId?.let { onMapExisting(item, it) }
                        activeItem = null
                    },
                ) {
                    Text(text = stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { activeItem = null }) {
                    Text(text = stringResource(R.string.cancel))
                }
            },
        )
    }

    showCreateFor?.let { item ->
        AddManualHeadDialog(
            primarySchedule = item.targetSchedule,
            availableExtraSchedules = emptyList(),
            onDismiss = { showCreateFor = null },
            onSave = { en, ta, _, _ ->
                onCreateNew(item, en, ta)
                showCreateFor = null
            },
        )
    }
}

private fun computeOpeningAssetsTotal(input: com.mpcs.audit.core.model.domain.AuditInput): Money {
    fun sum(kind: OpeningKind) = input.openingBalances.filter { it.kind == kind }.fold(Money.ZERO) { a, i -> a + i.amount }
    val fdOb = input.fixedDeposits.fold(Money.ZERO) { a, fd -> a + fd.ob }
    val stkOb = input.stockItems.filter { it.isOpening }.fold(Money.ZERO) { a, s -> a + s.value }
    return sum(OpeningKind.CASH_OB) +
        sum(OpeningKind.BANK_OB) +
        fdOb +
        sum(OpeningKind.SCH5_DEBTOR_OB) +
        sum(OpeningKind.SCH3_LAST_YEAR_DUE_C) +
        stkOb +
        sum(OpeningKind.FIXED_ASSETS_OB) +
        sum(OpeningKind.ACCUMULATED_LOSS_OB)
}

private fun computeOpeningLiabilitiesTotal(input: com.mpcs.audit.core.model.domain.AuditInput): Money {
    fun sum(kind: OpeningKind) = input.openingBalances.filter { it.kind == kind }.fold(Money.ZERO) { a, i -> a + i.amount }
    return sum(OpeningKind.SHARE_CAPITAL_OB) +
        sum(OpeningKind.SCH7_RESERVE_OB) +
        sum(OpeningKind.SCH6_PAYABLE_OB) +
        sum(OpeningKind.SCH4_CREDITOR_OB) +
        sum(OpeningKind.SCH1_LAST_YEAR_DUE_C) +
        sum(OpeningKind.SCH2_LAST_YEAR_DUE_C) +
        sum(OpeningKind.PROVISIONS_OB) +
        sum(OpeningKind.OTHER_LIABILITIES_OB) +
        sum(OpeningKind.UNDIVIDED_PROFIT_OB)
}

