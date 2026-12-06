package com.mpcs.audit.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.PlaylistAddCheck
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
import com.mpcs.audit.core.engine.AutoEntryExtractor
import com.mpcs.audit.core.engine.PostingRuleTable
import com.mpcs.audit.core.export.AUDIT_SCHEDULE_IDS
import com.mpcs.audit.core.export.ExportScope
import com.mpcs.audit.core.export.scheduleNumber
import com.mpcs.audit.core.model.assumptions.MilkSaleCounterTarget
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
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.12f)),
            modifier = Modifier.widthIn(max = 460.dp).padding(24.dp),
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
                    color = Color(0xFFE9EFF7),
                )
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)),
                    color = DesktopPalette.TealAccent,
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
    lockoutSeconds: () -> Long = { 0L },
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun tryUnlock() {
        val waitSec = lockoutSeconds()
        if (waitSec > 0L) {
            error = bi("Too many failed attempts. Wait ${waitSec}s.", "பல தவறான முயற்சிகள். ${waitSec}வி காத்திருக்கவும்.", lang)
            return
        }
        scope.launch {
            if (!onUnlock(pin)) {
                val postWait = lockoutSeconds()
                error = if (postWait > 0L) {
                    bi("Too many failed attempts. Wait ${postWait}s.", "பல தவறான முயற்சிகள். ${postWait}வி காத்திருக்கவும்.", lang)
                } else {
                    bi("Incorrect PIN", "தவறான PIN", lang)
                }
                pin = ""
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(DesktopPalette.splashGradient()),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = DesktopPalette.CardSurface),
            modifier = Modifier.widthIn(max = 400.dp).padding(24.dp),
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier.size(64.dp).clip(CircleShape).background(DesktopPalette.IndigoWash),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = DesktopPalette.DeepNavy, modifier = Modifier.size(32.dp))
                }
                Text(bi("App Locked", "செயலி பூட்டப்பட்டுள்ளது", lang), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 8 && it.all { c -> c.isDigit() }) pin = it },
                    label = { Text(bi("Enter PIN", "PIN உள்ளிடவும்", lang)) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown && ev.key == Key.Enter && pin.length >= 4) {
                            tryUnlock()
                            true
                        } else false
                    },
                )
                error?.let { Text(it, color = DesktopPalette.StatusFailRed, style = MaterialTheme.typography.bodySmall) }
                Button(
                    onClick = { tryUnlock() },
                    enabled = pin.length >= 4,
                    colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(bi("Unlock", "திற", lang))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopMainShell(
    controller: DesktopAppController,
    state: DesktopUiState,
) {
    val lang = state.settings.appLanguage
    var showWalkthrough by remember { mutableStateOf(false) }
    var autoShownTourOnce by remember { mutableStateOf(false) }

    LaunchedEffect(state.isInitializing, state.societies.size) {
        if (!state.isInitializing && state.societies.isEmpty() && !autoShownTourOnce) {
            autoShownTourOnce = true
            showWalkthrough = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(DesktopPalette.SkySurface)) {
        val sidebarWidth = if (maxWidth < 1150.dp) 224.dp else 256.dp
        val isWideContent = maxWidth >= 1120.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // ── Left Navigation Rail (30% Ai-iro Deep Japanese Indigo) ────────
            Surface(
                color = DesktopPalette.DeepNavyDark,
                modifier = Modifier.width(sidebarWidth).fillMaxHeight(),
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(8.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(38.dp).clip(CircleShape).background(DesktopPalette.TealAccent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.AccountBalance, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text("MPCS Audit", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text("Desktop v1.6.0", color = Color(0xFFC4D3E6), style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f), modifier = Modifier.padding(vertical = 8.dp))

                    Column(
                        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        var lastPhase: DesktopNavPhase? = null
                        DesktopNavRoute.entries.forEach { route ->
                            if (route.phase != lastPhase) {
                                lastPhase = route.phase
                                Text(
                                    text = route.phase.label(lang).uppercase(),
                                    color = Color(0xFF9EB4CE),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 10.dp, top = 10.dp, bottom = 4.dp),
                                )
                            }
                            val selected = route == state.currentRoute
                            val bg = if (selected) DesktopPalette.DeepNavyMid else Color.Transparent
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(bg)
                                    .clickable { controller.navigate(route) }
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(20.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(if (selected) DesktopPalette.TealAccent else Color.Transparent),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) DesktopPalette.TealAccent else Color.White.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "${route.stepIndex}",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Icon(routeIcon(route), contentDescription = null, tint = Color.White.copy(alpha = if (selected) 1f else 0.78f), modifier = Modifier.size(16.dp))
                                Text(
                                    route.label(lang),
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f), modifier = Modifier.padding(vertical = 8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        listOf(AppLanguage.EN to "EN", AppLanguage.TA to "தமிழ்", AppLanguage.BILINGUAL to "BI").forEach { (l, label) ->
                            val active = lang == l
                            FilterChip(
                                selected = active,
                                onClick = { controller.setAppLanguage(l) },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DesktopPalette.TealAccent,
                                    selectedLabelColor = Color.White,
                                    containerColor = Color.White.copy(alpha = 0.12f),
                                    labelColor = Color.White,
                                ),
                            )
                        }
                    }
                }
            }

            // ── Main Content Area (60% Shironeri Warm Washi) ─────────────────
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                // Top Header Bar (30% Ai-iro)
                Box(
                    modifier = Modifier.fillMaxWidth().background(DesktopPalette.headerGradient()).padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                state.currentRoute.label(lang),
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                            val ctx = buildString {
                                state.selectedSociety?.let { append("${it.code} – ${it.nameEn}") }
                                    ?: append(bi("No society selected", "சங்கம் தேர்ந்தெடுக்கப்படவில்லை", lang))
                                state.selectedYear?.let { append("  ·  ${it.label} (${it.status.name})") }
                            }
                            Text(ctx, style = MaterialTheme.typography.bodySmall, color = Color(0xFFE9EFF7))
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = { showWalkthrough = true },
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.12f),
                                    contentColor = Color.White,
                                ),
                            ) {
                                Icon(Icons.Default.CompassCalibration, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(bi("How It Works", "செயல்முறை வழிகாட்டி", lang), style = MaterialTheme.typography.labelMedium)
                            }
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

                // 12-Step Journey Progress Bar
                Row(
                    modifier = Modifier.fillMaxWidth().background(DesktopPalette.SubBarSurface).padding(horizontal = 20.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    DesktopNavRoute.entries.forEach { r ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    when {
                                        r == state.currentRoute -> DesktopPalette.TealAccent
                                        r.stepIndex < state.currentRoute.stepIndex -> DesktopPalette.DeepNavy
                                        else -> DesktopPalette.BorderSoft
                                    },
                                ),
                        )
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

                // Centered Scalable Content Workspace (max 1120.dp on 4K displays)
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        modifier = Modifier.widthIn(max = 1120.dp).fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Structured Contextual Pointer Strip on every screen
                        DesktopPointerStrip(
                            route = state.currentRoute,
                            lang = lang,
                            onNextClick = state.currentRoute.nextRoute()?.let { nxt -> { controller.navigate(nxt) } },
                        )

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (state.currentRoute) {
                                DesktopNavRoute.SOCIETIES -> SocietiesScreen(controller, state, lang, isWideContent)
                                DesktopNavRoute.OPENING -> OpeningScreen(controller, state, lang)
                                DesktopNavRoute.MILK -> MilkScreen(controller, state, lang, isWideContent)
                                DesktopNavRoute.DAYBOOK -> DayBookScreen(controller, state, lang)
                                DesktopNavRoute.BANK -> BankScreen(controller, state, lang)
                                DesktopNavRoute.UNION -> UnionScreen(controller, state, lang)
                                DesktopNavRoute.SCHEDULES -> SchedulesScreen(controller, state, lang)
                                DesktopNavRoute.STOCK_MANUAL -> StockManualScreen(controller, state, lang)
                                DesktopNavRoute.STATEMENTS -> StatementsScreen(controller, state, lang, isWideContent)
                                DesktopNavRoute.CHECKS -> CheckCentreScreen(controller, state, lang)
                                DesktopNavRoute.REPORT -> ReportExportScreen(controller, state, lang)
                                DesktopNavRoute.SETTINGS -> SettingsBackupScreen(controller, state, lang)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showWalkthrough) {
        DesktopWalkthroughDialog(lang = lang, onDismiss = { showWalkthrough = false })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DesktopPointerStrip(
    route: DesktopNavRoute,
    lang: AppLanguage,
    onNextClick: (() -> Unit)?,
) {
    var expanded by remember(route) { mutableStateOf(false) }

    Surface(
        color = DesktopPalette.IndigoWash,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, DesktopPalette.BorderSoft),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier.size(30.dp).clip(CircleShape).background(DesktopPalette.TealAccent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Lightbulb, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Step ${route.stepIndex} of ${DesktopNavRoute.entries.size} · ${route.phase.label(lang)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = DesktopPalette.TealAccent,
                    )
                    Text(
                        route.guide(lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = DesktopPalette.TextPrimary,
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { expanded = !expanded }) {
                        Text(if (expanded) bi("Hide Flow", "மறை", lang) else bi("Where it posts", "எங்கு பதிவாகும்", lang))
                    }
                    if (onNextClick != null) {
                        val nxt = route.nextRoute()!!
                        OutlinedButton(
                            onClick = onNextClick,
                            border = BorderStroke(1.2.dp, DesktopPalette.TealAccent),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = DesktopPalette.TealAccent),
                        ) {
                            Text(bi("Next: ${nxt.titleEn}", "அடுத்து: ${nxt.titleTa}", lang), style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
            AnimatedVisibility(visible = expanded) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, DesktopPalette.BorderSoft),
                ) {
                    Text(
                        text = route.postsTo(lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = DesktopPalette.DeepNavy,
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun DesktopWalkthroughDialog(lang: AppLanguage, onDismiss: () -> Unit) {
    data class StepItem(val title: String, val body: String, val pointer: String)
    val steps = listOf(
        StepItem(
            bi("1. Create Society or Import .msar", "1. சங்கத்தை உருவாக்கு அல்லது .msar ஏற்று", lang),
            bi(
                "Add a Milk Producers Co-operative Society once (registration code + English & Tamil names), or click Import .msar to load an audit directly from your Android phone.",
                "பால் கூட்டுறவு சங்கத்தை ஒருமுறை சேர்க்கவும், அல்லது உங்கள் Android தொலைபேசியிலிருந்து .msar கோப்பை ஏற்றவும்.",
                lang,
            ),
            bi("Pointer: Societies & Years (Step 1) holds all financial years for each society.", "வழிகாட்டி: சங்கம் & ஆண்டுகள் (படி 1) அனைத்து ஆண்டுகளையும் நிர்வகிக்கும்.", lang),
        ),
        StepItem(
            bi("2. Select Financial Year & Opening Balances", "2. நிதி ஆண்டு & தொடக்க இருப்பு", lang),
            bi(
                "Create a financial year (1 Apr – 31 Mar) or Carry Forward a closed prior year, then fill Opening Balances (Cash, Bank, Share Capital, Undivided Profit & Schedule O/Bs).",
                "நிதி ஆண்டை உருவாக்கவும் (அல்லது முந்தைய ஆண்டிலிருந்து Carry Forward), பின் தொடக்க இருப்புகளை உள்ளிடவும்.",
                lang,
            ),
            bi("Pointer: All amounts accept both English and Tamil digits (௧, ௨, ௩).", "வழிகாட்டி: தமிழ் மற்றும் ஆங்கில எண்கள் இரண்டையும் உள்ளிடலாம்.", lang),
        ),
        StepItem(
            bi("3. Enter Daily Ledgers (Steps 3 to 6)", "3. அன்றாட ஏடுகள் (படிகள் 3 முதல் 6)", lang),
            bi(
                "Record Milk Purchase & Sales, Cash Day Book, Bank Debits/Credits, and Union Deductions & Additions in order. Cross-postings update live.",
                "பால் கொள்முதல்/விற்பனை, நாள் புத்தகம், வங்கி மற்றும் ஒன்றிய கழிவு/சேர்ப்புகளை வரிசையாக உள்ளிடவும்.",
                lang,
            ),
            bi("Pointer: Use Tab to move between fields and 'Next →' on the top guide bar.", "வழிகாட்டி: மேல் உள்ள 'அடுத்து →' பொத்தான் மூலம் எளிதாக அடுத்த படிக்குச் செல்லலாம்.", lang),
        ),
        StepItem(
            bi("4. Schedules, Stock & Statements (Steps 7 to 9)", "4. அட்டவணைகள், சரக்கு & அறிக்கைகள்", lang),
            bi(
                "Add year-end dues in Schedules 1–9, update Closing Stock/FDs/Depreciation, then compare Prior vs Current figures across R&C, Trading, P&L & Balance Sheet.",
                "அட்டவணைகள் 1–9 ஆண்டிறுதி நிலுவை, சரக்கு, FD, தேய்மானம் சேர்த்து அறிக்கைகளை ஒப்பிட்டுப் பார்க்கவும்.",
                lang,
            ),
            bi("Pointer: This desktop app runs the exact Kotlin accounting engine shared with Android.", "வழிகாட்டி: Android மற்றும் Desktop இரண்டும் ஒரே கணக்கீட்டு இயந்திரத்தைப் பயன்படுத்துகின்றன.", lang),
        ),
        StepItem(
            bi("5. Clear Checks, Export & Back Up (.msar)", "5. சரிபார்ப்பு, ஏற்றுமதி & காப்பு (.msar)", lang),
            bi(
                "Verify all checks pass in Check Centre (click Go Fix to jump straight to issues), export bilingual PDF / formula Excel (.xlsx), close the year, and export a password-protected .msar.",
                "சரிபார்ப்பு மையத்தில் அனைத்தும் PASS ஆனதும் தமிழ்/ஆங்கில PDF மற்றும் Excel (.xlsx) ஏற்றுமதி செய்து .msar காப்பு எடுக்கவும்.",
                lang,
            ),
            bi("Pointer: Press Ctrl/Click 'How It Works' in the top bar anytime to reopen this tour.", "வழிகாட்டி: எப்போது வேண்டுமானாலும் மேல் பட்டையில் 'செயல்முறை வழிகாட்டி' மூலம் மீண்டும் காணலாம்.", lang),
        ),
    )

    var idx by remember { mutableStateOf(0) }
    val cur = steps[idx]

    AlertDialog(
        containerColor = DesktopPalette.SkySurface,
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(bi("How MPCS Audit Desktop Works", "பால் சங்க தணிக்கை செயலி வழிகாட்டி", lang), color = DesktopPalette.DeepNavy, fontWeight = FontWeight.Bold)
                Text("Step ${idx + 1} / ${steps.size}", style = MaterialTheme.typography.labelMedium, color = DesktopPalette.TealAccent)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.widthIn(max = 520.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    steps.indices.forEach { i ->
                        Box(
                            modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(
                                when {
                                    i == idx -> DesktopPalette.TealAccent
                                    i < idx -> DesktopPalette.DeepNavy
                                    else -> DesktopPalette.BorderSoft
                                },
                            ),
                        )
                    }
                }
                Surface(color = DesktopPalette.IndigoWash, shape = MaterialTheme.shapes.medium) {
                    Text(cur.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy, modifier = Modifier.fillMaxWidth().padding(12.dp))
                }
                Text(cur.body, style = MaterialTheme.typography.bodyMedium, color = DesktopPalette.TextPrimary)
                Surface(
                    color = DesktopPalette.EmeraldTint,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, DesktopPalette.TealAccent.copy(alpha = 0.4f)),
                ) {
                    Text(cur.pointer, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = DesktopPalette.TextPrimary, modifier = Modifier.fillMaxWidth().padding(10.dp))
                }
            }
        },
        confirmButton = {
            if (idx < steps.lastIndex) {
                Button(onClick = { idx++ }, colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent)) {
                    Text(bi("Next", "அடுத்து", lang))
                }
            } else {
                Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.DeepNavy)) {
                    Text(bi("Start Auditing", "தொடங்கு", lang))
                }
            }
        },
        dismissButton = {
            if (idx > 0) {
                TextButton(onClick = { idx-- }) { Text(bi("Previous", "முந்தைய", lang)) }
            } else {
                TextButton(onClick = onDismiss) { Text(bi("Close", "மூடு", lang)) }
            }
        },
    )
}

private fun routeIcon(route: DesktopNavRoute): ImageVector = when (route) {
    DesktopNavRoute.SOCIETIES -> Icons.Default.Business
    DesktopNavRoute.OPENING -> Icons.AutoMirrored.Filled.PlaylistAddCheck
    DesktopNavRoute.MILK -> Icons.Default.LocalDrink
    DesktopNavRoute.DAYBOOK -> Icons.AutoMirrored.Filled.MenuBook
    DesktopNavRoute.BANK -> Icons.Default.AccountBalance
    DesktopNavRoute.UNION -> Icons.Default.Hub
    DesktopNavRoute.SCHEDULES -> Icons.Default.TableChart
    DesktopNavRoute.STOCK_MANUAL -> Icons.Default.Inventory2
    DesktopNavRoute.STATEMENTS -> Icons.Default.Assessment
    DesktopNavRoute.CHECKS -> Icons.AutoMirrored.Filled.FactCheck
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

@Composable
private fun cardColorsWhite() = CardDefaults.cardColors(containerColor = DesktopPalette.CardSurface)

// ── Screen 1: Societies & Years ──────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SocietiesScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage, isWide: Boolean) {
    var code by remember { mutableStateOf("") }
    var nameEn by remember { mutableStateOf("") }
    var nameTa by remember { mutableStateOf("") }
    var yearLabel by remember { mutableStateOf("2024-25") }
    var cfLabel by remember { mutableStateOf("2025-26") }

    val content: @Composable () -> Unit = {
        @Composable
        fun SocietiesCard(mod: Modifier) {
            Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = mod) {
                Column(modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(bi("Societies", "சங்கங்கள்", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
                    if (state.societies.isEmpty()) {
                        Surface(color = DesktopPalette.EmeraldTint, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                bi("No societies yet — add a society below or import a .msar backup from your phone.", "இன்னும் சங்கம் இல்லை — கீழே சேர்க்கவும் அல்லது .msar கோப்பை இறக்குமதி செய்யவும்.", lang),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                    state.societies.forEach { soc ->
                        val selected = soc.id == state.selectedSocietyId
                        Surface(
                            color = if (selected) DesktopPalette.IndigoWash else DesktopPalette.SkySurface,
                            border = BorderStroke(1.dp, if (selected) DesktopPalette.DeepNavy else DesktopPalette.BorderSoft),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth().clickable { controller.selectSociety(soc.id) },
                        ) {
                            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${soc.code} – ${soc.nameEn}", fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
                                    Text(soc.nameTa, style = MaterialTheme.typography.bodySmall, color = DesktopPalette.TextSecondary)
                                }
                                if (selected) {
                                    Surface(color = DesktopPalette.TealAccent, shape = RoundedCornerShape(6.dp)) {
                                        Text("ACTIVE", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = DesktopPalette.BorderSoft)
                    Text(bi("Create New Society", "புதிய சங்கம் உருவாக்கு", lang), fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Code (e.g. TPD728)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = nameEn, onValueChange = { nameEn = it }, label = { Text("Name (English)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = nameTa, onValueChange = { nameTa = it }, label = { Text("Name (Tamil)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent),
                            onClick = {
                                if (code.isNotBlank() && nameEn.isNotBlank()) {
                                    controller.createSociety(code, nameEn, nameTa)
                                    code = ""; nameEn = ""; nameTa = ""
                                }
                            },
                        ) { Text(bi("Create Society", "சங்கம் உருவாக்கு", lang)) }
                        OutlinedButton(onClick = {
                            pickOpenFile("Import .msar Backup", "msar")?.let { f -> controller.importMsarFile(f, null) }
                        }) { Text(bi("Import .msar", ".msar இறக்குமதி", lang)) }
                    }
                }
            }
        }

        @Composable
        fun YearsCard(mod: Modifier) {
            Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = mod) {
                Column(modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(bi("Financial Years", "நிதி ஆண்டுகள்", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
                    state.yearsForSociety.forEach { yr ->
                        val selected = yr.id == state.selectedYearId
                        Surface(
                            color = if (selected) DesktopPalette.IndigoWash else DesktopPalette.SkySurface,
                            border = BorderStroke(1.dp, if (selected) DesktopPalette.DeepNavy else DesktopPalette.BorderSoft),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth().clickable { controller.selectYear(yr.id) },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(yr.label, fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
                                    Text("${yr.startDateIso} → ${yr.endDateIso}", style = MaterialTheme.typography.bodySmall, color = DesktopPalette.TextSecondary)
                                }
                                Surface(
                                    color = if (yr.isLocked) DesktopPalette.StatusPassBg else DesktopPalette.StatusWarnBg,
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    Text(
                                        yr.status.name,
                                        color = if (yr.isLocked) DesktopPalette.StatusPassGreen else DesktopPalette.StatusWarnAmber,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                    if (state.selectedSocietyId != null) {
                        HorizontalDivider(color = DesktopPalette.BorderSoft)
                        OutlinedTextField(value = yearLabel, onValueChange = { yearLabel = it }, label = { Text("New Year Label (e.g. 2024-25)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.DeepNavy),
                            onClick = {
                                val parts = yearLabel.split("-")
                                val startY = parts.firstOrNull()?.toIntOrNull() ?: 2024
                                controller.createYear(state.selectedSocietyId, yearLabel, "$startY-04-01", "${startY + 1}-03-31")
                            },
                        ) { Text(bi("Create Year", "ஆண்டு உருவாக்கு", lang)) }
                    }
                    if (state.selectedYear != null) {
                        HorizontalDivider(color = DesktopPalette.BorderSoft)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent),
                                onClick = { controller.navigate(DesktopNavRoute.OPENING) },
                            ) { Text(bi("Open Opening Balances →", "தொடக்க இருப்பு திற →", lang)) }
                            OutlinedButton(onClick = { controller.closeSelectedYear() }, enabled = !state.isYearLocked) {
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

        if (isWide) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxSize()) {
                SocietiesCard(Modifier.weight(1f).fillMaxHeight())
                YearsCard(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                SocietiesCard(Modifier.fillMaxWidth())
                YearsCard(Modifier.fillMaxWidth())
            }
        }
    }
    content()
}

// ── Screen 2: Opening Balances ───────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpeningScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage) {
    val input = state.auditInput ?: return NoYearPrompt(lang)
    val headsById = remember(input.heads) { input.heads.associateBy { it.id } }

    fun scheduleFor(k: OpeningKind): ScheduleId? = when (k) {
        OpeningKind.SCH1_LAST_YEAR_DUE_C -> ScheduleId.SCH_1_TRADING_EXPENSES
        OpeningKind.SCH2_LAST_YEAR_DUE_C -> ScheduleId.SCH_2_EC_EXPENSES
        OpeningKind.SCH3_LAST_YEAR_DUE_C -> ScheduleId.SCH_3_MISC_INCOME
        OpeningKind.SCH4_CREDITOR_OB -> ScheduleId.SCH_4_SUNDRY_CREDITORS
        OpeningKind.SCH5_DEBTOR_OB -> ScheduleId.SCH_5_SUNDRY_DEBTORS
        OpeningKind.SCH6_PAYABLE_OB -> ScheduleId.SCH_6_NET_PROFIT_SHARE
        OpeningKind.SCH7_RESERVE_OB -> ScheduleId.SCH_7_RESERVES_FUNDS
        OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB -> ScheduleId.SCH_9_NON_STATUTORY_RESERVES
        OpeningKind.BANK_OB -> ScheduleId.BANK_ACCOUNT
        OpeningKind.FURNITURES_OB -> ScheduleId.FURNITURES
        OpeningKind.SHARE_INVESTMENT_OB -> ScheduleId.SHARE_INVESTMENTS
        else -> null
    }

    fun kindLabel(k: OpeningKind): String = when (k) {
        OpeningKind.CASH_OB -> bi("Cash in hand O/B", "கைரொக்கம் தொடக்க இருப்பு", lang)
        OpeningKind.BANK_OB -> bi("Cash at bank O/B", "வங்கி ரொக்கம் தொடக்க இருப்பு", lang)
        OpeningKind.SHARE_CAPITAL_OB -> bi("Share Capital O/B", "பங்கு மூலதனம் தொடக்க இருப்பு", lang)
        OpeningKind.FIXED_ASSETS_OB -> bi("Fixed Assets (net) O/B", "நிரந்தர சொத்துக்கள் O/B", lang)
        OpeningKind.FURNITURES_OB -> bi("Furnitures O/B", "தளவாடங்கள் O/B", lang)
        OpeningKind.SHARE_INVESTMENT_OB -> bi("Share Invested in Institutions O/B", "நிறுவனங்களில் பங்கு முதலீடு O/B", lang)
        OpeningKind.UNDIVIDED_PROFIT_OB -> bi("Undivided Profit O/B", "பிரிக்கப்படாத இலாபம் O/B", lang)
        OpeningKind.PROVISIONS_OB -> bi("Provisions O/B", "ஒதுக்கீடுகள் O/B", lang)
        OpeningKind.OTHER_LIABILITIES_OB -> bi("Other Liabilities O/B", "பிற பொறுப்புகள் O/B", lang)
        OpeningKind.ACCUMULATED_LOSS_OB -> bi("Accumulated Loss O/B", "திரண்ட நட்டம் O/B", lang)
        OpeningKind.SCH1_LAST_YEAR_DUE_C -> bi("Schedule 1 – Trading Last-Year Due", "அட்டவணை 1 – முந்தைய நிலுவை", lang)
        OpeningKind.SCH2_LAST_YEAR_DUE_C -> bi("Schedule 2 – E&C Last-Year Due", "அட்டவணை 2 – முந்தைய நிலுவை", lang)
        OpeningKind.SCH3_LAST_YEAR_DUE_C -> bi("Schedule 3 – Misc Income Last-Year Due", "அட்டவணை 3 – முந்தைய நிலுவை", lang)
        OpeningKind.SCH4_CREDITOR_OB -> bi("Sundry Creditors O/B (Sch 4)", "அட்டவணை 4 – கொடுபட வேண்டிய இனங்கள்", lang)
        OpeningKind.SCH5_DEBTOR_OB -> bi("Sundry Debtors O/B (Sch 5)", "அட்டவணை 5 – வரவேண்டிய இனங்கள்", lang)
        OpeningKind.SCH6_PAYABLE_OB -> bi("Schedule 6 – Payable O/B", "அட்டவணை 6 – கொடுக்க வேண்டியது", lang)
        OpeningKind.SCH7_RESERVE_OB -> bi("Schedule 7 – Reserves & Funds O/B", "அட்டவணை 7 – காப்பு நிதி", lang)
        OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB -> bi("Schedule 9 – Non-Statutory Reserves O/B", "அட்டவணை 9 – சட்டப்பூர்வமற்ற காப்பு நிதிகள்", lang)
    }

    val liabilityKinds = setOf(
        OpeningKind.SHARE_CAPITAL_OB, OpeningKind.SCH7_RESERVE_OB, OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB,
        OpeningKind.UNDIVIDED_PROFIT_OB, OpeningKind.SCH6_PAYABLE_OB, OpeningKind.SCH4_CREDITOR_OB,
        OpeningKind.SCH1_LAST_YEAR_DUE_C, OpeningKind.SCH2_LAST_YEAR_DUE_C,
        OpeningKind.PROVISIONS_OB, OpeningKind.OTHER_LIABILITIES_OB,
    )
    val structuredKindsMenu: List<Pair<String, List<OpeningKind>>> = listOf(
        bi("I. Liabilities – Capital & Reserves", "I. பொறுப்புகள் – மூலதனம் & நிதிகள்", lang) to listOf(
            OpeningKind.SHARE_CAPITAL_OB, OpeningKind.SCH7_RESERVE_OB, OpeningKind.SCH9_NON_STATUTORY_RESERVE_OB, OpeningKind.UNDIVIDED_PROFIT_OB,
        ),
        bi("I. Liabilities – Payables & Provisions", "I. பொறுப்புகள் – கொடுபட வேண்டியவை", lang) to listOf(
            OpeningKind.SCH6_PAYABLE_OB, OpeningKind.SCH4_CREDITOR_OB, OpeningKind.SCH1_LAST_YEAR_DUE_C,
            OpeningKind.SCH2_LAST_YEAR_DUE_C, OpeningKind.PROVISIONS_OB, OpeningKind.OTHER_LIABILITIES_OB,
        ),
        bi("II. Assets – Cash, Banks & Investments", "II. சொத்துக்கள் – ரொக்கம், வங்கிகள் & முதலீடுகள்", lang) to listOf(
            OpeningKind.CASH_OB, OpeningKind.BANK_OB, OpeningKind.SHARE_INVESTMENT_OB,
        ),
        bi("II. Assets – Debtors, Fixed Assets, Furnitures & Loss", "II. சொத்துக்கள் – வரவேண்டியவை, சொத்து & தளவாடங்கள்", lang) to listOf(
            OpeningKind.SCH5_DEBTOR_OB, OpeningKind.SCH3_LAST_YEAR_DUE_C,
            OpeningKind.FIXED_ASSETS_OB, OpeningKind.FURNITURES_OB, OpeningKind.ACCUMULATED_LOSS_OB,
        ),
    )

    fun subHeadLabel(head: Head): String = when (head.systemKey) {
        SystemHeadKeys.SCH5_UNION_MILK_SALES ->
            bi("Net receivable A – Union Account (${head.nameEn})", "Net receivable A – ஒன்றிய கணக்கு (${head.nameTa})", lang)
        SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE ->
            bi("Net payable A – Milk Purchase (${head.nameEn})", "Net payable A – பால் கொள்முதல் (${head.nameTa})", lang)
        else -> if (lang == AppLanguage.TA) head.nameTa else head.nameEn
    }

    var editingId by remember { mutableStateOf<String?>(null) }
    var selectedKind by remember { mutableStateOf(OpeningKind.CASH_OB) }
    var selectedHeadId by remember { mutableStateOf<String?>(null) }
    var isOtherSubHead by remember { mutableStateOf(false) }
    var noteRaw by remember { mutableStateOf("") }
    var amountRaw by remember { mutableStateOf("") }
    var openingSubTab by remember { mutableStateOf(0) } // 0 = Balances & Sch 1-7, 1 = Stock & Sch 8 FDs

    val targetSched = scheduleFor(selectedKind)
    val scalarSched = when (selectedKind) {
        OpeningKind.SHARE_CAPITAL_OB -> ScheduleId.SHARE_CAPITAL
        OpeningKind.FIXED_ASSETS_OB -> ScheduleId.FIXED_ASSETS
        else -> null
    }
    val subHeadingSched = targetSched ?: scalarSched
    val scheduleHeads = remember(input, subHeadingSched) {
        if (subHeadingSched == null) emptyList() else OpeningSubHeadCatalog.headsForSchedule(input, subHeadingSched)
    }
    val activeHeadIds = remember(input, subHeadingSched) {
        if (subHeadingSched == null) emptySet() else OpeningSubHeadCatalog.activeCurrentYearHeadIds(input, subHeadingSched)
    }
    val currentYearNotes = remember(input, subHeadingSched) {
        if (subHeadingSched == null) emptyList() else OpeningSubHeadCatalog.currentYearNotesForSchedule(input, subHeadingSched)
    }

    fun resetForm() {
        editingId = null
        isOtherSubHead = false
        noteRaw = ""
        amountRaw = ""
        selectedHeadId = targetSched?.let { s -> OpeningSubHeadCatalog.headsForSchedule(input, s).firstOrNull()?.id }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = openingSubTab, containerColor = DesktopPalette.CardSurface, contentColor = DesktopPalette.DeepNavy) {
            Tab(
                selected = openingSubTab == 0,
                onClick = { openingSubTab = 0 },
                text = { Text(bi("Opening Balances & Schedules 1–7, 9", "தொடக்க இருப்பு & அட்டவணை 1–7, 9", lang), fontWeight = if (openingSubTab == 0) FontWeight.Bold else FontWeight.Normal) },
            )
            Tab(
                selected = openingSubTab == 1,
                onClick = { openingSubTab = 1 },
                text = { Text(bi("Opening Stock & Sch 8 Fixed Deposits (${input.stockItems.count { it.isOpening } + input.fixedDeposits.size})", "தொடக்க சரக்கு & FD (அட்டவணை 8)", lang), fontWeight = if (openingSubTab == 1) FontWeight.Bold else FontWeight.Normal) },
            )
        }

        if (openingSubTab == 0) {
            Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        var expanded by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(onClick = { expanded = true }) { Text(kindLabel(selectedKind)) }
                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                structuredKindsMenu.forEach { (sectionTitle, sectionKinds) ->
                                    DropdownMenuItem(
                                        text = { Text(sectionTitle, fontWeight = FontWeight.Bold, color = DesktopPalette.TealAccent) },
                                        onClick = {},
                                        enabled = false,
                                    )
                                    sectionKinds.forEach { k ->
                                        DropdownMenuItem(
                                            text = { Text("  ${kindLabel(k)}") },
                                            onClick = {
                                                selectedKind = k
                                                isOtherSubHead = false
                                                val s = scheduleFor(k)
                                                selectedHeadId = s?.let { sched -> OpeningSubHeadCatalog.headsForSchedule(input, sched).firstOrNull()?.id }
                                                expanded = false
                                            },
                                        )
                                    }
                                    HorizontalDivider(color = DesktopPalette.BorderSoft)
                                }
                            }
                        }

                        var expSub by remember { mutableStateOf(false) }
                        val subDisplay = when {
                            isOtherSubHead && noteRaw.isNotBlank() && currentYearNotes.any { it.equals(noteRaw, true) } -> "★ $noteRaw"
                            isOtherSubHead -> bi("Other", "Other / பிற", lang)
                            targetSched == null -> {
                                if (noteRaw.isNotBlank()) noteRaw else bi("Standard / Primary", "இயல்பான தலைப்பு", lang)
                            }
                            else -> {
                                val h = headsById[selectedHeadId] ?: scheduleHeads.firstOrNull()
                                h?.let {
                                    val base = subHeadLabel(it)
                                    if (it.id in activeHeadIds) "★ $base" else base
                                } ?: bi("Select Sub-Heading", "துணைத் தலைப்பு", lang)
                            }
                        }
                        Box {
                            OutlinedButton(onClick = { expSub = true }) { Text(subDisplay) }
                            DropdownMenu(expanded = expSub, onDismissRequest = { expSub = false }) {
                                if (targetSched == null) {
                                    DropdownMenuItem(
                                        text = { Text(bi("Standard / Primary", "இயல்பான தலைப்பு", lang)) },
                                        onClick = { isOtherSubHead = false; noteRaw = ""; expSub = false },
                                    )
                                    scheduleHeads.forEach { h ->
                                        val title = subHeadLabel(h)
                                        val lbl = if (h.id in activeHeadIds) "★ $title (Current Year)" else title
                                        DropdownMenuItem(
                                            text = { Text(lbl) },
                                            onClick = {
                                                isOtherSubHead = true
                                                noteRaw = if (lang == AppLanguage.TA) h.nameTa.ifBlank { h.nameEn } else h.nameEn.ifBlank { h.nameTa }
                                                expSub = false
                                            },
                                        )
                                    }
                                    if (currentYearNotes.isNotEmpty()) {
                                        HorizontalDivider()
                                        currentYearNotes.forEach { cyNote ->
                                            DropdownMenuItem(
                                                text = { Text("★ $cyNote (Current Year)") },
                                                onClick = { isOtherSubHead = true; noteRaw = cyNote; expSub = false },
                                            )
                                        }
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(bi("Other (with Notes)", "பிற (குறிப்புடன்)", lang)) },
                                        onClick = { isOtherSubHead = true; expSub = false },
                                    )
                                } else {
                                    scheduleHeads.forEach { h ->
                                        val title = subHeadLabel(h)
                                        val lbl = if (h.id in activeHeadIds) "★ $title (Current Year)" else title
                                        DropdownMenuItem(
                                            text = { Text(lbl) },
                                            onClick = {
                                                isOtherSubHead = false
                                                selectedHeadId = h.id
                                                expSub = false
                                            },
                                        )
                                    }
                                    if (currentYearNotes.isNotEmpty()) {
                                        HorizontalDivider()
                                        currentYearNotes.forEach { cyNote ->
                                            DropdownMenuItem(
                                                text = { Text("★ $cyNote (Current Year)") },
                                                onClick = {
                                                    isOtherSubHead = true
                                                    selectedHeadId = null
                                                    noteRaw = cyNote
                                                    expSub = false
                                                },
                                            )
                                        }
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(bi("Other (with Notes)", "பிற (குறிப்புடன்)", lang), fontWeight = FontWeight.Bold) },
                                        onClick = {
                                            isOtherSubHead = true
                                            selectedHeadId = null
                                            expSub = false
                                        },
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = noteRaw,
                            onValueChange = { noteRaw = it },
                            label = { Text(bi("Notes", "குறிப்புகள்", lang)) },
                            singleLine = true,
                            modifier = Modifier.widthIn(min = 180.dp, max = 300.dp),
                        )
                        OutlinedTextField(
                            value = amountRaw,
                            onValueChange = { amountRaw = it },
                            label = { Text(bi("Amount (₹, Tamil digits OK)", "தொகை (₹)", lang)) },
                            singleLine = true,
                            modifier = Modifier.widthIn(min = 180.dp, max = 280.dp),
                        )
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent),
                            onClick = {
                                val effectiveHeadId = if (targetSched != null && !isOtherSubHead) {
                                    selectedHeadId ?: scheduleHeads.firstOrNull()?.id
                                } else null
                                controller.saveOpeningBalance(
                                    kind = selectedKind,
                                    headId = effectiveHeadId,
                                    amountRaw = amountRaw,
                                    note = noteRaw,
                                    editingId = editingId,
                                    isOtherSubHead = isOtherSubHead && targetSched != null,
                                )
                                resetForm()
                            },
                            enabled = !state.isYearLocked,
                        ) { Text(if (editingId != null) bi("Update", "புதுப்பி", lang) else bi("Save", "சேமி", lang)) }
                        if (editingId != null) {
                            OutlinedButton(onClick = { resetForm() }) { Text(bi("Cancel", "ரத்து", lang)) }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        val unionHeadId = input.heads.firstOrNull { it.systemKey == SystemHeadKeys.SCH5_UNION_MILK_SALES }?.id
                        val milkPayHeadId = input.heads.firstOrNull { it.systemKey == SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE }?.id
                        var newBankName by remember { mutableStateOf("") }
                        if (unionHeadId != null) {
                            OutlinedButton(
                                onClick = {
                                    editingId = null
                                    selectedKind = OpeningKind.SCH5_DEBTOR_OB
                                    isOtherSubHead = false
                                    selectedHeadId = unionHeadId
                                },
                            ) { Text(bi("Union: Net receivable A (Sundry Debtors)", "ஒன்றிய கணக்கு: Net receivable A", lang)) }
                        }
                        if (milkPayHeadId != null) {
                            OutlinedButton(
                                onClick = {
                                    editingId = null
                                    selectedKind = OpeningKind.SCH4_CREDITOR_OB
                                    isOtherSubHead = false
                                    selectedHeadId = milkPayHeadId
                                },
                            ) { Text(bi("Milk Purchase: Net payable A (Sundry Creditors)", "பால் கொள்முதல்: Net payable A", lang)) }
                        }
                        OutlinedTextField(
                            value = newBankName,
                            onValueChange = { newBankName = it },
                            label = { Text(bi("New Bank Name", "புதிய வங்கி பெயர்", lang)) },
                            singleLine = true,
                            modifier = Modifier.widthIn(min = 170.dp, max = 240.dp),
                        )
                        OutlinedButton(
                            enabled = !state.isYearLocked && newBankName.isNotBlank(),
                            onClick = { controller.addBankAccount(newBankName.trim()); selectedKind = OpeningKind.BANK_OB; newBankName = "" },
                        ) { Text(bi("+ Add Bank", "+ வங்கி சேர்", lang)) }
                    }
                }
            }
            Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.weight(1f).fillMaxWidth()) {
                val liabObs = input.openingBalances.filter { it.kind in liabilityKinds }
                val assetObs = input.openingBalances.filter { it.kind !in liabilityKinds }
                LazyColumn(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        Text(bi("I. Liabilities Division (${liabObs.size})", "I. பொறுப்புகள் பிரிவு (${liabObs.size})", lang), fontWeight = FontWeight.Bold, color = DesktopPalette.TealAccent)
                    }
                    items(liabObs, key = { it.id }) { ob ->
                        val head = ob.headId?.let { headsById[it] }
                        val subLbl = head?.let { subHeadLabel(it) } ?: bi("Standard", "இயல்பு", lang)
                        val noteSuffix = if (ob.note.isNotBlank()) " · [${ob.note}]" else ""
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${kindLabel(ob.kind)} › $subLbl$noteSuffix", fontWeight = FontWeight.Medium, color = DesktopPalette.DeepNavy, modifier = Modifier.weight(1f))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(fmtMoney(ob.amount, showTamilNumerals = state.settings.showTamilNumerals), fontWeight = FontWeight.Bold)
                                if (!state.isYearLocked) {
                                    IconButton(
                                        onClick = {
                                            editingId = ob.id
                                            selectedKind = ob.kind
                                            selectedHeadId = ob.headId
                                            isOtherSubHead = ob.headId == null && ob.note.isNotBlank()
                                            noteRaw = ob.note
                                            amountRaw = ob.amount.toBigDecimal().toPlainString()
                                        },
                                    ) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = DesktopPalette.TealAccent) }
                                    IconButton(
                                        onClick = {
                                            if (editingId == ob.id) resetForm()
                                            controller.deleteOpeningBalance(ob.id)
                                        },
                                    ) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = DesktopPalette.StatusFailRed) }
                                }
                            }
                        }
                        HorizontalDivider(color = DesktopPalette.BorderSoft)
                    }
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text(bi("II. Assets Division (${assetObs.size})", "II. சொத்துக்கள் பிரிவு (${assetObs.size})", lang), fontWeight = FontWeight.Bold, color = DesktopPalette.TealAccent)
                    }
                    items(assetObs, key = { it.id }) { ob ->
                        val head = ob.headId?.let { headsById[it] }
                        val subLbl = head?.let { subHeadLabel(it) } ?: bi("Standard", "இயல்பு", lang)
                        val noteSuffix = if (ob.note.isNotBlank()) " · [${ob.note}]" else ""
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${kindLabel(ob.kind)} › $subLbl$noteSuffix", fontWeight = FontWeight.Medium, color = DesktopPalette.DeepNavy, modifier = Modifier.weight(1f))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(fmtMoney(ob.amount, showTamilNumerals = state.settings.showTamilNumerals), fontWeight = FontWeight.Bold)
                                if (!state.isYearLocked) {
                                    IconButton(
                                        onClick = {
                                            editingId = ob.id
                                            selectedKind = ob.kind
                                            selectedHeadId = ob.headId
                                            isOtherSubHead = ob.headId == null && ob.note.isNotBlank()
                                            noteRaw = ob.note
                                            amountRaw = ob.amount.toBigDecimal().toPlainString()
                                        },
                                    ) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = DesktopPalette.TealAccent) }
                                    IconButton(
                                        onClick = {
                                            if (editingId == ob.id) resetForm()
                                            controller.deleteOpeningBalance(ob.id)
                                        },
                                    ) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = DesktopPalette.StatusFailRed) }
                                }
                            }
                        }
                        HorizontalDivider(color = DesktopPalette.BorderSoft)
                    }
                }
            }
        } else {
            val stockHeads = remember(input) { OpeningSubHeadCatalog.headsForSchedule(input, ScheduleId.SCH_5_SUNDRY_DEBTORS) }
            val sch8Heads = remember(input) { OpeningSubHeadCatalog.headsForSchedule(input, ScheduleId.SCH_8_FIXED_DEPOSITS) }
            val sch8Active = remember(input) { OpeningSubHeadCatalog.activeCurrentYearHeadIds(input, ScheduleId.SCH_8_FIXED_DEPOSITS) }
            val sch8Notes = remember(input) { OpeningSubHeadCatalog.currentYearNotesForSchedule(input, ScheduleId.SCH_8_FIXED_DEPOSITS) }

            var stEditId by remember { mutableStateOf<String?>(null) }
            var stHeadId by remember(stockHeads) { mutableStateOf(stockHeads.firstOrNull()?.id.orEmpty()) }
            var stQty by remember { mutableStateOf("1.00") }
            var stRate by remember { mutableStateOf("") }

            var fdEditId by remember { mutableStateOf<String?>(null) }
            var fdHeadId by remember(sch8Heads) { mutableStateOf(sch8Heads.firstOrNull()?.id.orEmpty()) }
            var fdIsOther by remember { mutableStateOf(false) }
            var fdOtherNote by remember { mutableStateOf("") }
            var fdBank by remember { mutableStateOf("") }
            var fdNo by remember { mutableStateOf("") }
            var fdOb by remember { mutableStateOf("") }
            var fdPlaced by remember { mutableStateOf("0") }
            var fdMatured by remember { mutableStateOf("0") }

            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(bi("Schedule 8 – Opening Fixed Deposits", "அட்டவணை 8 – தொடக்க நிரந்தர வைப்பு (FD)", lang), fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                                var expFdHead by remember { mutableStateOf(false) }
                                val fdHeadDisp = if (fdIsOther) {
                                    fdOtherNote.ifBlank { bi("Other (with Notes)", "பிற (குறிப்புடன்)", lang) }
                                } else {
                                    val h = headsById[fdHeadId] ?: sch8Heads.firstOrNull()
                                    h?.let { if (it.id in sch8Active) "★ ${subHeadLabel(it)}" else subHeadLabel(it) } ?: "Select Sch 8 Head"
                                }
                                Box {
                                    OutlinedButton(onClick = { expFdHead = true }) { Text(fdHeadDisp) }
                                    DropdownMenu(expanded = expFdHead, onDismissRequest = { expFdHead = false }) {
                                        sch8Heads.forEach { h ->
                                            val lbl = if (h.id in sch8Active) "★ ${subHeadLabel(h)} (Current Year)" else subHeadLabel(h)
                                            DropdownMenuItem(text = { Text(lbl) }, onClick = { fdIsOther = false; fdHeadId = h.id; expFdHead = false })
                                        }
                                        if (sch8Notes.isNotEmpty()) {
                                            HorizontalDivider()
                                            sch8Notes.forEach { n ->
                                                DropdownMenuItem(text = { Text("★ $n (Current Year)") }, onClick = { fdIsOther = true; fdOtherNote = n; expFdHead = false })
                                            }
                                        }
                                        HorizontalDivider()
                                        DropdownMenuItem(text = { Text(bi("Other (with Notes)", "பிற (குறிப்புடன்)", lang)) }, onClick = { fdIsOther = true; expFdHead = false })
                                    }
                                }
                                if (fdIsOther) {
                                    OutlinedTextField(value = fdOtherNote, onValueChange = { fdOtherNote = it }, label = { Text(bi("Notes / Sub-Heading", "குறிப்புகள்", lang)) }, singleLine = true, modifier = Modifier.widthIn(min = 160.dp, max = 220.dp))
                                }
                                OutlinedTextField(value = fdBank, onValueChange = { fdBank = it }, label = { Text("Bank Name") }, singleLine = true, modifier = Modifier.widthIn(min = 140.dp, max = 200.dp))
                                OutlinedTextField(value = fdNo, onValueChange = { fdNo = it }, label = { Text("FD Number") }, singleLine = true, modifier = Modifier.widthIn(min = 120.dp, max = 180.dp))
                                OutlinedTextField(value = fdOb, onValueChange = { fdOb = it }, label = { Text("O/B Amount (₹)") }, singleLine = true, modifier = Modifier.widthIn(min = 130.dp, max = 180.dp))
                                Button(
                                    colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent),
                                    enabled = !state.isYearLocked,
                                    onClick = {
                                        controller.saveFixedDeposit(
                                            headId = if (fdIsOther) "" else (fdHeadId.ifBlank { sch8Heads.firstOrNull()?.id.orEmpty() }),
                                            bankName = fdBank,
                                            fdNumber = fdNo,
                                            obRaw = fdOb,
                                            placedRaw = fdPlaced,
                                            maturedRaw = fdMatured,
                                            editingId = fdEditId,
                                            customSubHeadNote = if (fdIsOther) fdOtherNote else null,
                                        )
                                        fdEditId = null; fdBank = ""; fdNo = ""; fdOb = ""; fdPlaced = "0"; fdMatured = "0"; fdIsOther = false; fdOtherNote = ""
                                    },
                                ) { Text(if (fdEditId != null) bi("Update FD", "புதுப்பி", lang) else bi("Save FD", "சேமி", lang)) }
                                if (fdEditId != null) {
                                    OutlinedButton(onClick = { fdEditId = null; fdBank = ""; fdNo = ""; fdOb = ""; fdIsOther = false; fdOtherNote = "" }) { Text(bi("Cancel", "ரத்து", lang)) }
                                }
                            }
                        }
                    }
                }
                items(input.fixedDeposits, key = { "ob_fd_${it.id}" }) { fd ->
                    val h = headsById[fd.headId]
                    Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                if (h != null) Text("${subHeadLabel(h)} (Sch 8)", style = MaterialTheme.typography.labelSmall, color = DesktopPalette.TealAccent)
                                Text("${fd.bankName} · #${fd.fdNumber}", fontWeight = FontWeight.Medium, color = DesktopPalette.DeepNavy)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("O/B: ${fmtMoney(fd.ob, showTamilNumerals = state.settings.showTamilNumerals)}", fontWeight = FontWeight.Bold)
                                if (!state.isYearLocked) {
                                    IconButton(onClick = {
                                        fdEditId = fd.id; fdHeadId = fd.headId; fdIsOther = false; fdOtherNote = ""
                                        fdBank = fd.bankName; fdNo = fd.fdNumber; fdOb = fd.ob.toBigDecimal().toPlainString()
                                        fdPlaced = fd.placed.toBigDecimal().toPlainString(); fdMatured = fd.matured.toBigDecimal().toPlainString()
                                    }) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = DesktopPalette.TealAccent) }
                                    IconButton(onClick = { if (fdEditId == fd.id) fdEditId = null; controller.deleteFixedDeposit(fd.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = DesktopPalette.StatusFailRed)
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(bi("Opening Stock Items", "தொடக்க சரக்கு இனங்கள்", lang), fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                                var expStHead by remember { mutableStateOf(false) }
                                val stHeadObj = headsById[stHeadId] ?: stockHeads.firstOrNull()
                                Box {
                                    OutlinedButton(onClick = { expStHead = true }) { Text(stHeadObj?.let { subHeadLabel(it) } ?: "Select Stock Head") }
                                    DropdownMenu(expanded = expStHead, onDismissRequest = { expStHead = false }) {
                                        stockHeads.forEach { h ->
                                            DropdownMenuItem(text = { Text(subHeadLabel(h)) }, onClick = { stHeadId = h.id; expStHead = false })
                                        }
                                    }
                                }
                                OutlinedTextField(value = stQty, onValueChange = { stQty = it }, label = { Text("Qty") }, singleLine = true, modifier = Modifier.widthIn(min = 100.dp, max = 140.dp))
                                OutlinedTextField(value = stRate, onValueChange = { stRate = it }, label = { Text("Rate (₹)") }, singleLine = true, modifier = Modifier.widthIn(min = 120.dp, max = 170.dp))
                                Button(
                                    colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.DeepNavy),
                                    enabled = !state.isYearLocked,
                                    onClick = {
                                        val h = headsById[stHeadId] ?: stockHeads.firstOrNull() ?: return@Button
                                        controller.saveStockItem(h.id, h.nameEn, h.nameTa, stQty, stRate, isOpening = true, editingId = stEditId)
                                        stEditId = null; stQty = "1.00"; stRate = ""
                                    },
                                ) { Text(if (stEditId != null) bi("Update Stock", "புதுப்பி", lang) else bi("Save Opening Stock", "சேமி", lang)) }
                                if (stEditId != null) {
                                    OutlinedButton(onClick = { stEditId = null; stQty = "1.00"; stRate = "" }) { Text(bi("Cancel", "ரத்து", lang)) }
                                }
                            }
                        }
                    }
                }
                items(input.stockItems.filter { it.isOpening }, key = { "ob_st_${it.id}" }) { st ->
                    Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(if (lang == AppLanguage.TA) st.nameTa else st.nameEn, fontWeight = FontWeight.Medium, color = DesktopPalette.DeepNavy, modifier = Modifier.weight(1f))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(fmtMoney(st.value, showTamilNumerals = state.settings.showTamilNumerals), fontWeight = FontWeight.Bold)
                                if (!state.isYearLocked) {
                                    IconButton(onClick = {
                                        stEditId = st.id; stHeadId = st.headId
                                        stQty = Money(st.quantityScaled).toBigDecimal().toPlainString()
                                        stRate = st.rate.toBigDecimal().toPlainString()
                                    }) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = DesktopPalette.TealAccent) }
                                    IconButton(onClick = { if (stEditId == st.id) stEditId = null; controller.deleteStockItem(st.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = DesktopPalette.StatusFailRed)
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

// ── Screen 3: Milk Data ──────────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MilkScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage, isWide: Boolean) {
    val input = state.auditInput ?: return NoYearPrompt(lang)
    val headsById = remember(input.heads) { input.heads.associateBy { it.id } }
    val purchaseHeads = remember(input.heads) { input.heads.filter { it.schedule == ScheduleId.MILK_PURCHASE } }
    val saleHeads = remember(input.heads) { input.heads.filter { it.schedule == ScheduleId.MILK_SALE } }
    val defaultCreditorHead = remember(input.heads) {
        input.heads.firstOrNull { it.systemKey == SystemHeadKeys.SCH4_MILK_PURCHASE_PAYABLE }?.id
            ?: input.heads.firstOrNull { it.kind == HeadKind.CREDITOR }?.id
            ?: input.heads.firstOrNull()?.id.orEmpty()
    }
    val sch5Heads = remember(input.heads) { input.heads.filter { it.schedule == ScheduleId.SCH_5_SUNDRY_DEBTORS } }
    val sch2Heads = remember(input.heads) { input.heads.filter { it.schedule == ScheduleId.SCH_2_EC_EXPENSES } }
    val bankHeads = remember(input.heads) {
        input.heads.filter { it.schedule == ScheduleId.BANK_ACCOUNT || it.kind == HeadKind.BANK_ACCOUNT }
            .sortedWith(compareBy({ it.sortOrder }, { it.nameEn }))
    }
    val defaultBankHeadId = remember(bankHeads) {
        bankHeads.firstOrNull { it.systemKey == SystemHeadKeys.BANK_PRIMARY }?.id
            ?: bankHeads.firstOrNull()?.id
    }

    var editingPurchaseId by remember { mutableStateOf<String?>(null) }
    var purchaseHeadId by remember(purchaseHeads) { mutableStateOf(purchaseHeads.firstOrNull()?.id.orEmpty()) }
    var creditorHeadId by remember(defaultCreditorHead) { mutableStateOf(defaultCreditorHead) }
    var pLitres by remember { mutableStateOf("") }
    var pAmt by remember { mutableStateOf("") }

    var editingSaleId by remember { mutableStateOf<String?>(null) }
    var sType by remember { mutableStateOf(MilkSaleType.LOCAL) }
    var saleHeadId by remember(saleHeads) {
        mutableStateOf(
            saleHeads.firstOrNull { it.systemKey == SystemHeadKeys.MILK_SALE_LOCAL }?.id
                ?: saleHeads.firstOrNull()?.id.orEmpty(),
        )
    }
    var sCounterTarget by remember { mutableStateOf(input.year.assumptions.defaultExtraMilkSaleCounterTarget) }
    var sCounterHeadId by remember { mutableStateOf<String?>(null) }
    var sBankHeadId by remember(defaultBankHeadId) { mutableStateOf(defaultBankHeadId) }
    var sLitres by remember { mutableStateOf("") }
    var sAmt by remember { mutableStateOf("") }

    fun resetPurchaseForm() {
        editingPurchaseId = null
        purchaseHeadId = purchaseHeads.firstOrNull()?.id.orEmpty()
        creditorHeadId = defaultCreditorHead
        pLitres = ""
        pAmt = ""
    }

    fun resetSaleForm() {
        editingSaleId = null
        sType = MilkSaleType.LOCAL
        saleHeadId = saleHeads.firstOrNull { it.systemKey == SystemHeadKeys.MILK_SALE_LOCAL }?.id
            ?: saleHeads.firstOrNull()?.id.orEmpty()
        sCounterTarget = input.year.assumptions.defaultExtraMilkSaleCounterTarget
        sCounterHeadId = null
        sBankHeadId = defaultBankHeadId
        sLitres = ""
        sAmt = ""
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(bi("Milk Purchase", "பால் கொள்முதல்", lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    var expPHead by remember { mutableStateOf(false) }
                    Box {
                        val activePHead = headsById[purchaseHeadId]
                        OutlinedButton(onClick = { expPHead = true }) {
                            Text(activePHead?.let { if (lang == AppLanguage.TA) it.nameTa else it.nameEn } ?: bi("Purchase Head", "கொள்முதல் தலைப்பு", lang))
                        }
                        DropdownMenu(expanded = expPHead, onDismissRequest = { expPHead = false }) {
                            purchaseHeads.forEach { h ->
                                DropdownMenuItem(
                                    text = { Text(if (lang == AppLanguage.TA) h.nameTa else h.nameEn) },
                                    onClick = { purchaseHeadId = h.id; expPHead = false },
                                )
                            }
                        }
                    }
                    OutlinedTextField(value = pLitres, onValueChange = { pLitres = it }, label = { Text(bi("Litres", "லிட்டர்", lang)) }, modifier = Modifier.widthIn(min = 130.dp, max = 200.dp), singleLine = true)
                    OutlinedTextField(value = pAmt, onValueChange = { pAmt = it }, label = { Text(bi("Amount (₹)", "தொகை (₹)", lang)) }, modifier = Modifier.widthIn(min = 150.dp, max = 240.dp), singleLine = true)
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent),
                        onClick = {
                            controller.saveMilkPurchase(purchaseHeadId, creditorHeadId, pLitres, pAmt, editingPurchaseId)
                            resetPurchaseForm()
                        },
                        enabled = !state.isYearLocked && purchaseHeadId.isNotBlank() && creditorHeadId.isNotBlank(),
                    ) { Text(if (editingPurchaseId != null) bi("Update Purchase", "புதுப்பி", lang) else bi("Add Purchase", "சேர்", lang)) }
                    if (editingPurchaseId != null) {
                        OutlinedButton(onClick = { resetPurchaseForm() }) { Text(bi("Cancel", "ரத்து", lang)) }
                    }
                }
                input.milkPurchases.forEach { mp ->
                    val hName = headsById[mp.headId]?.let { if (lang == AppLanguage.TA) it.nameTa else it.nameEn } ?: mp.headId
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("$hName · ${mp.litres.toBigDecimal().toPlainString()} L", modifier = Modifier.weight(1f), color = DesktopPalette.DeepNavy)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(fmtMoney(mp.amount, showTamilNumerals = state.settings.showTamilNumerals), fontWeight = FontWeight.Bold)
                            if (!state.isYearLocked) {
                                IconButton(
                                    onClick = {
                                        editingPurchaseId = mp.id
                                        purchaseHeadId = mp.headId
                                        creditorHeadId = mp.targetCreditorHeadId
                                        pLitres = mp.litres.toBigDecimal().toPlainString()
                                        pAmt = mp.amount.toBigDecimal().toPlainString()
                                    },
                                ) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = DesktopPalette.TealAccent) }
                                IconButton(
                                    onClick = {
                                        if (editingPurchaseId == mp.id) resetPurchaseForm()
                                        controller.deleteMilkPurchase(mp.id)
                                    },
                                ) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = DesktopPalette.StatusFailRed) }
                            }
                        }
                    }
                    HorizontalDivider(color = DesktopPalette.BorderSoft)
                }
            }
        }
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(bi("Milk Sales", "பால் விற்பனை", lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    var expType by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { expType = true }) { Text(sType.name) }
                        DropdownMenu(expanded = expType, onDismissRequest = { expType = false }) {
                            MilkSaleType.entries.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text(t.name) },
                                    onClick = {
                                        sType = t
                                        val autoKey = when (t) {
                                            MilkSaleType.LOCAL -> SystemHeadKeys.MILK_SALE_LOCAL
                                            MilkSaleType.UNION_COW -> SystemHeadKeys.MILK_SALE_UNION_COW
                                            MilkSaleType.UNION_BUFFALO -> SystemHeadKeys.MILK_SALE_UNION_BUFFALO
                                            MilkSaleType.STAFF_FREE -> SystemHeadKeys.MILK_SALE_STAFF_FREE
                                            MilkSaleType.OTHER -> null
                                        }
                                        if (autoKey != null) {
                                            saleHeads.firstOrNull { it.systemKey == autoKey }?.let { saleHeadId = it.id }
                                        }
                                        expType = false
                                    },
                                )
                            }
                        }
                    }
                    var expSHead by remember { mutableStateOf(false) }
                    Box {
                        val activeSHead = headsById[saleHeadId]
                        OutlinedButton(onClick = { expSHead = true }) {
                            Text(activeSHead?.let { if (lang == AppLanguage.TA) it.nameTa else it.nameEn } ?: bi("Sale Head", "விற்பனை தலைப்பு", lang))
                        }
                        DropdownMenu(expanded = expSHead, onDismissRequest = { expSHead = false }) {
                            saleHeads.forEach { h ->
                                DropdownMenuItem(
                                    text = { Text(if (lang == AppLanguage.TA) h.nameTa else h.nameEn) },
                                    onClick = { saleHeadId = h.id; expSHead = false },
                                )
                            }
                        }
                    }
                    if (sType == MilkSaleType.OTHER) {
                        var expTarget by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(onClick = { expTarget = true }) { Text(sCounterTarget.name) }
                            DropdownMenu(expanded = expTarget, onDismissRequest = { expTarget = false }) {
                                MilkSaleCounterTarget.entries.forEach { ct ->
                                    DropdownMenuItem(
                                        text = { Text(ct.name) },
                                        onClick = {
                                            sCounterTarget = ct
                                            sCounterHeadId = when (ct) {
                                                MilkSaleCounterTarget.DEBTOR_SCH5 -> sch5Heads.firstOrNull()?.id
                                                MilkSaleCounterTarget.EXPENSE_SCH2 -> sch2Heads.firstOrNull()?.id
                                                else -> null
                                            }
                                            expTarget = false
                                        },
                                    )
                                }
                            }
                        }
                                if (sCounterTarget == MilkSaleCounterTarget.DEBTOR_SCH5 || sCounterTarget == MilkSaleCounterTarget.EXPENSE_SCH2) {
                            val cand = if (sCounterTarget == MilkSaleCounterTarget.DEBTOR_SCH5) sch5Heads else sch2Heads
                            var expCHead by remember { mutableStateOf(false) }
                            Box {
                                val ch = headsById[sCounterHeadId]
                                OutlinedButton(onClick = { expCHead = true }) {
                                    Text(ch?.let { if (lang == AppLanguage.TA) it.nameTa else it.nameEn } ?: bi("Target Head", "இலக்கு தலைப்பு", lang))
                                }
                                DropdownMenu(expanded = expCHead, onDismissRequest = { expCHead = false }) {
                                    cand.forEach { h ->
                                        DropdownMenuItem(
                                            text = { Text(if (lang == AppLanguage.TA) h.nameTa else h.nameEn) },
                                            onClick = { sCounterHeadId = h.id; expCHead = false },
                                        )
                                    }
                                }
                            }
                        } else if (sCounterTarget == MilkSaleCounterTarget.BANK_CREDIT && bankHeads.isNotEmpty()) {
                            var expSBank by remember { mutableStateOf(false) }
                            Box {
                                val activeSB = headsById[sBankHeadId ?: defaultBankHeadId] ?: bankHeads.first()
                                OutlinedButton(onClick = { expSBank = true }) {
                                    Text("${bi("Bank", "வங்கி", lang)}: ${if (lang == AppLanguage.TA) activeSB.nameTa else activeSB.nameEn}")
                                }
                                DropdownMenu(expanded = expSBank, onDismissRequest = { expSBank = false }) {
                                    bankHeads.forEach { bh ->
                                        DropdownMenuItem(
                                            text = { Text(if (lang == AppLanguage.TA) bh.nameTa else bh.nameEn) },
                                            onClick = { sBankHeadId = bh.id; expSBank = false },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    OutlinedTextField(value = sLitres, onValueChange = { sLitres = it }, label = { Text(bi("Litres", "லிட்டர்", lang)) }, modifier = Modifier.widthIn(min = 130.dp, max = 200.dp), singleLine = true)
                    OutlinedTextField(value = sAmt, onValueChange = { sAmt = it }, label = { Text(bi("Amount (₹)", "தொகை (₹)", lang)) }, modifier = Modifier.widthIn(min = 150.dp, max = 240.dp), singleLine = true)
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent),
                        onClick = {
                            controller.saveMilkSale(sType, saleHeadId, sLitres, sAmt, editingSaleId, sCounterTarget, sCounterHeadId, sBankHeadId)
                            resetSaleForm()
                        },
                        enabled = !state.isYearLocked && saleHeadId.isNotBlank(),
                    ) { Text(if (editingSaleId != null) bi("Update Sale", "புதுப்பி", lang) else bi("Add Sale", "சேர்", lang)) }
                    if (editingSaleId != null) {
                        OutlinedButton(onClick = { resetSaleForm() }) { Text(bi("Cancel", "ரத்து", lang)) }
                    }
                }
                input.milkSales.forEach { ms ->
                    val hName = headsById[ms.headId]?.let { if (lang == AppLanguage.TA) it.nameTa else it.nameEn } ?: ms.headId
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${ms.saleType.name} · $hName · ${ms.litres.toBigDecimal().toPlainString()} L", modifier = Modifier.weight(1f), color = DesktopPalette.DeepNavy)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(fmtMoney(ms.amount, showTamilNumerals = state.settings.showTamilNumerals), fontWeight = FontWeight.Bold)
                            if (!state.isYearLocked) {
                                IconButton(
                                    onClick = {
                                        editingSaleId = ms.id
                                        sType = ms.saleType
                                        saleHeadId = ms.headId
                                        sCounterTarget = ms.customCounterTarget ?: input.year.assumptions.defaultExtraMilkSaleCounterTarget
                                        sCounterHeadId = ms.customCounterHeadId
                                        sBankHeadId = ms.bankHeadId ?: defaultBankHeadId
                                        sLitres = ms.litres.toBigDecimal().toPlainString()
                                        sAmt = ms.amount.toBigDecimal().toPlainString()
                                    },
                                ) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = DesktopPalette.TealAccent) }
                                IconButton(
                                    onClick = {
                                        if (editingSaleId == ms.id) resetSaleForm()
                                        controller.deleteMilkSale(ms.id)
                                    },
                                ) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = DesktopPalette.StatusFailRed) }
                            }
                        }
                    }
                    HorizontalDivider(color = DesktopPalette.BorderSoft)
                }
            }
        }
    }
}

