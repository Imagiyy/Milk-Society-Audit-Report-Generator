package com.mpcs.audit

import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mpcs.audit.core.data.repo.AuditRepository
import com.mpcs.audit.core.data.security.AppLockSessionState
import com.mpcs.audit.core.model.domain.ScheduleId
import com.mpcs.audit.core.model.domain.SourceScreen
import com.mpcs.audit.core.ui.R as UiR
import com.mpcs.audit.core.ui.components.AuditBrandLoadingScreen
import com.mpcs.audit.core.ui.components.WorkspaceSection
import com.mpcs.audit.core.ui.locale.AppLocaleManager
import com.mpcs.audit.core.ui.locale.LocalAppLanguage
import com.mpcs.audit.core.ui.theme.MilkAuditTheme
import com.mpcs.audit.feature.bank.BankScreen
import com.mpcs.audit.feature.checks.CheckCentreScreen
import com.mpcs.audit.feature.daybook.DayBookScreen
import com.mpcs.audit.feature.milk.MilkDataScreen
import com.mpcs.audit.feature.opening.OpeningWizardScreen
import com.mpcs.audit.feature.report.ReportExportScreen
import com.mpcs.audit.feature.schedules.SchedulesScreen
import com.mpcs.audit.feature.schedules.StockAndManualScreen
import com.mpcs.audit.feature.society.GlossaryReviewScreen
import com.mpcs.audit.feature.society.LockGateScreen
import com.mpcs.audit.feature.society.SettingsAndAssumptionsScreen
import com.mpcs.audit.feature.society.SocietyListScreen
import com.mpcs.audit.feature.society.SocietyListViewModel
import com.mpcs.audit.feature.society.YearListScreen
import com.mpcs.audit.feature.society.YearWorkspaceScreen
import com.mpcs.audit.feature.statements.StatementsScreen
import com.mpcs.audit.feature.union.UnionCalculationScreen
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

private object Routes {
    const val SOCIETIES = "societies"
    const val YEARS = "years/{societyId}"
    const val WORKSPACE = "workspace/{societyCode}/{yearLabel}/{yearId}"
    const val OPENING = "opening/{yearId}"
    const val MILK = "milk/{yearId}"
    const val DAYBOOK = "daybook/{yearId}"
    const val BANK = "bank/{yearId}"
    const val UNION = "union/{yearId}"
    const val SCHEDULES = "schedules/{yearId}?schedule={schedule}"
    const val STOCK_MANUAL = "stock_manual/{yearId}"
    const val STATEMENTS = "statements/{yearId}?tab={tab}"
    const val CHECKS = "checks/{yearId}"
    const val REPORT = "report/{yearId}"
    const val SETTINGS = "settings?yearId={yearId}"
    const val GLOSSARY = "glossary"

