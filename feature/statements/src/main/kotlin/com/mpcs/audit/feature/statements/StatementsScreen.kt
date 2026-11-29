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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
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
import com.mpcs.audit.core.model.domain.StatementLineResult
import com.mpcs.audit.core.model.format.IndianNumberFormatter
import com.mpcs.audit.core.model.types.Money
import com.mpcs.audit.core.ui.R
import com.mpcs.audit.core.ui.components.AuditSectionLoadingContent
import com.mpcs.audit.core.ui.components.AuditWorkspaceScaffold
import com.mpcs.audit.core.ui.components.BilingualLabel
import com.mpcs.audit.core.ui.components.PostingTraceSheet
import com.mpcs.audit.core.ui.components.TraceDialogPayload
import com.mpcs.audit.core.ui.components.WorkspaceSection
import com.mpcs.audit.core.ui.theme.AuditPalette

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

    val state = liveState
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
                    Text(
                        text = stringResource(R.string.stmt_tap_row_trace_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
                    Text(
                        text = formatter(line.priorAmount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f),
                    )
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
