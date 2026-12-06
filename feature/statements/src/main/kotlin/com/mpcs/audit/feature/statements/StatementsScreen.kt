package com.mpcs.audit.feature.statements

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.AppSettings
import com.mpcs.audit.core.model.domain.AuditResult
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.PriorStatementType
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.StatementLineKeys
import com.mpcs.audit.core.model.domain.StatementLineResult
import com.mpcs.audit.core.model.format.IndianNumberFormatter
import com.mpcs.audit.core.model.types.Money
import com.mpcs.audit.core.ui.R
import com.mpcs.audit.core.ui.components.AuditSectionLoadingContent
import com.mpcs.audit.core.ui.components.AuditWorkspaceScaffold
import com.mpcs.audit.core.ui.components.BilingualLabel
import com.mpcs.audit.core.ui.components.MoneyAmountField
import com.mpcs.audit.core.ui.components.PostingTraceSheet
import com.mpcs.audit.core.ui.components.TamilSafeTextField
import com.mpcs.audit.core.ui.components.TraceDialogPayload
import com.mpcs.audit.core.ui.components.WorkspaceSection
import com.mpcs.audit.core.ui.theme.AuditPalette

private data class PriorEditRequest(
    val statementType: PriorStatementType,
    val lineKey: String,
    val labelEn: String,
    val labelTa: String,
    val headId: String?,
    val currentPrior: Money,
    val isNewItem: Boolean = false,
)

