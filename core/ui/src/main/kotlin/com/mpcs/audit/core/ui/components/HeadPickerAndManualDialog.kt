package com.mpcs.audit.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mpcs.audit.core.model.bilingual.HeadSearchMatcher
import com.mpcs.audit.core.model.domain.Head
import com.mpcs.audit.core.model.domain.Sch6HeadType
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.ui.R
import com.mpcs.audit.core.ui.locale.LocalAppLanguage
import com.mpcs.audit.core.ui.theme.AuditPalette

/**
 * Clickable head selector field opening a searchable bilingual picker sheet that supports
 * Tamil, English, and Tanglish queries, preserves logical [Head.sortOrder], and always ends
 * with "Others – add manually" (Section 3 & 3A.3).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeadPickerField(
    heads: List<Head>,
    selectedHeadId: String?,
    onSelectHead: (Head) -> Unit,
    onCreateManualHead: (
        nameEn: String,
        nameTa: String,
        extraSchedules: List<ScheduleId>,
        sch6Type: Sch6HeadType?,
    ) -> Unit,
    primarySchedule: ScheduleId,
    availableExtraSchedules: List<ScheduleId> = emptyList(),
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.select_head_label),
    enabled: Boolean = true,
) {
    var showSheet by rememberSaveable { mutableStateOf(false) }
    var showAddManualDialog by rememberSaveable { mutableStateOf(false) }
    val selectedHead = remember(heads, selectedHeadId) {
        heads.firstOrNull { it.id == selectedHeadId }
    }

    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(enabled = enabled) { showSheet = true },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(2.dp))
                if (selectedHead != null) {
                    BilingualLabel(
                        textEn = selectedHead.nameEn,
                        textTa = selectedHead.nameTa,
                        language = LocalAppLanguage.current,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.select_head_label),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
    }

    if (showSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var searchQuery by rememberSaveable { mutableStateOf("") }
        val filteredHeads = remember(heads, searchQuery) {
            heads
                .sortedBy { it.sortOrder }
                .filter { h ->
                    HeadSearchMatcher.matchesQuery(searchQuery, h.nameEn, h.nameTa, h.aliases)
                }
        }

        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(text = stringResource(R.string.search_heads_hint)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                ) {
                    items(filteredHeads, key = { it.id }) { head ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .clickable {
                                    onSelectHead(head)
                                    showSheet = false
                                }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                        ) {
                            BilingualLabel(
                                textEn = head.nameEn,
                                textTa = head.nameTa,
                                language = LocalAppLanguage.current,
                            )
                        }
                        HorizontalDivider()
                    }
                    // Every head dropdown MUST end with "Others – add manually" (Section 3)
                    item(key = "others_add_manually") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .clickable {
                                    showSheet = false
                                    showAddManualDialog = true
                                }
                                .padding(vertical = 12.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.glossary_lbl_others_add_manually),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showAddManualDialog) {
        AddManualHeadDialog(
            primarySchedule = primarySchedule,
            availableExtraSchedules = availableExtraSchedules,
            onDismiss = { showAddManualDialog = false },
            onSave = { en, ta, extras, sch6Type ->
                onCreateManualHead(en, ta, extras, sch6Type)
                showAddManualDialog = false
            },
        )
    }
}

@Composable
fun AddManualHeadDialog(
    primarySchedule: ScheduleId,
    availableExtraSchedules: List<ScheduleId>,
    onDismiss: () -> Unit,
    onSave: (
        nameEn: String,
        nameTa: String,
        extraSchedules: List<ScheduleId>,
        sch6Type: Sch6HeadType?,
    ) -> Unit,
) {
    var nameEn by rememberSaveable { mutableStateOf("") }
    var nameTa by rememberSaveable { mutableStateOf("") }
    var selectedExtras by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var sch6Type by rememberSaveable { mutableStateOf(Sch6HeadType.PAYABLE) }
    var showRequiredError by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.add_manual_head_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TamilSafeTextField(
                    value = nameEn,
                    onValueChange = { nameEn = it; showRequiredError = false },
                    label = stringResource(R.string.head_name_en),
                    isError = showRequiredError && nameEn.isBlank() && nameTa.isBlank(),
                )
                TamilSafeTextField(
                    value = nameTa,
                    onValueChange = { nameTa = it; showRequiredError = false },
                    label = stringResource(R.string.head_name_ta),
                    isError = showRequiredError && nameEn.isBlank() && nameTa.isBlank(),
                    supportingText = if (showRequiredError && nameEn.isBlank() && nameTa.isBlank()) {
                        stringResource(R.string.error_required_field)
                    } else null,
                )
                // Optional explicit user-confirmed transliteration suggestion (Section 3A.3)
                if (nameTa.isNotBlank() && nameEn.isBlank()) {
                    TextButton(
                        onClick = {
                            nameEn = HeadSearchMatcher.toPhoneticTanglish(nameTa)
                                .replaceFirstChar { it.uppercase() }
                        },
                    ) {
                        Icon(Icons.Default.Translate, contentDescription = null)
                        Text(text = stringResource(R.string.suggest_tamil_translit))
                    }
                }
                if (nameEn.isBlank() xor nameTa.isBlank()) {
                    Text(
                        text = stringResource(R.string.missing_translation_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = AuditPalette.StatusWarnAmber,
                    )
                }

                if (availableExtraSchedules.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.target_schedules_label),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    availableExtraSchedules.forEach { sched ->
                        val checked = sched.name in selectedExtras
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedExtras = if (checked) {
                                        selectedExtras - sched.name
                                    } else {
                                        selectedExtras + sched.name
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedExtras = if (isChecked) {
                                        selectedExtras + sched.name
                                    } else {
                                        selectedExtras - sched.name
                                    }
                                },
                            )
                            Text(text = stringResource(scheduleLabelRes(sched)))
                        }
                    }
                }

                if (primarySchedule == ScheduleId.SCH_6_NET_PROFIT_SHARE ||
                    ScheduleId.SCH_6_NET_PROFIT_SHARE.name in selectedExtras
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Sch6HeadType.entries.forEach { t ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = sch6Type == t, onClick = { sch6Type = t })
                                @Suppress("HardcodedText")
                                Text(text = t.name)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (nameEn.isBlank() && nameTa.isBlank()) {
                        showRequiredError = true
                    } else {
                        onSave(
                            nameEn,
                            nameTa,
                            selectedExtras.map(ScheduleId::valueOf),
                            if (primarySchedule == ScheduleId.SCH_6_NET_PROFIT_SHARE) sch6Type else null,
                        )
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

fun scheduleLabelRes(schedule: ScheduleId): Int = when (schedule) {
    ScheduleId.SCH_1_TRADING_EXPENSES -> R.string.glossary_sch_1_title
    ScheduleId.SCH_2_EC_EXPENSES -> R.string.glossary_sch_2_title
    ScheduleId.SCH_3_MISC_INCOME -> R.string.glossary_sch_3_title
    ScheduleId.SCH_4_SUNDRY_CREDITORS -> R.string.glossary_sch_4_title
    ScheduleId.SCH_5_SUNDRY_DEBTORS -> R.string.glossary_sch_5_title
    ScheduleId.SCH_6_NET_PROFIT_SHARE -> R.string.glossary_sch_6_title
    ScheduleId.SCH_7_RESERVES_FUNDS -> R.string.glossary_sch_7_title
    ScheduleId.SCH_8_FIXED_DEPOSITS -> R.string.glossary_sch_8_title
    ScheduleId.SCH_9_NON_STATUTORY_RESERVES -> R.string.glossary_sch_9_title
    ScheduleId.SHARE_CAPITAL -> R.string.glossary_head_share_capital
    ScheduleId.FIXED_ASSETS -> R.string.glossary_line_fixed_assets_net
    ScheduleId.FURNITURES -> R.string.glossary_sch_furnitures
    ScheduleId.SHARE_INVESTMENTS -> R.string.glossary_sch_share_investments
    ScheduleId.BANK_ACCOUNT -> R.string.glossary_sch_bank_account
    ScheduleId.MILK_PURCHASE -> R.string.milk_tab_purchases
    ScheduleId.MILK_SALE -> R.string.milk_tab_sales
    ScheduleId.STOCK_ITEM -> R.string.opening_stock_section
}

