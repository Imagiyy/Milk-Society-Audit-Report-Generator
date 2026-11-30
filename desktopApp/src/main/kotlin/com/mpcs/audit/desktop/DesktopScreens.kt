package com.mpcs.audit.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.mpcs.audit.core.export.AUDIT_SCHEDULE_IDS
import com.mpcs.audit.core.export.ExportScope
import com.mpcs.audit.core.export.scheduleNumber
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.domain.*
import com.mpcs.audit.core.model.types.Money
import kotlinx.coroutines.launch
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

@Composable
fun DesktopBrandLoadingScreen() {
    Box(
        modifier = Modifier.fillMaxSize().background(DesktopPalette.splashGradient()),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.12f)),
            modifier = Modifier.widthIn(max = 440.dp).padding(24.dp),
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier.size(72.dp).clip(CircleShape).background(DesktopPalette.TealAccent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
                }
                Text(
                    "MPCS Audit Report Generator",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "பால் உற்பத்தியாளர் கூட்டுறவு சங்க தணிக்கை கருவி",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFD6E4F5),
                )
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)),
                    color = DesktopPalette.GoldBadge,
                    trackColor = Color.White.copy(alpha = 0.25f),
                )
            }
        }
    }
}

@Composable
fun DesktopAppLockScreen(
    lang: AppLanguage,
    onUnlock: suspend (String) -> Boolean,
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier.fillMaxSize().background(DesktopPalette.splashGradient()),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.width(380.dp),
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = DesktopPalette.DeepNavy, modifier = Modifier.size(44.dp))
                Text(bi("App Locked", "செயலி பூட்டப்பட்டுள்ளது", lang), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 8 && it.all { c -> c.isDigit() }) pin = it },
                    label = { Text(bi("Enter PIN", "PIN உள்ளிடவும்", lang)) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown && ev.key == Key.Enter && pin.length >= 4) {
                            scope.launch {
                                if (!onUnlock(pin)) error = bi("Incorrect PIN", "தவறான PIN", lang)
                            }
                            true
                        } else false
                    },
                )
                error?.let { Text(it, color = DesktopPalette.StatusFailRed, style = MaterialTheme.typography.bodySmall) }
                Button(
                    onClick = {
                        scope.launch {
                            if (!onUnlock(pin)) error = bi("Incorrect PIN", "தவறான PIN", lang)
                        }
                    },
                    enabled = pin.length >= 4,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(bi("Unlock", "திற", lang))
                }
            }
        }
    }
}