// ── Screen 4: Day Book ───────────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayBookScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage) {
    val input = state.auditInput ?: return NoYearPrompt(lang)
    val headsById = remember(input.heads) { input.heads.associateBy { it.id } }

    fun catsFor(p: DayBookPart): List<DayBookCategory> = if (p == DayBookPart.RECEIPT) {
        listOf(
            DayBookCategory.R1A_SHARE_CAPITAL_RECEIVED,
            DayBookCategory.R1B_DIRECT_INCOME_MISC,
            DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED,
            DayBookCategory.R1D_SUNDRY_CREDITOR_RECEIVED,
            DayBookCategory.R1E_BANK_WITHDRAWN,
            DayBookCategory.R1_OTHER,
        )
    } else {
        listOf(
            DayBookCategory.P2A_TRADE_EXPENSE,
            DayBookCategory.P2B_EC_EXPENSE,
            DayBookCategory.P2C_SUNDRY_DEBTOR_PAID,
            DayBookCategory.P2D_SUNDRY_CREDITOR_PAID,
            DayBookCategory.P2F_NET_PROFIT_SHARE_PAID,
            DayBookCategory.P2G_SHARE_CAPITAL_RETURNED,
            DayBookCategory.P2I_FUNDS_UTILISED,
            DayBookCategory.P2J_FIXED_ASSET_PURCHASED,
            DayBookCategory.P2K_BANK_CASH_DEPOSIT,
            DayBookCategory.P2L_FURNITURE_PURCHASED,
            DayBookCategory.P2M_SHARE_INVESTMENT_PAID,
            DayBookCategory.P2_OTHER,
        )
    }

    fun defaultSchedFor(cat: DayBookCategory): ScheduleId = when (cat) {
        DayBookCategory.R1A_SHARE_CAPITAL_RECEIVED, DayBookCategory.P2G_SHARE_CAPITAL_RETURNED -> ScheduleId.SHARE_CAPITAL
        DayBookCategory.R1B_DIRECT_INCOME_MISC -> ScheduleId.SCH_3_MISC_INCOME
        DayBookCategory.R1C_SUNDRY_DEBTOR_RECEIVED, DayBookCategory.P2C_SUNDRY_DEBTOR_PAID -> ScheduleId.SCH_5_SUNDRY_DEBTORS
        DayBookCategory.R1D_SUNDRY_CREDITOR_RECEIVED, DayBookCategory.P2D_SUNDRY_CREDITOR_PAID -> ScheduleId.SCH_4_SUNDRY_CREDITORS
        DayBookCategory.R1E_BANK_WITHDRAWN, DayBookCategory.P2K_BANK_CASH_DEPOSIT -> ScheduleId.BANK_ACCOUNT
        DayBookCategory.P2A_TRADE_EXPENSE -> ScheduleId.SCH_1_TRADING_EXPENSES
        DayBookCategory.P2B_EC_EXPENSE -> ScheduleId.SCH_2_EC_EXPENSES
        DayBookCategory.P2F_NET_PROFIT_SHARE_PAID -> ScheduleId.SCH_6_NET_PROFIT_SHARE
        DayBookCategory.P2I_FUNDS_UTILISED -> ScheduleId.SCH_7_RESERVES_FUNDS
        DayBookCategory.P2J_FIXED_ASSET_PURCHASED -> ScheduleId.FIXED_ASSETS
        DayBookCategory.P2L_FURNITURE_PURCHASED -> ScheduleId.FURNITURES
        DayBookCategory.P2M_SHARE_INVESTMENT_PAID -> ScheduleId.SHARE_INVESTMENTS
        DayBookCategory.R1_OTHER -> ScheduleId.SCH_3_MISC_INCOME
        DayBookCategory.P2_OTHER -> ScheduleId.SCH_1_TRADING_EXPENSES
    }

    fun resolveSystemHead(sysKey: String, sched: ScheduleId): String =
        input.heads.firstOrNull { it.systemKey == sysKey }?.id
            ?: input.heads.firstOrNull { it.schedule == sched }?.id
            ?: input.heads.firstOrNull()?.id.orEmpty()

    var editingId by remember { mutableStateOf<String?>(null) }
    var part by remember { mutableStateOf(DayBookPart.RECEIPT) }
    var cat by remember { mutableStateOf(DayBookCategory.R1B_DIRECT_INCOME_MISC) }
    var otherPreset by remember { mutableStateOf("SCH3_OTHER") }
    var customTargetSched by remember { mutableStateOf(ScheduleId.SCH_1_TRADING_EXPENSES) }
    var customTargetCol by remember { mutableStateOf(ScheduleColumn.COL_A_PAID_OR_RECEIVED) }
    var headId by remember(input.heads) {
        mutableStateOf(input.heads.firstOrNull { it.schedule == ScheduleId.SCH_3_MISC_INCOME }?.id ?: input.heads.firstOrNull()?.id.orEmpty())
    }
    var amountRaw by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val isOther = cat == DayBookCategory.P2_OTHER || cat == DayBookCategory.R1_OTHER
    val activeSched = if (isOther) customTargetSched else defaultSchedFor(cat)
    val candidateHeads = remember(input.heads, activeSched) {
        input.heads.filter { it.schedule == activeSched }.ifEmpty { input.heads }
    }

    fun selectCategory(newCat: DayBookCategory) {
        cat = newCat
        when (newCat) {
            DayBookCategory.P2_OTHER -> {
                otherPreset = "SCH1_OTHER"
                customTargetSched = ScheduleId.SCH_1_TRADING_EXPENSES
                customTargetCol = ScheduleColumn.COL_A_PAID_OR_RECEIVED
                headId = resolveSystemHead(SystemHeadKeys.SCH1_OTHER_EXPENSES, ScheduleId.SCH_1_TRADING_EXPENSES)
            }
            DayBookCategory.R1_OTHER -> {
                otherPreset = "SCH3_OTHER"
                customTargetSched = ScheduleId.SCH_3_MISC_INCOME
                customTargetCol = ScheduleColumn.COL_A_PAID_OR_RECEIVED
                headId = resolveSystemHead(SystemHeadKeys.SCH3_OTHER_INCOMES, ScheduleId.SCH_3_MISC_INCOME)
            }
            else -> {
                val sched = defaultSchedFor(newCat)
                headId = input.heads.firstOrNull { it.schedule == sched }?.id ?: input.heads.firstOrNull()?.id.orEmpty()
            }
        }
    }

    fun resetForm() {
        editingId = null
        amountRaw = ""
        note = ""
        selectCategory(if (part == DayBookPart.RECEIPT) DayBookCategory.R1B_DIRECT_INCOME_MISC else DayBookCategory.P2A_TRADE_EXPENSE)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    DayBookPart.entries.forEach { p ->
                        FilterChip(
                            selected = part == p,
                            onClick = {
                                part = p
                                selectCategory(if (p == DayBookPart.RECEIPT) DayBookCategory.R1B_DIRECT_INCOME_MISC else DayBookCategory.P2A_TRADE_EXPENSE)
                            },
                            label = { Text(p.name) },
                        )
                    }
                    var expCat by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { expCat = true }) { Text(cat.name) }
                        DropdownMenu(expanded = expCat, onDismissRequest = { expCat = false }) {
                            catsFor(part).forEach { c ->
                                DropdownMenuItem(text = { Text(c.name) }, onClick = { selectCategory(c); expCat = false })
                            }
                        }
                    }
                    if (!isOther) {
                        var expHead by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(onClick = { expHead = true }) {
                                Text(headsById[headId]?.let { if (lang == AppLanguage.TA) it.nameTa else it.nameEn } ?: "Head")
                            }
                            DropdownMenu(expanded = expHead, onDismissRequest = { expHead = false }) {
                                candidateHeads.take(40).forEach { h ->
                                    DropdownMenuItem(
                                        text = { Text("${if (lang == AppLanguage.TA) h.nameTa else h.nameEn} (${h.schedule.name})") },
                                        onClick = { headId = h.id; expHead = false },
                                    )
                                }
                            }
                        }
                    }
                }
                if (isOther) {
                    val headingOptions = if (cat == DayBookCategory.P2_OTHER) {
                        listOf(
                            "SCH1_OTHER" to bi("Sch_1_Other Expenses (→ Sch 1)", "Sch_1_Other Expenses (→ அட்டவணை 1)", lang),
                            "SCH2_OTHER" to bi("Sch_2_Other Expenses (→ Sch 2)", "Sch_2_Other Expenses (→ அட்டவணை 2)", lang),
                            "CUSTOM" to bi("Custom Schedule Target", "பிற அட்டவணை இலக்கு", lang),
                        )
                    } else {
                        listOf(
                            "SCH3_OTHER" to bi("Sch_3_Other Incomes (→ Sch 3)", "Sch_3_Other Incomes (→ அட்டவணை 3)", lang),
                            "CUSTOM" to bi("Custom Schedule Target", "பிற அட்டவணை இலக்கு", lang),
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        var expPreset by remember { mutableStateOf(false) }
                        Box {
                            val activeLabel = headingOptions.firstOrNull { it.first == otherPreset }?.second ?: headingOptions.first().second
                            OutlinedButton(onClick = { expPreset = true }) { Text(activeLabel) }
                            DropdownMenu(expanded = expPreset, onDismissRequest = { expPreset = false }) {
                                headingOptions.forEach { (key, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            otherPreset = key
                                            when (key) {
                                                "SCH1_OTHER" -> {
                                                    customTargetSched = ScheduleId.SCH_1_TRADING_EXPENSES
                                                    customTargetCol = ScheduleColumn.COL_A_PAID_OR_RECEIVED
                                                    headId = resolveSystemHead(SystemHeadKeys.SCH1_OTHER_EXPENSES, ScheduleId.SCH_1_TRADING_EXPENSES)
                                                }
                                                "SCH2_OTHER" -> {
                                                    customTargetSched = ScheduleId.SCH_2_EC_EXPENSES
                                                    customTargetCol = ScheduleColumn.COL_A_PAID_OR_RECEIVED
                                                    headId = resolveSystemHead(SystemHeadKeys.SCH2_OTHER_EXPENSES, ScheduleId.SCH_2_EC_EXPENSES)
                                                }
                                                "SCH3_OTHER" -> {
                                                    customTargetSched = ScheduleId.SCH_3_MISC_INCOME
                                                    customTargetCol = ScheduleColumn.COL_A_PAID_OR_RECEIVED
                                                    headId = resolveSystemHead(SystemHeadKeys.SCH3_OTHER_INCOMES, ScheduleId.SCH_3_MISC_INCOME)
                                                }
                                            }
                                            expPreset = false
                                        },
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            label = { Text(bi("Notes", "குறிப்புகள்", lang)) },
                            modifier = Modifier.widthIn(min = 220.dp, max = 380.dp),
                            singleLine = true,
                        )
                        if (otherPreset == "CUSTOM") {
                            val mappableTargets = listOf(
                                ScheduleId.SCH_1_TRADING_EXPENSES to ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                                ScheduleId.SCH_2_EC_EXPENSES to ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                                ScheduleId.SCH_3_MISC_INCOME to ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                                ScheduleId.SCH_4_SUNDRY_CREDITORS to ScheduleColumn.COL_4B_RECEIVED,
                                ScheduleId.SCH_4_SUNDRY_CREDITORS to ScheduleColumn.COL_4C_PAID,
                                ScheduleId.SCH_5_SUNDRY_DEBTORS to ScheduleColumn.COL_5B_PAID,
                                ScheduleId.SCH_5_SUNDRY_DEBTORS to ScheduleColumn.COL_5C_RECEIVED,
                                ScheduleId.SCH_6_NET_PROFIT_SHARE to ScheduleColumn.COL_6C_PAID,
                                ScheduleId.SCH_7_RESERVES_FUNDS to ScheduleColumn.COL_7C_UTILISED,
                                ScheduleId.FIXED_ASSETS to ScheduleColumn.DIRECT_RECEIPT,
                                ScheduleId.FIXED_ASSETS to ScheduleColumn.DIRECT_PAYMENT,
                                ScheduleId.FURNITURES to ScheduleColumn.DIRECT_RECEIPT,
                                ScheduleId.FURNITURES to ScheduleColumn.DIRECT_PAYMENT,
                                ScheduleId.SHARE_INVESTMENTS to ScheduleColumn.DIRECT_RECEIPT,
                                ScheduleId.SHARE_INVESTMENTS to ScheduleColumn.DIRECT_PAYMENT,
                            )
                            var expTarget by remember { mutableStateOf(false) }
                            Box {
                                OutlinedButton(onClick = { expTarget = true }) {
                                    Text("${customTargetSched.name} › ${customTargetCol.name}")
                                }
                                DropdownMenu(expanded = expTarget, onDismissRequest = { expTarget = false }) {
                                    mappableTargets.forEach { (s, c) ->
                                        DropdownMenuItem(
                                            text = { Text("${s.name} › ${c.name}") },
                                            onClick = {
                                                customTargetSched = s
                                                customTargetCol = c
                                                headId = input.heads.firstOrNull { it.schedule == s }?.id ?: headId
                                                expTarget = false
                                            },
                                        )
                                    }
                                }
                            }
                            var expHead by remember { mutableStateOf(false) }
                            Box {
                                OutlinedButton(onClick = { expHead = true }) {
                                    Text(headsById[headId]?.let { if (lang == AppLanguage.TA) it.nameTa else it.nameEn } ?: "Sub-Head")
                                }
                                DropdownMenu(expanded = expHead, onDismissRequest = { expHead = false }) {
                                    candidateHeads.take(40).forEach { h ->
                                        DropdownMenuItem(
                                            text = { Text(if (lang == AppLanguage.TA) h.nameTa else h.nameEn) },
                                            onClick = { headId = h.id; expHead = false },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = amountRaw, onValueChange = { amountRaw = it }, label = { Text("Amount (₹)") }, modifier = Modifier.widthIn(min = 160.dp, max = 240.dp), singleLine = true)
                    if (!isOther) {
                        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note") }, modifier = Modifier.widthIn(min = 220.dp, max = 380.dp), singleLine = true)
                    }
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent),
                        onClick = {
                            controller.addDayBookEntry(
                                part = part,
                                category = cat,
                                headId = headId,
                                amountRaw = amountRaw,
                                note = note,
                                customTargetSchedule = if (isOther) customTargetSched else null,
                                customTargetColumn = if (isOther) customTargetCol else null,
                                editingId = editingId,
                            )
                            resetForm()
                        },
                        enabled = !state.isYearLocked && headId.isNotBlank(),
                    ) { Text(if (editingId != null) bi("Update Entry", "புதுப்பி", lang) else bi("Save Entry", "சேமி", lang)) }
                    if (editingId != null) {
                        OutlinedButton(onClick = { resetForm() }) { Text(bi("Cancel", "ரத்து", lang)) }
                    }
                }
            }
        }
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(modifier = Modifier.padding(16.dp)) {
                items(input.dayBookEntries, key = { it.id }) { e ->
                    val h = headsById[e.headId]
                    val hName = h?.let { if (lang == AppLanguage.TA) it.nameTa else it.nameEn } ?: e.headId
                    val targetTag = e.customTargetSchedule?.let { " → ${it.name}" }.orEmpty()
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${e.part.name} · ${e.category.name} · $hName$targetTag ${if (e.note.isNotBlank()) "(${e.note})" else ""}", modifier = Modifier.weight(1f))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(fmtMoney(e.amount, showTamilNumerals = state.settings.showTamilNumerals), fontWeight = FontWeight.Bold)
                            if (!state.isYearLocked) {
                                IconButton(
                                    onClick = {
                                        editingId = e.id
                                        part = e.part
                                        cat = e.category
                                        customTargetSched = e.customTargetSchedule ?: defaultSchedFor(e.category)
                                        customTargetCol = e.customTargetColumn ?: ScheduleColumn.COL_A_PAID_OR_RECEIVED
                                        otherPreset = when {
                                            e.category == DayBookCategory.P2_OTHER && e.customTargetSchedule == ScheduleId.SCH_1_TRADING_EXPENSES -> "SCH1_OTHER"
                                            e.category == DayBookCategory.P2_OTHER && e.customTargetSchedule == ScheduleId.SCH_2_EC_EXPENSES -> "SCH2_OTHER"
                                            e.category == DayBookCategory.R1_OTHER && e.customTargetSchedule == ScheduleId.SCH_3_MISC_INCOME -> "SCH3_OTHER"
                                            else -> "CUSTOM"
                                        }
                                        headId = e.headId
                                        amountRaw = e.amount.toBigDecimal().toPlainString()
                                        note = e.note
                                    },
                                ) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = DesktopPalette.TealAccent) }
                                IconButton(
                                    onClick = {
                                        if (editingId == e.id) resetForm()
                                        controller.deleteDayBookEntry(e.id)
                                    },
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = DesktopPalette.StatusFailRed)
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = DesktopPalette.BorderSoft)
                }
            }
        }
    }
}

