package com.mpcs.audit.feature.schedules

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.StockItem
import com.mpcs.audit.core.model.format.IndianNumberFormatter
import com.mpcs.audit.core.model.types.Litres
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
import com.mpcs.audit.core.ui.theme.AuditPalette
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockAndManualScreen(
    yearId: String,
    appLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateSection: (WorkspaceSection) -> Unit,
    onOpenSettings: () -> Unit,
    onBadgeClick: () -> Unit,
    onExportClick: () -> Unit,
    viewModel: SchedulesViewModel = hiltViewModel(),
) {
    LaunchedEffect(yearId) { viewModel.bindYear(yearId) }

    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val isTablet = LocalConfiguration.current.screenWidthDp >= 840

    var phoneTab by rememberSaveable(yearId) { mutableIntStateOf(0) }
    var stockSubTab by rememberSaveable(yearId) { mutableIntStateOf(0) } // 0 = Opening, 1 = Closing
    var stockDialogOpen by rememberSaveable { mutableStateOf(false) }
    var stockDialogIsOpening by rememberSaveable { mutableStateOf(false) }
    var editingStockId by rememberSaveable { mutableStateOf<String?>(null) }

    var depText by rememberSaveable(yearId) { mutableStateOf("") }
    var provText by rememberSaveable(yearId) { mutableStateOf("") }
    var liabText by rememberSaveable(yearId) { mutableStateOf("") }
    var manualInit by rememberSaveable(yearId) { mutableStateOf(false) }

    var activeTrace by remember { mutableStateOf<TraceDialogPayload?>(null) }

    val undoLabel = stringResource(R.string.undo)
    val deletedMsg = stringResource(R.string.deleted_entry_msg)
    val savedMsg = stringResource(R.string.manual_saved_msg)
    LaunchedEffect(Unit) {
        viewModel.events.collect { ev ->
            when (ev) {
                is SchedulesEvent.DeletedStock -> {
                    val res = snackbarHostState.showSnackbar("$deletedMsg: ${ev.label}", undoLabel, duration = SnackbarDuration.Short)
                    if (res == SnackbarResult.ActionPerformed) viewModel.undoDeleteStockItem()
                }
                SchedulesEvent.ManualAdjustmentsSaved -> {
                    snackbarHostState.showSnackbar(savedMsg, duration = SnackbarDuration.Short)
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
    LaunchedEffect(input?.manualAdjustments) {
        val adj = input?.manualAdjustments
        if (adj != null && !manualInit) {
            depText = adj.depreciation.toBigDecimal().toPlainString()
            provText = adj.otherProvisions.toBigDecimal().toPlainString()
            liabText = adj.otherLiabilities.toBigDecimal().toPlainString()
            manualInit = true
        }
    }

    val checkStatus = when {
        result == null -> CheckStatus.WARNING
        result.checkReport.hasBlockingFailures -> CheckStatus.FAIL
        result.checkReport.hasWarnings -> CheckStatus.WARNING
        else -> CheckStatus.PASS
    }

    AuditWorkspaceScaffold(
        title = stringResource(R.string.sec_stock_manual),
        societyCode = input?.society?.code.orEmpty(),
        yearLabel = input?.year?.label.orEmpty(),
        isYearLocked = input?.year?.isLocked == true,
        appLanguage = appLanguage,
        checkStatus = checkStatus,
        isRecalculating = liveState?.isRecalculating == true,
        activeSection = WorkspaceSection.STOCK_MANUAL,
        onSelectLanguage = onSelectLanguage,
        onNavigateBack = onNavigateBack,
        onNavigateSection = onNavigateSection,
        onOpenSettings = onOpenSettings,
        onBadgeClick = onBadgeClick,
        onExportClick = onExportClick,
        snackbarHostState = snackbarHostState,
    ) {
        if (input == null || result == null) {
            AuditSectionLoadingContent(section = WorkspaceSection.STOCK_MANUAL)
            return@AuditWorkspaceScaffold
        }
        val isLocked = input.year.isLocked

        val stockListPane: @Composable (Boolean, Modifier) -> Unit = { isOpening, mod ->
            val items = input.stockItems.filter { it.isOpening == isOpening }
            val totalValue = items.fold(Money.ZERO) { acc, item -> acc + item.value }
            LazyColumn(
                modifier = mod.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    ComputedTraceCard(
                        titleEn = if (isOpening) "Opening Stock Total" else "Closing Stock Total",
                        titleTa = if (isOpening) "தொடக்கச் சரக்கு மொத்தம்" else "இறுதிச் சரக்கு மொத்தம்",
                        formattedAmount = IndianNumberFormatter.formatMoney(totalValue),
                        onClickTrace = {
                            activeTrace = TraceDialogPayload(
                                titleEn = if (isOpening) "Opening Stock Total" else "Closing Stock Total",
                                titleTa = if (isOpening) "தொடக்கச் சரக்கு மொத்தம்" else "இறுதிச் சரக்கு மொத்தம்",
                                totalFormatted = IndianNumberFormatter.formatMoney(totalValue),
                                lines = emptyList(),
                            )
                        },
                    )
                }
                item {
                    Button(
                        enabled = !isLocked,
                        onClick = {
                            editingStockId = null
                            stockDialogIsOpening = isOpening
                            stockDialogOpen = true
                        },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.stock_add_item))
                    }
                }
                items(items, key = { it.id }) { st ->
                    val qtyBd = BigDecimal.valueOf(st.quantityScaled, 2)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isLocked) {
                                editingStockId = st.id
                                stockDialogIsOpening = st.isOpening
                                stockDialogOpen = true
                            },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                BilingualLabel(textEn = st.nameEn, textTa = st.nameTa)
                                @Suppress("HardcodedText")
                                Text(
                                    text = "${qtyBd.toPlainString()} × ${IndianNumberFormatter.formatMoney(st.rate)}" +
                                        if (st.isOverrideValue) " (Override)" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = IndianNumberFormatter.formatMoney(st.value),
                                fontWeight = FontWeight.Bold,
                            )
                            if (!isLocked) {
                                IconButton(onClick = { viewModel.deleteStockItem(st.id, st.nameEn) }) {
                                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                                }
                            }
                        }
                    }
                }
            }
        }

        val manualPane: @Composable (Modifier) -> Unit = { mod ->
            val depParsed = Money.parseOrNull(depText)
            val provParsed = Money.parseOrNull(provText)
            val liabParsed = Money.parseOrNull(liabText)
            val allValid = depParsed != null && !depParsed.isNegative &&
                provParsed != null && !provParsed.isNegative &&
                liabParsed != null && !liabParsed.isNegative

            Column(
                modifier = mod
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.manual_adjustments_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.manual_offset_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MoneyAmountField(
                    rawText = depText,
                    onRawTextChange = { if (!isLocked) depText = it },
                    label = stringResource(R.string.manual_depreciation_label),
                    enabled = !isLocked,
                    isError = depParsed == null || depParsed.isNegative,
                )
                MoneyAmountField(
                    rawText = provText,
                    onRawTextChange = { if (!isLocked) provText = it },
                    label = stringResource(R.string.manual_provisions_label),
                    enabled = !isLocked,
                    isError = provParsed == null || provParsed.isNegative,
                )
                MoneyAmountField(
                    rawText = liabText,
                    onRawTextChange = { if (!isLocked) liabText = it },
                    label = stringResource(R.string.manual_other_liabilities_label),
                    enabled = !isLocked,
                    isError = liabParsed == null || liabParsed.isNegative,
                )
                Button(
                    enabled = !isLocked && allValid,
                    onClick = {
                        if (depParsed != null && provParsed != null && liabParsed != null) {
                            viewModel.saveManualAdjustments(depParsed, provParsed, liabParsed)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(text = stringResource(R.string.save))
                }
            }
        }

        if (isTablet) {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.weight(0.55f).fillMaxHeight()) {
                    PrimaryScrollableTabRow(selectedTabIndex = stockSubTab, edgePadding = 8.dp) {
                        Tab(
                            selected = stockSubTab == 0,
                            onClick = { stockSubTab = 0 },
                            text = { Text(text = stringResource(R.string.stock_tab_opening)) },
                        )
                        Tab(
                            selected = stockSubTab == 1,
                            onClick = { stockSubTab = 1 },
                            text = { Text(text = stringResource(R.string.stock_tab_closing)) },
                        )
                    }
                    stockListPane(stockSubTab == 0, Modifier.weight(1f))
                }
                manualPane(Modifier.weight(0.45f).fillMaxHeight())
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                PrimaryScrollableTabRow(selectedTabIndex = phoneTab, edgePadding = 8.dp) {
                    Tab(
                        selected = phoneTab == 0,
                        onClick = { phoneTab = 0 },
                        text = { Text(text = stringResource(R.string.stock_tab_opening)) },
                    )
                    Tab(
                        selected = phoneTab == 1,
                        onClick = { phoneTab = 1 },
                        text = { Text(text = stringResource(R.string.stock_tab_closing)) },
                    )
                    Tab(
                        selected = phoneTab == 2,
                        onClick = { phoneTab = 2 },
                        text = { Text(text = stringResource(R.string.stock_tab_manual)) },
                    )
                }
                when (phoneTab) {
                    0 -> stockListPane(true, Modifier.weight(1f))
                    1 -> stockListPane(false, Modifier.weight(1f))
                    else -> manualPane(Modifier.weight(1f).fillMaxWidth())
                }
            }
        }

        if (stockDialogOpen) {
            val editing = input.stockItems.firstOrNull { it.id == editingStockId }
            val candidateHeads = remember(input.heads) {
                input.heads.filter {
                    it.schedule == ScheduleId.STOCK_ITEM || it.schedule == ScheduleId.SCH_5_SUNDRY_DEBTORS
                }.sortedWith(compareByDescending<Head> { it.schedule == ScheduleId.STOCK_ITEM }.thenBy { it.sortOrder })
            }
            StockItemDialog(
                isOpening = stockDialogIsOpening,
                editing = editing,
                candidateHeads = candidateHeads,
                onCreateManualHead = { en, ta, extras, s6 ->
                    viewModel.createManualHead(en, ta, ScheduleId.STOCK_ITEM, extras, s6)
                },
                onDismiss = { stockDialogOpen = false; editingStockId = null },
                onSave = { item ->
                    viewModel.saveStockItem(item)
                    stockDialogOpen = false
                    editingStockId = null
                },
            )
        }

        activeTrace?.let { payload ->
            PostingTraceSheet(payload = payload, onDismiss = { activeTrace = null })
        }
    }
}

