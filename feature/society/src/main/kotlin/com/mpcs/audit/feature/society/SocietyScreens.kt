package com.mpcs.audit.feature.society

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CompassCalibration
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mpcs.audit.core.data.backup.MsarRestorePreview
import com.mpcs.audit.core.data.backup.RestoreConflictMode
import com.mpcs.audit.core.data.backup.RollingBackupInfo
import com.mpcs.audit.core.data.usecase.CloseYearPreview
import com.mpcs.audit.core.model.assumptions.AccountingAssumptions
import com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget
import com.mpcs.audit.core.model.assumptions.Sch6BaseProfitMode
import com.mpcs.audit.core.model.assumptions.Sch6PercentRoundingMode
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.AuditYear
import com.mpcs.audit.core.model.domain.AuditYearStatus
import com.mpcs.audit.core.model.domain.CheckReport
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.domain.Society
import com.mpcs.audit.core.model.format.CurrencyStyle
import com.mpcs.audit.core.model.format.IndianNumberFormatter
import com.mpcs.audit.core.model.format.NegativeStyle
import com.mpcs.audit.core.model.glossary.GeneratedGlossary
import com.mpcs.audit.core.ui.R
import com.mpcs.audit.core.ui.components.AppHowItWorksDialog
import com.mpcs.audit.core.ui.components.AuditWorkspaceScaffold
import com.mpcs.audit.core.ui.components.BilingualLabel
import com.mpcs.audit.core.ui.components.PageGuidePointerStrip
import com.mpcs.audit.core.ui.components.PersistentAuditFooter
import com.mpcs.audit.core.ui.components.ScreenHelpIconButton
import com.mpcs.audit.core.ui.components.ScreenHelpTopic
import com.mpcs.audit.core.ui.components.TamilSafeTextField
import com.mpcs.audit.core.ui.components.TopBarLanguageToggle
import com.mpcs.audit.core.ui.components.WorkspaceSection
import com.mpcs.audit.core.ui.components.visualStyle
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
    val databaseIntegrityOk by viewModel.databaseIntegrityOk.collectAsStateWithLifecycle()
    val pendingMsarPreview by viewModel.pendingMsarPreview.collectAsStateWithLifecycle()
    val promptBackupPassword by viewModel.promptBackupPassword.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showDialog by remember { mutableStateOf(false) }
    var showTourDialog by remember { mutableStateOf(false) }
    var editingSociety by remember { mutableStateOf<Society?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.inspectAndImportMsar { context.contentResolver.openInputStream(uri) }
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
                is SocietyUiEvent.ClosedAndCarriedForward,
                is SocietyUiEvent.ReopenBlockedByClosedSuccessor -> Unit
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
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AuditPalette.topBarGradient())
                        .statusBarsPadding(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 60.dp)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_audit_brand_emblem),
                            contentDescription = null,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.societies_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            maxLines = 2,
                            modifier = Modifier.weight(1f),
                        )
                        if (!isCompactPhone) {
                            TopBarLanguageToggle(
                                current = settings.appLanguage,
                                onSelect = { viewModel.selectLanguage(it) },
                                onDarkBackground = true,
                            )
                        }
                        IconButton(
                            onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(
                                Icons.Default.FileUpload,
                                contentDescription = stringResource(R.string.backup_restore_msar),
                                tint = Color.White,
                            )
                        }
                        ScreenHelpIconButton(topic = ScreenHelpTopic.SOCIETY_LIST, tint = Color.White)
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = stringResource(R.string.settings_title),
                                tint = Color.White,
                            )
                        }
                    }
                }
                if (isCompactPhone) {
                    Surface(modifier = Modifier.fillMaxWidth(), color = AuditPalette.SubHeaderSurface) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TopBarLanguageToggle(
                                current = settings.appLanguage,
                                onSelect = { viewModel.selectLanguage(it) },
                                onDarkBackground = false,
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                containerColor = AuditPalette.SecondaryTeal, // 10% Shu-iro accent for primary creation CTA
                contentColor = Color.White,
                onClick = {
                    editingSociety = null
                    showDialog = true
                },
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_society))
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
        Column(
            modifier = Modifier
                .widthIn(max = 920.dp)
                .fillMaxSize(),
        ) {
            if (databaseIntegrityOk == false) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                ) {
                    Text(
                        text = stringResource(R.string.db_integrity_warning),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            PageGuidePointerStrip(
                pointerText = stringResource(R.string.pointer_society),
                accentColor = AuditPalette.PrimaryBlue,
                containerColor = AuditPalette.SkyTint,
                helpTopic = ScreenHelpTopic.SOCIETY_LIST,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                OutlinedButton(
                    onClick = { showTourDialog = true },
                    border = BorderStroke(1.dp, AuditPalette.SecondaryTeal),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = AuditPalette.TealTint,
                        contentColor = AuditPalette.SecondaryTeal,
                    ),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.CompassCalibration,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.how_it_works_btn),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            if (societies.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 6.dp,
                        modifier = Modifier.size(96.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_audit_brand_emblem),
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp)
                                .clip(CircleShape),
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.empty_societies_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = AuditPalette.TableHeaderBlue,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.empty_societies_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AuditPalette.TealTint),
                        border = BorderStroke(1.2.dp, AuditPalette.SecondaryTeal.copy(alpha = 0.45f)),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.empty_societies_pointer),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = AuditPalette.TextPrimary,
                                textAlign = TextAlign.Center,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = {
                                        editingSociety = null
                                        showDialog = true
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = AuditPalette.SecondaryTeal),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = stringResource(R.string.empty_cta_add_society))
                                }
                                OutlinedButton(
                                    onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                                    border = BorderStroke(1.2.dp, AuditPalette.PrimaryBlue),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color.White,
                                        contentColor = AuditPalette.PrimaryBlue,
                                    ),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = stringResource(R.string.empty_cta_import_msar))
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(societies, key = { it.id }) { society ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenSociety(society.id) },
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, AuditPalette.PrimaryBlue.copy(alpha = 0.22f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(6.dp)
                                        .fillMaxHeight()
                                        .background(AuditPalette.PrimaryBlue),
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(14.dp),
                                ) {
                                    Surface(
                                        color = AuditPalette.SkyTint,
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Text(
                                            text = society.code,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = AuditPalette.PrimaryBlue,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    BilingualLabel(
                                        textEn = society.nameEn,
                                        textTa = society.nameTa,
                                        language = LocalAppLanguage.current,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.home_open_years_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AuditPalette.SecondaryTeal,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        editingSociety = society
                                        showDialog = true
                                    },
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = stringResource(R.string.edit_society),
                                        tint = AuditPalette.PrimaryBlue,
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.deleteSociety(society.id) },
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = stringResource(R.string.delete_society),
                                        tint = AuditPalette.StatusFailRed,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showTourDialog) {
        AppHowItWorksDialog(onDismiss = { showTourDialog = false })
    }

    if (promptBackupPassword) {
        MsarPasswordPromptDialog(
            onSubmit = { pwd -> viewModel.submitBackupPassword(pwd) },
            onDismiss = { viewModel.dismissPasswordPrompt() },
        )
    }

    pendingMsarPreview?.let { preview ->
        MsarConflictDialog(
            preview = preview,
            onOverwrite = { viewModel.confirmMsarRestore(RestoreConflictMode.OVERWRITE_EXISTING) },
            onImportCopy = { viewModel.confirmMsarRestore(RestoreConflictMode.CREATE_NEW_OR_COPY) },
            onDismiss = { viewModel.dismissMsarPreview() },
        )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguageOnboardingDialog(
    currentLanguage: AppLanguage,
    onConfirm: (AppLanguage) -> Unit,
) {
    var selected by remember(currentLanguage) { mutableStateOf(currentLanguage) }
    AlertDialog(
        onDismissRequest = {},
        title = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_audit_brand_emblem),
                    contentDescription = null,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape),
                )
                Text(
                    text = stringResource(R.string.choose_language_title),
                    color = AuditPalette.TableHeaderBlue,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = stringResource(R.string.choose_language_subtitle))

                Surface(
                    color = AuditPalette.SkyTint,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_quick_overview_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = AuditPalette.PrimaryBlue,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                R.string.onboarding_workflow_chip_1 to AuditPalette.PrimaryBlue,
                                R.string.onboarding_workflow_chip_2 to AuditPalette.PrimaryBlue,
                                R.string.onboarding_workflow_chip_3 to AuditPalette.PrimaryBlue,
                                R.string.onboarding_workflow_chip_4 to AuditPalette.SecondaryTeal,
                            ).forEach { (chipRes, badgeColor) ->
                                Surface(color = badgeColor, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        text = stringResource(chipRes),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }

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
    val pendingClosePreview by viewModel.pendingClosePreview.collectAsStateWithLifecycle()
    val blockedCloseReport by viewModel.blockedCloseReport.collectAsStateWithLifecycle()
    val appLockEnabled by viewModel.appLockEnabled.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showAddDialog by remember { mutableStateOf(false) }
    var pendingReopenYear by remember { mutableStateOf<AuditYear?>(null) }
    var exportOptionsYear by remember { mutableStateOf<AuditYear?>(null) }
    var pendingExportYearId by remember { mutableStateOf<String?>(null) }
    var pendingExportPassword by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        val yearId = pendingExportYearId
        val pwd = pendingExportPassword
        pendingExportYearId = null
        pendingExportPassword = null
        if (uri != null && yearId != null) {
            viewModel.exportYearMsar(yearId, pwd) { context.contentResolver.openOutputStream(uri) }
        }
    }

    val backupSuccess = stringResource(R.string.backup_success)
    val backupFail = stringResource(R.string.backup_failed)
    val closedDoneTemplate = stringResource(R.string.close_year_done_msg)
    val reopenBlockedTemplate = stringResource(R.string.reopen_blocked_closed_successor)
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is SocietyUiEvent.BackupResult -> {
                    snackbarHostState.showSnackbar(
                        if (event.success) backupSuccess else String.format(backupFail, event.detail.orEmpty()),
                    )
                }
                is SocietyUiEvent.ClosedAndCarriedForward -> {
                    snackbarHostState.showSnackbar(String.format(closedDoneTemplate, event.sourceLabel, event.targetLabel))
                }
                is SocietyUiEvent.ReopenBlockedByClosedSuccessor -> {
                    snackbarHostState.showSnackbar(String.format(reopenBlockedTemplate, event.yearLabel, event.successorLabel))
                }
                is SocietyUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                else -> Unit
            }
        }
    }

    val isCompactPhone = LocalConfiguration.current.screenWidthDp < 600

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AuditPalette.topBarGradient())
                        .statusBarsPadding(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cancel),
                                tint = Color.White,
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = state.society?.code ?: stringResource(R.string.audit_years_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                            )
                            state.society?.let {
                                BilingualLabel(
                                    textEn = it.nameEn,
                                    textTa = it.nameTa,
                                    language = appLanguage,
                                    primaryStyle = MaterialTheme.typography.bodySmall,
                                    primaryColor = Color.White.copy(alpha = 0.92f),
                                    secondaryColor = Color.White.copy(alpha = 0.8f),
                                )
                            }
                        }
                        if (!isCompactPhone) {
                            TopBarLanguageToggle(
                                current = appLanguage,
                                onSelect = onSelectLanguage,
                                onDarkBackground = true,
                            )
                        }
                        ScreenHelpIconButton(topic = ScreenHelpTopic.YEAR_LIST, tint = Color.White)
                    }
                }
                if (isCompactPhone) {
                    Surface(modifier = Modifier.fillMaxWidth(), color = AuditPalette.SubHeaderSurface) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TopBarLanguageToggle(
                                current = appLanguage,
                                onSelect = onSelectLanguage,
                                onDarkBackground = false,
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                containerColor = AuditPalette.SecondaryTeal,
                contentColor = Color.White,
                onClick = { showAddDialog = true },
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_audit_year))
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
        Column(
            modifier = Modifier
                .widthIn(max = 920.dp)
                .fillMaxSize(),
        ) {
            PageGuidePointerStrip(
                pointerText = stringResource(R.string.pointer_year),
                accentColor = AuditPalette.SecondaryTeal,
                containerColor = AuditPalette.TealTint,
                helpTopic = ScreenHelpTopic.YEAR_LIST,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (state.years.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.empty_years_subtitle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AuditPalette.TealTint),
                        border = BorderStroke(1.2.dp, AuditPalette.SecondaryTeal.copy(alpha = 0.45f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.empty_years_pointer),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = AuditPalette.TextPrimary,
                                textAlign = TextAlign.Center,
                            )
                            Button(
                                onClick = { showAddDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = AuditPalette.SecondaryTeal),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.add_audit_year))
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.years, key = { it.id }) { year ->
                        val isClosed = year.status == AuditYearStatus.CLOSED
                        val accent = if (isClosed) AuditPalette.StatusPassGreen else AuditPalette.PrimaryBlue
                        val statusBg = if (isClosed) AuditPalette.EmeraldTint else AuditPalette.AmberTint
                        val statusFg = if (isClosed) AuditPalette.StatusPassGreen else AuditPalette.StatusWarnAmber
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                                Box(
                                    modifier = Modifier
                                        .width(6.dp)
                                        .fillMaxHeight()
                                        .background(accent),
                                )
                                Column(modifier = Modifier.weight(1f).padding(14.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenYearWorkspace(year.id, year.label) },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column {
                                            Text(
                                                text = year.label,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = AuditPalette.TableHeaderBlue,
                                            )
                                            @Suppress("HardcodedText")
                                            Text(
                                                text = "${year.startDateIso} → ${year.endDateIso}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Surface(color = statusBg, shape = RoundedCornerShape(10.dp)) {
                                            Text(
                                                text = stringResource(
                                                    if (isClosed) R.string.status_closed else R.string.status_draft,
                                                ),
                                                color = statusFg,
                                                style = MaterialTheme.typography.labelMedium,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        itemVerticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Button(
                                            onClick = { onOpenYearWorkspace(year.id, year.label) },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                        ) {
                                            Text(text = stringResource(R.string.open_dashboard))
                                        }
                                        OutlinedButton(
                                            onClick = { exportOptionsYear = year },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                        ) {
                                            Icon(Icons.Default.FileDownload, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(text = stringResource(R.string.backup_export_msar))
                                        }
                                        IconButton(
                                            onClick = { onOpenYearSettings(year.id) },
                                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                        ) {
                                            Icon(
                                                Icons.Default.Settings,
                                                contentDescription = stringResource(R.string.assumptions_title),
                                                tint = AuditPalette.PrimaryBlue,
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (isClosed) {
                                                    pendingReopenYear = year
                                                } else {
                                                    viewModel.requestCloseYear(year.id)
                                                }
                                            },
                                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (isClosed) Icons.Default.Lock else Icons.Default.LockOpen,
                                                contentDescription = stringResource(
                                                    if (isClosed) R.string.reopen_year else R.string.close_year,
                                                ),
                                                tint = statusFg,
                                            )
                                        }
                                    }
                                }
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

    exportOptionsYear?.let { year ->
        MsarExportOptionsDialog(
            defaultEncrypt = appLockEnabled,
            onConfirm = { password ->
                val socCode = state.society?.code?.replace(" ", "_") ?: "society"
                pendingExportYearId = year.id
                pendingExportPassword = password
                exportOptionsYear = null
                exportLauncher.launch("${socCode}_${year.label}.msar")
            },
            onDismiss = { exportOptionsYear = null },
        )
    }

    pendingReopenYear?.let { year ->
        AlertDialog(
            onDismissRequest = { pendingReopenYear = null },
            title = { Text(text = stringResource(R.string.confirm_reopen_title)) },
            text = { Text(text = stringResource(R.string.confirm_reopen_body)) },
            confirmButton = {
                Button(onClick = {
                    viewModel.reopenYear(year.id)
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

    blockedCloseReport?.let { report ->
        CloseYearBlockedDialog(
            report = report,
            language = appLanguage,
            onDismiss = { viewModel.dismissCloseDialogs() },
        )
    }

    pendingClosePreview?.let { preview ->
        CloseYearDiffPreviewDialog(
            preview = preview,
            language = appLanguage,
            onConfirm = { viewModel.confirmCloseYearFromPreview() },
            onDismiss = { viewModel.dismissCloseDialogs() },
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
    val activeSections = remember { WorkspaceSection.entries.toSet() }
    var showTourDialog by remember { mutableStateOf(false) }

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
        onBadgeClick = { onOpenSection(WorkspaceSection.CHECKS) },
        onExportClick = { onOpenSection(WorkspaceSection.REPORT) },
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 920.dp).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(AuditPalette.topBarGradient())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.dashboard_banner_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                        Text(
                            text = stringResource(R.string.dashboard_banner_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f),
                        )
                        OutlinedButton(
                            onClick = { showTourDialog = true },
                            border = BorderStroke(1.dp, Color.White),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White.copy(alpha = 0.14f),
                                contentColor = Color.White,
                            ),
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.CompassCalibration,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.how_it_works_btn))
                        }
                    }
                }
            }

            items(WorkspaceSection.entries, key = { it.name }) { section ->
                val enabled = section in activeSections
                val style = section.visualStyle()
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = enabled) { onOpenSection(section) },
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, style.accentColor.copy(alpha = 0.25f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .fillMaxHeight()
                                .background(style.accentColor),
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(style.tintColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = style.icon,
                                    contentDescription = null,
                                    tint = style.accentColor,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        color = style.accentColor,
                                        shape = RoundedCornerShape(6.dp),
                                    ) {
                                        @Suppress("HardcodedText")
                                        Text(
                                            text = "${style.stepNumber}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                    Surface(
                                        color = style.tintColor,
                                        shape = RoundedCornerShape(6.dp),
                                    ) {
                                        Text(
                                            text = stringResource(style.phaseRes),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = style.accentColor,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = stringResource(section.titleRes),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AuditPalette.TextPrimary,
                                )
                                Text(
                                    text = stringResource(style.pointerRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = style.accentColor,
                            )
                        }
                    }
                }
            }
        }
        }
    }

    if (showTourDialog) {
        AppHowItWorksDialog(onDismiss = { showTourDialog = false })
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
    val exportableYears by viewModel.exportableYears.collectAsStateWithLifecycle()
    val hasPinConfigured by viewModel.hasPinConfigured.collectAsStateWithLifecycle()
    val rollingBackups by viewModel.rollingBackups.collectAsStateWithLifecycle()
    val pendingRollingPreview by viewModel.pendingRollingPreview.collectAsStateWithLifecycle()
    val assumptions: AccountingAssumptions = activeYear?.assumptions ?: settings.defaultAssumptions
    val locked = activeYear?.isLocked == true

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showPinDialog by remember { mutableStateOf(false) }
    var showYearPickerForMsar by remember { mutableStateOf(false) }
    var exportOptionsTarget by remember { mutableStateOf<ExportableYearOption?>(null) }
    var pendingExportYearId by remember { mutableStateOf<String?>(null) }
    var pendingExportPassword by remember { mutableStateOf<String?>(null) }

    val pinSavedMsg = stringResource(R.string.pin_saved_msg)
    val pinRemovedMsg = stringResource(R.string.pin_removed_msg)
    val restoreOkMsg = stringResource(R.string.restore_success)
    val backupOkMsg = stringResource(R.string.backup_success)
    val noYearsExportMsg = stringResource(R.string.msar_no_years_to_export)
    val backupFailTemplate = stringResource(R.string.backup_failed)

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val targetYearId = pendingExportYearId
        val pwd = pendingExportPassword
        pendingExportYearId = null
        pendingExportPassword = null
        if (uri != null && targetYearId != null) {
            viewModel.exportYearMsar(targetYearId, pwd) {
                context.contentResolver.openOutputStream(uri)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is SocietyUiEvent.ImportedYear -> snackbarHostState.showSnackbar(restoreOkMsg)
                is SocietyUiEvent.BackupResult -> {
                    if (event.success) {
                        snackbarHostState.showSnackbar(backupOkMsg)
                    } else {
                        snackbarHostState.showSnackbar(String.format(backupFailTemplate, event.detail.orEmpty()))
                    }
                }
                is SocietyUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                else -> Unit
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AuditPalette.TableHeaderBlue,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White,
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cancel))
                    }
                },
                title = { Text(text = stringResource(R.string.settings_title)) },
                actions = {
                    ScreenHelpIconButton(topic = ScreenHelpTopic.SETTINGS, tint = Color.White)
                },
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
                PageGuidePointerStrip(
                    pointerText = stringResource(R.string.pointer_settings),
                    accentColor = AuditPalette.PlumAccent,
                    containerColor = AuditPalette.PlumTint,
                    helpTopic = ScreenHelpTopic.SETTINGS,
                )
            }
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
                Text(
                    text = stringResource(R.string.assumption_union_net_settled),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp),
                )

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
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = stringResource(R.string.security_section_title), style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.app_lock_enable_label),
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = settings.appLockEnabled,
                        enabled = hasPinConfigured,
                        onCheckedChange = { enabled -> viewModel.toggleAppLock(enabled) },
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { showPinDialog = true }) {
                        Icon(Icons.Default.Lock, contentDescription = null)
                        Spacer(modifier = Modifier.padding(2.dp))
                        Text(
                            text = stringResource(
                                if (hasPinConfigured) R.string.app_lock_change_pin else R.string.app_lock_set_pin,
                            ),
                        )
                    }
                    if (hasPinConfigured) {
                        TextButton(onClick = {
                            viewModel.removePin()
                            scope.launch { snackbarHostState.showSnackbar(pinRemovedMsg) }
                        }) {
                            Text(text = stringResource(R.string.app_lock_remove_pin))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.app_lock_biometric_label),
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = settings.biometricEnabled,
                        enabled = hasPinConfigured,
                        onCheckedChange = { enabled -> viewModel.toggleBiometric(enabled) },
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = stringResource(R.string.app_lock_timeout_label), style = MaterialTheme.typography.labelLarge)
                listOf(
                    0 to stringResource(R.string.timeout_immediate),
                    30 to stringResource(R.string.timeout_seconds, 30),
                    120 to stringResource(R.string.timeout_minutes, 2),
                    300 to stringResource(R.string.timeout_minutes, 5),
                ).forEach { (sec, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.setLockTimeoutSeconds(sec) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = settings.lockTimeoutSeconds == sec,
                            onClick = { viewModel.setLockTimeoutSeconds(sec) },
                        )
                        Text(text = label)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.hide_recents_label),
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = settings.hideInRecents,
                        onCheckedChange = { hide -> viewModel.toggleHideInRecents(hide) },
                    )
                }
            }

            item {
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = stringResource(R.string.msar_rolling_backups_title), style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.msar_rolling_device_only_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Button(
                            onClick = {
                                val direct = activeYear?.let { current ->
                                    exportableYears.firstOrNull { it.yearId == current.id } ?: ExportableYearOption(
                                        societyCode = "MPCS",
                                        societyNameEn = "",
                                        societyNameTa = "",
                                        yearId = current.id,
                                        yearLabel = current.label,
                                    )
                                }
                                when {
                                    direct != null -> exportOptionsTarget = direct
                                    exportableYears.size == 1 -> exportOptionsTarget = exportableYears.single()
                                    exportableYears.isNotEmpty() -> showYearPickerForMsar = true
                                    else -> scope.launch { snackbarHostState.showSnackbar(noYearsExportMsg) }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = null)
                            Text(text = stringResource(R.string.msar_export_password_cta))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (rollingBackups.isEmpty()) {
                    Text(
                        text = stringResource(R.string.msar_rolling_none),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rollingBackups.forEach { info ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        @Suppress("HardcodedText")
                                        Text(
                                            text = "${info.societyCode} · ${info.yearLabel}",
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        @Suppress("HardcodedText")
                                        Text(
                                            text = info.exportedAtIso.take(19),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    OutlinedButton(onClick = { viewModel.inspectRollingBackup(info) }) {
                                        Text(text = stringResource(R.string.msar_restore_btn))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                var showLicenses by remember { mutableStateOf(false) }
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

    if (showPinDialog) {
        PinSetupDialog(
            hasExistingPin = hasPinConfigured,
            onDismiss = { showPinDialog = false },
            onSave = { currentPin, newPin -> viewModel.savePin(currentPin, newPin) },
            onSuccess = {
                showPinDialog = false
                scope.launch { snackbarHostState.showSnackbar(pinSavedMsg) }
            },
        )
    }

    pendingRollingPreview?.let { preview ->
        MsarConflictDialog(
            preview = preview,
            onOverwrite = { viewModel.confirmRollingRestore(RestoreConflictMode.OVERWRITE_EXISTING) },
            onImportCopy = { viewModel.confirmRollingRestore(RestoreConflictMode.CREATE_NEW_OR_COPY) },
            onDismiss = { viewModel.dismissRollingPreview() },
        )
    }

    if (showYearPickerForMsar) {
        AlertDialog(
            onDismissRequest = { showYearPickerForMsar = false },
            title = { Text(text = stringResource(R.string.msar_export_pick_year_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    exportableYears.forEach { opt ->
                        OutlinedButton(
                            onClick = {
                                showYearPickerForMsar = false
                                exportOptionsTarget = opt
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            @Suppress("HardcodedText")
                            Text(text = "${opt.societyCode} · ${opt.yearLabel}")
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showYearPickerForMsar = false }) {
                    Text(text = stringResource(R.string.cancel))
                }
            },
        )
    }

    exportOptionsTarget?.let { target ->
        MsarExportOptionsDialog(
            defaultEncrypt = true,
            forceEncrypt = true,
            onConfirm = { pwd ->
                val socCode = target.societyCode.replace(" ", "_")
                pendingExportYearId = target.yearId
                pendingExportPassword = pwd
                exportOptionsTarget = null
                exportLauncher.launch("${socCode}_${target.yearLabel}.msar")
            },
            onDismiss = { exportOptionsTarget = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlossaryReviewScreen(onBack: () -> Unit) {
    val terms = remember { GeneratedGlossary.terms }
    val unreviewedCount = remember(terms) { terms.count { !it.reviewed } }
    var unreviewedOnly by remember { mutableStateOf(false) }
    val visibleTerms = remember(terms, unreviewedOnly) {
        if (unreviewedOnly) terms.filter { !it.reviewed } else terms
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AuditPalette.TableHeaderBlue,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    ) {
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.glossary_unreviewed_count, unreviewedCount),
                        style = MaterialTheme.typography.titleMedium,
                        color = AuditPalette.StatusWarnAmber,
                        modifier = Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = unreviewedOnly,
                        onClick = { unreviewedOnly = !unreviewedOnly },
                        label = { Text(text = stringResource(R.string.glossary_unreviewed_only)) },
                    )
                }
            }
            items(visibleTerms, key = { it.key }) { term ->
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

@Composable
private fun MsarConflictDialog(
    preview: MsarRestorePreview,
    onOverwrite: () -> Unit,
    onImportCopy: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.msar_conflict_title)) },
        text = {
            Text(
                text = stringResource(
                    R.string.msar_conflict_body,
                    preview.manifest.societyCode,
                    preview.manifest.yearLabel,
                    preview.existingYear?.label ?: preview.manifest.yearLabel,
                ),
            )
        },
        confirmButton = {
            Button(onClick = onOverwrite) {
                Text(text = stringResource(R.string.msar_overwrite_btn))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.cancel))
                }
                OutlinedButton(onClick = onImportCopy) {
                    Text(text = stringResource(R.string.msar_import_copy_btn))
                }
            }
        },
    )
}

@Composable
private fun CloseYearBlockedDialog(
    report: CheckReport,
    language: AppLanguage,
    onDismiss: () -> Unit,
) {
    val failingChecks = report.items.filter { it.isBlocking && it.status == CheckStatus.FAIL }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.close_year_blocked_title)) },
        text = {
            Column(
                modifier = Modifier
                    .height(280.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = stringResource(R.string.close_year_blocked_body))
                failingChecks.forEach { chk ->
                    BilingualLabel(
                        textEn = "• ${chk.checkId}: ${chk.messageEn}",
                        textTa = "• ${chk.checkId}: ${chk.messageTa}",
                        language = language,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.close))
            }
        },
    )
}

@Composable
private fun CloseYearDiffPreviewDialog(
    preview: CloseYearPreview,
    language: AppLanguage,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.close_year_diff_title, preview.targetLabel)) },
        text = {
            Column(
                modifier = Modifier
                    .height(300.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(
                        if (preview.isTargetLocked) R.string.close_year_target_locked else R.string.close_year_diff_intro,
                        preview.targetLabel,
                    ),
                )
                if (preview.diffs.isEmpty()) {
                    Text(
                        text = stringResource(R.string.close_year_diff_no_changes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    preview.diffs.forEach { item ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                BilingualLabel(
                                    textEn = item.labelEn,
                                    textTa = item.labelTa,
                                    language = language,
                                )
                                @Suppress("HardcodedText")
                                Text(
                                    text = "${IndianNumberFormatter.formatMoney(item.previousAmount)} → ${IndianNumberFormatter.formatMoney(item.newAmount)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !preview.isTargetLocked,
            ) {
                Text(text = stringResource(R.string.close_year_confirm_btn))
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
private fun PinSetupDialog(
    hasExistingPin: Boolean,
    onDismiss: () -> Unit,
    onSave: suspend (currentPin: String?, newPin: String) -> PinSaveResult,
    onSuccess: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorRes by remember { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.pin_setup_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasExistingPin) {
                    OutlinedTextField(
                        value = currentPin,
                        onValueChange = { currentPin = it.filter(Char::isDigit).take(8); errorRes = null },
                        label = { Text(text = stringResource(R.string.pin_current_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                    )
                }
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it.filter(Char::isDigit).take(8); errorRes = null },
                    label = { Text(text = stringResource(R.string.pin_new_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { confirmPin = it.filter(Char::isDigit).take(8); errorRes = null },
                    label = { Text(text = stringResource(R.string.pin_confirm_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                )
                errorRes?.let { res ->
                    Text(
                        text = stringResource(res),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        newPin.length !in 4..8 -> errorRes = R.string.pin_error_digits
                        newPin != confirmPin -> errorRes = R.string.pin_error_mismatch
                        else -> scope.launch {
                            when (onSave(currentPin.takeIf { hasExistingPin }, newPin)) {
                                PinSaveResult.Success -> onSuccess()
                                PinSaveResult.WrongCurrentPin -> errorRes = R.string.pin_error_wrong
                                is PinSaveResult.KeystoreUnavailable -> errorRes = R.string.pin_error_keystore
                            }
                        }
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

@Composable
private fun MsarExportOptionsDialog(
    defaultEncrypt: Boolean,
    forceEncrypt: Boolean = false,
    onConfirm: (password: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var encrypt by remember { mutableStateOf(defaultEncrypt || forceEncrypt) }
    var pwd by remember { mutableStateOf("") }
    var confirmPwd by remember { mutableStateOf("") }
    var errorRes by remember { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.msar_export_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.msar_encrypt_switch_label),
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = encrypt,
                        enabled = !forceEncrypt,
                        onCheckedChange = { encrypt = it; errorRes = null },
                    )
                }
                if (encrypt) {
                    OutlinedTextField(
                        value = pwd,
                        onValueChange = { pwd = it; errorRes = null },
                        label = { Text(text = stringResource(R.string.msar_password_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = confirmPwd,
                        onValueChange = { confirmPwd = it; errorRes = null },
                        label = { Text(text = stringResource(R.string.msar_password_confirm_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                }
                errorRes?.let { res ->
                    Text(
                        text = stringResource(res),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!encrypt) {
                        onConfirm(null)
                    } else if (pwd.length < 4) {
                        errorRes = R.string.msar_password_short
                    } else if (pwd != confirmPwd) {
                        errorRes = R.string.msar_password_mismatch
                    } else {
                        onConfirm(pwd)
                    }
                },
            ) {
                Text(text = stringResource(R.string.backup_export_msar))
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
private fun MsarPasswordPromptDialog(
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var pwd by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.msar_password_prompt_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = stringResource(R.string.msar_password_prompt_body))
                OutlinedTextField(
                    value = pwd,
                    onValueChange = { pwd = it },
                    label = { Text(text = stringResource(R.string.msar_password_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            Button(
                enabled = pwd.length >= 4,
                onClick = { onSubmit(pwd) },
            ) {
                Text(text = stringResource(R.string.msar_decrypt_btn))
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
fun LockGateScreen(
    biometricAvailable: Boolean,
    onVerifyPin: suspend (String) -> Boolean,
    onUnlock: () -> Unit,
    onUseBiometric: () -> Unit,
    onVerifyPinRateLimited: (suspend (String) -> Long)? = null,
) {
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var wrongPinError by remember { mutableStateOf(false) }
    var lockoutSeconds by remember { mutableStateOf(0L) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AuditPalette.splashGradient())
            .systemBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = MaterialTheme.shapes.large,
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = CircleShape,
                    color = AuditPalette.SkyTint,
                    modifier = Modifier.size(72.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_audit_brand_emblem),
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp)
                            .clip(CircleShape),
                    )
                }
                Text(
                    text = stringResource(R.string.lock_gate_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = AuditPalette.TableHeaderBlue,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.lock_gate_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(8); wrongPinError = false; lockoutSeconds = 0L },
                    label = { Text(text = stringResource(R.string.pin_new_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (lockoutSeconds > 0L) {
                    Text(
                        text = stringResource(R.string.pin_error_rate_limited, lockoutSeconds.toInt()),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else if (wrongPinError) {
                    Text(
                        text = stringResource(R.string.pin_error_wrong),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Button(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                    enabled = pin.length >= 4,
                    onClick = {
                        scope.launch {
                            val checker = onVerifyPinRateLimited
                            if (checker != null) {
                                when (val res = checker(pin)) {
                                    0L -> {
                                        wrongPinError = false
                                        lockoutSeconds = 0L
                                        pin = ""
                                    }
                                    -1L -> {
                                        lockoutSeconds = 0L
                                        wrongPinError = true
                                        pin = ""
                                    }
                                    else -> {
                                        wrongPinError = false
                                        lockoutSeconds = res
                                        pin = ""
                                    }
                                }
                            } else if (onVerifyPin(pin)) {
                                wrongPinError = false
                                lockoutSeconds = 0L
                                pin = ""
                                onUnlock()
                            } else {
                                wrongPinError = true
                                pin = ""
                            }
                        }
                    },
                ) {
                    Text(text = stringResource(R.string.lock_unlock_btn))
                }
                if (biometricAvailable) {
                    OutlinedButton(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        onClick = onUseBiometric,
                    ) {
                        Text(text = stringResource(R.string.lock_biometric_btn))
                    }
                }
            }
        }
    }
}