// ── Screen 5: Bank ───────────────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BankScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage) {
    val input = state.auditInput ?: return NoYearPrompt(lang)
    val result = state.auditResult
    val headsById = remember(input.heads) { input.heads.associateBy { it.id } }
    val bankHeads = remember(input.heads) {
        input.heads.filter { it.schedule == ScheduleId.BANK_ACCOUNT || it.kind == HeadKind.BANK_ACCOUNT }
            .sortedWith(compareBy({ it.sortOrder }, { it.nameEn }))
    }
    val defaultBankHeadId = remember(input) { PostingRuleTable.resolveDefaultBankHeadId(input) }

    fun catsForSide(s: BankSide): List<BankCategory> = if (s == BankSide.DEBIT) {
        listOf(BankCategory.D_CASH_WITHDRAWN, BankCategory.D_BANK_COMMISSION, BankCategory.D_OTHER)
    } else {
        listOf(
            BankCategory.C_UNION_BILL_PAYMENT,
            BankCategory.C_MISC_INCOME,
            BankCategory.C_PAYMENT_RETURNED_ERROR,
            BankCategory.C_CASH_DEPOSIT,
            BankCategory.C_OTHER,
        )
    }

    fun defaultSchedForBankCat(c: BankCategory): ScheduleId = when (c) {
        BankCategory.D_CASH_WITHDRAWN, BankCategory.C_CASH_DEPOSIT -> ScheduleId.BANK_ACCOUNT
        BankCategory.D_BANK_COMMISSION -> ScheduleId.SCH_2_EC_EXPENSES
        BankCategory.C_UNION_BILL_PAYMENT -> ScheduleId.SCH_5_SUNDRY_DEBTORS
        BankCategory.C_MISC_INCOME -> ScheduleId.SCH_3_MISC_INCOME
        BankCategory.D_OTHER, BankCategory.C_PAYMENT_RETURNED_ERROR -> ScheduleId.SCH_2_EC_EXPENSES
        BankCategory.C_OTHER -> ScheduleId.SCH_3_MISC_INCOME
    }

    fun defaultHeadForBankCat(c: BankCategory, sched: ScheduleId): String {
        val sysKey = when (c) {
            BankCategory.D_BANK_COMMISSION -> SystemHeadKeys.SCH2_BANK_COMMISSION
            BankCategory.C_UNION_BILL_PAYMENT -> SystemHeadKeys.SCH5_UNION_MILK_SALES
            else -> null
        }
        return (sysKey?.let { k -> input.heads.firstOrNull { it.systemKey == k }?.id })
            ?: input.heads.firstOrNull { it.schedule == sched }?.id
            ?: input.heads.firstOrNull()?.id.orEmpty()
    }

    var filterBankHeadId by remember(bankHeads) { mutableStateOf<String?>(null) }
    val activeFilterBankId = filterBankHeadId?.takeIf { fid -> bankHeads.any { it.id == fid } }
    var newBankName by remember { mutableStateOf("") }

    var side by remember { mutableStateOf(BankSide.CREDIT) }
    var cat by remember { mutableStateOf(BankCategory.C_UNION_BILL_PAYMENT) }
    var selectedEntryBankId by remember(defaultBankHeadId) { mutableStateOf(defaultBankHeadId) }
    var customSched by remember { mutableStateOf(ScheduleId.SCH_2_EC_EXPENSES) }
    var customCol by remember { mutableStateOf(ScheduleColumn.COL_A_PAID_OR_RECEIVED) }
    var headId by remember(input.heads) { mutableStateOf(defaultHeadForBankCat(BankCategory.C_UNION_BILL_PAYMENT, ScheduleId.SCH_5_SUNDRY_DEBTORS)) }
    var amountRaw by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val needsExplicit = cat == BankCategory.D_OTHER || cat == BankCategory.C_OTHER || cat == BankCategory.C_PAYMENT_RETURNED_ERROR
    val activeSched = if (needsExplicit) customSched else defaultSchedForBankCat(cat)
    val candidateHeads = remember(input.heads, activeSched) {
        input.heads.filter { it.schedule == activeSched }.ifEmpty { input.heads }
    }
    val mappableTargets = remember(cat) {
        if (cat == BankCategory.C_PAYMENT_RETURNED_ERROR) {
            listOf(
                ScheduleId.SCH_1_TRADING_EXPENSES to ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                ScheduleId.SCH_2_EC_EXPENSES to ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                ScheduleId.SCH_4_SUNDRY_CREDITORS to ScheduleColumn.COL_4C_PAID,
                ScheduleId.SCH_5_SUNDRY_DEBTORS to ScheduleColumn.COL_5B_PAID,
                ScheduleId.SCH_6_NET_PROFIT_SHARE to ScheduleColumn.COL_6C_PAID,
                ScheduleId.SCH_7_RESERVES_FUNDS to ScheduleColumn.COL_7C_UTILISED,
                ScheduleId.FIXED_ASSETS to ScheduleColumn.DIRECT_RECEIPT,
                ScheduleId.FIXED_ASSETS to ScheduleColumn.DIRECT_PAYMENT,
                ScheduleId.FURNITURES to ScheduleColumn.DIRECT_RECEIPT,
                ScheduleId.FURNITURES to ScheduleColumn.DIRECT_PAYMENT,
                ScheduleId.SHARE_INVESTMENTS to ScheduleColumn.DIRECT_RECEIPT,
                ScheduleId.SHARE_INVESTMENTS to ScheduleColumn.DIRECT_PAYMENT,
            )
        } else {
            listOf(
                ScheduleId.SCH_1_TRADING_EXPENSES to ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                ScheduleId.SCH_2_EC_EXPENSES to ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                ScheduleId.SCH_3_MISC_INCOME to ScheduleColumn.COL_A_PAID_OR_RECEIVED,
                ScheduleId.SCH_4_SUNDRY_CREDITORS to ScheduleColumn.COL_4B_RECEIVED,
                ScheduleId.SCH_4_SUNDRY_CREDITORS to ScheduleColumn.COL_4C_PAID,
                ScheduleId.SCH_5_SUNDRY_DEBTORS to ScheduleColumn.COL_5B_PAID,
                ScheduleId.SCH_5_SUNDRY_DEBTORS to ScheduleColumn.COL_5C_RECEIVED,
                ScheduleId.SCH_6_NET_PROFIT_SHARE to ScheduleColumn.COL_6C_PAID,
                ScheduleId.SCH_7_RESERVES_FUNDS to ScheduleColumn.COL_7C_UTILISED,
                ScheduleId.FIXED_ASSETS to ScheduleColumn.DIRECT_RECEIPT,
                ScheduleId.FIXED_ASSETS to ScheduleColumn.DIRECT_PAYMENT,
                ScheduleId.FURNITURES to ScheduleColumn.DIRECT_RECEIPT,
                ScheduleId.FURNITURES to ScheduleColumn.DIRECT_PAYMENT,
                ScheduleId.SHARE_INVESTMENTS to ScheduleColumn.DIRECT_RECEIPT,
                ScheduleId.SHARE_INVESTMENTS to ScheduleColumn.DIRECT_PAYMENT,
            )
        }
    }

    val filteredManualEntries = remember(input.bankEntries, activeFilterBankId, defaultBankHeadId) {
        input.bankEntries.filter {
            activeFilterBankId == null || (it.bankHeadId ?: defaultBankHeadId) == activeFilterBankId
        }
    }
    val autoDebits = remember(input, result, activeFilterBankId) {
        if (result == null) emptyList() else AutoEntryExtractor.extractAutoBankRows(input, result, isDebit = true, bankHeadId = activeFilterBankId)
    }
    val autoCredits = remember(input, result, activeFilterBankId) {
        if (result == null) emptyList() else AutoEntryExtractor.extractAutoBankRows(input, result, isDebit = false, bankHeadId = activeFilterBankId)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        // Bank account filter strip + inline Add Bank
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = activeFilterBankId == null,
                        onClick = { filterBankHeadId = null },
                        label = { Text(bi("All Banks", "அனைத்து வங்கிகள்", lang)) },
                    )
                    bankHeads.forEach { bh ->
                        FilterChip(
                            selected = activeFilterBankId == bh.id,
                            onClick = {
                                filterBankHeadId = bh.id
                                selectedEntryBankId = bh.id
                            },
                            label = { Text(if (lang == AppLanguage.TA) bh.nameTa else bh.nameEn) },
                        )
                    }
                    if (!state.isYearLocked) {
                        OutlinedTextField(
                            value = newBankName,
                            onValueChange = { newBankName = it },
                            label = { Text(bi("New Bank Name", "புதிய வங்கி பெயர்", lang)) },
                            modifier = Modifier.widthIn(min = 170.dp, max = 230.dp),
                            singleLine = true,
                        )
                        OutlinedButton(
                            enabled = newBankName.isNotBlank(),
                            onClick = {
                                controller.addBankAccount(newBankName.trim())
                                newBankName = ""
                            },
                        ) { Text(bi("+ Add Bank", "+ வங்கி சேர்", lang)) }
                    }
                }
                if (result != null) {
                    val activeSummary = activeFilterBankId?.let { fid -> result.bankAccounts.firstOrNull { it.bankHeadId == fid } }
                    val ob = activeSummary?.openingBalance ?: if (activeFilterBankId == null) result.bankOb else Money.ZERO
                    val cr = activeSummary?.creditsTotal ?: if (activeFilterBankId == null) result.bankCreditsTotal else Money.ZERO
                    val dr = activeSummary?.debitsTotal ?: if (activeFilterBankId == null) result.bankDebitsTotal else Money.ZERO
                    val cb = activeSummary?.closingBalance ?: if (activeFilterBankId == null) result.bankCb else Money.ZERO
                    val activeBankName = activeSummary?.bankHeadId?.let { headsById[it]?.nameEn } ?: bi("All Banks", "அனைத்து வங்கிகள்", lang)
                    val u = result.unionReconciliation
                    val unionAccepted5 = !u.receiptDifference.isZero && u.receiptDifference.abs() <= Money.ofRupees(5) && result.unionPaymentDifferencePosted == u.receiptDifference
                    val unionOk = u.receiptDifference.isZero || unionAccepted5
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "$activeBankName: O/B ${fmtMoney(ob, showTamilNumerals = state.settings.showTamilNumerals)} + Cr ${fmtMoney(cr, showTamilNumerals = state.settings.showTamilNumerals)} - Dr ${fmtMoney(dr, showTamilNumerals = state.settings.showTamilNumerals)} = C/B ${fmtMoney(cb, showTamilNumerals = state.settings.showTamilNumerals)}",
                            fontWeight = FontWeight.SemiBold,
                            color = DesktopPalette.DeepNavy,
                        )
                        Surface(
                            color = if (unionOk) DesktopPalette.StatusPassBg else DesktopPalette.StatusFailBg,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (unionOk) DesktopPalette.StatusPassGreen else DesktopPalette.StatusFailRed),
                        ) {
                            val uMsg = if (unionAccepted5) {
                                bi("Union diff ${fmtMoney(u.receiptDifference.abs())} <= Rs.5 accepted (Sch 1)", "ஒன்றிய வேறுபாடு <= ₹5 ஏற்கப்பட்டது (அட் 1)", lang)
                            } else {
                                "${bi("Union Check", "ஒன்றிய சரிபார்ப்பு", lang)}: ${fmtMoney(u.receiptDifference)}"
                            }
                            Text(
                                uMsg,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                color = if (unionOk) DesktopPalette.StatusPassGreen else DesktopPalette.StatusFailRed,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    BankSide.entries.forEach { s ->
                        FilterChip(
                            selected = side == s,
                            onClick = {
                                side = s
                                val newCat = if (s == BankSide.DEBIT) BankCategory.D_CASH_WITHDRAWN else BankCategory.C_UNION_BILL_PAYMENT
                                cat = newCat
                                headId = defaultHeadForBankCat(newCat, defaultSchedForBankCat(newCat))
                            },
                            label = { Text(s.name) },
                        )
                    }
                    if (bankHeads.isNotEmpty()) {
                        var expBank by remember { mutableStateOf(false) }
                        Box {
                            val activeB = headsById[selectedEntryBankId] ?: bankHeads.first()
                            OutlinedButton(onClick = { expBank = true }) {
                                Text("${bi("Bank", "வங்கி", lang)}: ${if (lang == AppLanguage.TA) activeB.nameTa else activeB.nameEn}")
                            }
                            DropdownMenu(expanded = expBank, onDismissRequest = { expBank = false }) {
                                bankHeads.forEach { bh ->
                                    DropdownMenuItem(
                                        text = { Text("${bh.nameEn} (${bh.nameTa})") },
                                        onClick = { selectedEntryBankId = bh.id; expBank = false },
                                    )
                                }
                            }
                        }
                    }
                    var expCat by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { expCat = true }) { Text(cat.name) }
                        DropdownMenu(expanded = expCat, onDismissRequest = { expCat = false }) {
                            catsForSide(side).forEach { c ->
                                DropdownMenuItem(
                                    text = { Text(c.name) },
                                    onClick = {
                                        cat = c
                                        val sched = defaultSchedForBankCat(c)
                                        if (c == BankCategory.D_OTHER || c == BankCategory.C_OTHER || c == BankCategory.C_PAYMENT_RETURNED_ERROR) {
                                            customSched = sched
                                            customCol = ScheduleColumn.COL_A_PAID_OR_RECEIVED
                                        }
                                        headId = defaultHeadForBankCat(c, sched)
                                        expCat = false
                                    },
                                )
                            }
                        }
                    }
                    if (needsExplicit) {
                        var expTarget by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(onClick = { expTarget = true }) {
                                Text("${customSched.name} -> ${customCol.name}")
                            }
                            DropdownMenu(expanded = expTarget, onDismissRequest = { expTarget = false }) {
                                mappableTargets.forEach { (sched, col) ->
                                    DropdownMenuItem(
                                        text = { Text("${sched.name} · ${col.name}") },
                                        onClick = {
                                            customSched = sched
                                            customCol = col
                                            headId = input.heads.firstOrNull { it.schedule == sched }?.id ?: headId
                                            expTarget = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                    if (cat != BankCategory.D_CASH_WITHDRAWN && cat != BankCategory.C_CASH_DEPOSIT) {
                        var expHead by remember { mutableStateOf(false) }
                        Box {
                            val activeH = headsById[headId]
                            OutlinedButton(onClick = { expHead = true }) {
                                Text(activeH?.let { if (lang == AppLanguage.TA) it.nameTa else it.nameEn } ?: bi("Head", "தலைப்பு", lang))
                            }
                            DropdownMenu(expanded = expHead, onDismissRequest = { expHead = false }) {
                                candidateHeads.forEach { h ->
                                    DropdownMenuItem(
                                        text = { Text("${h.nameEn} (${h.nameTa})") },
                                        onClick = { headId = h.id; expHead = false },
                                    )
                                }
                            }
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = amountRaw, onValueChange = { amountRaw = it }, label = { Text("Amount (₹)") }, modifier = Modifier.widthIn(min = 160.dp, max = 240.dp), singleLine = true)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note") }, modifier = Modifier.widthIn(min = 220.dp, max = 380.dp), singleLine = true)
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent),
                        onClick = {
                            controller.addBankEntry(
                                side = side,
                                category = cat,
                                headId = headId,
                                amountRaw = amountRaw,
                                note = note,
                                bankHeadId = selectedEntryBankId,
                                customTargetSchedule = if (needsExplicit) customSched else null,
                                customTargetColumn = if (needsExplicit) customCol else null,
                            )
                            amountRaw = ""
                            note = ""
                        },
                        enabled = !state.isYearLocked,
                    ) { Text(bi("Save Entry", "சேமி", lang)) }
                }
            }
        }
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(modifier = Modifier.padding(16.dp)) {
                items(filteredManualEntries, key = { it.id }) { e ->
                    val bName = headsById[e.bankHeadId ?: defaultBankHeadId]?.let { if (lang == AppLanguage.TA) it.nameTa else it.nameEn } ?: ""
                    val hName = headsById[e.headId]?.let { if (lang == AppLanguage.TA) it.nameTa else it.nameEn } ?: e.headId
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${e.side.name} · ${e.category.name} [$bName] · $hName ${if (e.note.isNotBlank()) "(${e.note})" else ""}", modifier = Modifier.weight(1f))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(fmtMoney(e.amount, showTamilNumerals = state.settings.showTamilNumerals), fontWeight = FontWeight.Bold)
                            if (!state.isYearLocked) {
                                IconButton(onClick = { controller.deleteBankEntry(e.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = DesktopPalette.StatusFailRed)
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = DesktopPalette.BorderSoft)
                }
                items(autoCredits + autoDebits, key = { "auto_${it.id}" }) { row ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("[AUTO · ${row.sourceScreenLabelEn}] ${row.headNameEn}", modifier = Modifier.weight(1f), color = DesktopPalette.TealAccent)
                        Text(fmtMoney(row.amount, showTamilNumerals = state.settings.showTamilNumerals), fontWeight = FontWeight.Bold, color = DesktopPalette.TealAccent)
                    }
                    HorizontalDivider(color = DesktopPalette.BorderSoft)
                }
            }
        }
    }
}