@Composable
fun DesktopMainShell(
    controller: DesktopAppController,
    state: DesktopUiState,
) {
    val lang = state.settings.appLanguage

    Row(modifier = Modifier.fillMaxSize().background(DesktopPalette.SkySurface)) {
        // ── Left Navigation Rail / Sidebar ───────────────────────────────────
        Surface(
            color = DesktopPalette.DeepNavyDark,
            modifier = Modifier.width(248.dp).fillMaxHeight(),
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(8.dp),
                ) {
                    Box(
                        modifier = Modifier.size(36.dp).clip(CircleShape).background(DesktopPalette.TealAccent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.AccountBalance, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text("MPCS Audit", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text("Desktop v1.0.0", color = Color(0xFFB0C9E2), style = MaterialTheme.typography.labelSmall)
                    }
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.15f), modifier = Modifier.padding(vertical = 8.dp))

                Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DesktopNavRoute.entries.forEach { route ->
                        val selected = route == state.currentRoute
                        val bg = if (selected) DesktopPalette.TealAccent else Color.Transparent
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(bg)
                                .clickable { controller.navigate(route) }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            Icon(routeIcon(route), contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text(
                                route.label(lang),
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }

                // Live language quick switcher at bottom of sidebar
                HorizontalDivider(color = Color.White.copy(alpha = 0.15f), modifier = Modifier.padding(vertical = 8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    listOf(AppLanguage.EN to "EN", AppLanguage.TA to "தமிழ்", AppLanguage.BILINGUAL to "BI").forEach { (l, label) ->
                        val active = lang == l
                        FilterChip(
                            selected = active,
                            onClick = { controller.setAppLanguage(l) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DesktopPalette.GoldBadge,
                                selectedLabelColor = DesktopPalette.DeepNavyDark,
                                labelColor = Color.White,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // ── Main Content Area ────────────────────────────────────────────────
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            // Top Gradient Context Bar
            Box(
                modifier = Modifier.fillMaxWidth().background(DesktopPalette.headerGradient()).padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            state.currentRoute.label(lang),
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        val ctx = buildString {
                            state.selectedSociety?.let { append("${it.code} – ${it.nameEn}") }
                                ?: append(bi("No society selected", "சங்கம் தேர்ந்தெடுக்கப்படவில்லை", lang))
                            state.selectedYear?.let { append("  |  ${it.label} (${it.status.name})") }
                        }
                        Text(ctx, style = MaterialTheme.typography.bodySmall, color = Color(0xFFD6E4F5))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        state.auditResult?.let { res ->
                            val passed = res.checkReport.canExportFinalReport
                            AssistChip(
                                onClick = { controller.navigate(DesktopNavRoute.CHECKS) },
                                label = {
                                    Text(
                                        if (passed) bi("Checks PASS", "சரிபார்ப்பு தேர்ச்சி", lang)
                                        else bi("Checks FAIL", "சரிபார்ப்பு தோல்வி", lang),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = if (passed) DesktopPalette.StatusPassGreen else DesktopPalette.StatusFailRed,
                                ),
                            )
                        }
                        if (state.hasPin) {
                            IconButton(onClick = { controller.lockNow() }) {
                                Icon(Icons.Default.Lock, contentDescription = "Lock", tint = Color.White)
                            }
                        }
                    }
                }
            }

            // Status / Error banners
            state.statusBanner?.let { msg ->
                Surface(color = DesktopPalette.StatusPassBg, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(msg, color = DesktopPalette.StatusPassGreen, fontWeight = FontWeight.Medium)
                        TextButton(onClick = { controller.clearBanners() }) { Text("OK") }
                    }
                }
            }
            state.errorBanner?.let { err ->
                Surface(color = DesktopPalette.StatusFailBg, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(err, color = DesktopPalette.StatusFailRed, fontWeight = FontWeight.Medium)
                        TextButton(onClick = { controller.clearBanners() }) { Text("Dismiss") }
                    }
                }
            }

            // Per-screen first-time guide card
            if (state.currentRoute !in state.dismissedGuides) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DesktopPalette.EmeraldTint),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Lightbulb, contentDescription = null, tint = DesktopPalette.TealAccent)
                            Text(state.currentRoute.guide(lang), style = MaterialTheme.typography.bodySmall, color = Color(0xFF004D40))
                        }
                        TextButton(onClick = { controller.dismissGuide(state.currentRoute) }) {
                            Text(bi("Got it", "புரிந்தது", lang))
                        }
                    }
                }
            }

            // Active workspace screen
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                when (state.currentRoute) {
                    DesktopNavRoute.SOCIETIES -> SocietiesScreen(controller, state, lang)
                    DesktopNavRoute.OPENING -> OpeningScreen(controller, state, lang)
                    DesktopNavRoute.MILK -> MilkScreen(controller, state, lang)
                    DesktopNavRoute.DAYBOOK -> DayBookScreen(controller, state, lang)
                    DesktopNavRoute.BANK -> BankScreen(controller, state, lang)
                    DesktopNavRoute.UNION -> UnionScreen(controller, state, lang)
                    DesktopNavRoute.SCHEDULES -> SchedulesScreen(controller, state, lang)
                    DesktopNavRoute.STOCK_MANUAL -> StockManualScreen(controller, state, lang)
                    DesktopNavRoute.STATEMENTS -> StatementsScreen(state, lang)
                    DesktopNavRoute.CHECKS -> CheckCentreScreen(controller, state, lang)
                    DesktopNavRoute.REPORT -> ReportExportScreen(controller, state, lang)
                    DesktopNavRoute.SETTINGS -> SettingsBackupScreen(controller, state, lang)
                }
            }
        }
    }
}

private fun routeIcon(route: DesktopNavRoute): ImageVector = when (route) {
    DesktopNavRoute.SOCIETIES -> Icons.Default.Business
    DesktopNavRoute.OPENING -> Icons.Default.PlaylistAddCheck
    DesktopNavRoute.MILK -> Icons.Default.LocalDrink
    DesktopNavRoute.DAYBOOK -> Icons.Default.MenuBook
    DesktopNavRoute.BANK -> Icons.Default.AccountBalance
    DesktopNavRoute.UNION -> Icons.Default.Hub
    DesktopNavRoute.SCHEDULES -> Icons.Default.TableChart
    DesktopNavRoute.STOCK_MANUAL -> Icons.Default.Inventory2
    DesktopNavRoute.STATEMENTS -> Icons.Default.Assessment
    DesktopNavRoute.CHECKS -> Icons.Default.FactCheck
    DesktopNavRoute.REPORT -> Icons.Default.PictureAsPdf
    DesktopNavRoute.SETTINGS -> Icons.Default.Settings
}

private fun pickOpenFile(title: String, ext: String): File? {
    val fd = FileDialog(null as Frame?, title, FileDialog.LOAD)
    fd.file = "*.$ext"
    fd.isVisible = true
    return fd.directory?.let { dir -> fd.file?.let { f -> File(dir, f) } }
}

