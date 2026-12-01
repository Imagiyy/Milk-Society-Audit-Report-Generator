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
                            Text("Desktop v1.2.0", color = Color(0xFFC4D3E6), style = MaterialTheme.typography.labelSmall)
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
                                DesktopNavRoute.STATEMENTS -> StatementsScreen(state, lang, isWideContent)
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
                "Add year-end dues in Schedules 1–8, update Closing Stock/FDs/Depreciation, then compare Prior vs Current figures across R&C, Trading, P&L & Balance Sheet.",
                "அட்டவணைகள் 1–8 ஆண்டிறுதி நிலுவை, சரக்கு, FD, தேய்மானம் சேர்த்து அறிக்கைகளை ஒப்பிட்டுப் பார்க்கவும்.",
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
    var selectedKind by remember { mutableStateOf(OpeningKind.CASH_OB) }
    var amountRaw by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            FlowRow(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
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
                    modifier = Modifier.widthIn(min = 220.dp, max = 360.dp),
                )
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent),
                    onClick = { controller.saveOpeningBalance(selectedKind, null, amountRaw); amountRaw = "" },
                    enabled = !state.isYearLocked,
                ) { Text(bi("Save", "சேமி", lang)) }
            }
        }
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(input.openingBalances, key = { it.id }) { ob ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(ob.kind.name, fontWeight = FontWeight.Medium, color = DesktopPalette.DeepNavy)
                        Text(fmtMoney(ob.amount, showTamilNumerals = state.settings.showTamilNumerals), fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider(color = DesktopPalette.BorderSoft)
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
    var pLitres by remember { mutableStateOf("") }
    var pAmt by remember { mutableStateOf("") }
    var sLitres by remember { mutableStateOf("") }
    var sAmt by remember { mutableStateOf("") }
    var sType by remember { mutableStateOf(MilkSaleType.LOCAL) }

    val purchaseHead = input.heads.firstOrNull { it.kind == HeadKind.MILK_PURCHASE }?.id ?: input.heads.firstOrNull()?.id ?: "milk_purchase"
    val creditorHead = input.heads.firstOrNull { it.kind == HeadKind.CREDITOR }?.id ?: purchaseHead
    val saleHead = input.heads.firstOrNull { it.kind == HeadKind.MILK_SALE }?.id ?: purchaseHead

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(bi("Milk Purchase", "பால் கொள்முதல்", lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = pLitres, onValueChange = { pLitres = it }, label = { Text("Litres") }, modifier = Modifier.widthIn(min = 140.dp, max = 220.dp), singleLine = true)
                    OutlinedTextField(value = pAmt, onValueChange = { pAmt = it }, label = { Text("Amount (₹)") }, modifier = Modifier.widthIn(min = 160.dp, max = 260.dp), singleLine = true)
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent),
                        onClick = { controller.saveMilkPurchase(purchaseHead, creditorHead, pLitres, pAmt); pLitres = ""; pAmt = "" },
                        enabled = !state.isYearLocked,
                    ) { Text(bi("Add Purchase", "சேர்", lang)) }
                }
                input.milkPurchases.forEach { mp ->
                    SummaryRow("${mp.litres.centiLitres / 100.0} Litres", mp.amount, state.settings.showTamilNumerals)
                }
            }
        }
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(bi("Milk Sales", "பால் விற்பனை", lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    var exp by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { exp = true }) { Text(sType.name) }
                        DropdownMenu(expanded = exp, onDismissRequest = { exp = false }) {
                            MilkSaleType.entries.forEach { t -> DropdownMenuItem(text = { Text(t.name) }, onClick = { sType = t; exp = false }) }
                        }
                    }
                    OutlinedTextField(value = sLitres, onValueChange = { sLitres = it }, label = { Text("Litres") }, modifier = Modifier.widthIn(min = 140.dp, max = 220.dp), singleLine = true)
                    OutlinedTextField(value = sAmt, onValueChange = { sAmt = it }, label = { Text("Amount (₹)") }, modifier = Modifier.widthIn(min = 160.dp, max = 260.dp), singleLine = true)
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent),
                        onClick = { controller.saveMilkSale(sType, saleHead, sLitres, sAmt); sLitres = ""; sAmt = "" },
                        enabled = !state.isYearLocked,
                    ) { Text(bi("Add Sale", "சேர்", lang)) }
                }
                input.milkSales.forEach { ms ->
                    SummaryRow("${ms.saleType.name} · ${ms.litres.centiLitres / 100.0} L", ms.amount, state.settings.showTamilNumerals)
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
    var part by remember { mutableStateOf(DayBookPart.RECEIPT) }
    var cat by remember { mutableStateOf(DayBookCategory.R1B_DIRECT_INCOME_MISC) }
    var headId by remember(input.heads) { mutableStateOf(input.heads.firstOrNull()?.id.orEmpty()) }
    var amountRaw by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    DayBookPart.entries.forEach { p ->
                        FilterChip(
                            selected = part == p,
                            onClick = {
                                part = p
                                cat = if (p == DayBookPart.RECEIPT) DayBookCategory.R1B_DIRECT_INCOME_MISC else DayBookCategory.P2A_TRADE_EXPENSE
                            },
                            label = { Text(p.name) },
                        )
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
                            Text(input.heads.firstOrNull { it.id == headId }?.let { if (lang == AppLanguage.TA) it.nameTa else it.nameEn } ?: "Head")
                        }
                        DropdownMenu(expanded = expHead, onDismissRequest = { expHead = false }) {
                            input.heads.take(40).forEach { h ->
                                DropdownMenuItem(
                                    text = { Text("${if (lang == AppLanguage.TA) h.nameTa else h.nameEn} (${h.schedule.name})") },
                                    onClick = { headId = h.id; expHead = false },
                                )
                            }
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = amountRaw, onValueChange = { amountRaw = it }, label = { Text("Amount (₹)") }, modifier = Modifier.widthIn(min = 160.dp, max = 240.dp), singleLine = true)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note") }, modifier = Modifier.widthIn(min = 220.dp, max = 380.dp), singleLine = true)
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent),
                        onClick = { controller.addDayBookEntry(part, cat, headId, amountRaw, note); amountRaw = ""; note = "" },
                        enabled = !state.isYearLocked,
                    ) { Text(bi("Save Entry", "சேமி", lang)) }
                }
            }
        }
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.weight(1f).fillMaxWidth()) {
            val headsById = remember(input.heads) { input.heads.associateBy { it.id } }
            LazyColumn(modifier = Modifier.padding(16.dp)) {
                items(input.dayBookEntries, key = { it.id }) { e ->
                    val h = headsById[e.headId]
                    val hName = h?.let { if (lang == AppLanguage.TA) it.nameTa else it.nameEn } ?: e.headId
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${e.part.name} · ${e.category.name} · $hName ${if (e.note.isNotBlank()) "(${e.note})" else ""}", modifier = Modifier.weight(1f))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(fmtMoney(e.amount, showTamilNumerals = state.settings.showTamilNumerals), fontWeight = FontWeight.Bold)
                            if (!state.isYearLocked) {
                                IconButton(onClick = { controller.deleteDayBookEntry(e.id) }) {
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
    var side by remember { mutableStateOf(BankSide.CREDIT) }
    var cat by remember { mutableStateOf(BankCategory.C_UNION_BILL_PAYMENT) }
    var headId by remember(input.heads) { mutableStateOf(input.heads.firstOrNull()?.id.orEmpty()) }
    var amountRaw by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    BankSide.entries.forEach { s ->
                        FilterChip(
                            selected = side == s,
                            onClick = {
                                side = s
                                cat = if (s == BankSide.DEBIT) BankCategory.D_CASH_WITHDRAWN else BankCategory.C_UNION_BILL_PAYMENT
                            },
                            label = { Text(s.name) },
                        )
                    }
                    var expCat by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { expCat = true }) { Text(cat.name) }
                        DropdownMenu(expanded = expCat, onDismissRequest = { expCat = false }) {
                            BankCategory.entries.forEach { c -> DropdownMenuItem(text = { Text(c.name) }, onClick = { cat = c; expCat = false }) }
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = amountRaw, onValueChange = { amountRaw = it }, label = { Text("Amount (₹)") }, modifier = Modifier.widthIn(min = 160.dp, max = 240.dp), singleLine = true)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note") }, modifier = Modifier.widthIn(min = 220.dp, max = 380.dp), singleLine = true)
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent),
                        onClick = { controller.addBankEntry(side, cat, headId, amountRaw, note); amountRaw = ""; note = "" },
                        enabled = !state.isYearLocked,
                    ) { Text(bi("Save Entry", "சேமி", lang)) }
                }
            }
        }
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(modifier = Modifier.padding(16.dp)) {
                items(input.bankEntries, key = { it.id }) { e ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${e.side.name} · ${e.category.name} ${if (e.note.isNotBlank()) "(${e.note})" else ""}", modifier = Modifier.weight(1f))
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
    var pendingRaw by remember { mutableStateOf("") }
    var secSel by remember { mutableStateOf(UnionSection.CURRENT_YEAR) }
    var dirSel by remember { mutableStateOf(UnionDirection.DEDUCTION) }
    var catSel by remember { mutableStateOf(UnionLineCategory.DED_PURCHASE_CATTLE_FEED) }
    var lineAmt by remember { mutableStateOf("") }
    val defHead = input.heads.firstOrNull()?.id.orEmpty()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            FlowRow(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = pendingRaw, onValueChange = { pendingRaw = it }, label = { Text(bi("Union Pending Due (₹)", "ஒன்றிய நிலுவை (₹)", lang)) }, modifier = Modifier.widthIn(min = 220.dp, max = 340.dp), singleLine = true)
                Button(colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.TealAccent), onClick = { controller.saveUnionPendingDue(pendingRaw); pendingRaw = "" }, enabled = !state.isYearLocked) {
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
                        UnionLineCategory.entries.forEach { c -> DropdownMenuItem(text = { Text(c.name) }, onClick = { catSel = c; expC = false }) }
                    }
                }
                OutlinedTextField(value = lineAmt, onValueChange = { lineAmt = it }, label = { Text("Amount (₹)") }, modifier = Modifier.widthIn(min = 140.dp, max = 220.dp), singleLine = true)
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = DesktopPalette.DeepNavy),
                    onClick = { controller.addUnionLine(secSel, dirSel, catSel, defHead, lineAmt); lineAmt = "" },
                    enabled = !state.isYearLocked,
                ) { Text(bi("Add Union Line", "வரி சேர்", lang)) }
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
                }
            }
        }
    }
}