    fun years(societyId: String) = "years/$societyId"
    fun workspace(societyCode: String, yearLabel: String, yearId: String) =
        "workspace/${Uri.encode(societyCode)}/${Uri.encode(yearLabel)}/$yearId"
    fun schedules(yearId: String, schedule: ScheduleId? = null) =
        if (schedule == null) "schedules/$yearId" else "schedules/$yearId?schedule=${schedule.name}"
    fun statements(yearId: String, tab: Int = 0) = "statements/$yearId?tab=$tab"
    fun checks(yearId: String) = "checks/$yearId"
    fun report(yearId: String) = "report/$yearId"
    fun sectionRoute(section: WorkspaceSection, yearId: String): String = when (section) {
        WorkspaceSection.OPENING -> "opening/$yearId"
        WorkspaceSection.MILK -> "milk/$yearId"
        WorkspaceSection.DAYBOOK -> "daybook/$yearId"
        WorkspaceSection.BANK -> "bank/$yearId"
        WorkspaceSection.UNION -> "union/$yearId"
        WorkspaceSection.SCHEDULES -> schedules(yearId)
        WorkspaceSection.STOCK_MANUAL -> "stock_manual/$yearId"
        WorkspaceSection.STATEMENTS -> statements(yearId)
        WorkspaceSection.CHECKS -> checks(yearId)
        WorkspaceSection.REPORT -> report(yearId)
    }
    fun deepLinkRoute(screen: SourceScreen, yearId: String, schedule: ScheduleId? = null): String = when (screen) {
        SourceScreen.OPENING -> "opening/$yearId"
        SourceScreen.MILK -> "milk/$yearId"
        SourceScreen.DAYBOOK -> "daybook/$yearId"
        SourceScreen.BANK -> "bank/$yearId"
        SourceScreen.UNION -> "union/$yearId"
        SourceScreen.SCHEDULES -> schedules(yearId, schedule)
        SourceScreen.STOCK_AND_MANUAL -> "stock_manual/$yearId"
        SourceScreen.STATEMENTS -> statements(yearId)
    }
    fun settings(yearId: String? = null) =
        if (yearId == null) "settings" else "settings?yearId=$yearId"
}

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var repository: AuditRepository

    @Inject
    lateinit var appLockSessionState: AppLockSessionState

    private val lockCheckReady = MutableStateFlow(false)
    private var coldStartEvaluated = false

    override fun onStart() {
        super.onStart()
        lifecycleScope.launch {
            val settings = repository.getOrCreateSettings(AppLocaleManager.defaultLanguageFromSystem())
            val hasPin = repository.hasPinConfigured()
            applyFlagSecure(settings.hideInRecents)
            val nowElapsed = SystemClock.elapsedRealtime()
            if (!coldStartEvaluated) {
                coldStartEvaluated = true
                appLockSessionState.evaluateColdStart(settings.appLockEnabled, hasPin)
            } else {
                appLockSessionState.evaluateResume(
                    nowElapsedMs = nowElapsed,
                    appLockEnabled = settings.appLockEnabled,
                    hasPin = hasPin,
                    timeoutSeconds = settings.lockTimeoutSeconds,
                )
            }
            lockCheckReady.value = true
        }
    }

    override fun onStop() {
        appLockSessionState.markBackgrounded(SystemClock.elapsedRealtime())
        super.onStop()
    }

    private fun applyFlagSecure(hideInRecents: Boolean) {
        if (hideInRecents) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun isBiometricSupported(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val bm = getSystemService(BiometricManager::class.java)
            @Suppress("DEPRECATION")
            bm?.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
        } else {
            packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
        }
    }

    private fun launchBiometricUnlock() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        runCatching {
            val prompt = BiometricPrompt.Builder(this)
                .setTitle(getString(UiR.string.lock_gate_title))
                .setSubtitle(getString(UiR.string.lock_gate_subtitle))
                .setNegativeButton(getString(UiR.string.cancel), mainExecutor) { _, _ -> }
                .build()
            prompt.authenticate(
                CancellationSignal(),
                mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        appLockSessionState.unlock()
                    }
                },
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MilkAuditTheme {
                val navController = rememberNavController()
                val rootSettingsVm: SocietyListViewModel = hiltViewModel()
                val settings by rootSettingsVm.settings.collectAsStateWithLifecycle()
                val hasPin by repository.observeHasPinConfigured().collectAsStateWithLifecycle(initialValue = false)
                val isAppLocked by appLockSessionState.isLocked.collectAsStateWithLifecycle()
                val isLockReady by lockCheckReady.collectAsStateWithLifecycle()

                LaunchedEffect(settings.hideInRecents) {
                    applyFlagSecure(settings.hideInRecents)
                }

                LaunchedEffect(settings.appLockEnabled, hasPin) {
                    if (!settings.appLockEnabled || !hasPin) {
                        appLockSessionState.unlock()
                    }
                }

                fun navigateSection(section: WorkspaceSection, yearId: String) {
                    navController.navigate(Routes.sectionRoute(section, yearId)) { launchSingleTop = true }
                }

                CompositionLocalProvider(LocalAppLanguage provides settings.appLanguage) {
                    if (!isLockReady) {
                        AuditBrandLoadingScreen()
                    } else if (isAppLocked && settings.appLockEnabled && hasPin) {
                        LockGateScreen(
                            biometricAvailable = settings.biometricEnabled && isBiometricSupported(),
                            onVerifyPin = { pin -> repository.verifyAppPin(pin) },
                            onVerifyPinRateLimited = { pin ->
                                appLockSessionState.verifyWithRateLimit(pin) { candidate -> repository.verifyAppPin(candidate) }
                            },
                            onUnlock = { appLockSessionState.unlock() },
                            onUseBiometric = { launchBiometricUnlock() },
                        )
                    } else {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.SOCIETIES,
                        enterTransition = { fadeIn(animationSpec = tween(140)) },
                        exitTransition = { fadeOut(animationSpec = tween(100)) },
                        popEnterTransition = { fadeIn(animationSpec = tween(140)) },
                        popExitTransition = { fadeOut(animationSpec = tween(100)) },
                    ) {
                        composable(Routes.SOCIETIES) {
                            SocietyListScreen(
                                onOpenSociety = { societyId ->
                                    navController.navigate(Routes.years(societyId))
                                },
                                onOpenSettings = {
                                    navController.navigate(Routes.settings())
                                },
                                viewModel = rootSettingsVm,
                            )
                        }

                        composable(
                            route = Routes.YEARS,
                            arguments = listOf(navArgument("societyId") { type = NavType.StringType }),
                        ) { backStackEntry ->
                            val societyId = backStackEntry.arguments?.getString("societyId") ?: return@composable
                            val societies by rootSettingsVm.societies.collectAsStateWithLifecycle()
                            val societyCode = societies.firstOrNull { it.id == societyId }?.code.orEmpty()
                            YearListScreen(
                                societyId = societyId,
                                appLanguage = settings.appLanguage,
                                onSelectLanguage = { rootSettingsVm.selectLanguage(it) },
                                onBack = { navController.popBackStack() },
                                onOpenYearWorkspace = { yearId, yearLabel ->
                                    navController.navigate(Routes.workspace(societyCode, yearLabel, yearId))
                                },
                                onOpenYearSettings = { yearId ->
                                    navController.navigate(Routes.settings(yearId))
                                },
                            )
                        }

                        composable(
                            route = Routes.WORKSPACE,
                            arguments = listOf(
                                navArgument("societyCode") { type = NavType.StringType },
                                navArgument("yearLabel") { type = NavType.StringType },
                                navArgument("yearId") { type = NavType.StringType },
                            ),
                        ) { backStackEntry ->
                            val socCode = backStackEntry.arguments?.getString("societyCode").orEmpty()
                            val yearLabel = backStackEntry.arguments?.getString("yearLabel").orEmpty()
                            val yearId = backStackEntry.arguments?.getString("yearId").orEmpty()
                            YearWorkspaceScreen(
                                yearId = yearId,
                                societyCode = socCode,
                                yearLabel = yearLabel,
                                appLanguage = settings.appLanguage,
                                onSelectLanguage = { rootSettingsVm.selectLanguage(it) },
                                onBack = { navController.popBackStack() },
                                onOpenSection = { sec -> navigateSection(sec, yearId) },
                                onOpenSettings = { navController.navigate(Routes.settings(yearId)) },
                            )
                        }

                        composable(
                            route = Routes.OPENING,
                            arguments = listOf(navArgument("yearId") { type = NavType.StringType }),
                        ) { backStackEntry ->
                            val yearId = backStackEntry.arguments?.getString("yearId").orEmpty()
                            OpeningWizardScreen(
                                yearId = yearId,
                                appLanguage = settings.appLanguage,
                                onSelectLanguage = { rootSettingsVm.selectLanguage(it) },
                                onNavigateBack = { navController.popBackStack() },
                                onNavigateSection = { sec -> navigateSection(sec, yearId) },
                                onOpenSettings = { navController.navigate(Routes.settings(yearId)) },
                                onBadgeClick = { navigateSection(WorkspaceSection.CHECKS, yearId) },
                                onExportClick = { navigateSection(WorkspaceSection.REPORT, yearId) },
                            )
                        }

                        composable(
                            route = Routes.MILK,
                            arguments = listOf(navArgument("yearId") { type = NavType.StringType }),
                        ) { backStackEntry ->
                            val yearId = backStackEntry.arguments?.getString("yearId").orEmpty()
                            MilkDataScreen(
                                yearId = yearId,
                                appLanguage = settings.appLanguage,
                                onSelectLanguage = { rootSettingsVm.selectLanguage(it) },
                                onNavigateBack = { navController.popBackStack() },
                                onNavigateSection = { sec -> navigateSection(sec, yearId) },
                                onOpenSettings = { navController.navigate(Routes.settings(yearId)) },
                                onBadgeClick = { navigateSection(WorkspaceSection.CHECKS, yearId) },
                                onExportClick = { navigateSection(WorkspaceSection.REPORT, yearId) },
                            )
                        }

                        composable(
                            route = Routes.DAYBOOK,
                            arguments = listOf(navArgument("yearId") { type = NavType.StringType }),
                        ) { backStackEntry ->
                            val yearId = backStackEntry.arguments?.getString("yearId").orEmpty()
                            DayBookScreen(
                                yearId = yearId,
                                appLanguage = settings.appLanguage,
                                onSelectLanguage = { rootSettingsVm.selectLanguage(it) },
                                onNavigateBack = { navController.popBackStack() },
                                onNavigateSection = { sec -> navigateSection(sec, yearId) },
                                onOpenSettings = { navController.navigate(Routes.settings(yearId)) },
                                onBadgeClick = { navigateSection(WorkspaceSection.CHECKS, yearId) },
                                onExportClick = { navigateSection(WorkspaceSection.REPORT, yearId) },
                            )
                        }

                        composable(
                            route = Routes.BANK,
                            arguments = listOf(navArgument("yearId") { type = NavType.StringType }),
                        ) { backStackEntry ->
                            val yearId = backStackEntry.arguments?.getString("yearId").orEmpty()
                            BankScreen(
                                yearId = yearId,
                                appLanguage = settings.appLanguage,
                                onSelectLanguage = { rootSettingsVm.selectLanguage(it) },
                                onNavigateBack = { navController.popBackStack() },
                                onNavigateSection = { sec -> navigateSection(sec, yearId) },
                                onOpenSettings = { navController.navigate(Routes.settings(yearId)) },
                                onBadgeClick = { navigateSection(WorkspaceSection.CHECKS, yearId) },
                                onExportClick = { navigateSection(WorkspaceSection.REPORT, yearId) },
                            )
                        }

                        composable(
                            route = Routes.UNION,
                            arguments = listOf(navArgument("yearId") { type = NavType.StringType }),
                        ) { backStackEntry ->
                            val yearId = backStackEntry.arguments?.getString("yearId").orEmpty()
                            UnionCalculationScreen(
                                yearId = yearId,
                                appLanguage = settings.appLanguage,
                                onSelectLanguage = { rootSettingsVm.selectLanguage(it) },
                                onNavigateBack = { navController.popBackStack() },
                                onNavigateSection = { sec -> navigateSection(sec, yearId) },
                                onOpenSettings = { navController.navigate(Routes.settings(yearId)) },
                                onBadgeClick = { navigateSection(WorkspaceSection.CHECKS, yearId) },
                                onExportClick = { navigateSection(WorkspaceSection.REPORT, yearId) },
                            )
                        }

                        composable(
                            route = Routes.SCHEDULES,
                            arguments = listOf(
                                navArgument("yearId") { type = NavType.StringType },
                                navArgument("schedule") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                },
                            ),
                        ) { backStackEntry ->
                            val yearId = backStackEntry.arguments?.getString("yearId").orEmpty()
                            val scheduleName = backStackEntry.arguments?.getString("schedule")
                            val initialSched = scheduleName?.let { name ->
                                ScheduleId.entries.firstOrNull { it.name == name }
                            }
                            SchedulesScreen(
                                yearId = yearId,
                                appLanguage = settings.appLanguage,
                                onSelectLanguage = { rootSettingsVm.selectLanguage(it) },
                                onNavigateBack = { navController.popBackStack() },
                                onNavigateSection = { sec -> navigateSection(sec, yearId) },
                                onOpenSettings = { navController.navigate(Routes.settings(yearId)) },
                                onBadgeClick = { navigateSection(WorkspaceSection.CHECKS, yearId) },
                                onExportClick = { navigateSection(WorkspaceSection.REPORT, yearId) },
                                initialSchedule = initialSched,
                            )
                        }

                        composable(
                            route = Routes.STOCK_MANUAL,
                            arguments = listOf(navArgument("yearId") { type = NavType.StringType }),
                        ) { backStackEntry ->
                            val yearId = backStackEntry.arguments?.getString("yearId").orEmpty()
                            StockAndManualScreen(
                                yearId = yearId,
                                appLanguage = settings.appLanguage,
                                onSelectLanguage = { rootSettingsVm.selectLanguage(it) },
                                onNavigateBack = { navController.popBackStack() },
                                onNavigateSection = { sec -> navigateSection(sec, yearId) },
                                onOpenSettings = { navController.navigate(Routes.settings(yearId)) },
                                onBadgeClick = { navigateSection(WorkspaceSection.CHECKS, yearId) },
                                onExportClick = { navigateSection(WorkspaceSection.REPORT, yearId) },
                            )
                        }

                        composable(
                            route = Routes.STATEMENTS,
                            arguments = listOf(
                                navArgument("yearId") { type = NavType.StringType },
                                navArgument("tab") {
                                    type = NavType.IntType
                                    defaultValue = 0
                                },
                            ),
                        ) { backStackEntry ->
                            val yearId = backStackEntry.arguments?.getString("yearId").orEmpty()
                            val tab = backStackEntry.arguments?.getInt("tab") ?: 0
                            StatementsScreen(
                                yearId = yearId,
                                initialTab = tab,
                                appLanguage = settings.appLanguage,
                                onSelectLanguage = { rootSettingsVm.selectLanguage(it) },
                                onNavigateBack = { navController.popBackStack() },
                                onNavigateSection = { sec -> navigateSection(sec, yearId) },
                                onOpenSettings = { navController.navigate(Routes.settings(yearId)) },
                                onBadgeClick = { navigateSection(WorkspaceSection.CHECKS, yearId) },
                                onExportClick = { navigateSection(WorkspaceSection.REPORT, yearId) },
                            )
                        }

                        composable(
                            route = Routes.REPORT,
                            arguments = listOf(navArgument("yearId") { type = NavType.StringType }),
                        ) { backStackEntry ->
                            val yearId = backStackEntry.arguments?.getString("yearId").orEmpty()
                            ReportExportScreen(
                                yearId = yearId,
                                appLanguage = settings.appLanguage,
                                onSelectLanguage = { rootSettingsVm.selectLanguage(it) },
                                onNavigateBack = { navController.popBackStack() },
                                onNavigateSection = { sec -> navigateSection(sec, yearId) },
                                onOpenSettings = { navController.navigate(Routes.settings(yearId)) },
                                onBadgeClick = { navigateSection(WorkspaceSection.CHECKS, yearId) },
                            )
                        }

                        composable(
                            route = Routes.CHECKS,
                            arguments = listOf(navArgument("yearId") { type = NavType.StringType }),
                        ) { backStackEntry ->
                            val yearId = backStackEntry.arguments?.getString("yearId").orEmpty()
                            CheckCentreScreen(
                                yearId = yearId,
                                appLanguage = settings.appLanguage,
                                onSelectLanguage = { rootSettingsVm.selectLanguage(it) },
                                onNavigateBack = { navController.popBackStack() },
                                onNavigateSection = { sec -> navigateSection(sec, yearId) },
                                onOpenSettings = { navController.navigate(Routes.settings(yearId)) },
                                onBadgeClick = {},
                                onExportClick = { navigateSection(WorkspaceSection.REPORT, yearId) },
                                onDeepLink = { targetScreen, targetSched ->
                                    navController.navigate(Routes.deepLinkRoute(targetScreen, yearId, targetSched)) {
                                        launchSingleTop = true
                                    }
                                },
                            )
                        }

                        composable(
                            route = Routes.SETTINGS,
                            arguments = listOf(
                                navArgument("yearId") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                },
                            ),
                        ) { backStackEntry ->
                            val yearId = backStackEntry.arguments?.getString("yearId")
                            SettingsAndAssumptionsScreen(
                                yearId = yearId,
                                onBack = { navController.popBackStack() },
                                onOpenGlossaryReview = { navController.navigate(Routes.GLOSSARY) },
                            )
                        }

                        composable(Routes.GLOSSARY) {
                            GlossaryReviewScreen(
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                    }
                }
            }
        }
    }
}
