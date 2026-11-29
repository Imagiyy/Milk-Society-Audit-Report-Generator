package com.mpcs.audit.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mpcs.audit.core.model.domain.PostingLine
import com.mpcs.audit.core.model.format.CurrencyStyle
import com.mpcs.audit.core.model.format.IndianNumberFormatter
import com.mpcs.audit.core.model.format.NegativeStyle
import com.mpcs.audit.core.ui.R
import com.mpcs.audit.core.ui.locale.LocalAppLanguage

data class TraceDialogPayload(
    val titleEn: String,
    val titleTa: String,
    val totalFormatted: String,
    val lines: List<PostingLine>,
)

/**
 * Drill-down sheet shown whenever any computed figure is tapped ("How calculated", Section 6).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostingTraceSheet(
    payload: TraceDialogPayload,
    onDismiss: () -> Unit,
    currencyStyle: CurrencyStyle = CurrencyStyle.SYMBOL,
    negativeStyle: NegativeStyle = NegativeStyle.BRACKETS,
    showTamilNumerals: Boolean = false,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.how_calculated_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BilingualLabel(
                    textEn = payload.titleEn,
                    textTa = payload.titleTa,
                    language = LocalAppLanguage.current,
                    primaryStyle = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = payload.totalFormatted,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider()
            if (payload.lines.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_posting_traces),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                ) {
                    items(payload.lines, key = { it.id }) { line ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                BilingualLabel(
                                    textEn = line.sourceDescriptionEn,
                                    textTa = line.sourceDescriptionTa,
                                    language = LocalAppLanguage.current,
                                )
                                @Suppress("HardcodedText")
                                Text(
                                    text = "${line.sourceScreen.name} · ${line.ruleId}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = IndianNumberFormatter.formatMoney(
                                    line.signedAmount,
                                    currencyStyle = currencyStyle,
                                    negativeStyle = negativeStyle,
                                    showTamilNumerals = showTamilNumerals,
                                ),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.End,
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.close))
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