// ── Screen 6: Union ──────────────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnionScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage) {
    val input = state.auditInput ?: return NoYearPrompt(lang)
    val res = state.auditResult
    val headsById = remember(input.heads) { input.heads.associateBy { it.id } }

    fun unionHeadsFor(cat: UnionLineCategory): List<Head> {
        val prefSched = when (cat) {
            UnionLineCategory.DED_TRADE_FLAG_DAY, UnionLineCategory.DED_TRADE_LN2, UnionLineCategory.DED_TRADE_MPCS_INCENTIVE, UnionLineCategory.DED_TRADE_OTHER -> ScheduleId.SCH_1_TRADING_EXPENSES
            UnionLineCategory.ADD_OTHER -> ScheduleId.SCH_3_MISC_INCOME
            UnionLineCategory.ADD_BMC_HONORARIUM -> ScheduleId.SCH_4_SUNDRY_CREDITORS
            UnionLineCategory.DED_SPLIT_ANNA_FUND, UnionLineCategory.DED_SPLIT_EX_GRATIA, UnionLineCategory.DED_SPLIT_OTHER -> ScheduleId.SCH_5_SUNDRY_DEBTORS
            else -> ScheduleId.SCH_5_SUNDRY_DEBTORS
        }
        return input.heads.sortedWith(compareByDescending<Head> { it.schedule == prefSched }.thenBy { it.sortOrder }.thenBy { it.nameEn })
    }

    var pendingRaw by remember(input.unionPendingDue) { mutableStateOf(input.unionPendingDue.toBigDecimal().toPlainString()) }
    var editingLineId by remember { mutableStateOf<String?>(null) }
    var secSel by remember { mutableStateOf(UnionSection.CURRENT_YEAR) }
    var dirSel by remember { mutableStateOf(UnionDirection.DEDUCTION) }
    var catSel by remember { mutableStateOf(UnionLineCategory.DED_PURCHASE_CATTLE_FEED) }
    val catHeads = remember(input.heads, catSel) { unionHeadsFor(catSel) }
    var lineHeadId by remember { mutableStateOf(catHeads.firstOrNull()?.id.orEmpty()) }
    var lineAmt by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            FlowRow(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = pendingRaw, onValueChange = { pendingRaw = it }, label = { Text(bi("Union Pending Due (₹)", "ஒன்றிய நிலுவை (₹)", lang)) }, modifier = Modifier.widthIn(min = 220.dp, max = 340.dp), singleLine = true)
                Button(colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent), onClick = { controller.saveUnionPendingDue(pendingRaw) }, enabled = !state.isYearLocked) {
                    Text(bi("Update Pending Due", "புதுப்பி", lang))
                }
            }
        }
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            FlowRow(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                var expS by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { expS = true }) { Text(secSel.name) }
                    DropdownMenu(expanded = expS, onDismissRequest = { expS = false }) {
                        UnionSection.entries.forEach { s -> DropdownMenuItem(text = { Text(s.name) }, onClick = { secSel = s; expS = false }) }
                    }
                }
                var expD by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { expD = true }) { Text(dirSel.name) }
                    DropdownMenu(expanded = expD, onDismissRequest = { expD = false }) {
                        UnionDirection.entries.forEach { d -> DropdownMenuItem(text = { Text(d.name) }, onClick = { dirSel = d; expD = false }) }
                    }
                }
                var expC by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { expC = true }) { Text(catSel.name) }
                    DropdownMenu(expanded = expC, onDismissRequest = { expC = false }) {
                        UnionLineCategory.entries.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.name) },
                                onClick = {
                                    catSel = c
                                    lineHeadId = unionHeadsFor(c).firstOrNull()?.id.orEmpty()
                                    expC = false
                                },
                            )
                        }
                    }
                }
                var expH by remember { mutableStateOf(false) }
                val selHead = headsById[lineHeadId] ?: catHeads.firstOrNull()
                Box {
                    OutlinedButton(onClick = { expH = true }) {
                        Text(selHead?.let { if (lang == AppLanguage.TA) it.nameTa.ifBlank { it.nameEn } else it.nameEn.ifBlank { it.nameTa } } ?: "Head")
                    }
                    DropdownMenu(expanded = expH, onDismissRequest = { expH = false }) {
                        catHeads.forEach { h ->
                            val lbl = if (lang == AppLanguage.TA) h.nameTa.ifBlank { h.nameEn } else h.nameEn.ifBlank { h.nameTa }
                            DropdownMenuItem(text = { Text(lbl) }, onClick = { lineHeadId = h.id; expH = false })
                        }
                    }
                }
                OutlinedTextField(value = lineAmt, onValueChange = { lineAmt = it }, label = { Text("Amount (₹)") }, modifier = Modifier.widthIn(min = 140.dp, max = 220.dp), singleLine = true)
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.DeepNavy),
                    onClick = {
                        val hid = lineHeadId.ifBlank { catHeads.firstOrNull()?.id.orEmpty() }
                        controller.saveUnionLine(secSel, dirSel, catSel, hid, lineAmt, editingId = editingLineId)
                        editingLineId = null
                        lineAmt = ""
                    },
                    enabled = !state.isYearLocked,
                ) { Text(if (editingLineId != null) bi("Update Union Line", "புதுப்பி", lang) else bi("Add Union Line", "வரி சேர்", lang)) }
                if (editingLineId != null) {
                    OutlinedButton(onClick = { editingLineId = null; lineAmt = "" }) { Text(bi("Cancel", "ரத்து", lang)) }
                }
            }
        }
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(bi("Entered Union Lines (${input.unionLines.size})", "உள்ளிட்ட ஒன்றிய வரிகள் (${input.unionLines.size})", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
                if (input.unionLines.isEmpty()) {
                    Text(bi("No Union lines entered yet.", "ஒன்றிய வரிகள் இன்னும் இல்லை.", lang), style = MaterialTheme.typography.bodySmall, color = DesktopPalette.TextSecondary)
                } else {
                    input.unionLines.forEach { ul ->
                        val head = headsById[ul.headId]
                        val headName = head?.let { if (lang == AppLanguage.TA) it.nameTa.ifBlank { it.nameEn } else it.nameEn.ifBlank { it.nameTa } } ?: ul.headId
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${ul.section.name} · ${ul.direction.name} · ${ul.category.name}", style = MaterialTheme.typography.labelSmall, color = DesktopPalette.TealAccent)
                                Text(headName, fontWeight = FontWeight.Medium, color = DesktopPalette.DeepNavy)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(fmtMoney(ul.amount, showTamilNumerals = state.settings.showTamilNumerals), fontWeight = FontWeight.Bold)
                                if (!state.isYearLocked) {
                                    IconButton(
                                        onClick = {
                                            editingLineId = ul.id
                                            secSel = ul.section
                                            dirSel = ul.direction
                                            catSel = ul.category
                                            lineHeadId = ul.headId
                                            lineAmt = ul.amount.toBigDecimal().toPlainString()
                                        },
                                    ) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = DesktopPalette.TealAccent) }
                                    IconButton(
                                        onClick = {
                                            if (editingLineId == ul.id) {
                                                editingLineId = null
                                                lineAmt = ""
                                            }
                                            controller.deleteUnionLine(ul.id)
                                        },
                                    ) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = DesktopPalette.StatusFailRed) }
                                }
                            }
                        }
                        HorizontalDivider(color = DesktopPalette.BorderSoft)
                    }
                }
            }
        }
        res?.unionReconciliation?.let { u ->
            Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(bi("Union 3-Section Reconciliation", "ஒன்றிய 3-பிரிவு சமன்பாடு", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
                    SummaryRow("Net Last Year Receivable (A)", u.netLastYearReceivableA, state.settings.showTamilNumerals)
                    SummaryRow("Net Current Year Receivable (B)", u.netCurrentYearReceivableB, state.settings.showTamilNumerals)
                    SummaryRow("Net Pending Due (C)", u.netPendingDueC, state.settings.showTamilNumerals)
                    HorizontalDivider(color = DesktopPalette.BorderSoft)
                    SummaryRow("Calculated Union Receipt (A+B-C)", u.calculatedUnionReceipt, state.settings.showTamilNumerals, bold = true)
                    SummaryRow("Bank Entered Union Receipt", u.bankEnteredUnionReceipt, state.settings.showTamilNumerals, bold = true)
                    SummaryRow("Receipt Difference", u.receiptDifference, state.settings.showTamilNumerals, bold = true)
                    if (!u.receiptDifference.isZero && u.receiptDifference.abs() <= Money.ofRupees(5)) {
                        Text(
                            bi(
                                "Difference within ₹5 (${fmtMoney(u.receiptDifference.abs())}) auto-posted to Schedule 1 Trade Expenses ('Union payment difference') and accepted.",
                                "₹5-க்குள் உள்ள வேறுபாடு வியாபாரச் செலவு ('ஒன்றிய பில் வேறுபாடு') தலைப்பில் சேர்க்கப்பட்டு ஏற்கப்பட்டது.",
                                lang,
                            ),
                            color = DesktopPalette.StatusPassGreen,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

// ── Screen 7: Schedules 1-9 ──────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SchedulesScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage) {
    val input = state.auditInput ?: return NoYearPrompt(lang)
    val res = state.auditResult ?: return NoYearPrompt(lang)
    val headsById = remember(input.heads) { input.heads.associateBy { it.id } }
    var selectedSch by remember { mutableStateOf(ScheduleId.SCH_1_TRADING_EXPENSES) }
    var newHeadName by remember { mutableStateOf("") }
    var inputHeadId by remember(selectedSch, input.heads) {
        mutableStateOf(input.heads.firstOrNull { it.schedule == selectedSch }?.id ?: input.heads.firstOrNull()?.id.orEmpty())
    }
    var inputCol by remember(selectedSch) {
        mutableStateOf(
            when (selectedSch) {
                ScheduleId.SCH_9_NON_STATUTORY_RESERVES -> ScheduleColumn.COL_9B_RESERVATION_MADE
                else -> ScheduleColumn.COL_B_YEAR_END_DUE
            },
        )
    }
    var inputAmt by remember { mutableStateOf("") }
    var sch9ObA by remember { mutableStateOf("") }
    var sch9MadeB by remember { mutableStateOf("") }
    var sch9RelC by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            AUDIT_SCHEDULE_IDS.forEach { sch ->
                FilterChip(
                    selected = selectedSch == sch,
                    onClick = { selectedSch = sch },
                    label = { Text("Sch ${sch.scheduleNumber()}") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = DesktopPalette.DeepNavy,
                        selectedLabelColor = Color.White,
                    ),
                )
            }
        }
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (selectedSch == ScheduleId.SCH_9_NON_STATUTORY_RESERVES) {
                    Text(
                        bi("Schedule 9 – Non-Statutory Reserves (A = O/B, B = Reservation Made → P&L Exp, C = Released → P&L Inc)", "அட்டவணை 9 – சட்டப்பூர்வமற்ற காப்பு நிதிகள் (A = தொடக்க, B = ஒதுக்கீடு, C = விடுவிப்பு)", lang),
                        fontWeight = FontWeight.Bold,
                        color = DesktopPalette.DeepNavy,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        var expH by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(onClick = { expH = true }) {
                                Text(headsById[inputHeadId]?.let { if (lang == AppLanguage.TA) it.nameTa else it.nameEn } ?: "Select Reserve Head")
                            }
                            DropdownMenu(expanded = expH, onDismissRequest = { expH = false }) {
                                input.heads.filter { it.schedule == ScheduleId.SCH_9_NON_STATUTORY_RESERVES }.forEach { h ->
                                    DropdownMenuItem(
                                        text = { Text("${h.nameTa} / ${h.nameEn}") },
                                        onClick = { inputHeadId = h.id; expH = false },
                                    )
                                }
                            }
                        }
                        OutlinedTextField(value = sch9ObA, onValueChange = { sch9ObA = it }, label = { Text("O/B A (₹)") }, modifier = Modifier.widthIn(min = 110.dp, max = 160.dp), singleLine = true)
                        OutlinedTextField(value = sch9MadeB, onValueChange = { sch9MadeB = it }, label = { Text("Made B (₹)") }, modifier = Modifier.widthIn(min = 120.dp, max = 170.dp), singleLine = true)
                        OutlinedTextField(value = sch9RelC, onValueChange = { sch9RelC = it }, label = { Text("Released C (₹)") }, modifier = Modifier.widthIn(min = 120.dp, max = 170.dp), singleLine = true)
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent),
                            onClick = {
                                if (inputHeadId.isNotBlank()) {
                                    controller.saveSchedule9Row(inputHeadId, sch9ObA, sch9MadeB, sch9RelC)
                                    sch9ObA = ""; sch9MadeB = ""; sch9RelC = ""
                                }
                            },
                            enabled = !state.isYearLocked,
                        ) { Text(bi("Save Sch 9 Entry", "சேமி", lang)) }
                    }
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        var expH by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(onClick = { expH = true }) {
                                Text(headsById[inputHeadId]?.let { if (lang == AppLanguage.TA) it.nameTa else it.nameEn } ?: "Select Head")
                            }
                            DropdownMenu(expanded = expH, onDismissRequest = { expH = false }) {
                                input.heads.filter { it.schedule == selectedSch }.forEach { h ->
                                    DropdownMenuItem(text = { Text(if (lang == AppLanguage.TA) h.nameTa else h.nameEn) }, onClick = { inputHeadId = h.id; expH = false })
                                }
                            }
                        }
                        var expC by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(onClick = { expC = true }) { Text(inputCol.name) }
                            DropdownMenu(expanded = expC, onDismissRequest = { expC = false }) {
                                ScheduleColumn.entries.forEach { c -> DropdownMenuItem(text = { Text(c.name) }, onClick = { inputCol = c; expC = false }) }
                            }
                        }
                        OutlinedTextField(value = inputAmt, onValueChange = { inputAmt = it }, label = { Text("Amount (₹)") }, modifier = Modifier.widthIn(min = 140.dp, max = 220.dp), singleLine = true)
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent),
                            onClick = {
                                if (inputHeadId.isNotBlank() && inputAmt.isNotBlank()) {
                                    controller.saveScheduleInput(selectedSch, inputHeadId, inputCol, inputAmt)
                                    inputAmt = ""
                                }
                            },
                            enabled = !state.isYearLocked,
                        ) { Text(bi("Save Entry", "சேமி", lang)) }
                    }
                }
                HorizontalDivider(color = DesktopPalette.BorderSoft)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newHeadName, onValueChange = { newHeadName = it }, label = { Text("New Custom Head in Sch ${selectedSch.scheduleNumber()}") }, modifier = Modifier.widthIn(min = 240.dp, max = 420.dp), singleLine = true)
                    OutlinedButton(onClick = {
                        if (newHeadName.isNotBlank()) {
                            val newKind = when (selectedSch) {
                                ScheduleId.SCH_3_MISC_INCOME -> HeadKind.INCOME
                                ScheduleId.SCH_4_SUNDRY_CREDITORS -> HeadKind.CREDITOR
                                ScheduleId.SCH_5_SUNDRY_DEBTORS -> HeadKind.DEBTOR
                                ScheduleId.SCH_6_NET_PROFIT_SHARE -> HeadKind.PROFIT_SHARE
                                ScheduleId.SCH_7_RESERVES_FUNDS -> HeadKind.RESERVE_FUND
                                ScheduleId.SCH_8_FIXED_DEPOSITS -> HeadKind.FIXED_DEPOSIT
                                ScheduleId.SCH_9_NON_STATUTORY_RESERVES -> HeadKind.NON_STATUTORY_RESERVE
                                else -> HeadKind.EXPENSE
                            }
                            controller.addManualHead(selectedSch, newKind, newHeadName, newHeadName)
                            newHeadName = ""
                        }
                    }, enabled = !state.isYearLocked) { Text(bi("Add Custom Head", "தலைப்பு சேர்", lang)) }
                }
            }
        }
        val schRes = res.schedules[selectedSch]
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (schRes == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No rows") }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(modifier = Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(schRes.rows, key = { "${selectedSch.name}:${it.headId}" }) { row ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${row.slNo}. ${if (lang == AppLanguage.TA) row.labelTa else row.labelEn}", modifier = Modifier.weight(2f), style = MaterialTheme.typography.bodySmall)
                                Text("A: ${fmtMoney(row.colA)}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                Text("B: ${fmtMoney(row.colB)}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                Text("C: ${fmtMoney(row.colC)}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                Text(fmtMoney(row.closingOrTotal), fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            }
                            HorizontalDivider(color = DesktopPalette.BorderSoft)
                        }
                    }
                    Surface(color = DesktopPalette.IndigoWash, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Totals", fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy, modifier = Modifier.weight(2f))
                            Text(fmtMoney(schRes.totalA), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(fmtMoney(schRes.totalB), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(fmtMoney(schRes.totalC), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(fmtMoney(schRes.totalClosingOrTotal), fontWeight = FontWeight.Bold, color = DesktopPalette.TealAccent, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

// ── Screen 8: Stock & Manual ─────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StockManualScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage) {
    val input = state.auditInput ?: return NoYearPrompt(lang)
    var depRaw by remember { mutableStateOf("") }
    var provRaw by remember { mutableStateOf("") }
    var liabRaw by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(bi("Manual Adjustments", "கையேடு சரிசெய்தல்கள்", lang), fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
                Text(
                    "Current: Dep=${fmtMoney(input.manualAdjustments.depreciation)}, Prov=${fmtMoney(input.manualAdjustments.otherProvisions)}, Liab=${fmtMoney(input.manualAdjustments.otherLiabilities)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = DesktopPalette.TextSecondary,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = depRaw, onValueChange = { depRaw = it }, label = { Text("Depreciation (₹)") }, modifier = Modifier.widthIn(min = 160.dp, max = 230.dp), singleLine = true)
                    OutlinedTextField(value = provRaw, onValueChange = { provRaw = it }, label = { Text("Provisions (₹)") }, modifier = Modifier.widthIn(min = 160.dp, max = 230.dp), singleLine = true)
                    OutlinedTextField(value = liabRaw, onValueChange = { liabRaw = it }, label = { Text("Other Liab (₹)") }, modifier = Modifier.widthIn(min = 160.dp, max = 230.dp), singleLine = true)
                    Button(colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent), onClick = { controller.saveManualAdjustments(depRaw, provRaw, liabRaw) }, enabled = !state.isYearLocked) {
                        Text(bi("Save", "சேமி", lang))
                    }
                }
            }
        }
        val stockHeads = remember(input) { OpeningSubHeadCatalog.headsForSchedule(input, ScheduleId.SCH_5_SUNDRY_DEBTORS) }
        val sch8Heads = remember(input) { OpeningSubHeadCatalog.headsForSchedule(input, ScheduleId.SCH_8_FIXED_DEPOSITS) }
        val headsById = remember(input.heads) { input.heads.associateBy { it.id } }
        var stEditId by remember { mutableStateOf<String?>(null) }
        var stIsOb by remember { mutableStateOf(false) }
        var stHeadId by remember(stockHeads) { mutableStateOf(stockHeads.firstOrNull()?.id.orEmpty()) }
        var stQty by remember { mutableStateOf("1.00") }
        var stRate by remember { mutableStateOf("") }

        var fdEditId by remember { mutableStateOf<String?>(null) }
        var fdHeadId by remember(sch8Heads) { mutableStateOf(sch8Heads.firstOrNull()?.id.orEmpty()) }
        var fdBank by remember { mutableStateOf("") }
        var fdNo by remember { mutableStateOf("") }
        var fdOb by remember { mutableStateOf("0") }
        var fdPlaced by remember { mutableStateOf("0") }
        var fdMatured by remember { mutableStateOf("0") }

        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Stock Items (${input.stockItems.size}) & Fixed Deposits (${input.fixedDeposits.size})", fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    var expStH by remember { mutableStateOf(false) }
                    val stH = headsById[stHeadId] ?: stockHeads.firstOrNull()
                    Box {
                        OutlinedButton(onClick = { expStH = true }) { Text(stH?.nameEn ?: "Stock Head") }
                        DropdownMenu(expanded = expStH, onDismissRequest = { expStH = false }) {
                            stockHeads.forEach { h -> DropdownMenuItem(text = { Text(h.nameEn) }, onClick = { stHeadId = h.id; expStH = false }) }
                        }
                    }
                    OutlinedButton(onClick = { stIsOb = !stIsOb }) { Text(if (stIsOb) "[OB] Opening Stock" else "[CB] Closing Stock") }
                    OutlinedTextField(value = stQty, onValueChange = { stQty = it }, label = { Text("Qty") }, singleLine = true, modifier = Modifier.widthIn(min = 90.dp, max = 130.dp))
                    OutlinedTextField(value = stRate, onValueChange = { stRate = it }, label = { Text("Rate (₹)") }, singleLine = true, modifier = Modifier.widthIn(min = 110.dp, max = 160.dp))
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.DeepNavy),
                        enabled = !state.isYearLocked,
                        onClick = {
                            val h = headsById[stHeadId] ?: stockHeads.firstOrNull() ?: return@Button
                            controller.saveStockItem(h.id, h.nameEn, h.nameTa, stQty, stRate, stIsOb, editingId = stEditId)
                            stEditId = null; stQty = "1.00"; stRate = ""
                        },
                    ) { Text(if (stEditId != null) bi("Update Stock", "புதுப்பி", lang) else bi("Save Stock", "சேமி", lang)) }
                    if (stEditId != null) OutlinedButton(onClick = { stEditId = null; stQty = "1.00"; stRate = "" }) { Text("Cancel") }
                }
                input.stockItems.forEach { s ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${if (s.isOpening) "[OB]" else "[CB]"} ${s.nameEn}", modifier = Modifier.weight(1f), color = DesktopPalette.DeepNavy)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(fmtMoney(s.value, showTamilNumerals = state.settings.showTamilNumerals), fontWeight = FontWeight.Bold)
                            if (!state.isYearLocked) {
                                IconButton(onClick = {
                                    stEditId = s.id; stIsOb = s.isOpening; stHeadId = s.headId
                                    stQty = Money(s.quantityScaled).toBigDecimal().toPlainString()
                                    stRate = s.rate.toBigDecimal().toPlainString()
                                }) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = DesktopPalette.TealAccent) }
                                IconButton(onClick = { if (stEditId == s.id) stEditId = null; controller.deleteStockItem(s.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = DesktopPalette.StatusFailRed)
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = DesktopPalette.BorderSoft)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    var expFdH by remember { mutableStateOf(false) }
                    val fdH = headsById[fdHeadId] ?: sch8Heads.firstOrNull()
                    Box {
                        OutlinedButton(onClick = { expFdH = true }) { Text(fdH?.nameEn ?: "Sch 8 FD Head") }
                        DropdownMenu(expanded = expFdH, onDismissRequest = { expFdH = false }) {
                            sch8Heads.forEach { h -> DropdownMenuItem(text = { Text(h.nameEn) }, onClick = { fdHeadId = h.id; expFdH = false }) }
                        }
                    }
                    OutlinedTextField(value = fdBank, onValueChange = { fdBank = it }, label = { Text("Bank") }, singleLine = true, modifier = Modifier.widthIn(min = 110.dp, max = 160.dp))
                    OutlinedTextField(value = fdNo, onValueChange = { fdNo = it }, label = { Text("FD #") }, singleLine = true, modifier = Modifier.widthIn(min = 90.dp, max = 140.dp))
                    OutlinedTextField(value = fdOb, onValueChange = { fdOb = it }, label = { Text("O/B") }, singleLine = true, modifier = Modifier.widthIn(min = 90.dp, max = 130.dp))
                    OutlinedTextField(value = fdPlaced, onValueChange = { fdPlaced = it }, label = { Text("Placed") }, singleLine = true, modifier = Modifier.widthIn(min = 90.dp, max = 130.dp))
                    OutlinedTextField(value = fdMatured, onValueChange = { fdMatured = it }, label = { Text("Matured") }, singleLine = true, modifier = Modifier.widthIn(min = 90.dp, max = 130.dp))
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent),
                        enabled = !state.isYearLocked,
                        onClick = {
                            controller.saveFixedDeposit(fdHeadId.ifBlank { sch8Heads.firstOrNull()?.id.orEmpty() }, fdBank, fdNo, fdOb, fdPlaced, fdMatured, editingId = fdEditId)
                            fdEditId = null; fdBank = ""; fdNo = ""; fdOb = "0"; fdPlaced = "0"; fdMatured = "0"
                        },
                    ) { Text(if (fdEditId != null) bi("Update FD", "புதுப்பி", lang) else bi("Save FD", "சேமி", lang)) }
                    if (fdEditId != null) OutlinedButton(onClick = { fdEditId = null; fdBank = ""; fdNo = ""; fdOb = "0"; fdPlaced = "0"; fdMatured = "0" }) { Text("Cancel") }
                }
                input.fixedDeposits.forEach { fd ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("FD ${fd.bankName} #${fd.fdNumber}", modifier = Modifier.weight(1f), color = DesktopPalette.DeepNavy)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(fmtMoney(fd.ob + fd.placed - fd.matured, showTamilNumerals = state.settings.showTamilNumerals), fontWeight = FontWeight.Bold)
                            if (!state.isYearLocked) {
                                IconButton(onClick = {
                                    fdEditId = fd.id; fdHeadId = fd.headId; fdBank = fd.bankName; fdNo = fd.fdNumber
                                    fdOb = fd.ob.toBigDecimal().toPlainString()
                                    fdPlaced = fd.placed.toBigDecimal().toPlainString()
                                    fdMatured = fd.matured.toBigDecimal().toPlainString()
                                }) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = DesktopPalette.TealAccent) }
                                IconButton(onClick = { if (fdEditId == fd.id) fdEditId = null; controller.deleteFixedDeposit(fd.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = DesktopPalette.StatusFailRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── Screen 9: Statements ─────────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatementsScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage, isWide: Boolean) {
    val res = state.auditResult ?: return NoYearPrompt(lang)
    val input = state.auditInput
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf("R&C", "Trading", "P&L", "Balance Sheet")

    var pType by remember { mutableStateOf(PriorStatementType.RC_RECEIPTS) }
    var pLineKey by remember { mutableStateOf("") }
    var pLabelEn by remember { mutableStateOf("") }
    var pLabelTa by remember { mutableStateOf("") }
    var pAmtRaw by remember { mutableStateOf("") }
    var pEditingExisting by remember { mutableStateOf(false) }

    fun tabDefaultTypes(t: Int): Pair<PriorStatementType, PriorStatementType> = when (t) {
        0 -> PriorStatementType.RC_RECEIPTS to PriorStatementType.RC_CHARGES
        1 -> PriorStatementType.TRADING_EXPENDITURE to PriorStatementType.TRADING_INCOME
        2 -> PriorStatementType.PL_EXPENDITURE to PriorStatementType.PL_INCOME
        else -> PriorStatementType.BS_LIABILITIES to PriorStatementType.BS_ASSETS
    }

    fun pickForPriorEdit(type: PriorStatementType, line: StatementLineResult) {
        pType = type
        pLineKey = line.lineKey
        pLabelEn = line.labelEn
        pLabelTa = line.labelTa
        pAmtRaw = if (line.priorAmount.isZero) "" else line.priorAmount.toBigDecimal().toPlainString()
        pEditingExisting = true
    }

    fun resetPriorForm() {
        val (lType, _) = tabDefaultTypes(tab)
        pType = lType
        pLineKey = ""
        pLabelEn = ""
        pLabelTa = ""
        pAmtRaw = ""
        pEditingExisting = false
    }

    val sch1Due = res.schedules[ScheduleId.SCH_1_TRADING_EXPENSES]?.totalC ?: Money.ZERO
    val sch2Due = res.schedules[ScheduleId.SCH_2_EC_EXPENSES]?.totalC ?: Money.ZERO
    val sch3Due = res.schedules[ScheduleId.SCH_3_MISC_INCOME]?.totalC ?: Money.ZERO
    val sch4Ob = res.schedules[ScheduleId.SCH_4_SUNDRY_CREDITORS]?.totalA ?: Money.ZERO
    val sch5Ob = res.schedules[ScheduleId.SCH_5_SUNDRY_DEBTORS]?.totalA ?: Money.ZERO

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab, containerColor = DesktopPalette.CardSurface, contentColor = DesktopPalette.DeepNavy) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = tab == idx,
                    onClick = {
                        tab = idx
                        if (!pEditingExisting) pType = tabDefaultTypes(idx).first
                    },
                    text = { Text(title, fontWeight = if (tab == idx) FontWeight.Bold else FontWeight.Normal) },
                )
            }
        }
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    bi(
                        "Prior Year Data & OB Dues Flow · Sch1 Due: ${fmtMoney(sch1Due)} · Sch2 Due: ${fmtMoney(sch2Due)} · Sch3 Due: ${fmtMoney(sch3Due)} · Sch4 O/B: ${fmtMoney(sch4Ob)} · Sch5 O/B: ${fmtMoney(sch5Ob)}",
                        "முந்தைய ஆண்டு தரவு & அட்டவணை 1–5 நிலுவைகள்: அ1 ${fmtMoney(sch1Due)} · அ2 ${fmtMoney(sch2Due)} · அ3 ${fmtMoney(sch3Due)} · அ4 ${fmtMoney(sch4Ob)} · அ5 ${fmtMoney(sch5Ob)}",
                        lang,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = DesktopPalette.TealAccent,
                    fontWeight = FontWeight.SemiBold,
                )
                if (!state.isYearLocked && input != null) {
                    val (lType, rType) = tabDefaultTypes(tab)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        FilterChip(selected = pType == lType, onClick = { pType = lType }, label = { Text(lType.name) })
                        FilterChip(selected = pType == rType, onClick = { pType = rType }, label = { Text(rType.name) })
                        OutlinedTextField(
                            value = pLabelEn,
                            onValueChange = { if (!pEditingExisting) pLabelEn = it },
                            readOnly = pEditingExisting,
                            label = { Text(bi("Item (click row ✎ or type new)", "இனம் (✎ தட்டவும் / புதிதாக சேர்)", lang)) },
                            modifier = Modifier.widthIn(min = 210.dp, max = 310.dp),
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = pAmtRaw,
                            onValueChange = { pAmtRaw = it },
                            label = { Text(bi("Prior Amount (₹)", "முந்தைய தொகை (₹)", lang)) },
                            modifier = Modifier.widthIn(min = 140.dp, max = 200.dp),
                            singleLine = true,
                        )
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent),
                            enabled = pAmtRaw.isNotBlank() && pLabelEn.isNotBlank(),
                            onClick = {
                                val key = pLineKey.ifBlank { "custom_${System.currentTimeMillis()}" }
                                controller.upsertPriorStatementLine(
                                    statementType = pType,
                                    lineKey = key,
                                    labelEn = pLabelEn,
                                    labelTa = pLabelTa.ifBlank { pLabelEn },
                                    amountRaw = pAmtRaw,
                                )
                                resetPriorForm()
                            },
                        ) { Text(bi("Save Prior", "சேமி", lang)) }
                        if (pEditingExisting || pLabelEn.isNotBlank() || pAmtRaw.isNotBlank()) {
                            OutlinedButton(onClick = { resetPriorForm() }) { Text(bi("Clear", "அழி", lang)) }
                        }
                    }
                }
            }
        }
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.weight(1f).fillMaxWidth()) {
            val (lType, rType) = tabDefaultTypes(tab)
            val (leftTitle, leftRows, leftTotal, rightTitle, rightRows, rightTotal) = when (tab) {
                0 -> StatementViewData("Receipts", res.rcReceipts, res.rcReceiptsTotal, "Charges", res.rcCharges, res.rcChargesTotal)
                1 -> StatementViewData("Expenditure", res.tradingExpenditure, res.tradingTotal, "Income", res.tradingIncome, res.tradingTotal)
                2 -> StatementViewData("Expenditure", res.plExpenditure, res.plTotal, "Income", res.plIncome, res.plTotal)
                else -> StatementViewData("Liabilities", res.bsLiabilities, res.bsLiabilitiesTotal, "Assets", res.bsAssets, res.bsAssetsTotal)
            }
            if (isWide) {
                Row(modifier = Modifier.padding(16.dp).fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    StatementSideColumn(
                        leftTitle, leftRows, leftTotal, lang, state.settings.showTamilNumerals,
                        onEditPrior = if (state.isYearLocked) null else { line -> pickForPriorEdit(lType, line) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    VerticalDivider(color = DesktopPalette.BorderSoft)
                    StatementSideColumn(
                        rightTitle, rightRows, rightTotal, lang, state.settings.showTamilNumerals,
                        onEditPrior = if (state.isYearLocked) null else { line -> pickForPriorEdit(rType, line) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            } else {
                Column(modifier = Modifier.padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatementSideColumn(
                        leftTitle, leftRows, leftTotal, lang, state.settings.showTamilNumerals,
                        onEditPrior = if (state.isYearLocked) null else { line -> pickForPriorEdit(lType, line) },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                    HorizontalDivider(color = DesktopPalette.BorderSoft)
                    StatementSideColumn(
                        rightTitle, rightRows, rightTotal, lang, state.settings.showTamilNumerals,
                        onEditPrior = if (state.isYearLocked) null else { line -> pickForPriorEdit(rType, line) },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            }
        }
    }
}

private data class StatementViewData(
    val leftTitle: String, val leftRows: List<StatementLineResult>, val leftTotal: Money,
    val rightTitle: String, val rightRows: List<StatementLineResult>, val rightTotal: Money,
)

@Composable
private fun StatementSideColumn(
    title: String,
    rows: List<StatementLineResult>,
    total: Money,
    lang: AppLanguage,
    tamilNums: Boolean,
    onEditPrior: ((StatementLineResult) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val priorTotal = rows.fold(Money.ZERO) { a, l -> a + l.priorAmount }
    Column(modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy, modifier = Modifier.weight(1.6f))
            Text(bi("Prior", "முந்தைய", lang), style = MaterialTheme.typography.labelMedium, color = DesktopPalette.TextSecondary, modifier = Modifier.weight(1f))
            Text(bi("Current", "நடப்பு", lang), style = MaterialTheme.typography.labelMedium, color = DesktopPalette.DeepNavy, modifier = Modifier.weight(1f))
        }
        HorizontalDivider(color = DesktopPalette.BorderSoft, modifier = Modifier.padding(vertical = 6.dp))
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(rows, key = { "$title:${it.lineKey}" }) { r ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (lang == AppLanguage.TA) r.labelTa else r.labelEn, modifier = Modifier.weight(1.6f), style = MaterialTheme.typography.bodySmall)
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            fmtMoney(r.priorAmount, showTamilNumerals = tamilNums),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (onEditPrior != null) DesktopPalette.TealAccent else DesktopPalette.TextSecondary,
                            modifier = if (onEditPrior != null) Modifier.clickable { onEditPrior(r) } else Modifier,
                        )
                        if (onEditPrior != null) {
                            IconButton(onClick = { onEditPrior(r) }, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Prior", tint = DesktopPalette.TealAccent, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                    Text(fmtMoney(r.currentAmount, showTamilNumerals = tamilNums), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                }
            }
        }
        HorizontalDivider(color = DesktopPalette.BorderSoft)
        Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Total ($title)", fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy, modifier = Modifier.weight(1.6f))
            Text(fmtMoney(priorTotal, showTamilNumerals = tamilNums), fontWeight = FontWeight.SemiBold, color = DesktopPalette.TextSecondary, modifier = Modifier.weight(1f))
            Text(fmtMoney(total, showTamilNumerals = tamilNums), fontWeight = FontWeight.Bold, color = DesktopPalette.TealAccent, modifier = Modifier.weight(1f))
        }
    }
}

// ── Screen 10: Check Centre ──────────────────────────────────────────────────

@Composable
private fun CheckCentreScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage) {
    val res = state.auditResult ?: return NoYearPrompt(lang)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
        items(res.checkReport.items, key = { it.checkId }) { item ->
            val (bg, fg) = when (item.status) {
                CheckStatus.PASS -> DesktopPalette.StatusPassBg to DesktopPalette.StatusPassGreen
                CheckStatus.WARNING -> DesktopPalette.StatusWarnBg to DesktopPalette.StatusWarnAmber
                CheckStatus.FAIL -> DesktopPalette.StatusFailBg to DesktopPalette.StatusFailRed
            }
            Card(colors = CardDefaults.cardColors(containerColor = bg), border = BorderStroke(1.dp, fg.copy(alpha = 0.25f)), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${item.checkId} — ${item.status.name}", fontWeight = FontWeight.Bold, color = fg)
                        Text(if (lang == AppLanguage.TA) item.messageTa else item.messageEn, style = MaterialTheme.typography.bodySmall, color = DesktopPalette.TextPrimary)
                        if (item.difference != Money.ZERO) {
                            Text("Diff: ${fmtMoney(item.difference)}", style = MaterialTheme.typography.labelSmall, color = fg)
                        }
                    }
                    OutlinedButton(onClick = { controller.navigate(DesktopNavRoute.fromSourceScreen(item.targetScreen)) }) {
                        Text(bi("Go Fix →", "சரிசெய் →", lang))
                    }
                }
            }
        }
    }
}