private fun pickSaveFile(title: String, defaultName: String): File? {
    val fd = FileDialog(null as Frame?, title, FileDialog.SAVE)
    fd.file = defaultName
    fd.isVisible = true
    return fd.directory?.let { dir -> fd.file?.let { f -> File(dir, f) } }
}

// ── Screen 1: Societies & Years ──────────────────────────────────────────────

@Composable
private fun SocietiesScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage) {
    var code by remember { mutableStateOf("") }
    var nameEn by remember { mutableStateOf("") }
    var nameTa by remember { mutableStateOf("") }
    var yearLabel by remember { mutableStateOf("2024-25") }
    var cfLabel by remember { mutableStateOf("2025-26") }

    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxSize()) {
        // Left: Societies list + create + import .msar
        Card(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Column(modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(bi("Societies", "சங்கங்கள்", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                state.societies.forEach { soc ->
                    val selected = soc.id == state.selectedSocietyId
                    Surface(
                        color = if (selected) DesktopPalette.EmeraldTint else DesktopPalette.SkySurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().clickable { controller.selectSociety(soc.id) },
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("${soc.code} – ${soc.nameEn}", fontWeight = FontWeight.Bold)
                            Text(soc.nameTa, style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                        }
                    }
                }
                HorizontalDivider()
                Text(bi("New Society", "புதிய சங்கம்", lang), fontWeight = FontWeight.Bold)
                OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Code (e.g. TPD728)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = nameEn, onValueChange = { nameEn = it }, label = { Text("Name (English)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = nameTa, onValueChange = { nameTa = it }, label = { Text("Name (Tamil)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        if (code.isNotBlank() && nameEn.isNotBlank()) {
                            controller.createSociety(code, nameEn, nameTa)
                            code = ""; nameEn = ""; nameTa = ""
                        }
                    }) { Text(bi("Create Society", "சங்கம் உருவாக்கு", lang)) }
                    OutlinedButton(onClick = {
                        pickOpenFile("Import .msar Backup", "msar")?.let { f ->
                            controller.importMsarFile(f, null)
                        }
                    }) { Text(bi("Import .msar", ".msar இறக்குமதி", lang)) }
                }
            }
        }

        // Right: Years for selected society
        Card(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Column(modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(bi("Financial Years", "நிதி ஆண்டுகள்", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                state.yearsForSociety.forEach { yr ->
                    val selected = yr.id == state.selectedYearId
                    Surface(
                        color = if (selected) DesktopPalette.EmeraldTint else DesktopPalette.SkySurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().clickable { controller.selectYear(yr.id) },
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(yr.label, fontWeight = FontWeight.Bold)
                                Text("${yr.startDateIso} → ${yr.endDateIso}", style = MaterialTheme.typography.bodySmall)
                            }
                            Badge(containerColor = if (yr.isLocked) DesktopPalette.StatusFailRed else DesktopPalette.StatusPassGreen) {
                                Text(yr.status.name, color = Color.White, modifier = Modifier.padding(4.dp))
                            }
                        }
                    }
                }
                if (state.selectedSocietyId != null) {
                    HorizontalDivider()
                    OutlinedTextField(value = yearLabel, onValueChange = { yearLabel = it }, label = { Text("New Year Label (e.g. 2024-25)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(onClick = {
                        val parts = yearLabel.split("-")
                        val startY = parts.firstOrNull()?.toIntOrNull() ?: 2024
                        controller.createYear(state.selectedSocietyId, yearLabel, "$startY-04-01", "${startY + 1}-03-31")
                    }) { Text(bi("Create Year", "ஆண்டு உருவாக்கு", lang)) }
                }
                if (state.selectedYear != null) {
                    HorizontalDivider()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { controller.closeSelectedYear() }, enabled = !state.isYearLocked) {
                            Text(bi("Close Year", "ஆண்டை மூடு", lang))
                        }
                        OutlinedButton(onClick = { controller.reopenSelectedYear() }, enabled = state.isYearLocked) {
                            Text(bi("Reopen", "மீண்டும் திற", lang))
                        }
                    }
                    if (state.isYearLocked) {
                        OutlinedTextField(value = cfLabel, onValueChange = { cfLabel = it }, label = { Text("Carry-Forward Next Year") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button(onClick = {
                            val startY = cfLabel.split("-").firstOrNull()?.toIntOrNull() ?: 2025
                            controller.carryForwardSelectedYear(cfLabel, "$startY-04-01", "${startY + 1}-03-31")
                        }) { Text(bi("Carry Forward", "முன்னெடுத்துச் செல்", lang)) }
                    }
                }
            }
        }
    }
}

// ── Screen 2: Opening Balances ───────────────────────────────────────────────

@Composable
private fun OpeningScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage) {
    val input = state.auditInput ?: return NoYearPrompt(lang)
    var selectedKind by remember { mutableStateOf(OpeningKind.CASH_OB) }
    var amountRaw by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                var expanded by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { expanded = true }) { Text(selectedKind.name) }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        OpeningKind.entries.forEach { k ->
                            DropdownMenuItem(text = { Text(k.name) }, onClick = { selectedKind = k; expanded = false })
                        }
                    }
                }
                OutlinedTextField(
                    value = amountRaw,
                    onValueChange = { amountRaw = it },
                    label = { Text(bi("Amount (₹, Tamil digits OK)", "தொகை (₹)", lang)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { controller.saveOpeningBalance(selectedKind, null, amountRaw); amountRaw = "" },
                    enabled = !state.isYearLocked,
                ) { Text(bi("Save", "சேமி", lang)) }
            }
        }
        Card(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(input.openingBalances) { ob ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(ob.kind.name, fontWeight = FontWeight.Medium)
                        Text(fmtMoney(ob.amount), fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

// ── Screen 3: Milk Data ──────────────────────────────────────────────────────

@Composable
private fun MilkScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage) {
    val input = state.auditInput ?: return NoYearPrompt(lang)
    var pLitres by remember { mutableStateOf("") }
    var pAmt by remember { mutableStateOf("") }
    var sLitres by remember { mutableStateOf("") }
    var sAmt by remember { mutableStateOf("") }
    var sType by remember { mutableStateOf(MilkSaleType.LOCAL) }

    val purchaseHead = input.heads.firstOrNull { it.kind == HeadKind.MILK_PURCHASE }?.id ?: input.heads.firstOrNull()?.id ?: "milk_purchase"
    val creditorHead = input.heads.firstOrNull { it.kind == HeadKind.CREDITOR }?.id ?: purchaseHead
    val saleHead = input.heads.firstOrNull { it.kind == HeadKind.MILK_SALE }?.id ?: purchaseHead

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(bi("Milk Purchase", "பால் கொள்முதல்", lang), fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = pLitres, onValueChange = { pLitres = it }, label = { Text("Litres") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = pAmt, onValueChange = { pAmt = it }, label = { Text("Amount (₹)") }, modifier = Modifier.weight(1f), singleLine = true)
                    Button(onClick = { controller.saveMilkPurchase(purchaseHead, creditorHead, pLitres, pAmt); pLitres = ""; pAmt = "" }, enabled = !state.isYearLocked) {
                        Text(bi("Add", "சேர்", lang))
                    }
                }
                input.milkPurchases.forEach { mp ->
                    Text("• ${mp.litres.centiLitres / 100.0} L  —  ${fmtMoney(mp.amount)}")
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(bi("Milk Sales", "பால் விற்பனை", lang), fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    var exp by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { exp = true }) { Text(sType.name) }
                        DropdownMenu(expanded = exp, onDismissRequest = { exp = false }) {
                            MilkSaleType.entries.forEach { t -> DropdownMenuItem(text = { Text(t.name) }, onClick = { sType = t; exp = false }) }
                        }
                    }
                    OutlinedTextField(value = sLitres, onValueChange = { sLitres = it }, label = { Text("Litres") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = sAmt, onValueChange = { sAmt = it }, label = { Text("Amount (₹)") }, modifier = Modifier.weight(1f), singleLine = true)
                    Button(onClick = { controller.saveMilkSale(sType, saleHead, sLitres, sAmt); sLitres = ""; sAmt = "" }, enabled = !state.isYearLocked) {
                        Text(bi("Add", "சேர்", lang))
                    }
                }
                input.milkSales.forEach { ms ->
                    Text("• ${ms.saleType.name}: ${ms.litres.centiLitres / 100.0} L  —  ${fmtMoney(ms.amount)}")
                }
            }
        }
    }
}

