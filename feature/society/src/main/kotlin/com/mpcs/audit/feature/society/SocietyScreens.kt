package com.mpcs.audit.feature.society

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget
import com.mpcs.audit.core.model.assumptions.Sch6BaseProfitMode
import com.mpcs.audit.core.model.assumptions.Sch6PercentRoundingMode
import com.mpcs.audit.core.model.assumptions.UnionPendingPostingMode
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.AuditYear
import com.mpcs.audit.core.model.domain.AuditYearStatus
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.Society
import com.mpcs.audit.core.model.format.CurrencyStyle
import com.mpcs.audit.core.model.format.NegativeStyle
import com.mpcs.audit.core.model.glossary.GeneratedGlossary
import com.mpcs.audit.core.ui.R
import com.mpcs.audit.core.ui.components.AuditWorkspaceScaffold
import com.mpcs.audit.core.ui.components.BilingualLabel
import com.mpcs.audit.core.ui.components.PersistentAuditFooter
import com.mpcs.audit.core.ui.components.TamilSafeTextField
import com.mpcs.audit.core.ui.components.TopBarLanguageToggle
import com.mpcs.audit.core.ui.components.WorkspaceSection
import com.mpcs.audit.core.ui.locale.LocalAppLanguage
import com.mpcs.audit.core.ui.theme.AuditPalette
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SocietyListScreen(
    onOpenSociety: (String) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: SocietyListViewModel = hiltViewModel(),
) {
    val societies by viewModel.societies.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showDialog by remember { mutableStateOf(false) }
    var editingSociety by remember { mutableStateOf<Society?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.importMsar { context.contentResolver.openInputStream(uri) }
        }
    }

    val undoLabel = stringResource(R.string.undo)
    val deletedMsgTemplate = stringResource(R.string.deleted_society_msg)
    val restoreOkMsg = stringResource(R.string.restore_success)
    val backupFailTemplate = stringResource(R.string.backup_failed)

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is SocietyUiEvent.SocietyDeleted -> {
                    val res = snackbarHostState.showSnackbar(
                        message = String.format(deletedMsgTemplate, event.societyCode),
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Short,
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.undoDeleteSociety()
                    }
                }
                is SocietyUiEvent.ImportedYear -> {
                    snackbarHostState.showSnackbar(restoreOkMsg)
                    onOpenSociety(event.societyId)
                }
                is SocietyUiEvent.BackupResult -> {
                    if (!event.success) {
                        snackbarHostState.showSnackbar(String.format(backupFailTemplate, event.detail.orEmpty()))
                    }
                }
                is SocietyUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    if (!settings.hasCompletedLanguageOnboarding) {
        LanguageOnboardingDialog(
            currentLanguage = settings.appLanguage,
            onConfirm = { chosen -> viewModel.selectLanguage(chosen, markOnboarded = true) },
        )
    }

    val isCompactPhone = LocalConfiguration.current.screenWidthDp < 600

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.societies_title),
                            maxLines = 2,
                        )
                    },
                    actions = {
                        if (!isCompactPhone) {
                            TopBarLanguageToggle(
                                current = settings.appLanguage,
                                onSelect = { viewModel.selectLanguage(it) },
                            )
                        }
                        IconButton(onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }) {
                            Icon(Icons.Default.FileUpload, contentDescription = stringResource(R.string.backup_restore_msar))
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings_title))
                        }
                    },
                )
                if (isCompactPhone) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TopBarLanguageToggle(
                            current = settings.appLanguage,
                            onSelect = { viewModel.selectLanguage(it) },
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingSociety = null
                    showDialog = true
                },
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_society))
            }
        },
    ) { padding ->
        if (societies.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(text = stringResource(R.string.empty_societies_title), style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.empty_societies_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(societies, key = { it.id }) { society ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenSociety(society.id) },
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = society.code,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                BilingualLabel(
                                    textEn = society.nameEn,
                                    textTa = society.nameTa,
                                    language = LocalAppLanguage.current,
                                )
                            }
                            IconButton(
                                onClick = {
                                    editingSociety = society
                                    showDialog = true
                                },
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit_society))
                            }
                            IconButton(onClick = { viewModel.deleteSociety(society.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete_society))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        SocietyFormDialog(
            initial = editingSociety,
            onDismiss = { showDialog = false },
            onSave = { code, en, ta, onError ->
                scope.launch {
                    val err = viewModel.saveSociety(editingSociety?.id, code, en, ta)
                    if (err == null) {
                        showDialog = false
                    } else {
                        onError(err)
                    }
                }
            },
        )
    }
}

