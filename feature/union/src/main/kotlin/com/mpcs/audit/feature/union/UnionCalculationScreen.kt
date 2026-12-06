package com.mpcs.audit.feature.union

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.PrimaryTabRow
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
import com.mpcs.audit.core.model.domain.PostingTargetArea
import com.mpcs.audit.core.model.domain.ScheduleColumn
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.SystemHeadKeys
import com.mpcs.audit.core.model.domain.UnionDirection
import com.mpcs.audit.core.model.domain.UnionLine
import com.mpcs.audit.core.model.domain.UnionLineCategory
import com.mpcs.audit.core.model.domain.UnionSection
import com.mpcs.audit.core.model.format.IndianNumberFormatter
import com.mpcs.audit.core.model.types.Money
import com.mpcs.audit.core.model.types.NumericInputNormalizer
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
import com.mpcs.audit.core.ui.components.scheduleLabelRes
import com.mpcs.audit.core.ui.theme.AuditPalette
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UnionCalculationScreen(
    yearId: String,
    appLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateSection: (WorkspaceSection) -> Unit,
    onOpenSettings: () -> Unit,
    onBadgeClick: () -> Unit,
    onExportClick: () -> Unit,
    viewModel: UnionViewModel = hiltViewModel(),
) {
    LaunchedEffect(yearId) { viewModel.bindYear(yearId) }

    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val isTablet = LocalConfiguration.current.screenWidthDp >= 840

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var dialogSectionName by rememberSaveable { mutableStateOf<String?>(null) }
    var editingLineId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDueText by rememberSaveable(yearId) { mutableStateOf("") }
    var pendingInitialized by rememberSaveable(yearId) { mutableStateOf(false) }
    var activeTrace by remember { mutableStateOf<TraceDialogPayload?>(null) }

    val undoLabel = stringResource(R.string.undo)
    val deletedMsg = stringResource(R.string.deleted_entry_msg)
    LaunchedEffect(Unit) {
        viewModel.events.collect { ev ->
            when (ev) {
                is UnionEvent.Deleted -> {
                    val res = snackbarHostState.showSnackbar(
                        message = "$deletedMsg: ${ev.label}",
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Short,
                    )
                    if (res == SnackbarResult.ActionPerformed) viewModel.undoDelete()
                }
                is UnionEvent.Error -> {
                    snackbarHostState.showSnackbar(message = ev.message, duration = SnackbarDuration.Short)
                }
            }
        }
    }

    val input = liveState?.input
    val result = liveState?.result
    LaunchedEffect(input?.unionPendingDue) {
        if (input != null && !pendingInitialized) {
            pendingDueText = if (input.unionPendingDue.isZero) "" else input.unionPendingDue.toBigDecimal().toPlainString()
            pendingInitialized = true
        }
    }

    val checkStatus = when {
        result == null -> CheckStatus.WARNING
        result.checkReport.hasBlockingFailures -> CheckStatus.FAIL
        result.checkReport.hasWarnings -> CheckStatus.WARNING
        else -> CheckStatus.PASS
    }

    AuditWorkspaceScaffold(
        title = stringResource(R.string.sec_union_calc),
        societyCode = input?.society?.code.orEmpty(),
        yearLabel = input?.year?.label.orEmpty(),
        isYearLocked = input?.year?.isLocked == true,
        appLanguage = appLanguage,
        checkStatus = checkStatus,
        isRecalculating = liveState?.isRecalculating == true,
        activeSection = WorkspaceSection.UNION,
        onSelectLanguage = onSelectLanguage,
        onNavigateBack = onNavigateBack,
        onNavigateSection = onNavigateSection,
        onOpenSettings = onOpenSettings,
        onBadgeClick = onBadgeClick,
        onExportClick = onExportClick,
        snackbarHostState = snackbarHostState,
    ) {
        if (input == null || result == null) {
            AuditSectionLoadingContent(section = WorkspaceSection.UNION)
            return@AuditWorkspaceScaffold
        }
        val isLocked = input.year.isLocked
        val union = result.unionReconciliation
        val headsById = remember(input.heads) { input.heads.associateBy { it.id } }

        // Heads from entered items appear first in Union dropdowns
        val enteredHeadIds = remember(input) {
            buildSet {
                input.milkPurchases.forEach { add(it.headId); add(it.targetCreditorHeadId) }
                input.milkSales.forEach { add(it.headId); it.customCounterHeadId?.let(::add) }
                input.openingBalances.forEach { it.headId?.let(::add) }
                input.dayBookEntries.forEach { add(it.headId) }
                input.bankEntries.forEach { add(it.headId) }
                input.scheduleInputs.forEach { add(it.headId) }
                input.unionLines.forEach {
                    add(it.headId)
                    it.memberHeadId?.let(::add)
                    it.societyHeadId?.let(::add)
                    it.customTargetHeadId?.let(::add)
                }
            }
        }

        val sections = listOf(UnionSection.LAST_YEAR, UnionSection.CURRENT_YEAR, UnionSection.PENDING)
        val activeSectionEnum = sections[selectedTab.coerceIn(0, sections.lastIndex)]
        val activeLines = input.unionLines.filter { it.section == activeSectionEnum }
        val sectionLineIds = remember(activeLines) { activeLines.map { it.id }.toSet() }
        val bankUnionSourceIds = remember(input.bankEntries) {
            input.bankEntries.map { it.id }.toSet()
        }

        val summaryPanel: @Composable (Modifier) -> Unit = { mod ->
            val unionDiffNegligibleAccepted = !union.receiptDifference.isZero &&
                union.receiptDifference.abs() <= Money.ofRupees(5) &&
                result.unionPaymentDifferencePosted == union.receiptDifference
            val unionDiffOk = union.receiptDifference.isZero || unionDiffNegligibleAccepted

            Column(
                modifier = mod.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    color = if (unionDiffOk) AuditPalette.StatusPassGreen else AuditPalette.StatusFailRed,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.union_calc_summary_title),
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.bank_union_calculated),
                                    color = Color.White.copy(alpha = 0.9f),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    text = IndianNumberFormatter.formatMoney(union.calculatedUnionReceipt),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.bank_union_entered),
                                    color = Color.White.copy(alpha = 0.9f),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    text = IndianNumberFormatter.formatMoney(union.bankEnteredUnionReceipt),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.bank_union_diff),
                                    color = Color.White.copy(alpha = 0.9f),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    text = IndianNumberFormatter.formatMoney(union.receiptDifference),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        if (unionDiffNegligibleAccepted) {
                            Text(
                                text = stringResource(R.string.union_diff_within_5_ok, IndianNumberFormatter.formatMoney(union.receiptDifference.abs())),
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (!unionDiffOk) {
                            Button(
                                onClick = { onNavigateSection(WorkspaceSection.BANK) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = AuditPalette.StatusFailRed,
                                ),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text(text = stringResource(R.string.union_fix_in_bank))
                            }
                        }
                    }
                }
            }
        }

        val sectionListPane: @Composable (Modifier) -> Unit = { mod ->
            Column(modifier = mod) {
                PrimaryTabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text(text = stringResource(R.string.union_tab_last_year)) },
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text(text = stringResource(R.string.union_tab_current_year)) },
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text(text = stringResource(R.string.union_tab_pending)) },
                    )
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Section header computed card(s) tappable for posting trace
                    when (activeSectionEnum) {
                        UnionSection.LAST_YEAR -> {
                            item {
                                ComputedTraceCard(
                                    titleEn = "Last-Year Union O/B",
                                    titleTa = "கடந்த ஆண்டு ஒன்றிய தொடக்க இருப்பு",
                                    formattedAmount = IndianNumberFormatter.formatMoney(union.lastYearOb),
                                    onClickTrace = {
                                        activeTrace = TraceDialogPayload(
                                            titleEn = "Last-Year Union O/B",
                                            titleTa = "கடந்த ஆண்டு ஒன்றிய தொடக்க இருப்பு",
                                            totalFormatted = IndianNumberFormatter.formatMoney(union.lastYearOb),
                                            lines = emptyList(),
                                        )
                                    },
                                )
                            }
                            item {
                                ComputedTraceCard(
                                    titleEn = "Net Last-Year Receivable (A)",
                                    titleTa = "நிகர கடந்த ஆண்டு வரவு (A)",
                                    formattedAmount = IndianNumberFormatter.formatMoney(union.netLastYearReceivableA),
                                    onClickTrace = {
                                        activeTrace = TraceDialogPayload(
                                            titleEn = "Net Last-Year Receivable (A)",
                                            titleTa = "நிகர கடந்த ஆண்டு வரவு (A)",
                                            totalFormatted = IndianNumberFormatter.formatMoney(union.netLastYearReceivableA),
                                            lines = viewModel.tracesForSourceIds(sectionLineIds),
                                        )
                                    },
                                )
                            }
                        }

                        UnionSection.CURRENT_YEAR -> {
                            item {
                                val unionHeadId = remember(input.heads) {
                                    input.heads.firstOrNull { it.systemKey == SystemHeadKeys.SCH5_UNION_MILK_SALES }?.id
                                }
                                ComputedTraceCard(
                                    titleEn = "Current-Year Union Milk Sales",
                                    titleTa = "நடப்பு ஆண்டு ஒன்றிய பால் விற்பனை",
                                    formattedAmount = IndianNumberFormatter.formatMoney(union.currentYearUnionSales),
                                    onClickTrace = {
                                        val saleTraces = result.postingLines.filter {
                                            it.targetArea == PostingTargetArea.SCH_5 &&
                                                it.targetColumn == ScheduleColumn.COL_5B_PAID &&
                                                it.headId == unionHeadId
                                        }
                                        activeTrace = TraceDialogPayload(
                                            titleEn = "Current-Year Union Milk Sales",
                                            titleTa = "நடப்பு ஆண்டு ஒன்றிய பால் விற்பனை",
                                            totalFormatted = IndianNumberFormatter.formatMoney(union.currentYearUnionSales),
                                            lines = saleTraces,
                                        )
                                    },
                                )
                            }
                            item {
                                ComputedTraceCard(
                                    titleEn = "Net Current-Year Receivable (B)",
                                    titleTa = "நிகர நடப்பு ஆண்டு வரவு (B)",
                                    formattedAmount = IndianNumberFormatter.formatMoney(union.netCurrentYearReceivableB),
                                    onClickTrace = {
                                        activeTrace = TraceDialogPayload(
                                            titleEn = "Net Current-Year Receivable (B)",
                                            titleTa = "நிகர நடப்பு ஆண்டு வரவு (B)",
                                            totalFormatted = IndianNumberFormatter.formatMoney(union.netCurrentYearReceivableB),
                                            lines = viewModel.tracesForSourceIds(sectionLineIds),
                                        )
                                    },
                                )
                            }
                        }

                        UnionSection.PENDING -> {
                            item {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.union_pending_due_gross),
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Text(
                                            text = stringResource(R.string.union_pending_posting_note),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        val parsedPending = Money.parseOrNull(pendingDueText)
                                        MoneyAmountField(
                                            rawText = pendingDueText,
                                            onRawTextChange = { if (!isLocked) pendingDueText = it },
                                            label = stringResource(R.string.union_pending_due_gross),
                                            enabled = !isLocked,
                                            isError = pendingDueText.isNotBlank() && (parsedPending == null || parsedPending.isNegative),
                                        )
                                        Button(
                                            enabled = !isLocked && parsedPending != null && !parsedPending.isNegative,
                                            onClick = {
                                                parsedPending?.let { viewModel.savePendingDue(it) }
                                            },
                                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                                        ) {
                                            Text(text = stringResource(R.string.save))
                                        }
                                    }
                                }
                            }
                            item {
                                ComputedTraceCard(
                                    titleEn = "Net Pending Due (C)",
                                    titleTa = "நிகர நிலுவைத் தொகை (C)",
                                    formattedAmount = IndianNumberFormatter.formatMoney(union.netPendingDueC),
                                    onClickTrace = {
                                        activeTrace = TraceDialogPayload(
                                            titleEn = "Net Pending Due (C)",
                                            titleTa = "நிகர நிலுவைத் தொகை (C)",
                                            totalFormatted = IndianNumberFormatter.formatMoney(union.netPendingDueC),
                                            lines = viewModel.tracesForSourceIds(sectionLineIds),
                                        )
                                    },
                                )
                            }
                        }
                    }

                    item {
                        Button(
                            enabled = !isLocked,
                            onClick = {
                                editingLineId = null
                                dialogSectionName = activeSectionEnum.name
                            },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.union_add_line))
                        }
                    }

                    if (activeLines.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.union_empty_section),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    } else {
                        items(activeLines, key = { it.id }) { line ->
                            val head = headsById[line.headId]
                            val postingSummary = viewModel.categoryPostingSummary(line.category)
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isLocked) {
                                        editingLineId = line.id
                                        dialogSectionName = line.section.name
                                    },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = unionCategoryLabel(line.category),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (line.direction == UnionDirection.DEDUCTION) {
                                                AuditPalette.StatusWarnAmber
                                            } else {
                                                AuditPalette.StatusPassGreen
                                            },
                                        )
                                        BilingualLabel(
                                            textEn = head?.nameEn ?: line.headId,
                                            textTa = head?.nameTa ?: line.headId,
                                        )
                                        if (line.category == UnionLineCategory.DED_SPLIT_OTHER &&
                                            line.splitNumerator != null && line.splitDenominator != null
                                        ) {
                                            val (memShare, socShare) = viewModel.previewSplit(
                                                line.amount,
                                                line.splitNumerator!!,
                                                line.splitDenominator!!,
                                            )
                                            Text(
                                                text = stringResource(
                                                    R.string.union_split_preview_line,
                                                    IndianNumberFormatter.formatMoney(memShare),
                                                    IndianNumberFormatter.formatMoney(socShare),
                                                ),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                            )
                                        }
                                        if (postingSummary.first.isNotBlank()) {
                                            BilingualLabel(
                                                textEn = postingSummary.first,
                                                textTa = postingSummary.second,
                                                primaryStyle = MaterialTheme.typography.bodySmall,
                                                secondaryStyle = MaterialTheme.typography.bodySmall,
                                                primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = IndianNumberFormatter.formatMoney(line.amount),
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (!isLocked) {
                                        IconButton(
                                            onClick = {
                                                editingLineId = line.id
                                                dialogSectionName = line.section.name
                                            },
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                                        }
                                        IconButton(
                                            onClick = { viewModel.deleteUnionLine(line.id, head?.nameEn ?: line.category.name) },
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        ComputedTraceCard(
                            titleEn = "Bank Union Receipt Total",
                            titleTa = "வங்கி ஒன்றிய பில் வரவு மொத்தம்",
                            formattedAmount = IndianNumberFormatter.formatMoney(union.bankEnteredUnionReceipt),
                            onClickTrace = {
                                val lines = viewModel.tracesForTargetArea(PostingTargetArea.BANK_UNION_CROSS_CHECK)
                                    .filter { it.sourceEntryId in bankUnionSourceIds }
                                activeTrace = TraceDialogPayload(
                                    titleEn = "Bank Union Receipt Total",
                                    titleTa = "வங்கி ஒன்றிய பில் வரவு மொத்தம்",
                                    totalFormatted = IndianNumberFormatter.formatMoney(union.bankEnteredUnionReceipt),
                                    lines = lines,
                                )
                            },
                        )
                    }
                }
            }
        }

        if (isTablet) {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(0.4f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                ) {
                    summaryPanel(Modifier.fillMaxWidth())
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ComputedTraceCard(
                            titleEn = "Net Last-Year (A)",
                            titleTa = "நிகர கடந்த ஆண்டு (A)",
                            formattedAmount = IndianNumberFormatter.formatMoney(union.netLastYearReceivableA),
                            onClickTrace = {
                                activeTrace = TraceDialogPayload(
                                    titleEn = "Net Last-Year (A)",
                                    titleTa = "நிகர கடந்த ஆண்டு (A)",
                                    totalFormatted = IndianNumberFormatter.formatMoney(union.netLastYearReceivableA),
                                    lines = viewModel.tracesForSourceIds(
                                        input.unionLines.filter { it.section == UnionSection.LAST_YEAR }.map { it.id }.toSet(),
                                    ),
                                )
                            },
                        )
                        ComputedTraceCard(
                            titleEn = "Net Current-Year (B)",
                            titleTa = "நிகர நடப்பு ஆண்டு (B)",
                            formattedAmount = IndianNumberFormatter.formatMoney(union.netCurrentYearReceivableB),
                            onClickTrace = {
                                activeTrace = TraceDialogPayload(
                                    titleEn = "Net Current-Year (B)",
                                    titleTa = "நிகர நடப்பு ஆண்டு (B)",
                                    totalFormatted = IndianNumberFormatter.formatMoney(union.netCurrentYearReceivableB),
                                    lines = viewModel.tracesForSourceIds(
                                        input.unionLines.filter { it.section == UnionSection.CURRENT_YEAR }.map { it.id }.toSet(),
                                    ),
                                )
                            },
                        )
                        ComputedTraceCard(
                            titleEn = "Net Pending Due (C)",
                            titleTa = "நிகர நிலுவைத் தொகை (C)",
                            formattedAmount = IndianNumberFormatter.formatMoney(union.netPendingDueC),
                            onClickTrace = {
                                activeTrace = TraceDialogPayload(
                                    titleEn = "Net Pending Due (C)",
                                    titleTa = "நிகர நிலுவைத் தொகை (C)",
                                    totalFormatted = IndianNumberFormatter.formatMoney(union.netPendingDueC),
                                    lines = viewModel.tracesForSourceIds(
                                        input.unionLines.filter { it.section == UnionSection.PENDING }.map { it.id }.toSet(),
                                    ),
                                )
                            },
                        )
                    }
                }
                sectionListPane(Modifier.weight(0.6f).fillMaxHeight())
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                summaryPanel(Modifier.fillMaxWidth())
                sectionListPane(Modifier.weight(1f).fillMaxWidth())
            }
        }

        dialogSectionName?.let { secName ->
            val section = UnionSection.valueOf(secName)
            val editing = input.unionLines.firstOrNull { it.id == editingLineId }
            UnionLineDialog(
                section = section,
                editing = editing,
                allHeads = input.heads,
                enteredHeadIds = enteredHeadIds,
                describePosting = { viewModel.describeCategoryPosting(it) },
                summarizePosting = { viewModel.categoryPostingSummary(it) },
                previewSplit = { amt, x, y -> viewModel.previewSplit(amt, x, y) },
                onCreateManualHead = { en, ta, prim, extras, s6 ->
                    viewModel.createManualHead(en, ta, prim, extras, s6)
                },
                onDismiss = { dialogSectionName = null; editingLineId = null },
                onSave = { builtLine ->
                    viewModel.saveUnionLine(builtLine)
                    dialogSectionName = null
                    editingLineId = null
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
private fun UnionLineDialog(
    section: UnionSection,
    editing: UnionLine?,
    allHeads: List<Head>,
    enteredHeadIds: Set<String>,
    describePosting: (UnionLineCategory) -> List<String>,
    summarizePosting: (UnionLineCategory) -> Pair<String, String>,
    previewSplit: (Money, Int, Int) -> Pair<Money, Money>,
    onCreateManualHead: suspend (String, String, ScheduleId, List<ScheduleId>, com.mpcs.audit.core.model.domain.Sch6HeadType?) -> Head?,
    onDismiss: () -> Unit,
    onSave: (UnionLine) -> Unit,
) {
    val key = editing?.id ?: "new_${section.name}"
    var directionName by rememberSaveable(key) {
        mutableStateOf((editing?.direction ?: UnionDirection.DEDUCTION).name)
    }
    val direction = UnionDirection.valueOf(directionName)

    val deductionCategories = remember {
        listOf(
            UnionLineCategory.DED_PURCHASE_CATTLE_FEED,
            UnionLineCategory.DED_PURCHASE_BY_PRODUCTS,
            UnionLineCategory.DED_PURCHASE_MINERAL_MIXTURE,
            UnionLineCategory.DED_PURCHASE_SEMEN,
            UnionLineCategory.DED_PURCHASE_OTHER,
            UnionLineCategory.DED_TRADE_FLAG_DAY,
            UnionLineCategory.DED_TRADE_LN2,
            UnionLineCategory.DED_TRADE_MPCS_INCENTIVE,
            UnionLineCategory.DED_TRADE_OTHER,
            UnionLineCategory.DED_DUES_TDS_Q,
            UnionLineCategory.DED_DUES_NLM_INSURANCE,
            UnionLineCategory.DED_DUES_KALAIGNAR_FUND,
            UnionLineCategory.DED_DUES_OTHER,
            UnionLineCategory.DED_SPLIT_ANNA_FUND,
            UnionLineCategory.DED_SPLIT_EX_GRATIA,
            UnionLineCategory.DED_SPLIT_OTHER,
        )
    }
    val additionCategories = remember {
        listOf(
            UnionLineCategory.ADD_BMC_HONORARIUM,
            UnionLineCategory.ADD_OTHER,
        )
    }
    val availableCategories = if (direction == UnionDirection.DEDUCTION) deductionCategories else additionCategories

    var categoryName by rememberSaveable(key) {
        mutableStateOf((editing?.category ?: availableCategories.first()).name)
    }
    val category = availableCategories.firstOrNull { it.name == categoryName } ?: availableCategories.first()

    val isCustomOther = category == UnionLineCategory.ADD_OTHER ||
        category == UnionLineCategory.DED_DUES_OTHER ||
        category == UnionLineCategory.DED_TRADE_OTHER
    val isPurchaseOther = category == UnionLineCategory.DED_PURCHASE_OTHER
    val isSplitOther = category == UnionLineCategory.DED_SPLIT_OTHER

    var customSchedName by rememberSaveable(key) {
        mutableStateOf((editing?.customTargetSchedule ?: ScheduleId.SCH_5_SUNDRY_DEBTORS).name)
    }
    var customColName by rememberSaveable(key) {
        mutableStateOf((editing?.customTargetColumn ?: ScheduleColumn.COL_5B_PAID).name)
    }

    val defaultSched = if (isCustomOther) {
        ScheduleId.valueOf(customSchedName)
    } else {
        defaultScheduleForUnionCategory(category)
    }

    val candidateHeads = remember(allHeads, enteredHeadIds, category, defaultSched) {
        val preferredSystemKey = preferredSystemKeyForUnionCategory(category)
        allHeads
            .filter { head ->
                when {
                    head.systemKey == SystemHeadKeys.SCH5_UNION_MILK_SALES && !isCustomOther -> false
                    isCustomOther || isPurchaseOther -> head.schedule == defaultSched
                    category == UnionLineCategory.DED_SPLIT_ANNA_FUND ||
                        category == UnionLineCategory.DED_SPLIT_EX_GRATIA ->
                        head.schedule == ScheduleId.SCH_5_SUNDRY_DEBTORS || head.schedule == ScheduleId.SCH_2_EC_EXPENSES
                    else -> head.schedule == defaultSched
                }
            }
            .sortedWith(
                compareByDescending<Head> { it.systemKey == preferredSystemKey }
                    .thenByDescending { it.id in enteredHeadIds }
                    .thenBy { it.sortOrder },
            )
    }

    var selectedHeadId by rememberSaveable(key) {
        mutableStateOf(editing?.headId ?: candidateHeads.firstOrNull()?.id)
    }
    var amountText by rememberSaveable(key) {
        mutableStateOf(editing?.amount?.toBigDecimal()?.toPlainString() ?: "")
    }
    var splitXText by rememberSaveable(key) {
        mutableStateOf(editing?.splitNumerator?.toString() ?: "")
    }
    var splitYText by rememberSaveable(key) {
        mutableStateOf(editing?.splitDenominator?.toString() ?: "")
    }

    val sch5Heads = remember(allHeads, enteredHeadIds) {
        allHeads.filter {
            it.schedule == ScheduleId.SCH_5_SUNDRY_DEBTORS &&
                it.systemKey != SystemHeadKeys.SCH5_UNION_MILK_SALES
        }.sortedWith(compareByDescending<Head> { it.id in enteredHeadIds }.thenBy { it.sortOrder })
    }
    val sch2Heads = remember(allHeads, enteredHeadIds) {
        allHeads.filter { it.schedule == ScheduleId.SCH_2_EC_EXPENSES }
            .sortedWith(compareByDescending<Head> { it.id in enteredHeadIds }.thenBy { it.sortOrder })
    }

    var memberHeadId by rememberSaveable(key) {
        mutableStateOf(editing?.memberHeadId ?: sch5Heads.firstOrNull()?.id)
    }
    var societyHeadId by rememberSaveable(key) {
        mutableStateOf(editing?.societyHeadId ?: sch2Heads.firstOrNull()?.id)
    }
    var showError by rememberSaveable(key) { mutableStateOf(false) }
    var catExpanded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(if (editing == null) R.string.union_add_line else R.string.union_edit_line))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = stringResource(R.string.union_direction_label), style = MaterialTheme.typography.labelMedium)
                UnionDirection.entries.forEach { dir ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                directionName = dir.name
                                val newList = if (dir == UnionDirection.DEDUCTION) deductionCategories else additionCategories
                                val newCat = newList.first()
                                categoryName = newCat.name
                                val prefKey = preferredSystemKeyForUnionCategory(newCat)
                                selectedHeadId = allHeads.firstOrNull { it.systemKey == prefKey }?.id
                                    ?: allHeads.firstOrNull { it.schedule == defaultScheduleForUnionCategory(newCat) }?.id
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = direction == dir,
                            onClick = {
                                directionName = dir.name
                                val newList = if (dir == UnionDirection.DEDUCTION) deductionCategories else additionCategories
                                val newCat = newList.first()
                                categoryName = newCat.name
                                val prefKey = preferredSystemKeyForUnionCategory(newCat)
                                selectedHeadId = allHeads.firstOrNull { it.systemKey == prefKey }?.id
                                    ?: allHeads.firstOrNull { it.schedule == defaultScheduleForUnionCategory(newCat) }?.id
                            },
                        )
                        Text(
                            text = stringResource(
                                if (dir == UnionDirection.DEDUCTION) R.string.union_direction_deduction else R.string.union_direction_addition,
                            ),
                        )
                    }
                }

                ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = !catExpanded }) {
                    OutlinedTextField(
                        value = unionCategoryLabel(category),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(text = stringResource(R.string.union_category_label)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(catExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        availableCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(text = unionCategoryLabel(cat)) },
                                onClick = {
                                    categoryName = cat.name
                                    val prefKey = preferredSystemKeyForUnionCategory(cat)
                                    val sched = defaultScheduleForUnionCategory(cat)
                                    customSchedName = sched.name
                                    customColName = defaultColumnForUnionCategory(cat).name
                                    selectedHeadId = allHeads.firstOrNull { it.systemKey == prefKey }?.id
                                        ?: allHeads.firstOrNull { it.schedule == sched }?.id
                                    catExpanded = false
                                },
                            )
                        }
                    }
                }

                // Posting Rule Preview Card (Section 6.2)
                val summaryPair = summarizePosting(category)
                val legLines = describePosting(category)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.union_posting_preview_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (summaryPair.first.isNotBlank()) {
                            BilingualLabel(
                                textEn = summaryPair.first,
                                textTa = summaryPair.second,
                                primaryStyle = MaterialTheme.typography.bodySmall,
                                secondaryStyle = MaterialTheme.typography.bodySmall,
                            )
                        }
                        legLines.forEach { legText ->
                            @Suppress("HardcodedText")
                            Text(
                                text = "• $legText",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (section == UnionSection.PENDING) {
                            HorizontalDivider()
                            Text(
                                text = stringResource(R.string.union_pending_posting_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = AuditPalette.StatusWarnAmber,
                            )
                        }
                    }
                }

                if (isCustomOther) {
                    val targetOptions = listOf(
                        ScheduleId.SCH_1_TRADING_EXPENSES to ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                        ScheduleId.SCH_2_EC_EXPENSES to ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                        ScheduleId.SCH_3_MISC_INCOME to ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                        ScheduleId.SCH_4_SUNDRY_CREDITORS to ScheduleColumn.COL_4B_RECEIVED,
                        ScheduleId.SCH_4_SUNDRY_CREDITORS to ScheduleColumn.COL_4C_PAID,
                        ScheduleId.SCH_5_SUNDRY_DEBTORS to ScheduleColumn.COL_5B_PAID,
                        ScheduleId.SCH_5_SUNDRY_DEBTORS to ScheduleColumn.COL_5C_RECEIVED,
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
                            targetOptions.forEach { (s, c) ->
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

                if (!isSplitOther) {
                    Text(
                        text = stringResource(R.string.union_entered_heads_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HeadPickerField(
                        heads = candidateHeads,
                        selectedHeadId = selectedHeadId,
                        onSelectHead = { selectedHeadId = it.id; showError = false },
                        onCreateManualHead = { en, ta, extras, s6 ->
                            scope.launch {
                                val created = onCreateManualHead(en, ta, defaultSched, extras, s6)
                                if (created != null) selectedHeadId = created.id
                            }
                        },
                        primarySchedule = defaultSched,
                    )
                }

                MoneyAmountField(
                    rawText = amountText,
                    onRawTextChange = { amountText = it; showError = false },
                    label = stringResource(R.string.milk_amount_label),
                    isError = showError && Money.parseOrNull(amountText) == null,
                )

                if (isSplitOther) {
                    Surface(
                        color = AuditPalette.PrimaryBlue.copy(alpha = 0.08f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.union_split_explain),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                            val parsedAmt = Money.parseOrNull(amountText) ?: Money.ZERO
                            val parsedX = NumericInputNormalizer.tamilToWesternDigits(splitXText).trim().toIntOrNull()
                            val parsedY = NumericInputNormalizer.tamilToWesternDigits(splitYText).trim().toIntOrNull()
                            OutlinedTextField(
                                value = splitXText,
                                onValueChange = { splitXText = it; showError = false },
                                label = { Text(text = stringResource(R.string.union_split_x_label)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = splitYText,
                                onValueChange = { splitYText = it; showError = false },
                                label = { Text(text = stringResource(R.string.union_split_y_label)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (parsedX != null && parsedY != null && parsedY > 0 && parsedX in 0..parsedY) {
                                val (memShare, socShare) = previewSplit(parsedAmt, parsedX, parsedY)
                                Text(
                                    text = stringResource(
                                        R.string.union_split_preview_line,
                                        IndianNumberFormatter.formatMoney(memShare),
                                        IndianNumberFormatter.formatMoney(socShare),
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AuditPalette.PrimaryBlue,
                                )
                            } else if (showError) {
                                Text(
                                    text = stringResource(R.string.union_split_invalid_error),
                                    color = AuditPalette.StatusFailRed,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }

                            HeadPickerField(
                                heads = sch5Heads,
                                selectedHeadId = memberHeadId,
                                onSelectHead = { memberHeadId = it.id; showError = false },
                                onCreateManualHead = { en, ta, extras, s6 ->
                                    scope.launch {
                                        val created = onCreateManualHead(en, ta, ScheduleId.SCH_5_SUNDRY_DEBTORS, extras, s6)
                                        if (created != null) memberHeadId = created.id
                                    }
                                },
                                primarySchedule = ScheduleId.SCH_5_SUNDRY_DEBTORS,
                                label = stringResource(R.string.union_split_member_head),
                            )
                            HeadPickerField(
                                heads = sch2Heads,
                                selectedHeadId = societyHeadId,
                                onSelectHead = { societyHeadId = it.id; showError = false },
                                onCreateManualHead = { en, ta, extras, s6 ->
                                    scope.launch {
                                        val created = onCreateManualHead(en, ta, ScheduleId.SCH_2_EC_EXPENSES, extras, s6)
                                        if (created != null) societyHeadId = created.id
                                    }
                                },
                                primarySchedule = ScheduleId.SCH_2_EC_EXPENSES,
                                label = stringResource(R.string.union_split_society_head),
                            )
                        }
                    }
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
                    val amt = Money.parseOrNull(amountText)
                    if (amt == null || amt.isNegative) {
                        showError = true
                        return@Button
                    }
                    if (isSplitOther) {
                        val x = NumericInputNormalizer.tamilToWesternDigits(splitXText).trim().toIntOrNull()
                        val y = NumericInputNormalizer.tamilToWesternDigits(splitYText).trim().toIntOrNull()
                        val mHead = memberHeadId
                        val sHead = societyHeadId
                        if (x == null || y == null || y <= 0 || x !in 0..y || mHead == null || sHead == null) {
                            showError = true
                            return@Button
                        }
                        onSave(
                            UnionLine(
                                id = editing?.id ?: UUID.randomUUID().toString(),
                                yearId = "",
                                section = section,
                                direction = direction,
                                category = category,
                                headId = mHead,
                                amount = amt,
                                splitNumerator = x,
                                splitDenominator = y,
                                memberHeadId = mHead,
                                societyHeadId = sHead,
                            ),
                        )
                    } else {
                        val hid = selectedHeadId
                        if (hid == null) {
                            showError = true
                            return@Button
                        }
                        val customSched = when {
                            isCustomOther -> ScheduleId.valueOf(customSchedName)
                            isPurchaseOther -> ScheduleId.SCH_5_SUNDRY_DEBTORS
                            else -> null
                        }
                        val customCol = when {
                            isCustomOther -> ScheduleColumn.valueOf(customColName)
                            isPurchaseOther -> ScheduleColumn.COL_5B_PAID
                            else -> null
                        }
                        val customTargetHead = if (isCustomOther || isPurchaseOther) hid else null
                        onSave(
                            UnionLine(
                                id = editing?.id ?: UUID.randomUUID().toString(),
                                yearId = "",
                                section = section,
                                direction = direction,
                                category = category,
                                headId = hid,
                                amount = amt,
                                customTargetSchedule = customSched,
                                customTargetHeadId = customTargetHead,
                                customTargetColumn = customCol,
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

private fun defaultScheduleForUnionCategory(cat: UnionLineCategory): ScheduleId = when (cat) {
    UnionLineCategory.DED_PURCHASE_CATTLE_FEED,
    UnionLineCategory.DED_PURCHASE_BY_PRODUCTS,
    UnionLineCategory.DED_PURCHASE_MINERAL_MIXTURE,
    UnionLineCategory.DED_PURCHASE_SEMEN,
    UnionLineCategory.DED_PURCHASE_OTHER,
    UnionLineCategory.DED_DUES_TDS_Q,
    UnionLineCategory.DED_DUES_NLM_INSURANCE,
    UnionLineCategory.DED_DUES_KALAIGNAR_FUND,
    UnionLineCategory.DED_DUES_OTHER,
    UnionLineCategory.DED_SPLIT_ANNA_FUND,
    UnionLineCategory.DED_SPLIT_EX_GRATIA,
    UnionLineCategory.DED_SPLIT_OTHER,
    -> ScheduleId.SCH_5_SUNDRY_DEBTORS

    UnionLineCategory.DED_TRADE_FLAG_DAY,
    UnionLineCategory.DED_TRADE_LN2,
    UnionLineCategory.DED_TRADE_MPCS_INCENTIVE,
    UnionLineCategory.DED_TRADE_OTHER,
    -> ScheduleId.SCH_1_TRADING_EXPENSES

    UnionLineCategory.ADD_BMC_HONORARIUM,
    -> ScheduleId.SCH_4_SUNDRY_CREDITORS

    UnionLineCategory.ADD_OTHER -> ScheduleId.SCH_3_MISC_INCOME
}

private fun defaultColumnForUnionCategory(cat: UnionLineCategory): ScheduleColumn = when (cat) {
    UnionLineCategory.DED_TRADE_OTHER -> ScheduleColumn.COL_A_PAID_OR_RECEIVED
    UnionLineCategory.DED_DUES_OTHER, UnionLineCategory.DED_PURCHASE_OTHER -> ScheduleColumn.COL_5B_PAID
    UnionLineCategory.ADD_OTHER -> ScheduleColumn.COL_A_PAID_OR_RECEIVED
    else -> ScheduleColumn.COL_5B_PAID
}

private fun preferredSystemKeyForUnionCategory(cat: UnionLineCategory): String? = when (cat) {
    UnionLineCategory.DED_PURCHASE_CATTLE_FEED -> SystemHeadKeys.SCH5_CATTLE_FEED
    UnionLineCategory.DED_PURCHASE_BY_PRODUCTS -> SystemHeadKeys.SCH5_BY_PRODUCTS
    UnionLineCategory.DED_PURCHASE_MINERAL_MIXTURE -> SystemHeadKeys.SCH5_MINERAL_MIXTURE
    UnionLineCategory.DED_PURCHASE_SEMEN -> SystemHeadKeys.SCH5_SEMEN
    UnionLineCategory.DED_TRADE_FLAG_DAY -> SystemHeadKeys.SCH1_FLAG_DAY
    UnionLineCategory.DED_TRADE_LN2 -> SystemHeadKeys.SCH1_LN2
    UnionLineCategory.DED_TRADE_MPCS_INCENTIVE -> SystemHeadKeys.SCH1_MPCS_INCENTIVE
    UnionLineCategory.DED_DUES_TDS_Q -> SystemHeadKeys.SCH5_TDS_Q
    UnionLineCategory.DED_DUES_NLM_INSURANCE -> SystemHeadKeys.SCH5_NLM_INSURANCE
    UnionLineCategory.DED_DUES_KALAIGNAR_FUND -> SystemHeadKeys.SCH5_KALAIGNAR_FUND
    UnionLineCategory.DED_SPLIT_ANNA_FUND -> SystemHeadKeys.SCH5_ANNA_FUND_MEMBER
    UnionLineCategory.DED_SPLIT_EX_GRATIA -> SystemHeadKeys.SCH5_EX_GRATIA_MEMBER
    UnionLineCategory.ADD_BMC_HONORARIUM -> SystemHeadKeys.SCH4_BMC_HONORARIUM
    else -> null
}

@Composable
private fun unionCategoryLabel(cat: UnionLineCategory): String = when (cat) {
    UnionLineCategory.DED_PURCHASE_CATTLE_FEED -> stringResource(R.string.union_cat_feed)
    UnionLineCategory.DED_PURCHASE_BY_PRODUCTS -> stringResource(R.string.union_cat_by_products)
    UnionLineCategory.DED_PURCHASE_MINERAL_MIXTURE -> stringResource(R.string.union_cat_mineral_mixture)
    UnionLineCategory.DED_PURCHASE_SEMEN -> stringResource(R.string.union_cat_semen)
    UnionLineCategory.DED_PURCHASE_OTHER -> stringResource(R.string.union_cat_other_purchase)
    UnionLineCategory.DED_TRADE_FLAG_DAY -> stringResource(R.string.union_cat_flag_day)
    UnionLineCategory.DED_TRADE_LN2 -> stringResource(R.string.union_cat_ln2)
    UnionLineCategory.DED_TRADE_MPCS_INCENTIVE -> stringResource(R.string.union_cat_mpcs_incentive)
    UnionLineCategory.DED_TRADE_OTHER -> stringResource(R.string.union_cat_other_trade)
    UnionLineCategory.DED_DUES_TDS_Q -> stringResource(R.string.union_cat_tds_q)
    UnionLineCategory.DED_DUES_NLM_INSURANCE -> stringResource(R.string.union_cat_nlm)
    UnionLineCategory.DED_DUES_KALAIGNAR_FUND -> stringResource(R.string.union_cat_kalaignar)
    UnionLineCategory.DED_DUES_OTHER -> stringResource(R.string.union_cat_other_dues)
    UnionLineCategory.DED_SPLIT_ANNA_FUND -> stringResource(R.string.union_cat_anna_fund)
    UnionLineCategory.DED_SPLIT_EX_GRATIA -> stringResource(R.string.union_cat_ex_gratia)
    UnionLineCategory.DED_SPLIT_OTHER -> stringResource(R.string.union_cat_other_split)
    UnionLineCategory.ADD_BMC_HONORARIUM -> stringResource(R.string.union_cat_bmc_honorarium)
    UnionLineCategory.ADD_OTHER -> stringResource(R.string.union_cat_other_addition)
}