@Composable
private fun StockItemDialog(
    isOpening: Boolean,
    editing: StockItem?,
    candidateHeads: List<Head>,
    onCreateManualHead: suspend (String, String, List<ScheduleId>, Sch6HeadType?) -> Head?,
    onDismiss: () -> Unit,
    onSave: (StockItem) -> Unit,
) {
    val key = editing?.id ?: "new_stock_${isOpening}"
    var selectedHeadId by rememberSaveable(key) {
        mutableStateOf(editing?.headId ?: candidateHeads.firstOrNull()?.id)
    }
    var nameEn by rememberSaveable(key) {
        mutableStateOf(editing?.nameEn ?: candidateHeads.firstOrNull()?.nameEn.orEmpty())
    }
    var nameTa by rememberSaveable(key) {
        mutableStateOf(editing?.nameTa ?: candidateHeads.firstOrNull()?.nameTa.orEmpty())
    }
    var qtyText by rememberSaveable(key) {
        mutableStateOf(editing?.let { BigDecimal.valueOf(it.quantityScaled, 2).toPlainString() } ?: "1.00")
    }
    var rateText by rememberSaveable(key) {
        mutableStateOf(editing?.rate?.toBigDecimal()?.toPlainString() ?: "")
    }
    var isOverride by rememberSaveable(key) {
        mutableStateOf(editing?.isOverrideValue ?: false)
    }
    var overrideValueText by rememberSaveable(key) {
        mutableStateOf(editing?.value?.toBigDecimal()?.toPlainString() ?: "")
    }
    var showError by rememberSaveable(key) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val qtyLitres = Litres.parseOrNull(qtyText)
    val parsedRate = Money.parseOrNull(rateText)
    val autoValue = if (qtyLitres != null && parsedRate != null && !parsedRate.isNegative) {
        Money.ofRupees(qtyLitres.toBigDecimal().multiply(parsedRate.toBigDecimal()))
    } else Money.ZERO

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(if (editing == null) R.string.stock_add_item else R.string.stock_edit_item))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HeadPickerField(
                    heads = candidateHeads,
                    selectedHeadId = selectedHeadId,
                    onSelectHead = { h ->
                        selectedHeadId = h.id
                        if (editing == null || nameEn.isBlank()) nameEn = h.nameEn
                        if (editing == null || nameTa.isBlank()) nameTa = h.nameTa
                        showError = false
                    },
                    onCreateManualHead = { en, ta, extras, s6 ->
                        scope.launch {
                            val created = onCreateManualHead(en, ta, extras, s6)
                            if (created != null) {
                                selectedHeadId = created.id
                                nameEn = created.nameEn
                                nameTa = created.nameTa
                            }
                        }
                    },
                    primarySchedule = ScheduleId.STOCK_ITEM,
                )
                TamilSafeTextField(
                    value = nameEn,
                    onValueChange = { nameEn = it; showError = false },
                    label = stringResource(R.string.stock_name_en),
                    isError = showError && nameEn.isBlank() && nameTa.isBlank(),
                )
                TamilSafeTextField(
                    value = nameTa,
                    onValueChange = { nameTa = it; showError = false },
                    label = stringResource(R.string.stock_name_ta),
                )
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it; showError = false },
                    label = { Text(text = stringResource(R.string.stock_qty_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    isError = showError && qtyLitres == null,
                )
                MoneyAmountField(
                    rawText = rateText,
                    onRawTextChange = { rateText = it; showError = false },
                    label = stringResource(R.string.stock_rate_label),
                    isError = showError && (parsedRate == null || parsedRate.isNegative),
                )
                Text(
                    text = stringResource(R.string.stock_auto_value, IndianNumberFormatter.formatMoney(autoValue)),
                    style = MaterialTheme.typography.labelLarge,
                    color = AuditPalette.PrimaryBlue,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.stock_override_switch),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = isOverride, onCheckedChange = { isOverride = it; showError = false })
                }
                if (isOverride) {
                    MoneyAmountField(
                        rawText = overrideValueText,
                        onRawTextChange = { overrideValueText = it; showError = false },
                        label = stringResource(R.string.stock_override_value_label),
                        isError = showError && Money.parseOrNull(overrideValueText) == null,
                    )
                }
                if (showError) {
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
                    val hid = selectedHeadId
                    val rate = parsedRate
                    val qty = qtyLitres
                    val overrideVal = if (isOverride) Money.parseOrNull(overrideValueText) else autoValue
                    if (hid == null || qty == null || rate == null || rate.isNegative ||
                        overrideVal == null || overrideVal.isNegative || (nameEn.isBlank() && nameTa.isBlank())
                    ) {
                        showError = true
                    } else {
                        onSave(
                            StockItem(
                                id = editing?.id ?: UUID.randomUUID().toString(),
                                yearId = "",
                                headId = hid,
                                nameEn = nameEn.ifBlank { nameTa }.trim(),
                                nameTa = nameTa.ifBlank { nameEn }.trim(),
                                quantityScaled = qty.centiLitres,
                                rate = rate,
                                value = overrideVal,
                                isOverrideValue = isOverride,
                                isOpening = isOpening,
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

