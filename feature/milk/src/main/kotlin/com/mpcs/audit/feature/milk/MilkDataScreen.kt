package com.mpcs.audit.feature.milk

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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.MilkPurchase
import com.mpcs.audit.core.model.domain.MilkSale
import com.mpcs.audit.core.model.domain.MilkSaleType
import com.mpcs.audit.core.model.domain.PostingTargetArea
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.SystemHeadKeys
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
import com.mpcs.audit.core.ui.components.TraceDialogPayload
import com.mpcs.audit.core.ui.components.WorkspaceSection
import com.mpcs.audit.core.ui.theme.AuditPalette
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MilkDataScreen(
    yearId: String,
    appLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateSection: (WorkspaceSection) -> Unit,
    onOpenSettings: () -> Unit,
    onBadgeClick: () -> Unit,
    onExportClick: () -> Unit,
    viewModel: MilkViewModel = hiltViewModel(),
) {
    LaunchedEffect(yearId) { viewModel.bindYear(yearId) }

    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val isTablet = LocalConfiguration.current.screenWidthDp >= 600

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showPurchaseDialog by rememberSaveable { mutableStateOf(false) }
    var editingPurchaseId by rememberSaveable { mutableStateOf<String?>(null) }
    var showSaleDialog by rememberSaveable { mutableStateOf(false) }
    var editingSaleId by rememberSaveable { mutableStateOf<String?>(null) }
    var activeTrace by remember { mutableStateOf<TraceDialogPayload?>(null) }

    val undoLabel = stringResource(R.string.undo)
    val deletedMsg = stringResource(R.string.deleted_entry_msg)
    LaunchedEffect(Unit) {
        viewModel.events.collect { ev ->
            if (ev is MilkEvent.Deleted) {
                val res = snackbarHostState.showSnackbar(
                    message = "$deletedMsg: ${ev.label}",
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Short,
                )
                if (res == SnackbarResult.ActionPerformed) viewModel.undoLastDelete()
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
        title = stringResource(R.string.sec_milk_data),
        societyCode = input?.society?.code.orEmpty(),
        yearLabel = input?.year?.label.orEmpty(),
        isYearLocked = input?.year?.isLocked == true,
        appLanguage = appLanguage,
        checkStatus = checkStatus,
        isRecalculating = liveState?.isRecalculating == true,
        activeSection = WorkspaceSection.MILK,
        onSelectLanguage = onSelectLanguage,
        onNavigateBack = onNavigateBack,
        onNavigateSection = onNavigateSection,
        onOpenSettings = onOpenSettings,
        onBadgeClick = onBadgeClick,
        onExportClick = onExportClick,
        snackbarHostState = snackbarHostState,
    ) {
        if (input == null || result == null) {
            AuditSectionLoadingContent(section = WorkspaceSection.MILK)
            return@AuditWorkspaceScaffold
        }
        val isLocked = input.year.isLocked
        val headsById = remember(input.heads) { input.heads.associateBy { it.id } }

        val purchaseTotal = input.milkPurchases.fold(Money.ZERO) { a, p -> a + p.amount }
        val purchaseLitres = input.milkPurchases.fold(Litres.ZERO) { a, p -> a + p.litres }
        val saleTotal = input.milkSales.fold(Money.ZERO) { a, s -> a + s.amount }
        val saleLitres = input.milkSales.fold(Litres.ZERO) { a, s -> a + s.litres }

        val purchasePane: @Composable () -> Unit = {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    ComputedTraceCard(
                        titleEn = "Total Milk Purchases (${IndianNumberFormatter.formatLitres(purchaseLitres)} L)",
                        titleTa = "மொத்த பால் கொள்முதல் (${IndianNumberFormatter.formatLitres(purchaseLitres)} லி.)",
                        formattedAmount = IndianNumberFormatter.formatMoney(purchaseTotal),
                        onClickTrace = {
                            val lines = result.postingLines.filter { it.targetArea == PostingTargetArea.TRADING_PURCHASES }
                            activeTrace = TraceDialogPayload(
                                "Total Milk Purchases",
                                "மொத்த பால் கொள்முதல்",
                                IndianNumberFormatter.formatMoney(purchaseTotal),
                                lines,
                            )
                        },
                    )
                }
                item {
                    Button(
                        enabled = !isLocked,
                        onClick = { editingPurchaseId = null; showPurchaseDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text(text = stringResource(R.string.add_milk_purchase))
                    }
                }
                items(input.milkPurchases, key = { it.id }) { item ->
                    val head = headsById[item.headId]
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable(enabled = !isLocked) {
                            editingPurchaseId = item.id; showPurchaseDialog = true
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                BilingualLabel(textEn = head?.nameEn ?: item.headId, textTa = head?.nameTa ?: item.headId)
                                @Suppress("HardcodedText")
                                Text(
                                    text = "${IndianNumberFormatter.formatLitres(item.litres)} L",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(text = IndianNumberFormatter.formatMoney(item.amount), fontWeight = FontWeight.Bold)
                            if (!isLocked) {
                                IconButton(onClick = { editingPurchaseId = item.id; showPurchaseDialog = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                                }
                                IconButton(onClick = { viewModel.deletePurchase(item.id, head?.nameEn ?: "Purchase") }) {
                                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                                }
                            }
                        }
                    }
                }
            }
        }

        val salesPane: @Composable () -> Unit = {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    ComputedTraceCard(
                        titleEn = "Total Milk Sales (${IndianNumberFormatter.formatLitres(saleLitres)} L)",
                        titleTa = "மொத்த பால் விற்பனை (${IndianNumberFormatter.formatLitres(saleLitres)} லி.)",
                        formattedAmount = IndianNumberFormatter.formatMoney(saleTotal),
                        onClickTrace = {
                            val lines = result.postingLines.filter { it.targetArea == PostingTargetArea.TRADING_SALES }
                            activeTrace = TraceDialogPayload(
                                "Total Milk Sales",
                                "மொத்த பால் விற்பனை",
                                IndianNumberFormatter.formatMoney(saleTotal),
                                lines,
                            )
                        },
                    )
                }
                item {
                    Button(
                        enabled = !isLocked,
                        onClick = { editingSaleId = null; showSaleDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text(text = stringResource(R.string.add_milk_sale))
                    }
                }
                items(input.milkSales, key = { it.id }) { item ->
                    val head = headsById[item.headId]
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable(enabled = !isLocked) {
                            editingSaleId = item.id; showSaleDialog = true
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(saleTypeLabelRes(item.saleType)),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                BilingualLabel(textEn = head?.nameEn ?: item.headId, textTa = head?.nameTa ?: item.headId)
                                @Suppress("HardcodedText")
                                Text(
                                    text = "${IndianNumberFormatter.formatLitres(item.litres)} L",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(text = IndianNumberFormatter.formatMoney(item.amount), fontWeight = FontWeight.Bold)
                            if (!isLocked) {
                                IconButton(onClick = { editingSaleId = item.id; showSaleDialog = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                                }
                                IconButton(onClick = { viewModel.deleteSale(item.id, head?.nameEn ?: "Sale") }) {
                                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isTablet) {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) { purchasePane() }
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) { salesPane() }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                PrimaryTabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text(text = stringResource(R.string.milk_tab_purchases)) },
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text(text = stringResource(R.string.milk_tab_sales)) },
                    )
                }
                if (selectedTab == 0) purchasePane() else salesPane()
            }
        }

        if (showPurchaseDialog) {
            val editingPurchase = input.milkPurchases.firstOrNull { it.id == editingPurchaseId }
            val purchaseHeads = input.heads.filter { it.schedule == ScheduleId.MILK_PURCHASE }
            var selectedHeadId by rememberSaveable(editingPurchase?.id) {
                mutableStateOf(editingPurchase?.headId ?: purchaseHeads.firstOrNull()?.id)
            }
            var litresText by rememberSaveable(editingPurchase?.id) {
                mutableStateOf(editingPurchase?.litres?.toBigDecimal()?.toPlainString() ?: "")
            }
            var amountText by rememberSaveable(editingPurchase?.id) {
                mutableStateOf(editingPurchase?.amount?.toBigDecimal()?.toPlainString() ?: "")
            }
            var showErr by rememberSaveable { mutableStateOf(false) }

            AlertDialog(
                onDismissRequest = { showPurchaseDialog = false },
                title = {
                    Text(
                        text = stringResource(
                            if (editingPurchase != null) R.string.edit_milk_purchase else R.string.add_milk_purchase,
                        ),
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HeadPickerField(
                            heads = purchaseHeads,
                            selectedHeadId = selectedHeadId,
                            onSelectHead = { selectedHeadId = it.id; showErr = false },
                            onCreateManualHead = { en, ta, extras, s6 ->
                                scope.launch {
                                    val c = viewModel.createManualHead(en, ta, ScheduleId.MILK_PURCHASE, extras, s6)
                                    if (c != null) selectedHeadId = c.id
                                }
                            },
                            primarySchedule = ScheduleId.MILK_PURCHASE,
                        )
                        OutlinedTextField(
                            value = litresText,
                            onValueChange = { litresText = it; showErr = false },
                            label = { Text(text = stringResource(R.string.milk_litres_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            isError = showErr && Litres.parseOrNull(litresText) == null,
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.End),
                        )
                        MoneyAmountField(
                            rawText = amountText,
                            onRawTextChange = { amountText = it; showErr = false },
                            label = stringResource(R.string.milk_amount_label),
                            isError = showErr && Money.parseOrNull(amountText) == null,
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
                            val l = Litres.parseOrNull(litresText)
                            val m = Money.parseOrNull(amountText)
                            if (hid == null || l == null || m == null) {
                                showErr = true
                            } else {
                                viewModel.savePurchase(editingPurchase?.id, hid, l, m)
                                showPurchaseDialog = false
                            }
                        },
                    ) {
                        Text(text = stringResource(R.string.save))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showPurchaseDialog = false }) { Text(text = stringResource(R.string.cancel)) }
                },
            )
        }

        if (showSaleDialog) {
            val editingSale = input.milkSales.firstOrNull { it.id == editingSaleId }
            val saleHeads = input.heads.filter { it.schedule == ScheduleId.MILK_SALE }
            val sch5Heads = input.heads.filter { it.schedule == ScheduleId.SCH_5_SUNDRY_DEBTORS }
            val sch2Heads = input.heads.filter { it.schedule == ScheduleId.SCH_2_EC_EXPENSES }
            val bankHeads = input.heads.filter { it.schedule == ScheduleId.BANK_ACCOUNT || it.kind == com.mpcs.audit.core.model.domain.HeadKind.BANK_ACCOUNT }
            var saleType by rememberSaveable(editingSale?.id) {
                mutableStateOf(editingSale?.saleType ?: MilkSaleType.LOCAL)
            }
            var selectedHeadId by rememberSaveable(editingSale?.id) {
                mutableStateOf(editingSale?.headId ?: saleHeads.firstOrNull()?.id)
            }
            var counterTarget by rememberSaveable(editingSale?.id) {
                mutableStateOf(editingSale?.customCounterTarget ?: input.year.assumptions.defaultExtraMilkSaleCounterTarget)
            }
            var counterHeadId by rememberSaveable(editingSale?.id) {
                mutableStateOf(editingSale?.customCounterHeadId)
            }
            var saleBankHeadId by rememberSaveable(editingSale?.id) {
                mutableStateOf(editingSale?.bankHeadId ?: bankHeads.firstOrNull()?.id)
            }
            var litresText by rememberSaveable(editingSale?.id) {
                mutableStateOf(editingSale?.litres?.toBigDecimal()?.toPlainString() ?: "")
            }
            var amountText by rememberSaveable(editingSale?.id) {
                mutableStateOf(editingSale?.amount?.toBigDecimal()?.toPlainString() ?: "")
            }
            var showErr by rememberSaveable { mutableStateOf(false) }

            val selectSaleType: (MilkSaleType) -> Unit = { t ->
                saleType = t
                val autoSysKey = when (t) {
                    MilkSaleType.LOCAL -> SystemHeadKeys.MILK_SALE_LOCAL
                    MilkSaleType.UNION_COW -> SystemHeadKeys.MILK_SALE_UNION_COW
                    MilkSaleType.UNION_BUFFALO -> SystemHeadKeys.MILK_SALE_UNION_BUFFALO
                    MilkSaleType.STAFF_FREE -> SystemHeadKeys.MILK_SALE_STAFF_FREE
                    MilkSaleType.OTHER -> null
                }
                if (autoSysKey != null) {
                    saleHeads.firstOrNull { it.systemKey == autoSysKey }?.let { selectedHeadId = it.id }
                }
            }

            AlertDialog(
                onDismissRequest = { showSaleDialog = false },
                title = {
                    Text(
                        text = stringResource(
                            if (editingSale != null) R.string.edit_milk_sale else R.string.add_milk_sale,
                        ),
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(text = stringResource(R.string.milk_sale_type_label), style = MaterialTheme.typography.labelLarge)
                        MilkSaleType.entries.forEach { t ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { selectSaleType(t) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = saleType == t, onClick = { selectSaleType(t) })
                                Text(text = stringResource(saleTypeLabelRes(t)), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        HeadPickerField(
                            heads = saleHeads,
                            selectedHeadId = selectedHeadId,
                            onSelectHead = { selectedHeadId = it.id; showErr = false },
                            onCreateManualHead = { en, ta, extras, s6 ->
                                scope.launch {
                                    val c = viewModel.createManualHead(en, ta, ScheduleId.MILK_SALE, extras, s6)
                                    if (c != null) selectedHeadId = c.id
                                }
                            },
                            primarySchedule = ScheduleId.MILK_SALE,
                        )
                        if (saleType == MilkSaleType.OTHER) {
                            Text(text = stringResource(R.string.assumption_extra_sale_target_label), style = MaterialTheme.typography.labelLarge)
                            MilkSaleCounterTarget.entries.forEach { ct ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = counterTarget == ct, onClick = { counterTarget = ct; counterHeadId = null })
                                    Text(text = stringResource(counterTargetLabelRes(ct)), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            if (counterTarget == MilkSaleCounterTarget.DEBTOR_SCH5 || counterTarget == MilkSaleCounterTarget.EXPENSE_SCH2) {
                                val targetSched = if (counterTarget == MilkSaleCounterTarget.DEBTOR_SCH5) {
                                    ScheduleId.SCH_5_SUNDRY_DEBTORS
                                } else {
                                    ScheduleId.SCH_2_EC_EXPENSES
                                }
                                HeadPickerField(
                                    heads = if (targetSched == ScheduleId.SCH_5_SUNDRY_DEBTORS) sch5Heads else sch2Heads,
                                    selectedHeadId = counterHeadId,
                                    onSelectHead = { counterHeadId = it.id; showErr = false },
                                    onCreateManualHead = { en, ta, extras, s6 ->
                                        scope.launch {
                                            val c = viewModel.createManualHead(en, ta, targetSched, extras, s6)
                                            if (c != null) counterHeadId = c.id
                                        }
                                    },
                                    primarySchedule = targetSched,
                                )
                            } else if (counterTarget == MilkSaleCounterTarget.BANK_CREDIT && bankHeads.isNotEmpty()) {
                                HeadPickerField(
                                    heads = bankHeads,
                                    selectedHeadId = saleBankHeadId,
                                    onSelectHead = { saleBankHeadId = it.id; showErr = false },
                                    onCreateManualHead = { en, ta, extras, s6 ->
                                        scope.launch {
                                            val c = viewModel.createManualHead(en, ta, ScheduleId.BANK_ACCOUNT, extras, s6)
                                            if (c != null) saleBankHeadId = c.id
                                        }
                                    },
                                    primarySchedule = ScheduleId.BANK_ACCOUNT,
                                )
                            }
                        }
                        OutlinedTextField(
                            value = litresText,
                            onValueChange = { litresText = it; showErr = false },
                            label = { Text(text = stringResource(R.string.milk_litres_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            isError = showErr && Litres.parseOrNull(litresText) == null,
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.End),
                        )
                        MoneyAmountField(
                            rawText = amountText,
                            onRawTextChange = { amountText = it; showErr = false },
                            label = stringResource(R.string.milk_amount_label),
                            isError = showErr && Money.parseOrNull(amountText) == null,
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
                            val l = Litres.parseOrNull(litresText)
                            val m = Money.parseOrNull(amountText)
                            val needsCounterHead = saleType == MilkSaleType.OTHER &&
                                (counterTarget == MilkSaleCounterTarget.DEBTOR_SCH5 || counterTarget == MilkSaleCounterTarget.EXPENSE_SCH2)
                            if (hid == null || l == null || m == null || (needsCounterHead && counterHeadId == null)) {
                                showErr = true
                            } else {
                                viewModel.saveSale(editingSale?.id, saleType, hid, counterTarget, counterHeadId, l, m, saleBankHeadId)
                                showSaleDialog = false
                            }
                        },
                    ) {
                        Text(text = stringResource(R.string.save))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showSaleDialog = false }) { Text(text = stringResource(R.string.cancel)) }
                },
            )
        }

        activeTrace?.let { payload ->
            PostingTraceSheet(payload = payload, onDismiss = { activeTrace = null })
        }
    }
}

private fun saleTypeLabelRes(t: MilkSaleType): Int = when (t) {
    MilkSaleType.LOCAL -> R.string.sale_type_local
    MilkSaleType.UNION_COW -> R.string.sale_type_union_cow
    MilkSaleType.UNION_BUFFALO -> R.string.sale_type_union_buffalo
    MilkSaleType.STAFF_FREE -> R.string.sale_type_staff_free
    MilkSaleType.OTHER -> R.string.sale_type_other
}

private fun counterTargetLabelRes(t: MilkSaleCounterTarget): Int = when (t) {
    MilkSaleCounterTarget.CASH_DAYBOOK -> R.string.counter_target_cash
    MilkSaleCounterTarget.DEBTOR_SCH5 -> R.string.counter_target_debtor
    MilkSaleCounterTarget.EXPENSE_SCH2 -> R.string.counter_target_expense
    MilkSaleCounterTarget.BANK_CREDIT -> R.string.counter_target_bank
}