// ── Screen 11: Report & Export ───────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReportExportScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage) {
    val input = state.auditInput ?: return NoYearPrompt(lang)
    var scopeSel by remember { mutableStateOf<ExportScope>(ExportScope.FullBundle) }
    var reportLang by remember(lang) { mutableStateOf(lang) }
    var allowDraft by remember { mutableStateOf(true) }

    Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(bi("Export Audit Report", "தணிக்கை அறிக்கை ஏற்றுமதி", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Text(bi("Report Language:", "அறிக்கை மொழி:", lang), fontWeight = FontWeight.Medium)
                AppLanguage.entries.forEach { l ->
                    FilterChip(selected = reportLang == l, onClick = { reportLang = l }, label = { Text(l.name) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = allowDraft, onCheckedChange = { allowDraft = it })
                Text(bi("Allow DRAFT watermark export if blocking checks fail", "சரிபார்ப்பு தோல்வியுற்றால் DRAFT ஏற்றுமதி அனுமதி", lang))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent),
                    onClick = {
                        pickSaveFile("Save PDF Report", "${input.society.code}_${input.year.label}_${scopeSel.fileSlug}.pdf")?.let { f ->
                            controller.exportReportPdf(f, scopeSel, reportLang, allowDraft)
                        }
                    },
                ) {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsBackupScreen(controller: DesktopAppController, state: DesktopUiState, lang: AppLanguage) {
    var pinInput by remember { mutableStateOf("") }
    var msarPassword by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(bi("Language & Numerals", "மொழி & எண்கள்", lang), fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(bi("App Lock (PBKDF2 + Windows DPAPI)", "செயலி பூட்டு", lang), fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = pinInput, onValueChange = { if (it.length <= 8 && it.all { c -> c.isDigit() }) pinInput = it }, label = { Text("4-8 digit PIN") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                    Button(colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.DeepNavy), onClick = { if (pinInput.length in 4..8) { controller.setPin(pinInput); pinInput = "" } }) { Text("Set PIN") }
                    if (state.hasPin) {
                        OutlinedButton(onClick = { controller.clearPin() }) { Text("Remove PIN") }
                    }
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = DesktopPalette.StatusWarnBg), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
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
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent), onClick = {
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
        Surface(color = DesktopPalette.IndigoWash, shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, DesktopPalette.BorderSoft)) {
            Text(
                bi("Select or create a Society & Year in Step 1 (Societies & Years) first.", "முதலில் படி 1-இல் சங்கம் மற்றும் நிதி ஆண்டைத் தேர்ந்தெடுக்கவும்.", lang),
                style = MaterialTheme.typography.titleSmall,
                color = DesktopPalette.DeepNavy,
                modifier = Modifier.padding(24.dp),
            )
        }
    }
}

@Composable
private fun SummaryRow(label: String, money: Money, tamilNums: Boolean = false, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, color = DesktopPalette.TextPrimary)
        Text(fmtMoney(money, showTamilNumerals = tamilNums), fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium, color = if (bold) DesktopPalette.TealAccent else DesktopPalette.DeepNavy)
    }
}