// ── Screen 7: Schedules 1-8 ──────────────────────────────────────────────────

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
    var inputCol by remember { mutableStateOf(ScheduleColumn.COL_B_YEAR_END_DUE) }
    var inputAmt by remember { mutableStateOf("") }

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
                HorizontalDivider(color = DesktopPalette.BorderSoft)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newHeadName, onValueChange = { newHeadName = it }, label = { Text("New Custom Head in Sch ${selectedSch.scheduleNumber()}") }, modifier = Modifier.widthIn(min = 240.dp, max = 420.dp), singleLine = true)
                    OutlinedButton(onClick = {
                        if (newHeadName.isNotBlank()) {
                            controller.addManualHead(selectedSch, HeadKind.EXPENSE, newHeadName, newHeadName)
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
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Stock Items (${input.stockItems.size}) & Fixed Deposits (${input.fixedDeposits.size})", fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
                input.stockItems.forEach { s -> SummaryRow("${if (s.isOpening) "[OB]" else "[CB]"} ${s.nameEn}", s.value, state.settings.showTamilNumerals) }
                input.fixedDeposits.forEach { fd -> SummaryRow("FD ${fd.bankName} #${fd.fdNumber}", fd.ob + fd.placed - fd.matured, state.settings.showTamilNumerals) }
            }
        }
    }
}