// ── Screen 4: Day Book ───────────────────────────────────────────────────────

@Composable
private fun DayBookScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage) {
    val input = state.auditInput ?: return NoYearPrompt(lang)
    var part by remember { mutableStateOf(DayBookPart.RECEIPT) }
    var cat by remember { mutableStateOf(DayBookCategory.R1B_DIRECT_INCOME_MISC) }
    var headId by remember(input.heads) { mutableStateOf(input.heads.firstOrNull()?.id.orEmpty()) }
    var amountRaw by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DayBookPart.entries.forEach { p ->
                        FilterChip(selected = part == p, onClick = {
                            part = p
                            cat = if (p == DayBookPart.RECEIPT) DayBookCategory.R1B_DIRECT_INCOME_MISC else DayBookCategory.P2A_TRADE_EXPENSE
                        }, label = { Text(p.name) })
                    }
                    var expCat by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { expCat = true }) { Text(cat.name) }
                        DropdownMenu(expanded = expCat, onDismissRequest = { expCat = false }) {
                            DayBookCategory.entries.forEach { c -> DropdownMenuItem(text = { Text(c.name) }, onClick = { cat = c; expCat = false }) }
                        }
                    }
                    var expHead by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { expHead = true }) {
                            Text(input.heads.firstOrNull { it.id == headId }?.nameEn ?: "Head")
                        }
                        DropdownMenu(expanded = expHead, onDismissRequest = { expHead = false }) {
                            input.heads.take(40).forEach { h -> DropdownMenuItem(text = { Text("${h.nameEn} (${h.schedule.name})") }, onClick = { headId = h.id; expHead = false }) }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amountRaw, onValueChange = { amountRaw = it }, label = { Text("Amount (₹)") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note") }, modifier = Modifier.weight(1f), singleLine = true)
                    Button(onClick = { controller.addDayBookEntry(part, cat, headId, amountRaw, note); amountRaw = ""; note = "" }, enabled = !state.isYearLocked) {
                        Text(bi("Save", "சேமி", lang))
                    }
                }
            }
        }
        Card(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(modifier = Modifier.padding(16.dp)) {
                items(input.dayBookEntries, key = { it.id }) { e ->
                    val hName = input.heads.firstOrNull { it.id == e.headId }?.nameEn ?: e.headId
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${e.part.name} · ${e.category.name} · $hName ${if (e.note.isNotBlank()) "(${e.note})" else ""}")
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(fmtMoney(e.amount), fontWeight = FontWeight.Bold)
                            if (!state.isYearLocked) {
                                IconButton(onClick = { controller.deleteDayBookEntry(e.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = DesktopPalette.StatusFailRed)
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

// ── Screen 5: Bank ───────────────────────────────────────────────────────────

@Composable
private fun BankScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage) {
    val input = state.auditInput ?: return NoYearPrompt(lang)
    var side by remember { mutableStateOf(BankSide.CREDIT) }
    var cat by remember { mutableStateOf(BankCategory.C_UNION_BILL_PAYMENT) }
    var headId by remember(input.heads) { mutableStateOf(input.heads.firstOrNull()?.id.orEmpty()) }
    var amountRaw by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BankSide.entries.forEach { s ->
                        FilterChip(selected = side == s, onClick = {
                            side = s
                            cat = if (s == BankSide.DEBIT) BankCategory.D_CASH_WITHDRAWN else BankCategory.C_UNION_BILL_PAYMENT
                        }, label = { Text(s.name) })
                    }
                    var expCat by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { expCat = true }) { Text(cat.name) }
                        DropdownMenu(expanded = expCat, onDismissRequest = { expCat = false }) {
                            BankCategory.entries.forEach { c -> DropdownMenuItem(text = { Text(c.name) }, onClick = { cat = c; expCat = false }) }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amountRaw, onValueChange = { amountRaw = it }, label = { Text("Amount (₹)") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note") }, modifier = Modifier.weight(1f), singleLine = true)
                    Button(onClick = { controller.addBankEntry(side, cat, headId, amountRaw, note); amountRaw = ""; note = "" }, enabled = !state.isYearLocked) {
                        Text(bi("Save", "சேமி", lang))
                    }
                }
            }
        }
        Card(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(modifier = Modifier.padding(16.dp)) {
                items(input.bankEntries, key = { it.id }) { e ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${e.side.name} · ${e.category.name} ${if (e.note.isNotBlank()) "(${e.note})" else ""}")
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(fmtMoney(e.amount), fontWeight = FontWeight.Bold)
                            if (!state.isYearLocked) {
                                IconButton(onClick = { controller.deleteBankEntry(e.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = DesktopPalette.StatusFailRed)
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

// ── Screen 6: Union ──────────────────────────────────────────────────────────

@Composable
private fun UnionScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage) {
    val input = state.auditInput ?: return NoYearPrompt(lang)
    val res = state.auditResult
    var pendingRaw by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = pendingRaw, onValueChange = { pendingRaw = it }, label = { Text(bi("Union Pending Due (₹)", "ஒன்றிய நிலுவை (₹)", lang)) }, modifier = Modifier.weight(1f), singleLine = true)
                Button(onClick = { controller.saveUnionPendingDue(pendingRaw); pendingRaw = "" }, enabled = !state.isYearLocked) {
                    Text(bi("Update", "புதுப்பி", lang))
                }
            }
        }
        res?.unionReconciliation?.let { u ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(bi("Union 3-Section Reconciliation", "ஒன்றிய 3-பிரிவு சமன்பாடு", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    SummaryRow("Net Last Year Receivable (A)", u.netLastYearReceivableA)
                    SummaryRow("Net Current Year Receivable (B)", u.netCurrentYearReceivableB)
                    SummaryRow("Net Pending Due (C)", u.netPendingDueC)
                    HorizontalDivider()
                    SummaryRow("Calculated Union Receipt (A+B-C)", u.calculatedUnionReceipt, bold = true)
                    SummaryRow("Bank Entered Union Receipt", u.bankEnteredUnionReceipt, bold = true)
                    SummaryRow("Receipt Difference", u.receiptDifference, bold = true)
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(bi("Union Lines (${input.unionLines.size})", "ஒன்றிய வரிகள்", lang), fontWeight = FontWeight.Bold)
                input.unionLines.forEach { l ->
                    SummaryRow("${l.section.name} · ${l.direction.name} · ${l.category.name}", l.amount)
                }
            }
        }
    }
}

// ── Screen 7: Schedules 1-8 ──────────────────────────────────────────────────

@Composable
private fun SchedulesScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage) {
    val res = state.auditResult ?: return NoYearPrompt(lang)
    var selectedSch by remember { mutableStateOf(ScheduleId.SCH_1_TRADING_EXPENSES) }
    var newHeadName by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            AUDIT_SCHEDULE_IDS.forEach { sch ->
                FilterChip(
                    selected = selectedSch == sch,
                    onClick = { selectedSch = sch },
                    label = { Text("Sch ${sch.scheduleNumber()}") },
                )
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = newHeadName, onValueChange = { newHeadName = it }, label = { Text("Add Custom Head in Sch ${selectedSch.scheduleNumber()}") }, modifier = Modifier.weight(1f), singleLine = true)
                Button(onClick = {
                    if (newHeadName.isNotBlank()) {
                        controller.addManualHead(selectedSch, HeadKind.EXPENSE, newHeadName, newHeadName)
                        newHeadName = ""
                    }
                }, enabled = !state.isYearLocked) { Text("Add Head") }
            }
        }
        val schRes = res.schedules[selectedSch]
        Card(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (schRes == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No rows") }
            } else {
                LazyColumn(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(schRes.rows) { row ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${row.slNo}. ${if (lang == AppLanguage.TA) row.labelTa else row.labelEn}", modifier = Modifier.weight(2f))
                            Text("A: ${fmtMoney(row.colA)}", modifier = Modifier.weight(1f))
                            Text("B: ${fmtMoney(row.colB)}", modifier = Modifier.weight(1f))
                            Text("C: ${fmtMoney(row.colC)}", modifier = Modifier.weight(1f))
                            Text("End: ${fmtMoney(row.closingOrTotal)}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

// ── Screen 8: Stock & Manual ─────────────────────────────────────────────────

@Composable
private fun StockManualScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage) {
    val input = state.auditInput ?: return NoYearPrompt(lang)
    var depRaw by remember { mutableStateOf("") }
    var provRaw by remember { mutableStateOf("") }
    var liabRaw by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(bi("Manual Adjustments", "கையேடு சரிசெய்தல்கள்", lang), fontWeight = FontWeight.Bold)
                Text("Current: Dep=${fmtMoney(input.manualAdjustments.depreciation)}, Prov=${fmtMoney(input.manualAdjustments.otherProvisions)}, Liab=${fmtMoney(input.manualAdjustments.otherLiabilities)}")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = depRaw, onValueChange = { depRaw = it }, label = { Text("Depreciation (₹)") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = provRaw, onValueChange = { provRaw = it }, label = { Text("Provisions (₹)") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = liabRaw, onValueChange = { liabRaw = it }, label = { Text("Other Liab (₹)") }, modifier = Modifier.weight(1f), singleLine = true)
                    Button(onClick = { controller.saveManualAdjustments(depRaw, provRaw, liabRaw) }, enabled = !state.isYearLocked) {
                        Text(bi("Save", "சேமி", lang))
                    }
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Stock Items (${input.stockItems.size}) & Fixed Deposits (${input.fixedDeposits.size})", fontWeight = FontWeight.Bold)
                input.stockItems.forEach { s -> SummaryRow("${if (s.isOpening) "[OB]" else "[CB]"} ${s.nameEn}", s.value) }
                input.fixedDeposits.forEach { fd -> SummaryRow("FD ${fd.bankName} #${fd.fdNumber}", fd.ob + fd.placed - fd.matured) }
            }
        }
    }
}

// ── Screen 9: Statements ─────────────────────────────────────────────────────

@Composable
private fun StatementsScreen(state: DesktopUiState, lang: AppLanguage) {
    val res = state.auditResult ?: return NoYearPrompt(lang)
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf("R&C", "Trading", "P&L", "Balance Sheet")

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            tabs.forEachIndexed { idx, title -> Tab(selected = tab == idx, onClick = { tab = idx }, text = { Text(title) }) }
        }
        Card(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val (leftTitle, leftRows, leftTotal, rightTitle, rightRows, rightTotal) = when (tab) {
                0 -> StatementViewData("Receipts", res.rcReceipts, res.rcReceiptsTotal, "Charges", res.rcCharges, res.rcChargesTotal)
                1 -> StatementViewData("Expenditure", res.tradingExpenditure, res.tradingTotal, "Income", res.tradingIncome, res.tradingTotal)
                2 -> StatementViewData("Expenditure", res.plExpenditure, res.plTotal, "Income", res.plIncome, res.plTotal)
                else -> StatementViewData("Liabilities", res.bsLiabilities, res.bsLiabilitiesTotal, "Assets", res.bsAssets, res.bsAssetsTotal)
            }
            Row(modifier = Modifier.padding(16.dp).fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                StatementSideColumn(leftTitle, leftRows, leftTotal, lang, Modifier.weight(1f))
                VerticalDivider()
                StatementSideColumn(rightTitle, rightRows, rightTotal, lang, Modifier.weight(1f))
            }
        }
    }
}

private data class StatementViewData(
    val leftTitle: String, val leftRows: List<StatementLineResult>, val leftTotal: Money,
    val rightTitle: String, val rightRows: List<StatementLineResult>, val rightTotal: Money,
)

@Composable
private fun StatementSideColumn(title: String, rows: List<StatementLineResult>, total: Money, lang: AppLanguage, modifier: Modifier) {
    Column(modifier = modifier.fillMaxHeight()) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(rows) { r ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (lang == AppLanguage.TA) r.labelTa else r.labelEn, modifier = Modifier.weight(1.6f), style = MaterialTheme.typography.bodySmall)
                    Text(fmtMoney(r.priorAmount), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    Text(fmtMoney(r.currentAmount), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                }
            }
        }
        HorizontalDivider()
        Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Total ($title)", fontWeight = FontWeight.Bold)
            Text(fmtMoney(total), fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
        }
    }
}

// ── Screen 10: Check Centre ──────────────────────────────────────────────────

@Composable
private fun CheckCentreScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage) {
    val res = state.auditResult ?: return NoYearPrompt(lang)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
        items(res.checkReport.items) { item ->
            val (bg, fg) = when (item.status) {
                CheckStatus.PASS -> DesktopPalette.StatusPassBg to DesktopPalette.StatusPassGreen
                CheckStatus.WARNING -> DesktopPalette.StatusWarnBg to DesktopPalette.StatusWarnAmber
                CheckStatus.FAIL -> DesktopPalette.StatusFailBg to DesktopPalette.StatusFailRed
            }
            Card(colors = CardDefaults.cardColors(containerColor = bg), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${item.checkId} — ${item.status.name}", fontWeight = FontWeight.Bold, color = fg)
                        Text(if (lang == AppLanguage.TA) item.messageTa else item.messageEn, style = MaterialTheme.typography.bodySmall)
                        if (item.difference != Money.ZERO) {
                            Text("Diff: ${fmtMoney(item.difference)}", style = MaterialTheme.typography.labelSmall, color = fg)
                        }
                    }
                    TextButton(onClick = { controller.navigate(DesktopNavRoute.fromSourceScreen(item.targetScreen)) }) {
                        Text(bi("Go to Source", "மூலத்திற்குச் செல்", lang))
                    }
                }
            }
        }
    }
}