private enum class StatementTab(val labelRes: Int) {
    RC(R.string.glossary_stmt_receipts_and_charges),
    TRADING(R.string.glossary_stmt_trading_account),
    PL(R.string.glossary_stmt_profit_and_loss),
    BALANCE_SHEET(R.string.glossary_stmt_balance_sheet),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatementsScreen(
    yearId: String,
    initialTab: Int = 0,
    appLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateSection: (WorkspaceSection) -> Unit,
    onOpenSettings: () -> Unit,
    onBadgeClick: () -> Unit,
    onExportClick: () -> Unit,
    viewModel: StatementsViewModel = hiltViewModel(),
) {
    LaunchedEffect(yearId) { viewModel.bindYear(yearId) }
    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val settings by viewModel.appSettings.collectAsStateWithLifecycle()

    var selectedTabIndex by rememberSaveable(initialTab) {
        mutableIntStateOf(initialTab.coerceIn(0, StatementTab.entries.lastIndex))
    }
    var tracePayload by remember { mutableStateOf<TraceDialogPayload?>(null) }
    var priorEdit by remember { mutableStateOf<PriorEditRequest?>(null) }

    val state = liveState
    val isLocked = state?.input?.year?.isLocked == true
    val result = state?.result
    val checkStatus = when {
        result?.checkReport?.hasBlockingFailures == true -> CheckStatus.FAIL
        result?.checkReport?.hasWarnings == true -> CheckStatus.WARNING
        else -> CheckStatus.PASS
    }

    fun fmt(money: Money): String = IndianNumberFormatter.formatMoney(
        money = money,
        currencyStyle = settings.currencyStyle,
        negativeStyle = settings.negativeStyle,
        showTamilNumerals = settings.showTamilNumerals,
    )

    AuditWorkspaceScaffold(
        title = stringResource(R.string.sec_statements),
        societyCode = state?.input?.society?.code.orEmpty(),
        yearLabel = state?.input?.year?.label.orEmpty(),
        isYearLocked = state?.input?.year?.isLocked == true,
        appLanguage = appLanguage,
        checkStatus = checkStatus,
        isRecalculating = state?.isRecalculating == true,
        activeSection = WorkspaceSection.STATEMENTS,
        onSelectLanguage = onSelectLanguage,
        onNavigateBack = onNavigateBack,
        onNavigateSection = onNavigateSection,
        onOpenSettings = onOpenSettings,
        onBadgeClick = onBadgeClick,
        onExportClick = onExportClick,
    ) {
        if (state == null || result == null) {
            AuditSectionLoadingContent(section = WorkspaceSection.STATEMENTS)
            return@AuditWorkspaceScaffold
        }

        val config = LocalConfiguration.current
        val isTwoColumn = config.screenWidthDp >= 720 && LocalDensity.current.fontScale < 1.5f
        val currentTab = StatementTab.entries[selectedTabIndex]

        Column(modifier = Modifier.fillMaxSize()) {
            PrimaryScrollableTabRow(
                selectedTabIndex = selectedTabIndex,
                edgePadding = 8.dp,
            ) {
                StatementTab.entries.forEachIndexed { idx, tab ->
                    Tab(
                        selected = selectedTabIndex == idx,
                        onClick = { selectedTabIndex = idx },
                        text = { Text(text = stringResource(tab.labelRes)) },
                    )
                }
            }

            val onLineClick: (StatementLineResult) -> Unit = { line ->
                tracePayload = TraceDialogPayload(
                    titleEn = line.labelEn,
                    titleTa = line.labelTa,
                    totalFormatted = fmt(line.currentAmount),
                    lines = viewModel.resolveTraces(line.tracePostingLineIds),
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "kpi") {
                    StatementKpiBanner(
                        tab = currentTab,
                        result = result,
                        formatter = ::fmt,
                    )
                }

                item(key = "hint") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.stmt_tap_row_trace_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            if (!isLocked) {
                                OutlinedButton(
                                    onClick = {
                                        val defaultType = when (currentTab) {
                                            StatementTab.RC -> PriorStatementType.RC_RECEIPTS
                                            StatementTab.TRADING -> PriorStatementType.TRADING_EXPENDITURE
                                            StatementTab.PL -> PriorStatementType.PL_EXPENDITURE
                                            StatementTab.BALANCE_SHEET -> PriorStatementType.BS_LIABILITIES
                                        }
                                        priorEdit = PriorEditRequest(
                                            statementType = defaultType,
                                            lineKey = "custom_${System.currentTimeMillis()}",
                                            labelEn = "",
                                            labelTa = "",
                                            headId = null,
                                            currentPrior = Money.ZERO,
                                            isNewItem = true,
                                        )
                                    },
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Text(text = stringResource(R.string.stmt_add_prior_item))
                                }
                            }
                        }
                        Text(
                            text = stringResource(R.string.stmt_prior_flow_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                when (currentTab) {
                    StatementTab.RC -> {
                        item(key = "rc_body") {
                            StatementSidesContainer(
                                isTwoColumn = isTwoColumn,
                                leftTitleEn = "Receipts",
                                leftTitleTa = "வரவுகள்",
                                leftLines = result.rcReceipts,
                                leftTotal = result.rcReceiptsTotal,
                                leftPriorTotal = result.rcReceipts.fold(Money.ZERO) { a, l -> a + l.priorAmount },
                                rightTitleEn = "Charges",
                                rightTitleTa = "செலவுகள்",
                                rightLines = result.rcCharges,
                                rightTotal = result.rcChargesTotal,
                                rightPriorTotal = result.rcCharges.fold(Money.ZERO) { a, l -> a + l.priorAmount },
                                appLanguage = appLanguage,
                                formatter = ::fmt,
                                onLineClick = onLineClick,
                                onEditPrior = if (isLocked) null else { isLeft, line ->
                                    priorEdit = PriorEditRequest(
                                        statementType = if (isLeft) PriorStatementType.RC_RECEIPTS else PriorStatementType.RC_CHARGES,
                                        lineKey = line.lineKey,
                                        labelEn = line.labelEn,
                                        labelTa = line.labelTa,
                                        headId = line.headId,
                                        currentPrior = line.priorAmount,
                                    )
                                },
                            )
                        }
                    }

                    StatementTab.TRADING -> {
                        item(key = "tr_body") {
                            StatementSidesContainer(
                                isTwoColumn = isTwoColumn,
                                leftTitleEn = "Expenditure",
                                leftTitleTa = "செலவினம்",
                                leftLines = result.tradingExpenditure,
                                leftTotal = result.tradingTotal,
                                leftPriorTotal = result.tradingExpenditure.fold(Money.ZERO) { a, l -> a + l.priorAmount },
                                rightTitleEn = "Income",
                                rightTitleTa = "வருமானம்",
                                rightLines = result.tradingIncome,
                                rightTotal = result.tradingTotal,
                                rightPriorTotal = result.tradingIncome.fold(Money.ZERO) { a, l -> a + l.priorAmount },
                                appLanguage = appLanguage,
                                formatter = ::fmt,
                                onLineClick = onLineClick,
                                onEditPrior = if (isLocked) null else { isLeft, line ->
                                    priorEdit = PriorEditRequest(
                                        statementType = if (isLeft) PriorStatementType.TRADING_EXPENDITURE else PriorStatementType.TRADING_INCOME,
                                        lineKey = line.lineKey,
                                        labelEn = line.labelEn,
                                        labelTa = line.labelTa,
                                        headId = line.headId,
                                        currentPrior = line.priorAmount,
                                    )
                                },
                            )
                        }
                    }

                    StatementTab.PL -> {
                        item(key = "pl_body") {
                            StatementSidesContainer(
                                isTwoColumn = isTwoColumn,
                                leftTitleEn = "Expenditure",
                                leftTitleTa = "செலவினம்",
                                leftLines = result.plExpenditure,
                                leftTotal = result.plTotal,
                                leftPriorTotal = result.plExpenditure.fold(Money.ZERO) { a, l -> a + l.priorAmount },
                                rightTitleEn = "Income",
                                rightTitleTa = "வருமானம்",
                                rightLines = result.plIncome,
                                rightTotal = result.plTotal,
                                rightPriorTotal = result.plIncome.fold(Money.ZERO) { a, l -> a + l.priorAmount },
                                appLanguage = appLanguage,
                                formatter = ::fmt,
                                onLineClick = onLineClick,
                                onEditPrior = if (isLocked) null else { isLeft, line ->
                                    priorEdit = PriorEditRequest(
                                        statementType = if (isLeft) PriorStatementType.PL_EXPENDITURE else PriorStatementType.PL_INCOME,
                                        lineKey = line.lineKey,
                                        labelEn = line.labelEn,
                                        labelTa = line.labelTa,
                                        headId = line.headId,
                                        currentPrior = line.priorAmount,
                                    )
                                },
                            )
                        }
                    }

                    StatementTab.BALANCE_SHEET -> {
                        item(key = "bs_body") {
                            StatementSidesContainer(
                                isTwoColumn = isTwoColumn,
                                leftTitleEn = "Liabilities",
                                leftTitleTa = "பொறுப்புகள்",
                                leftLines = result.bsLiabilities,
                                leftTotal = result.bsLiabilitiesTotal,
                                leftPriorTotal = result.bsLiabilities.fold(Money.ZERO) { a, l -> a + l.priorAmount },
                                rightTitleEn = "Assets",
                                rightTitleTa = "சொத்துக்கள்",
                                rightLines = result.bsAssets,
                                rightTotal = result.bsAssetsTotal,
                                rightPriorTotal = result.bsAssets.fold(Money.ZERO) { a, l -> a + l.priorAmount },
                                appLanguage = appLanguage,
                                formatter = ::fmt,
                                onLineClick = onLineClick,
                                onEditPrior = if (isLocked) null else { isLeft, line ->
                                    priorEdit = PriorEditRequest(
                                        statementType = if (isLeft) PriorStatementType.BS_LIABILITIES else PriorStatementType.BS_ASSETS,
                                        lineKey = line.lineKey,
                                        labelEn = line.labelEn,
                                        labelTa = line.labelTa,
                                        headId = line.headId,
                                        currentPrior = line.priorAmount,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    tracePayload?.let { payload ->
        PostingTraceSheet(
            payload = payload,
            onDismiss = { tracePayload = null },
            currencyStyle = settings.currencyStyle,
            negativeStyle = settings.negativeStyle,
            showTamilNumerals = settings.showTamilNumerals,
        )
    }

    priorEdit?.let { req ->
        PriorLineEditDialog(
            request = req,
            activeTab = StatementTab.entries[selectedTabIndex],
            onDismiss = { priorEdit = null },
            onSave = { stType, key, en, ta, amt ->
                viewModel.savePriorLine(stType, key, en, ta, amt, req.headId)
                priorEdit = null
            },
        )
    }
}

@Composable
private fun StatementKpiBanner(
    tab: StatementTab,
    result: AuditResult,
    formatter: (Money) -> String,
) {
    val balancedColor = AuditPalette.StatusPassGreen
    val failColor = AuditPalette.StatusFailRed

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (tab) {
                StatementTab.RC -> {
                    val diff = result.rcReceiptsTotal - result.rcChargesTotal
                    val balanced = diff.isZero
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        KpiMetric(stringResource(R.string.glossary_sec_receipts), formatter(result.rcReceiptsTotal))
                        KpiMetric(stringResource(R.string.glossary_sec_charges), formatter(result.rcChargesTotal))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        KpiMetric(stringResource(R.string.stmt_cash_ob_short), formatter(result.dayBookCashOb))
                        KpiMetric(stringResource(R.string.stmt_cash_cb_short), formatter(result.dayBookCashCb))
                        KpiMetric(stringResource(R.string.stmt_bank_cb_short), formatter(result.bankCb))
                    }
                    BalancePill(balanced = balanced, diffText = formatter(diff), okColor = balancedColor, errColor = failColor)
                }

                StatementTab.TRADING -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        KpiMetric(stringResource(R.string.glossary_lbl_total), formatter(result.tradingTotal))
                        if (result.grossLoss.isPositive) {
                            KpiMetric(stringResource(R.string.stmt_gross_loss), formatter(result.grossLoss), failColor)
                        } else {
                            KpiMetric(stringResource(R.string.stmt_gross_profit), formatter(result.grossProfit), balancedColor)
                        }
                    }
                }

                StatementTab.PL -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        KpiMetric(stringResource(R.string.glossary_lbl_total), formatter(result.plTotal))
                        if (result.netLoss.isPositive) {
                            KpiMetric(stringResource(R.string.stmt_net_loss), formatter(result.netLoss), failColor)
                        } else {
                            KpiMetric(stringResource(R.string.stmt_net_profit), formatter(result.netProfit), balancedColor)
                        }
                    }
                }

                StatementTab.BALANCE_SHEET -> {
                    val diff = result.bsLiabilitiesTotal - result.bsAssetsTotal
                    val balanced = diff.isZero
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        KpiMetric(stringResource(R.string.glossary_sec_liabilities), formatter(result.bsLiabilitiesTotal))
                        KpiMetric(stringResource(R.string.glossary_sec_assets), formatter(result.bsAssetsTotal))
                    }
                    BalancePill(balanced = balanced, diffText = formatter(diff), okColor = balancedColor, errColor = failColor)
                }
            }
        }
    }
}

@Composable
private fun KpiMetric(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor,
        )
    }
}

@Composable
private fun BalancePill(
    balanced: Boolean,
    diffText: String,
    okColor: Color,
    errColor: Color,
) {
    Surface(
        color = if (balanced) okColor.copy(alpha = 0.14f) else errColor.copy(alpha = 0.14f),
        shape = MaterialTheme.shapes.small,
    ) {
        Text(
            text = if (balanced) {
                stringResource(R.string.stmt_balanced)
            } else {
                stringResource(R.string.stmt_unbalanced_diff, diffText)
            },
            color = if (balanced) okColor else errColor,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun StatementSidesContainer(
    isTwoColumn: Boolean,
    leftTitleEn: String,
    leftTitleTa: String,
    leftLines: List<StatementLineResult>,
    leftTotal: Money,
    leftPriorTotal: Money,
    rightTitleEn: String,
    rightTitleTa: String,
    rightLines: List<StatementLineResult>,
    rightTotal: Money,
    rightPriorTotal: Money,
    appLanguage: AppLanguage,
    formatter: (Money) -> String,
    onLineClick: (StatementLineResult) -> Unit,
    onEditPrior: ((isLeft: Boolean, StatementLineResult) -> Unit)? = null,
) {
    if (isTwoColumn) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            StatementSideCard(
                titleEn = leftTitleEn,
                titleTa = leftTitleTa,
                lines = leftLines,
                currentTotal = leftTotal,
                priorTotal = leftPriorTotal,
                appLanguage = appLanguage,
                formatter = formatter,
                onLineClick = onLineClick,
                onEditPrior = onEditPrior?.let { cb -> { line -> cb(true, line) } },
                modifier = Modifier.weight(1f),
            )
            StatementSideCard(
                titleEn = rightTitleEn,
                titleTa = rightTitleTa,
                lines = rightLines,
                currentTotal = rightTotal,
                priorTotal = rightPriorTotal,
                appLanguage = appLanguage,
                formatter = formatter,
                onLineClick = onLineClick,
                onEditPrior = onEditPrior?.let { cb -> { line -> cb(false, line) } },
                modifier = Modifier.weight(1f),
            )
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StatementSideCard(
                titleEn = leftTitleEn,
                titleTa = leftTitleTa,
                lines = leftLines,
                currentTotal = leftTotal,
                priorTotal = leftPriorTotal,
                appLanguage = appLanguage,
                formatter = formatter,
                onLineClick = onLineClick,
                onEditPrior = onEditPrior?.let { cb -> { line -> cb(true, line) } },
            )
            StatementSideCard(
                titleEn = rightTitleEn,
                titleTa = rightTitleTa,
                lines = rightLines,
                currentTotal = rightTotal,
                priorTotal = rightPriorTotal,
                appLanguage = appLanguage,
                formatter = formatter,
                onLineClick = onLineClick,
                onEditPrior = onEditPrior?.let { cb -> { line -> cb(false, line) } },
            )
        }
    }
}

@Composable
private fun StatementSideCard(
    titleEn: String,
    titleTa: String,
    lines: List<StatementLineResult>,
    currentTotal: Money,
    priorTotal: Money,
    appLanguage: AppLanguage,
    formatter: (Money) -> String,
    onLineClick: (StatementLineResult) -> Unit,
    onEditPrior: ((StatementLineResult) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Section banner + Dark-Blue repeating table column header matching PDF export styling (#0D3B66)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AuditPalette.TableHeaderBlue)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                BilingualLabel(
                    textEn = titleEn,
                    textTa = titleTa,
                    language = appLanguage,
                    primaryStyle = MaterialTheme.typography.titleMedium,
                    primaryColor = AuditPalette.TableHeaderText,
                    secondaryColor = AuditPalette.TableHeaderText.copy(alpha = 0.85f),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.glossary_col_particulars),
                        color = AuditPalette.TableHeaderText,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1.4f),
                    )
                    Text(
                        text = stringResource(R.string.stmt_current_col_short),
                        color = AuditPalette.TableHeaderText,
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stringResource(R.string.stmt_prior_col_short),
                        color = AuditPalette.TableHeaderText,
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            lines.forEachIndexed { idx, line ->
                val stripeColor = if (idx % 2 == 1) AuditPalette.SkyTint.copy(alpha = 0.42f) else Color.Transparent
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(stripeColor)
                        .clickable { onLineClick(line) }
                        .defaultMinSize(minHeight = 48.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BilingualLabel(
                        textEn = line.labelEn,
                        textTa = line.labelTa,
                        language = appLanguage,
                        primaryStyle = MaterialTheme.typography.bodyMedium,
                        secondaryStyle = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1.4f),
                    )
                    Text(
                        text = formatter(line.currentAmount),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f),
                    )
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = formatter(line.priorAmount),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (onEditPrior != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            modifier = if (onEditPrior != null) Modifier.clickable { onEditPrior(line) }.padding(horizontal = 4.dp, vertical = 4.dp) else Modifier,
                        )
                        if (onEditPrior != null) {
                            IconButton(onClick = { onEditPrior(line) }) {
                                Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit_prior_line), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            }

            // Total row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.glossary_lbl_total),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1.4f),
                )
                Text(
                    text = formatter(currentTotal),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = formatter(priorTotal),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PriorLineEditDialog(
    request: PriorEditRequest,
    activeTab: StatementTab,
    onDismiss: () -> Unit,
    onSave: (PriorStatementType, String, String, String, Money) -> Unit,
) {
    val tabTypes = when (activeTab) {
        StatementTab.RC -> listOf(PriorStatementType.RC_RECEIPTS, PriorStatementType.RC_CHARGES)
        StatementTab.TRADING -> listOf(PriorStatementType.TRADING_EXPENDITURE, PriorStatementType.TRADING_INCOME)
        StatementTab.PL -> listOf(PriorStatementType.PL_EXPENDITURE, PriorStatementType.PL_INCOME)
        StatementTab.BALANCE_SHEET -> listOf(PriorStatementType.BS_LIABILITIES, PriorStatementType.BS_ASSETS)
    }
    var selectedType by remember(request) { mutableStateOf(request.statementType) }
    var labelEn by remember(request) { mutableStateOf(request.labelEn) }
    var labelTa by remember(request) { mutableStateOf(request.labelTa) }
    var amtText by remember(request) {
        mutableStateOf(if (request.currentPrior.isZero) "" else request.currentPrior.toBigDecimal().toPlainString())
    }
    var lineKey by remember(request) { mutableStateOf(request.lineKey) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.stmt_enter_prior_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (request.isNewItem) {
                    var typeExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(expanded = typeExpanded, onExpandedChange = { typeExpanded = !typeExpanded }) {
                        OutlinedTextField(
                            value = selectedType.name,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(text = stringResource(R.string.stmt_prior_side_label)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(typeExpanded) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
                        )
                        ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                            tabTypes.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text(text = t.name) },
                                    onClick = { selectedType = t; typeExpanded = false },
                                )
                            }
                        }
                    }
                    TamilSafeTextField(
                        value = labelEn,
                        onValueChange = { labelEn = it },
                        label = stringResource(R.string.stmt_prior_item_name_en),
                    )
                    TamilSafeTextField(
                        value = labelTa,
                        onValueChange = { labelTa = it },
                        label = stringResource(R.string.stmt_prior_item_name_ta),
                    )
                } else {
                    Text(
                        text = "${request.labelEn} (${request.labelTa})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                MoneyAmountField(
                    rawText = amtText,
                    onRawTextChange = { amtText = it; showError = false },
                    label = stringResource(R.string.stmt_prior_amount_label),
                    isError = showError,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = Money.parseOrNull(amtText.ifBlank { "0" })
                    if (parsed == null || (request.isNewItem && labelEn.isBlank())) {
                        showError = true
                    } else {
                        onSave(selectedType, lineKey, labelEn, labelTa, parsed)
                    }
                },
            ) {
                Text(text = stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.cancel))
            }
        },
    )
}