// ── Screen 9: Statements ─────────────────────────────────────────────────────

@Composable
private fun StatementsScreen(state: DesktopUiState, lang: AppLanguage, isWide: Boolean) {
    val res = state.auditResult ?: return NoYearPrompt(lang)
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf("R&C", "Trading", "P&L", "Balance Sheet")

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab, containerColor = DesktopPalette.CardSurface, contentColor = DesktopPalette.DeepNavy) {
            tabs.forEachIndexed { idx, title -> Tab(selected = tab == idx, onClick = { tab = idx }, text = { Text(title, fontWeight = if (tab == idx) FontWeight.Bold else FontWeight.Normal) }) }
        }
        Card(colors = cardColorsWhite(), border = BorderStroke(1.dp, DesktopPalette.BorderSoft), modifier = Modifier.weight(1f).fillMaxWidth()) {
            val (leftTitle, leftRows, leftTotal, rightTitle, rightRows, rightTotal) = when (tab) {
                0 -> StatementViewData("Receipts", res.rcReceipts, res.rcReceiptsTotal, "Charges", res.rcCharges, res.rcChargesTotal)
                1 -> StatementViewData("Expenditure", res.tradingExpenditure, res.tradingTotal, "Income", res.tradingIncome, res.tradingTotal)
                2 -> StatementViewData("Expenditure", res.plExpenditure, res.plTotal, "Income", res.plIncome, res.plTotal)
                else -> StatementViewData("Liabilities", res.bsLiabilities, res.bsLiabilitiesTotal, "Assets", res.bsAssets, res.bsAssetsTotal)
            }
            if (isWide) {
                Row(modifier = Modifier.padding(16.dp).fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    StatementSideColumn(leftTitle, leftRows, leftTotal, lang, state.settings.showTamilNumerals, Modifier.weight(1f).fillMaxHeight())
                    VerticalDivider(color = DesktopPalette.BorderSoft)
                    StatementSideColumn(rightTitle, rightRows, rightTotal, lang, state.settings.showTamilNumerals, Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Column(modifier = Modifier.padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatementSideColumn(leftTitle, leftRows, leftTotal, lang, state.settings.showTamilNumerals, Modifier.weight(1f).fillMaxWidth())
                    HorizontalDivider(color = DesktopPalette.BorderSoft)
                    StatementSideColumn(rightTitle, rightRows, rightTotal, lang, state.settings.showTamilNumerals, Modifier.weight(1f).fillMaxWidth())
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
private fun StatementSideColumn(title: String, rows: List<StatementLineResult>, total: Money, lang: AppLanguage, tamilNums: Boolean, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
        HorizontalDivider(color = DesktopPalette.BorderSoft, modifier = Modifier.padding(vertical = 6.dp))
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(rows, key = { "$title:${it.lineKey}" }) { r ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (lang == AppLanguage.TA) r.labelTa else r.labelEn, modifier = Modifier.weight(1.6f), style = MaterialTheme.typography.bodySmall)
                    Text(fmtMoney(r.priorAmount, showTamilNumerals = tamilNums), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = DesktopPalette.TextSecondary)
                    Text(fmtMoney(r.currentAmount, showTamilNumerals = tamilNums), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                }
            }
        }
        HorizontalDivider(color = DesktopPalette.BorderSoft)
        Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Total ($title)", fontWeight = FontWeight.Bold, color = DesktopPalette.DeepNavy)
            Text(fmtMoney(total, showTamilNumerals = tamilNums), fontWeight = FontWeight.Bold, color = DesktopPalette.TealAccent)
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