// ── Screen 11: Report & Export ───────────────────────────────────────────────

@Composable
private fun ReportExportScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage) {
    val input = state.auditInput ?: return NoYearPrompt(lang)
    var scopeSel by remember { mutableStateOf<ExportScope>(ExportScope.FullBundle) }
    var reportLang by remember(lang) { mutableStateOf(lang) }
    var allowDraft by remember { mutableStateOf(true) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(bi("Export Audit Report", "தணிக்கை அறிக்கை ஏற்றுமதி", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    ExportScope.FullBundle to "Full Bundle",
                    ExportScope.ReceiptsAndCharges to "R&C",
                    ExportScope.TradingAccount to "Trading",
                    ExportScope.ProfitAndLoss to "P&L",
                    ExportScope.BalanceSheet to "Balance Sheet",
                    ExportScope.UnionSheet to "Union",
                ).forEach { (sc, lbl) ->
                    FilterChip(selected = scopeSel == sc, onClick = { scopeSel = sc }, label = { Text(lbl) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Report Language:")
                AppLanguage.entries.forEach { l ->
                    FilterChip(selected = reportLang == l, onClick = { reportLang = l }, label = { Text(l.name) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = allowDraft, onCheckedChange = { allowDraft = it })
                Text(bi("Allow DRAFT watermark export if blocking checks fail", "சரிபார்ப்பு தோல்வியுற்றால் DRAFT ஏற்றுமதி அனுமதி", lang))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = {
                    pickSaveFile("Save PDF Report", "${input.society.code}_${input.year.label}_${scopeSel.fileSlug}.pdf")?.let { f ->
                        controller.exportReportPdf(f, scopeSel, reportLang, allowDraft)
                    }
                }) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(bi("Export PDF (Tamil/English)", "PDF ஏற்றுமதி", lang))
                }
                OutlinedButton(onClick = {
                    pickSaveFile("Save Excel Workbook", "${input.society.code}_${input.year.label}.xlsx")?.let { f ->
                        controller.exportReportXlsx(f, scopeSel, reportLang, allowDraft)
                    }
                }) {
                    Icon(Icons.Default.TableChart, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(bi("Export Excel (.xlsx)", "Excel (.xlsx) ஏற்றுமதி", lang))
                }
            }
        }
    }
}

// ── Screen 12: Settings & Backup ─────────────────────────────────────────────

@Composable
private fun SettingsBackupScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage) {
    var pinInput by remember { mutableStateOf("") }
    var msarPassword by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(bi("Language & Numerals", "மொழி & எண்கள்", lang), fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { l ->
                        FilterChip(selected = lang == l, onClick = { controller.setAppLanguage(l) }, label = { Text(l.name) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = state.settings.showTamilNumerals, onCheckedChange = { controller.toggleTamilNumerals(it) })
                    Spacer(Modifier.width(8.dp))
                    Text(bi("Show Tamil Numerals (௧, ௨, ௩)", "தமிழ் எண்கள் காட்டு", lang))
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(bi("App Lock (PBKDF2 + Windows DPAPI)", "செயலி பூட்டு", lang), fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = pinInput, onValueChange = { if (it.length <= 8 && it.all { c -> c.isDigit() }) pinInput = it }, label = { Text("4-8 digit PIN") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                    Button(onClick = { if (pinInput.length in 4..8) { controller.setPin(pinInput); pinInput = "" } }) { Text("Set PIN") }
                    if (state.hasPin) {
                        OutlinedButton(onClick = { controller.clearPin() }) { Text("Remove PIN") }
                    }
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = DesktopPalette.StatusWarnBg), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(bi("Portable Backup (.msar)", "கையடக்க காப்பு (.msar)", lang), fontWeight = FontWeight.Bold, color = DesktopPalette.StatusWarnAmber)
                Text(
                    bi(
                        "Local DPAPI backups on Windows are tied to your Windows user account on this PC. Always export a password-protected .msar to transfer between phone and PC.",
                        "Windows DPAPI காப்புகள் இந்த கணினி பயனருக்கு மட்டுமே உரியவை. தொலைபேசி மற்றும் கணினி இடையே மாற்ற கடவுச்சொல் பாதுகாக்கப்பட்ட .msar ஏற்றுமதி செய்யவும்.",
                        lang,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(value = msarPassword, onValueChange = { msarPassword = it }, label = { Text("Backup Password (optional for plain, min 4 chars for AES-256)") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val code = state.selectedSociety?.code ?: "MPCS"
                        val yr = state.selectedYear?.label ?: "audit"
                        pickSaveFile("Export .msar Backup", "${code}_${yr}.msar")?.let { f ->
                            controller.exportMsarFile(f, msarPassword.takeIf { it.isNotBlank() })
                        }
                    }) { Text(bi("Export .msar", ".msar ஏற்றுமதி", lang)) }
                    OutlinedButton(onClick = {
                        pickOpenFile("Import .msar Backup", "msar")?.let { f ->
                            controller.importMsarFile(f, msarPassword.takeIf { it.isNotBlank() })
                        }
                    }) { Text(bi("Import .msar", ".msar இறக்குமதி", lang)) }
                }
            }
        }
    }
}

@Composable
private fun NoYearPrompt(lang: AppLanguage) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            bi("Select or create a Society & Year in Societies first.", "முதலில் சங்கம் மற்றும் நிதி ஆண்டைத் தேர்ந்தெடுக்கவும்.", lang),
            style = MaterialTheme.typography.titleMedium,
            color = Color.Gray,
        )
    }
}

@Composable
private fun SummaryRow(label: String, money: Money, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(fmtMoney(money), fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)
    }
}