@Composable
private fun LanguageOnboardingDialog(
    currentLanguage: AppLanguage,
    onConfirm: (AppLanguage) -> Unit,
) {
    var selected by remember(currentLanguage) { mutableStateOf(currentLanguage) }
    AlertDialog(
        onDismissRequest = {},
        title = { Text(text = stringResource(R.string.choose_language_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = stringResource(R.string.choose_language_subtitle))
                val choices = listOf(
                    AppLanguage.TA to R.string.lang_tamil,
                    AppLanguage.EN to R.string.lang_english,
                    AppLanguage.BILINGUAL to R.string.lang_bilingual,
                )
                choices.forEach { (lang, labelRes) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { selected = lang },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selected == lang, onClick = { selected = lang })
                        Text(text = stringResource(labelRes))
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selected) }) {
                Text(text = stringResource(R.string.continue_label))
            }
        },
    )
}

@Composable
private fun SocietyFormDialog(
    initial: Society?,
    onDismiss: () -> Unit,
    onSave: (code: String, nameEn: String, nameTa: String, onError: (SocietyFormError) -> Unit) -> Unit,
) {
    var code by remember(initial) { mutableStateOf(initial?.code.orEmpty()) }
    var nameEn by remember(initial) { mutableStateOf(initial?.nameEn.orEmpty()) }
    var nameTa by remember(initial) { mutableStateOf(initial?.nameTa.orEmpty()) }
    var error by remember { mutableStateOf<SocietyFormError?>(null) }

    val requiredMsg = stringResource(R.string.error_required_field)
    val dupMsg = stringResource(R.string.error_duplicate_code)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(if (initial == null) R.string.add_society else R.string.edit_society))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TamilSafeTextField(
                    value = code,
                    onValueChange = { code = it; error = null },
                    label = stringResource(R.string.society_code),
                    isError = error != null && (code.isBlank() || error == SocietyFormError.DUPLICATE_CODE),
                    supportingText = when (error) {
                        SocietyFormError.DUPLICATE_CODE -> dupMsg
                        SocietyFormError.REQUIRED -> if (code.isBlank()) requiredMsg else null
                        null -> null
                    },
                )
                TamilSafeTextField(
                    value = nameEn,
                    onValueChange = { nameEn = it; error = null },
                    label = stringResource(R.string.society_name_en),
                    isError = error == SocietyFormError.REQUIRED && nameEn.isBlank() && nameTa.isBlank(),
                )
                TamilSafeTextField(
                    value = nameTa,
                    onValueChange = { nameTa = it; error = null },
                    label = stringResource(R.string.society_name_ta),
                    isError = error == SocietyFormError.REQUIRED && nameEn.isBlank() && nameTa.isBlank(),
                    supportingText = if (error == SocietyFormError.REQUIRED && nameEn.isBlank() && nameTa.isBlank()) requiredMsg else null,
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(code, nameEn, nameTa) { error = it } }) {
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun YearListScreen(
    societyId: String,
    appLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onBack: () -> Unit,
    onOpenYearWorkspace: (yearId: String, yearLabel: String) -> Unit,
    onOpenYearSettings: (String) -> Unit,
    viewModel: YearListViewModel = hiltViewModel(),
) {
    LaunchedEffect(societyId) {
        viewModel.bindSociety(societyId)
    }

    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showAddDialog by remember { mutableStateOf(false) }
    var pendingReopenYear by remember { mutableStateOf<AuditYear?>(null) }
    var pendingExportYearId by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        val yearId = pendingExportYearId
        pendingExportYearId = null
        if (uri != null && yearId != null) {
            viewModel.exportYearMsar(yearId) { context.contentResolver.openOutputStream(uri) }
        }
    }

    val backupSuccess = stringResource(R.string.backup_success)
    val backupFail = stringResource(R.string.backup_failed)
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            if (event is SocietyUiEvent.BackupResult) {
                snackbarHostState.showSnackbar(
                    if (event.success) backupSuccess else String.format(backupFail, event.detail.orEmpty()),
                )
            }
        }
    }

    val isCompactPhone = LocalConfiguration.current.screenWidthDp < 600

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cancel))
                        }
                    },
                    title = {
                        Column {
                            Text(text = state.society?.code ?: stringResource(R.string.audit_years_title))
                            state.society?.let {
                                BilingualLabel(
                                    textEn = it.nameEn,
                                    textTa = it.nameTa,
                                    language = appLanguage,
                                    primaryStyle = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    },
                    actions = {
                        if (!isCompactPhone) {
                            TopBarLanguageToggle(current = appLanguage, onSelect = onSelectLanguage)
                        }
                    },
                )
                if (isCompactPhone) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TopBarLanguageToggle(current = appLanguage, onSelect = onSelectLanguage)
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_audit_year))
            }
        },
    ) { padding ->
        if (state.years.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.empty_years_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.years, key = { it.id }) { year ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenYearWorkspace(year.id, year.label) },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(text = year.label, style = MaterialTheme.typography.titleMedium)
                                    @Suppress("HardcodedText")
                                    Text(
                                        text = "${year.startDateIso} → ${year.endDateIso}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = stringResource(
                                        if (year.status == AuditYearStatus.CLOSED) R.string.status_closed else R.string.status_draft,
                                    ),
                                    color = if (year.status == AuditYearStatus.CLOSED) {
                                        AuditPalette.StatusPassGreen
                                    } else {
                                        AuditPalette.StatusWarnAmber
                                    },
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                itemVerticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(onClick = { onOpenYearWorkspace(year.id, year.label) }) {
                                    Text(text = stringResource(R.string.open_dashboard))
                                }
                                OutlinedButton(onClick = {
                                    val socCode = state.society?.code?.replace(" ", "_") ?: "society"
                                    pendingExportYearId = year.id
                                    exportLauncher.launch("${socCode}_${year.label}.msar")
                                }) {
                                    Icon(Icons.Default.FileDownload, contentDescription = null)
                                    Text(text = stringResource(R.string.backup_export_msar))
                                }
                                IconButton(onClick = { onOpenYearSettings(year.id) }) {
                                    Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.assumptions_title))
                                }
                                IconButton(onClick = {
                                    if (year.status == AuditYearStatus.CLOSED) {
                                        pendingReopenYear = year
                                    } else {
                                        viewModel.setYearStatus(year.id, AuditYearStatus.CLOSED)
                                    }
                                }) {
                                    Icon(
                                        imageVector = if (year.status == AuditYearStatus.CLOSED) Icons.Default.Lock else Icons.Default.LockOpen,
                                        contentDescription = stringResource(
                                            if (year.status == AuditYearStatus.CLOSED) R.string.reopen_year else R.string.close_year,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        val (defLabel, defStart, defEnd) = remember { viewModel.defaultYearSuggestion() }
        AddYearDialog(
            defaultLabel = defLabel,
            defaultStart = defStart,
            defaultEnd = defEnd,
            previousYears = state.years,
            onDismiss = { showAddDialog = false },
            onSave = { label, start, end, prevId, onErr ->
                scope.launch {
                    val err = viewModel.createYear(societyId, label, start, end, prevId)
                    if (err == null) showAddDialog = false else onErr(err)
                }
            },
        )
    }

    pendingReopenYear?.let { year ->
        AlertDialog(
            onDismissRequest = { pendingReopenYear = null },
            title = { Text(text = stringResource(R.string.confirm_reopen_title)) },
            text = { Text(text = stringResource(R.string.confirm_reopen_body)) },
            confirmButton = {
                Button(onClick = {
                    viewModel.setYearStatus(year.id, AuditYearStatus.DRAFT)
                    pendingReopenYear = null
                }) {
                    Text(text = stringResource(R.string.reopen_year))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingReopenYear = null }) {
                    Text(text = stringResource(R.string.cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddYearDialog(
    defaultLabel: String,
    defaultStart: String,
    defaultEnd: String,
    previousYears: List<AuditYear>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String?, (YearFormError) -> Unit) -> Unit,
) {
    var label by remember { mutableStateOf(defaultLabel) }
    var startDate by remember { mutableStateOf(defaultStart) }
    var endDate by remember { mutableStateOf(defaultEnd) }
    var selectedPrevId by remember { mutableStateOf(previousYears.firstOrNull()?.id) }
    var expanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<YearFormError?>(null) }

    val reqMsg = stringResource(R.string.error_required_field)
    val dupMsg = stringResource(R.string.error_duplicate_year)
    val dateMsg = stringResource(R.string.error_invalid_date)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.add_audit_year)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TamilSafeTextField(
                    value = label,
                    onValueChange = { label = it; error = null },
                    label = stringResource(R.string.year_label),
                    isError = error == YearFormError.REQUIRED || error == YearFormError.DUPLICATE_YEAR,
                    supportingText = when (error) {
                        YearFormError.REQUIRED -> reqMsg
                        YearFormError.DUPLICATE_YEAR -> dupMsg
                        else -> null
                    },
                )
                TamilSafeTextField(
                    value = startDate,
                    onValueChange = { startDate = it; error = null },
                    label = stringResource(R.string.start_date),
                    isError = error == YearFormError.INVALID_DATE,
                )
                TamilSafeTextField(
                    value = endDate,
                    onValueChange = { endDate = it; error = null },
                    label = stringResource(R.string.end_date),
                    isError = error == YearFormError.INVALID_DATE,
                    supportingText = if (error == YearFormError.INVALID_DATE) dateMsg else null,
                )
                if (previousYears.isNotEmpty()) {
                    val manualText = stringResource(R.string.manual_opening_mode)
                    val selectedLabel = previousYears.firstOrNull { it.id == selectedPrevId }?.let {
                        stringResource(R.string.carry_forward_from_prev, it.label)
                    } ?: manualText

                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = { expanded = !expanded },
                    ) {
                        OutlinedTextField(
                            value = selectedLabel,
                            onValueChange = {},
                            readOnly = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                        )
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            previousYears.forEach { prev ->
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.carry_forward_from_prev, prev.label)) },
                                    onClick = {
                                        selectedPrevId = prev.id
                                        expanded = false
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(text = manualText) },
                                onClick = {
                                    selectedPrevId = null
                                    expanded = false
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(label, startDate, endDate, selectedPrevId) { error = it } }) {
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

@Composable
fun YearWorkspaceScreen(
    yearId: String,
    societyCode: String,
    yearLabel: String,
    appLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onBack: () -> Unit,
    onOpenSection: (WorkspaceSection) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: YearWorkspaceViewModel = hiltViewModel(),
) {
    LaunchedEffect(yearId) { viewModel.bindYear(yearId) }
    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val result = liveState?.result
    val checkStatus = when {
        result == null -> CheckStatus.WARNING
        result.checkReport.hasBlockingFailures -> CheckStatus.FAIL
        result.checkReport.hasWarnings -> CheckStatus.WARNING
        else -> CheckStatus.PASS
    }
    val activeSections = remember {
        setOf(
            WorkspaceSection.OPENING,
            WorkspaceSection.MILK,
            WorkspaceSection.DAYBOOK,
            WorkspaceSection.BANK,
        )
    }

    AuditWorkspaceScaffold(
        title = "$societyCode · $yearLabel",
        societyCode = societyCode,
        yearLabel = yearLabel,
        isYearLocked = liveState?.input?.year?.isLocked == true,
        appLanguage = appLanguage,
        checkStatus = checkStatus,
        isRecalculating = liveState?.isRecalculating == true,
        activeSection = null,
        onSelectLanguage = onSelectLanguage,
        onNavigateBack = onBack,
        onNavigateSection = { if (it in activeSections) onOpenSection(it) },
        onOpenSettings = onOpenSettings,
        onBadgeClick = {},
        onExportClick = {},
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(WorkspaceSection.entries, key = { it.name }) { section ->
                val enabled = section in activeSections
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = enabled) { onOpenSection(section) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (enabled) {
                            MaterialTheme.colorScheme.surface
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        },
                    ),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(section.titleRes),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (!enabled) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.phase3b_pending_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAndAssumptionsScreen(
    yearId: String?,
    onBack: () -> Unit,
    onOpenGlossaryReview: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    LaunchedEffect(yearId) {
        viewModel.bindYear(yearId)
    }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeYear by viewModel.activeYear.collectAsStateWithLifecycle()
    val assumptions: AccountingAssumptions = activeYear?.assumptions ?: settings.defaultAssumptions
    val locked = activeYear?.isLocked == true

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cancel))
                    }
                },
                title = { Text(text = stringResource(R.string.settings_title)) },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(text = stringResource(R.string.app_language_label), style = MaterialTheme.typography.titleMedium)
                listOf(
                    AppLanguage.TA to R.string.lang_tamil,
                    AppLanguage.EN to R.string.lang_english,
                    AppLanguage.BILINGUAL to R.string.lang_bilingual,
                ).forEach { (lang, res) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.updateSettings { it.copy(appLanguage = lang) } },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = settings.appLanguage == lang,
                            onClick = { viewModel.updateSettings { it.copy(appLanguage = lang) } },
                        )
                        Text(text = stringResource(res))
                    }
                }
            }

            item {
                Text(text = stringResource(R.string.report_language_label), style = MaterialTheme.typography.titleMedium)
                listOf(
                    AppLanguage.TA to R.string.lang_tamil,
                    AppLanguage.EN to R.string.lang_english,
                    AppLanguage.BILINGUAL to R.string.lang_bilingual,
                ).forEach { (lang, res) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.updateSettings { it.copy(reportLanguage = lang) } },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = settings.reportLanguage == lang,
                            onClick = { viewModel.updateSettings { it.copy(reportLanguage = lang) } },
                        )
                        Text(text = stringResource(res))
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = stringResource(R.string.show_tamil_numerals_label))
                    Switch(
                        checked = settings.showTamilNumerals,
                        onCheckedChange = { v -> viewModel.updateSettings { it.copy(showTamilNumerals = v) } },
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = stringResource(R.string.currency_style_label), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(
                        CurrencyStyle.SYMBOL to R.string.currency_symbol_option,
                        CurrencyStyle.TEXT to R.string.currency_text_option,
                    ).forEach { (style, res) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = settings.currencyStyle == style,
                                onClick = { viewModel.updateSettings { it.copy(currencyStyle = style) } },
                            )
                            Text(text = stringResource(res))
                        }
                    }
                }
                Text(text = stringResource(R.string.negative_style_label), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(
                        NegativeStyle.BRACKETS to R.string.negative_brackets_option,
                        NegativeStyle.MINUS to R.string.negative_minus_option,
                    ).forEach { (style, res) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = settings.negativeStyle == style,
                                onClick = { viewModel.updateSettings { it.copy(negativeStyle = style) } },
                            )
                            Text(text = stringResource(res))
                        }
                    }
                }
            }

            item {
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = stringResource(R.string.assumptions_title), style = MaterialTheme.typography.titleMedium)
                if (locked) {
                    Text(
                        text = stringResource(R.string.assumptions_locked_notice),
                        color = AuditPalette.StatusFailRed,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(text = stringResource(R.string.assumption_union_pending_label), style = MaterialTheme.typography.labelLarge)
                listOf(
                    UnionPendingPostingMode.NET_SETTLED_MINUS_PENDING to R.string.assumption_union_net_settled,
                    UnionPendingPostingMode.MEMO_ONLY_NO_POSTING to R.string.assumption_union_memo_only,
                ).forEach { (mode, res) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = assumptions.unionPendingSectionPostingMode == mode,
                            enabled = !locked,
                            onClick = { viewModel.updateAssumptions(assumptions.copy(unionPendingSectionPostingMode = mode)) },
                        )
                        Text(text = stringResource(res))
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(text = stringResource(R.string.assumption_sch6_rounding_label), style = MaterialTheme.typography.labelLarge)
                listOf(
                    Sch6PercentRoundingMode.EACH_HALF_UP_EXACT to R.string.assumption_sch6_round_each,
                    Sch6PercentRoundingMode.PUSH_RESIDUAL_WHEN_100_PCT to R.string.assumption_sch6_push_residual,
                ).forEach { (mode, res) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = assumptions.sch6PercentRoundingMode == mode,
                            enabled = !locked,
                            onClick = { viewModel.updateAssumptions(assumptions.copy(sch6PercentRoundingMode = mode)) },
                        )
                        Text(text = stringResource(res))
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(text = stringResource(R.string.assumption_sch6_base_label), style = MaterialTheme.typography.labelLarge)
                listOf(
                    Sch6BaseProfitMode.EDITABLE_DEFAULT_OB to R.string.assumption_sch6_base_editable,
                    Sch6BaseProfitMode.LOCKED_TO_UNDIVIDED_PROFIT_OB to R.string.assumption_sch6_base_locked,
                ).forEach { (mode, res) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = assumptions.sch6BaseProfitMode == mode,
                            enabled = !locked,
                            onClick = { viewModel.updateAssumptions(assumptions.copy(sch6BaseProfitMode = mode)) },
                        )
                        Text(text = stringResource(res))
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(text = stringResource(R.string.assumption_extra_sale_target_label), style = MaterialTheme.typography.labelLarge)
                MilkSaleCounterTarget.entries.forEach { target ->
                    val targetLabelRes = when (target) {
                        MilkSaleCounterTarget.CASH_DAYBOOK -> R.string.counter_target_cash
                        MilkSaleCounterTarget.DEBTOR_SCH5 -> R.string.counter_target_debtor
                        MilkSaleCounterTarget.EXPENSE_SCH2 -> R.string.counter_target_expense
                        MilkSaleCounterTarget.BANK_CREDIT -> R.string.counter_target_bank
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = assumptions.defaultExtraMilkSaleCounterTarget == target,
                            enabled = !locked,
                            onClick = { viewModel.updateAssumptions(assumptions.copy(defaultExtraMilkSaleCounterTarget = target)) },
                        )
                        Text(text = stringResource(targetLabelRes))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.assumption_cf_extended_bs_label),
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = assumptions.carryForwardExtendedBsItems,
                        enabled = !locked,
                        onCheckedChange = { v -> viewModel.updateAssumptions(assumptions.copy(carryForwardExtendedBsItems = v)) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.assumption_cf_net_equity_label),
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = assumptions.netPriorProfitAndLossOnCarryForward,
                        enabled = !locked,
                        onCheckedChange = { v -> viewModel.updateAssumptions(assumptions.copy(netPriorProfitAndLossOnCarryForward = v)) },
                    )
                }
            }

            item {
                var showLicenses by remember { mutableStateOf(false) }
                val context = LocalContext.current
                OutlinedButton(
                    onClick = onOpenGlossaryReview,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Translate, contentDescription = null)
                    Text(text = stringResource(R.string.glossary_review_title))
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showLicenses = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Info, contentDescription = null)
                    Text(text = stringResource(R.string.open_source_licenses_title))
                }
                if (showLicenses) {
                    val licenseText = remember {
                        context.resources.openRawResource(R.raw.ofl_noto_fonts)
                            .bufferedReader(Charsets.UTF_8)
                            .use { it.readText() }
                    }
                    AlertDialog(
                        onDismissRequest = { showLicenses = false },
                        title = { Text(text = stringResource(R.string.open_source_licenses_title)) },
                        text = {
                            Column(
                                modifier = Modifier
                                    .height(320.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.open_source_licenses_summary),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                @Suppress("HardcodedText")
                                Text(
                                    text = licenseText,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showLicenses = false }) {
                                Text(text = stringResource(R.string.close))
                            }
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlossaryReviewScreen(onBack: () -> Unit) {
    val terms = remember { GeneratedGlossary.terms }
    val unreviewedCount = remember(terms) { terms.count { !it.reviewed } }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cancel))
                    }
                },
                title = { Text(text = stringResource(R.string.glossary_review_title)) },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.glossary_unreviewed_count, unreviewedCount),
                    style = MaterialTheme.typography.titleMedium,
                    color = AuditPalette.StatusWarnAmber,
                )
            }
            items(terms, key = { it.key }) { term ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            @Suppress("HardcodedText")
                            Text(
                                text = term.key,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(
                                    if (term.reviewed) R.string.reviewed_label else R.string.needs_auditor_review,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (term.reviewed) AuditPalette.StatusPassGreen else AuditPalette.StatusWarnAmber,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        BilingualLabel(
                            textEn = term.textEn,
                            textTa = term.textTa,
                            language = AppLanguage.BILINGUAL,
                        )
                    }
                }
            }
        }
    }
}
