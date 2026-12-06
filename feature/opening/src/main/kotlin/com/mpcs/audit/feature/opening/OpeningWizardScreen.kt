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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import com.mpcs.audit.core.model.domain.OpeningSubHeadCatalog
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
                    onSaveScalar = { kind, raw, note, headId -> viewModel.saveScalar(kind, raw, note, headId) },
                    onSaveHeadQuickDue = { id, kind, headId, amt, note ->
                        viewModel.saveHeadOpening(id, kind, headId, amt, note)
                    },
                    onDeleteOpening = { id, label -> viewModel.deleteHeadOpening(id, label) },
                    onCreateBankAccount = { en, ta -> viewModel.createBankAccount(en, ta) },
                    onDeleteBankAccount = { headId -> viewModel.deleteBankAccount(headId) },
                    onSaveStock = { id, headId, en, ta, qty, rate, value ->
                        viewModel.saveOpeningStock(headId, en, ta, qty, rate, value, editingId = id)
                    },
                    onDeleteStock = { id, label -> viewModel.deleteOpeningStock(id, label) },
                    onSaveFd = { id, headId, bank, fdNo, ob ->
                        viewModel.saveOpeningFd(bank, fdNo, ob, editingId = id, headId = headId)
                    },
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
                    onSavePriorLine = { id, t, en, ta, amt, lk -> viewModel.savePriorStatementLine(t, en, ta, amt, editingId = id, lineKeyOverride = lk) },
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
    onSaveScalar: (OpeningKind, String, String, String?) -> Unit,
    onSaveHeadQuickDue: (id: String?, kind: OpeningKind, headId: String, amount: Money, note: String) -> Unit,
    onDeleteOpening: (String, String) -> Unit,
    onCreateBankAccount: suspend (String, String) -> com.mpcs.audit.core.model.domain.Head?,
    onDeleteBankAccount: suspend (String) -> String?,
    onSaveStock: (id: String?, headId: String, en: String, ta: String, qtyScaled: Long, rate: Money, value: Money) -> Unit,
    onDeleteStock: (String, String) -> Unit,
    onSaveFd: (id: String?, headId: String?, bank: String, fdNo: String, ob: Money) -> Unit,
    onDeleteFd: (String, String) -> Unit,
    onCreateManualHead: suspend (String, String, ScheduleId, List<ScheduleId>, com.mpcs.audit.core.model.domain.Sch6HeadType?) -> com.mpcs.audit.core.model.domain.Head?,
) {
    val liabilityCapitalItems = listOf(
        Triple(OpeningKind.SHARE_CAPITAL_OB, "Share Capital O/B", "பங்கு மூலதனம் தொடக்க இருப்பு"),
        Triple(OpeningKind.UNDIVIDED_PROFIT_OB, "Undivided Profit O/B", "பிரிக்கப்படாத இலாபம் தொடக்க இருப்பு"),
    )
    val liabilityPayableItems = listOf(
        Triple(OpeningKind.PROVISIONS_OB, "Provisions O/B", "ஒதுக்கீடுகள் தொடக்க இருப்பு"),
        Triple(OpeningKind.OTHER_LIABILITIES_OB, "Other Liabilities O/B", "பிற பொறுப்புகள் தொடக்க இருப்பு"),
    )
    val assetCashItem = Triple(OpeningKind.CASH_OB, "Cash in hand O/B", "கைரொக்கம் தொடக்க இருப்பு")
    val assetShareInvItem = Triple(OpeningKind.SHARE_INVESTMENT_OB, "Share Invested in Institutions O/B", "நிறுவனங்களில் பங்கு முதலீடு தொடக்க இருப்பு")
    val assetLossItem = Triple(OpeningKind.ACCUMULATED_LOSS_OB, "Accumulated Loss O/B", "திரண்ட நட்டம் தொடக்க இருப்பு")
    val assetFixedAndFurnItems = listOf(
        Triple(OpeningKind.FIXED_ASSETS_OB, "Fixed Assets (net) O/B", "நிரந்தர சொத்துக்கள் (நிகர) தொடக்க இருப்பு"),
        Triple(OpeningKind.FURNITURES_OB, "Furnitures O/B", "தளவாடங்கள் தொடக்க இருப்பு"),
    )

    var showAddBank by rememberSaveable { mutableStateOf(false) }
    var newBankEn by rememberSaveable { mutableStateOf("") }
    var newBankTa by rememberSaveable { mutableStateOf("") }
    var bankDeleteErr by rememberSaveable { mutableStateOf<String?>(null) }

    var showAddStock by rememberSaveable { mutableStateOf(false) }
    var editingStockId by rememberSaveable { mutableStateOf<String?>(null) }
    var stockHeadId by rememberSaveable { mutableStateOf<String?>(null) }
    var stockQtyText by rememberSaveable { mutableStateOf("1.00") }
    var stockRateText by rememberSaveable { mutableStateOf("") }
    var stockValueText by rememberSaveable { mutableStateOf("") }

    var showAddFd by rememberSaveable { mutableStateOf(false) }
    var editingFdId by rememberSaveable { mutableStateOf<String?>(null) }
    var fdHeadId by rememberSaveable { mutableStateOf<String?>(null) }
    var fdBank by rememberSaveable { mutableStateOf("") }
    var fdNo by rememberSaveable { mutableStateOf("") }
    var fdObText by rememberSaveable { mutableStateOf("") }
    var fdIsOther by rememberSaveable { mutableStateOf(false) }
    var fdOtherName by rememberSaveable { mutableStateOf("") }

    val scope = rememberCoroutineScope()
    val appLang = LocalAppLanguage.current
    val currentYearTag = stringResource(R.string.opening_current_year_tag)
    val headsById = remember(input.heads) { input.heads.associateBy { it.id } }
    val unionHead = remember(input.heads) {
        input.heads.firstOrNull { it.systemKey == SystemHeadKeys.SCH5_UNION_MILK_SALES }
    }
    val milkCreditorHead = remember(input.heads) {
        input.heads.firstOrNull { it.systemKey == SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE }
    }
    val bankHeads = remember(input.heads) {
        input.heads
            .filter { it.schedule == ScheduleId.BANK_ACCOUNT || it.kind == com.mpcs.audit.core.model.domain.HeadKind.BANK_ACCOUNT }
            .sortedWith(compareBy({ it.sortOrder }, { it.nameEn }))
    }

    @Composable
    fun DivisionBanner(titleRes: Int) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        ) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }

    @Composable
    fun ScalarOpeningCard(
        kind: OpeningKind,
        en: String,
        ta: String,
        headId: String? = null,
        isPrimaryBankFallback: Boolean = false,
        tag: String = "scalar_${kind.name}",
        canDeleteBankHead: Boolean = false,
    ) {
        val currentOb = input.openingBalances.firstOrNull { it.kind == kind && it.headId == headId }
            ?: if (isPrimaryBankFallback) input.openingBalances.firstOrNull { it.kind == kind && it.headId == null } else null
        val currentVal = currentOb?.amount?.toBigDecimal()?.toPlainString() ?: ""
        val currentNote = currentOb?.note.orEmpty()
        var draftText by rememberSaveable("${kind.name}_${headId ?: "scalar"}", currentVal) { mutableStateOf(currentVal) }
        var subMode by rememberSaveable("${kind.name}_${headId ?: "scalar"}_mode", currentNote) {
            mutableStateOf(if (currentNote.isNotBlank()) "OTHER" else "STD")
        }
        var noteText by rememberSaveable("${kind.name}_${headId ?: "scalar"}_note", currentNote) { mutableStateOf(currentNote) }
        var subExpanded by remember { mutableStateOf(false) }
        val amountFocus = remember { FocusRequester() }
        val scalarSchedule = when (kind) {
            OpeningKind.SHARE_CAPITAL_OB -> ScheduleId.SHARE_CAPITAL
            OpeningKind.FIXED_ASSETS_OB -> ScheduleId.FIXED_ASSETS
            OpeningKind.FURNITURES_OB -> ScheduleId.FURNITURES
            OpeningKind.SHARE_INVESTMENT_OB -> ScheduleId.SHARE_INVESTMENTS
            else -> null
        }
        val scalarHeads = remember(input, scalarSchedule) {
            scalarSchedule?.let { OpeningSubHeadCatalog.headsForSchedule(input, it) }.orEmpty()
        }
        val scalarActiveIds = remember(input, scalarSchedule) {
            scalarSchedule?.let { OpeningSubHeadCatalog.activeCurrentYearHeadIds(input, it) }.orEmpty()
        }
        val scalarCurrentNotes = remember(input, scalarSchedule) {
            scalarSchedule?.let { OpeningSubHeadCatalog.currentYearNotesForSchedule(input, it) }.orEmpty()
        }
        val subLabel = when {
            subMode == "STD" -> stringResource(R.string.opening_subheading_standard)
            noteText.isNotBlank() && (scalarHeads.any { it.nameEn.equals(noteText, true) || it.nameTa.equals(noteText, true) } ||
                scalarCurrentNotes.any { it.equals(noteText, true) }) -> noteText
            else -> stringResource(R.string.opening_subheading_other)
        }
        Card(modifier = Modifier.fillMaxWidth().testTag(tag)) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BilingualLabel(textEn = en, textTa = ta, language = appLang, modifier = Modifier.weight(1f))
                    if (!isLocked && canDeleteBankHead && headId != null) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    bankDeleteErr = onDeleteBankAccount(headId)
                                }
                            },
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                        }
                    }
                }
                if (kind != OpeningKind.BANK_OB) {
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
                                scalarHeads.forEach { head ->
                                    val title = if (appLang == AppLanguage.TA) head.nameTa.ifBlank { head.nameEn } else head.nameEn.ifBlank { head.nameTa }
                                    val display = if (head.id in scalarActiveIds) "★ $title ($currentYearTag)" else title
                                    DropdownMenuItem(
                                        text = { Text(text = display) },
                                        onClick = { subMode = "OTHER"; noteText = title; subExpanded = false },
                                    )
                                }
                                if (scalarCurrentNotes.isNotEmpty()) {
                                    HorizontalDivider()
                                    scalarCurrentNotes.forEach { cyNote ->
                                        val cyDisplay = "★ $cyNote ($currentYearTag)"
                                        DropdownMenuItem(
                                            text = { Text(text = cyDisplay) },
                                            onClick = { subMode = "OTHER"; noteText = cyNote; subExpanded = false },
                                        )
                                    }
                                }
                                HorizontalDivider()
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
                        modifier = Modifier.weight(1f).focusRequester(amountFocus),
                    )
                    Button(
                        enabled = !isLocked && (draftText.isBlank() || Money.parseOrNull(draftText) != null),
                        onClick = {
                            val resolvedHeadId = if (currentOb?.headId == null && isPrimaryBankFallback) null else headId
                            onSaveScalar(kind, draftText, noteText, resolvedHeadId)
                        },
                    ) {
                        Text(text = stringResource(R.string.save))
                    }
                    if (!isLocked && currentOb != null) {
                        IconButton(
                            onClick = {
                                draftText = currentVal
                                noteText = currentNote
                                subMode = if (currentNote.isNotBlank()) "OTHER" else "STD"
                                amountFocus.requestFocus()
                            },
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                        }
                        IconButton(onClick = { onDeleteOpening(currentOb.id, en) }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                        }
                    }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("scalar_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // I. LIABILITIES DIVISION
        item(key = "div_liabilities") { DivisionBanner(R.string.opening_division_liabilities) }
        item(key = "sec_liab_capital") {
            Text(text = stringResource(R.string.opening_sec_capital_reserves), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        items(liabilityCapitalItems, key = { "liab_${it.first.name}" }) { (kind, en, ta) ->
            ScalarOpeningCard(kind = kind, en = en, ta = ta)
        }
        item(key = "sec_liab_payables") {
            Text(text = stringResource(R.string.opening_sec_payables_creditors), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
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
                val milkFocus = remember { FocusRequester() }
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
                                modifier = Modifier.weight(1f).focusRequester(milkFocus),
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
                            if (!isLocked && existing != null) {
                                IconButton(
                                    onClick = {
                                        amtDraft = initAmt
                                        noteDraft = initNote
                                        milkFocus.requestFocus()
                                    },
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                                }
                                IconButton(onClick = { onDeleteOpening(existing.id, milkCreditorHead.nameEn) }) {
                                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                                }
                            }
                        }
                    }
                }
            }
        }
        items(liabilityPayableItems, key = { "liab_${it.first.name}" }) { (kind, en, ta) ->
            ScalarOpeningCard(kind = kind, en = en, ta = ta)
        }

        // II. ASSETS DIVISION
        item(key = "div_assets") { DivisionBanner(R.string.opening_division_assets) }
        item(key = "sec_asset_cash_banks") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = stringResource(R.string.opening_sec_cash_banks), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                OutlinedButton(
                    enabled = !isLocked,
                    onClick = { newBankEn = ""; newBankTa = ""; bankDeleteErr = null; showAddBank = true },
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(text = stringResource(R.string.add_bank_account))
                }
            }
            bankDeleteErr?.let { msg ->
                Text(text = msg, color = AuditPalette.StatusFailRed, style = MaterialTheme.typography.bodySmall)
            }
        }
        item(key = "asset_cash_ob") {
            ScalarOpeningCard(kind = assetCashItem.first, en = assetCashItem.second, ta = assetCashItem.third)
        }
        if (bankHeads.isEmpty()) {
            item(key = "asset_bank_fallback") {
                ScalarOpeningCard(kind = OpeningKind.BANK_OB, en = "Cash at bank O/B", ta = "வங்கி ரொக்கம் தொடக்க இருப்பு")
            }
        } else {
            items(bankHeads, key = { "bank_${it.id}" }) { bh ->
                val isPrimary = bh.systemKey == SystemHeadKeys.BANK_PRIMARY || bankHeads.firstOrNull()?.id == bh.id
                ScalarOpeningCard(
                    kind = OpeningKind.BANK_OB,
                    en = "Cash at bank – ${bh.nameEn}",
                    ta = "வங்கி ரொக்கம் – ${bh.nameTa}",
                    headId = bh.id,
                    isPrimaryBankFallback = isPrimary,
                    tag = if (isPrimary) "scalar_BANK_OB" else "scalar_BANK_OB_${bh.id}",
                    canDeleteBankHead = !bh.isSystem,
                )
            }
        }
        item(key = "sec_asset_investments") {
            Text(text = stringResource(R.string.opening_sec_investments_deposits), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        item(key = "asset_share_inv") {
            ScalarOpeningCard(kind = assetShareInvItem.first, en = assetShareInvItem.second, ta = assetShareInvItem.third)
        }
        item(key = "sec_asset_fixed_furn") {
            Text(text = stringResource(R.string.opening_sec_fixed_furnitures), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        items(assetFixedAndFurnItems, key = { "asset_${it.first.name}" }) { (kind, en, ta) ->
            ScalarOpeningCard(kind = kind, en = en, ta = ta)
        }
        item(key = "sec_asset_debtors_loss") {
            Text(text = stringResource(R.string.opening_sec_receivables_stock), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        item(key = "asset_acc_loss") {
            ScalarOpeningCard(kind = assetLossItem.first, en = assetLossItem.second, ta = assetLossItem.third)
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
                val unionFocus = remember { FocusRequester() }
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
                                modifier = Modifier.weight(1f).focusRequester(unionFocus),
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
                            if (!isLocked && existing != null) {
                                IconButton(
                                    onClick = {
                                        amtDraft = initAmt
                                        noteDraft = initNote
                                        unionFocus.requestFocus()
                                    },
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                                }
                                IconButton(onClick = { onDeleteOpening(existing.id, unionHead.nameEn) }) {
                                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick milk payable card moved into Liabilities division above; keep Asset sections right below

        // Opening Stock section
        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = stringResource(R.string.opening_stock_section), style = MaterialTheme.typography.titleMedium)
                OutlinedButton(
                    enabled = !isLocked,
                    onClick = {
                        editingStockId = null
                        stockHeadId = null
                        stockQtyText = "1.00"
                        stockRateText = ""
                        stockValueText = ""
                        showAddStock = true
                    },
                ) {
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
                        IconButton(
                            onClick = {
                                editingStockId = st.id
                                stockHeadId = st.headId
                                stockQtyText = Money(st.quantityScaled).toBigDecimal().toPlainString()
                                stockRateText = st.rate.toBigDecimal().toPlainString()
                                stockValueText = st.value.toBigDecimal().toPlainString()
                                showAddStock = true
                            },
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                        }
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
                OutlinedButton(
                    enabled = !isLocked,
                    onClick = {
                        editingFdId = null
                        fdHeadId = null
                        fdBank = ""
                        fdNo = ""
                        fdObText = ""
                        fdIsOther = false
                        fdOtherName = ""
                        showAddFd = true
                    },
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(text = stringResource(R.string.add_opening_fd))
                }
            }
        }
        items(input.fixedDeposits, key = { it.id }) { fd ->
            val fdHead = headsById[fd.headId]
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        if (fdHead != null) {
                            Text(
                                text = "${stringResource(R.string.glossary_sch_8_title)} · ${if (appLang == AppLanguage.TA) fdHead.nameTa.ifBlank { fdHead.nameEn } else fdHead.nameEn.ifBlank { fdHead.nameTa }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        @Suppress("HardcodedText")
                        Text(text = "${fd.bankName} · ${fd.fdNumber}", style = MaterialTheme.typography.bodyLarge)
                    }
                    Text(
                        text = IndianNumberFormatter.formatMoney(fd.ob),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    if (!isLocked) {
                        IconButton(
                            onClick = {
                                editingFdId = fd.id
                                fdHeadId = fd.headId
                                fdBank = fd.bankName
                                fdNo = fd.fdNumber
                                fdObText = fd.ob.toBigDecimal().toPlainString()
                                fdIsOther = false
                                fdOtherName = ""
                                showAddFd = true
                            },
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                        }
                        IconButton(onClick = { onDeleteFd(fd.id, fd.fdNumber) }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                        }
                    }
                }
            }
        }
    }

    if (showAddBank) {
        AlertDialog(
            onDismissRequest = { showAddBank = false },
            title = { Text(text = stringResource(R.string.add_bank_account)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newBankEn,
                        onValueChange = { newBankEn = it },
                        label = { Text(text = stringResource(R.string.bank_account_name_en)) },
                        singleLine = true,
                    )
                    TamilSafeTextField(
                        value = newBankTa,
                        onValueChange = { newBankTa = it },
                        label = stringResource(R.string.bank_account_name_ta),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = newBankEn.isNotBlank() || newBankTa.isNotBlank(),
                    onClick = {
                        scope.launch {
                            onCreateBankAccount(newBankEn.ifBlank { newBankTa }.trim(), newBankTa.ifBlank { newBankEn }.trim())
                            showAddBank = false
                        }
                    },
                ) { Text(text = stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { showAddBank = false }) { Text(text = stringResource(R.string.cancel)) }
            },
        )
    }

    if (showAddStock) {
        val stockHeads = remember(input) {
            OpeningSubHeadCatalog.headsForSchedule(input, ScheduleId.SCH_5_SUNDRY_DEBTORS)
        }
        LaunchedEffect(showAddStock, stockHeads) {
            if (stockHeadId == null || stockHeads.none { it.id == stockHeadId }) {
                stockHeadId = stockHeads.firstOrNull()?.id
            }
        }

        AlertDialog(
            onDismissRequest = { showAddStock = false },
            title = { Text(text = stringResource(if (editingStockId != null) R.string.stock_edit_item else R.string.add_opening_stock)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeadPickerField(
                        heads = stockHeads,
                        selectedHeadId = stockHeadId,
                        onSelectHead = { stockHeadId = it.id },
                        onCreateManualHead = { en, ta, extras, s6 ->
                            scope.launch {
                                val created = onCreateManualHead(en, ta, ScheduleId.SCH_5_SUNDRY_DEBTORS, extras, s6)
                                if (created != null) stockHeadId = created.id
                            }
                        },
                        primarySchedule = ScheduleId.SCH_5_SUNDRY_DEBTORS,
                    )
                    MoneyAmountField(rawText = stockQtyText, onRawTextChange = { stockQtyText = it }, label = stringResource(R.string.stock_qty_label))
                    MoneyAmountField(rawText = stockRateText, onRawTextChange = {
                        stockRateText = it
                        val q = Money.parseOrNull(stockQtyText)?.paise
                        val r = Money.parseOrNull(it)?.paise
                        if (q != null && r != null) {
                            stockValueText = Money((q * r) / 100L).toBigDecimal().toPlainString()
                        }
                    }, label = stringResource(R.string.stock_rate_label))
                    MoneyAmountField(rawText = stockValueText, onRawTextChange = { stockValueText = it }, label = stringResource(R.string.milk_amount_label))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val hid = stockHeadId ?: return@Button
                        val h = stockHeads.firstOrNull { it.id == hid } ?: return@Button
                        val qty = Money.parseOrNull(stockQtyText)?.paise ?: 0L
                        val rate = Money.parseOrNull(stockRateText) ?: Money.ZERO
                        val value = Money.parseOrNull(stockValueText) ?: return@Button
                        onSaveStock(editingStockId, hid, h.nameEn, h.nameTa, qty, rate, value)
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
        val sch8Heads = remember(input) {
            OpeningSubHeadCatalog.headsForSchedule(input, ScheduleId.SCH_8_FIXED_DEPOSITS)
        }
        val sch8ActiveIds = remember(input) {
            OpeningSubHeadCatalog.activeCurrentYearHeadIds(input, ScheduleId.SCH_8_FIXED_DEPOSITS)
        }
        val sch8CurrentNotes = remember(input) {
            OpeningSubHeadCatalog.currentYearNotesForSchedule(input, ScheduleId.SCH_8_FIXED_DEPOSITS)
        }
        LaunchedEffect(showAddFd, sch8Heads) {
            if (!fdIsOther && (fdHeadId == null || sch8Heads.none { it.id == fdHeadId })) {
                fdHeadId = sch8Heads.firstOrNull()?.id
            }
        }
        var fdSubExpanded by remember { mutableStateOf(false) }
        val selectedFdHead = sch8Heads.firstOrNull { it.id == fdHeadId }
        val fdSubDisplay = when {
            fdIsOther -> stringResource(R.string.opening_subheading_other)
            selectedFdHead != null -> if (appLang == AppLanguage.TA) selectedFdHead.nameTa.ifBlank { selectedFdHead.nameEn } else selectedFdHead.nameEn.ifBlank { selectedFdHead.nameTa }
            else -> stringResource(R.string.glossary_sch_8_title)
        }
        AlertDialog(
            onDismissRequest = { showAddFd = false },
            title = { Text(text = stringResource(if (editingFdId != null) R.string.sch_8_edit_fd else R.string.add_opening_fd)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExposedDropdownMenuBox(expanded = fdSubExpanded, onExpandedChange = { fdSubExpanded = !fdSubExpanded }) {
                        OutlinedTextField(
                            value = fdSubDisplay,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(text = stringResource(R.string.opening_subheading_label)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(fdSubExpanded) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                        )
                        ExposedDropdownMenu(expanded = fdSubExpanded, onDismissRequest = { fdSubExpanded = false }) {
                            sch8Heads.forEach { head ->
                                val title = if (appLang == AppLanguage.TA) head.nameTa.ifBlank { head.nameEn } else head.nameEn.ifBlank { head.nameTa }
                                val display = if (head.id in sch8ActiveIds) "★ $title ($currentYearTag)" else title
                                DropdownMenuItem(
                                    text = { Text(text = display) },
                                    onClick = {
                                        fdIsOther = false
                                        fdHeadId = head.id
                                        fdSubExpanded = false
                                    },
                                )
                            }
                            if (sch8CurrentNotes.isNotEmpty()) {
                                HorizontalDivider()
                                sch8CurrentNotes.forEach { cyNote ->
                                    val cyFdText = "★ $cyNote ($currentYearTag)"
                                    DropdownMenuItem(
                                        text = { Text(text = cyFdText) },
                                        onClick = {
                                            fdIsOther = true
                                            fdHeadId = null
                                            fdOtherName = cyNote
                                            fdSubExpanded = false
                                        },
                                    )
                                }
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(text = stringResource(R.string.opening_subheading_other)) },
                                onClick = {
                                    fdIsOther = true
                                    fdHeadId = null
                                    fdSubExpanded = false
                                },
                            )
                        }
                    }
                    if (fdIsOther) {
                        TamilSafeTextField(value = fdOtherName, onValueChange = { fdOtherName = it }, label = stringResource(R.string.opening_notes_label))
                    }
                    TamilSafeTextField(value = fdBank, onValueChange = { fdBank = it }, label = stringResource(R.string.fd_bank_name))
                    TamilSafeTextField(value = fdNo, onValueChange = { fdNo = it }, label = stringResource(R.string.fd_number))
                    MoneyAmountField(rawText = fdObText, onRawTextChange = { fdObText = it }, label = stringResource(R.string.milk_amount_label))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val m = Money.parseOrNull(fdObText) ?: return@Button
                        if (fdBank.isNotBlank() && fdNo.isNotBlank()) {
                            scope.launch {
                                val resolvedHeadId = if (fdIsOther && fdOtherName.isNotBlank()) {
                                    onCreateManualHead(fdOtherName.trim(), fdOtherName.trim(), ScheduleId.SCH_8_FIXED_DEPOSITS, emptyList(), null)?.id ?: fdHeadId
                                } else {
                                    fdHeadId
                                }
                                onSaveFd(editingFdId, resolvedHeadId, fdBank, fdNo, m)
                                showAddFd = false
                            }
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
            OpeningKind.SCH7_RESERVE_OB to ScheduleId.SCH_7_RESERVES_FUNDS,
            OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB to ScheduleId.SCH_9_NON_STATUTORY_RESERVES,
            OpeningKind.SCH6_PAYABLE_OB to ScheduleId.SCH_6_NET_PROFIT_SHARE,
            OpeningKind.SCH4_CREDITOR_OB to ScheduleId.SCH_4_SUNDRY_CREDITORS,
            OpeningKind.SCH1_LAST_YEAR_DUE_C to ScheduleId.SCH_1_TRADING_EXPENSES,
            OpeningKind.SCH2_LAST_YEAR_DUE_C to ScheduleId.SCH_2_EC_EXPENSES,
            OpeningKind.SHARE_INVESTMENT_OB to ScheduleId.SHARE_INVESTMENTS,
            OpeningKind.SCH5_DEBTOR_OB to ScheduleId.SCH_5_SUNDRY_DEBTORS,
            OpeningKind.SCH3_LAST_YEAR_DUE_C to ScheduleId.SCH_3_MISC_INCOME,
            OpeningKind.FURNITURES_OB to ScheduleId.FURNITURES,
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
        val currentYearTag = stringResource(R.string.opening_current_year_tag)
        val activeCurrentYearIds = remember(input, curSchedule) {
            OpeningSubHeadCatalog.activeCurrentYearHeadIds(input, curSchedule)
        }
        val scheduleHeads = remember(input, curSchedule) {
            OpeningSubHeadCatalog.headsForSchedule(input, curSchedule)
        }
        val currentYearNotes = remember(input, curSchedule) {
            OpeningSubHeadCatalog.currentYearNotesForSchedule(input, curSchedule)
        }
        val activeHead = scheduleHeads.firstOrNull { it.id == selectedHeadId }
        val activeSubHeadDisplay = when {
            isOtherSelected && noteText.isNotBlank() && currentYearNotes.any { it.equals(noteText, ignoreCase = true) } ->
                "★ $noteText ($currentYearTag)"
            isOtherSelected -> otherLabel
            activeHead != null -> {
                val lbl = subHeadLabel(activeHead)
                if (activeHead.id in activeCurrentYearIds) "★ $lbl ($currentYearTag)" else lbl
            }
            else -> scheduleHeads.firstOrNull()?.let { h ->
                val lbl = subHeadLabel(h)
                if (h.id in activeCurrentYearIds) "★ $lbl ($currentYearTag)" else lbl
            } ?: otherLabel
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
                                        val headsForNew = OpeningSubHeadCatalog.headsForSchedule(input, sched)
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
                                    val lbl = subHeadLabel(head)
                                    val display = if (head.id in activeCurrentYearIds) "★ $lbl ($currentYearTag)" else lbl
                                    DropdownMenuItem(
                                        text = { Text(text = display) },
                                        onClick = {
                                            isOtherSelected = false
                                            selectedHeadId = head.id
                                            showErr = false
                                            subHeadExpanded = false
                                        },
                                    )
                                }
                                if (currentYearNotes.isNotEmpty()) {
                                    HorizontalDivider()
                                    currentYearNotes.forEach { cyNote ->
                                        val cyNoteText = "★ $cyNote ($currentYearTag)"
                                        DropdownMenuItem(
                                            text = { Text(text = cyNoteText) },
                                            onClick = {
                                                isOtherSelected = true
                                                selectedHeadId = null
                                                noteText = cyNote
                                                showErr = false
                                                subHeadExpanded = false
                                            },
                                        )
                                    }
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
    onSavePriorLine: (id: String?, PriorStatementType, String, String, Money, String?) -> Unit,
    onDeletePriorLine: (String) -> Unit,
) {
    var showAddLine by rememberSaveable { mutableStateOf(false) }
    var editingPriorId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingLineKey by rememberSaveable { mutableStateOf<String?>(null) }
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
                OutlinedButton(
                    enabled = !isLocked,
                    onClick = {
                        editingPriorId = null
                        editingLineKey = null
                        selectedType = PriorStatementType.BS_LIABILITIES
                        labelEn = ""
                        labelTa = ""
                        amtText = ""
                        showAddLine = true
                    },
                ) {
                    Text(text = stringResource(R.string.add_prior_line))
                }
            }
        }
        item {
            OutlinedButton(
                enabled = !isLocked,
                onClick = {
                    val existingNsr = input.priorYearStatements.firstOrNull {
                        it.statementType == PriorStatementType.BS_LIABILITIES &&
                            it.lineKey == com.mpcs.audit.core.model.domain.StatementLineKeys.BS_LIAB_NON_STATUTORY_RESERVES
                    }
                    editingPriorId = existingNsr?.id
                    editingLineKey = com.mpcs.audit.core.model.domain.StatementLineKeys.BS_LIAB_NON_STATUTORY_RESERVES
                    selectedType = PriorStatementType.BS_LIABILITIES
                    labelEn = "Non-Statutory Reserves"
                    labelTa = "சட்டப்பூர்வமற்ற காப்பு நிதிகள்"
                    amtText = existingNsr?.amount?.toBigDecimal()?.toPlainString().orEmpty()
                    showAddLine = true
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.prior_bs_preset_non_stat_res))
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
                        IconButton(
                            onClick = {
                                editingPriorId = line.id
                                editingLineKey = line.lineKey
                                selectedType = line.statementType
                                labelEn = line.labelEn
                                labelTa = line.labelTa
                                amtText = line.amount.toBigDecimal().toPlainString()
                                showAddLine = true
                            },
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                        }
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
            title = { Text(text = stringResource(if (editingPriorId != null) R.string.edit_prior_line else R.string.add_prior_line)) },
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
                            onSavePriorLine(editingPriorId, selectedType, labelEn, labelTa, m, editingLineKey)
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
        sum(OpeningKind.SHARE_INVESTMENT_OB) +
        sum(OpeningKind.SCH5_DEBTOR_OB) +
        sum(OpeningKind.SCH3_LAST_YEAR_DUE_C) +
        stkOb +
        sum(OpeningKind.FIXED_ASSETS_OB) +
        sum(OpeningKind.FURNITURES_OB) +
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
        sum(OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB) +
        sum(OpeningKind.OTHER_LIABILITIES_OB) +
        sum(OpeningKind.UNDIVIDED_PROFIT_OB)
}

