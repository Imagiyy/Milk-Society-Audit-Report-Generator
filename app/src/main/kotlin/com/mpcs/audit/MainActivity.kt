package com.mpcs.audit

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mpcs.audit.core.ui.locale.LocalAppLanguage
import com.mpcs.audit.core.ui.theme.MilkAuditTheme
import com.mpcs.audit.feature.society.GlossaryReviewScreen
import com.mpcs.audit.feature.society.SettingsAndAssumptionsScreen
import com.mpcs.audit.feature.society.SocietyListScreen
import com.mpcs.audit.feature.society.SocietyListViewModel
import com.mpcs.audit.feature.society.YearListScreen
import com.mpcs.audit.feature.society.YearWorkspaceScreen
import dagger.hilt.android.AndroidEntryPoint

private object Routes {
    const val SOCIETIES = "societies"
    const val YEARS = "years/{societyId}"
    const val WORKSPACE = "workspace/{societyCode}/{yearLabel}/{yearId}"
    const val SETTINGS = "settings?yearId={yearId}"
    const val GLOSSARY = "glossary"

    fun years(societyId: String) = "years/$societyId"
    fun workspace(societyCode: String, yearLabel: String, yearId: String) =
        "workspace/${android.net.Uri.encode(societyCode)}/${android.net.Uri.encode(yearLabel)}/$yearId"
    fun settings(yearId: String? = null) =
        if (yearId == null) "settings" else "settings?yearId=$yearId"
}

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MilkAuditTheme {
                val navController = rememberNavController()
                val rootSettingsVm: SocietyListViewModel = hiltViewModel()
                val settings by rootSettingsVm.settings.collectAsStateWithLifecycle()

                CompositionLocalProvider(LocalAppLanguage provides settings.appLanguage) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.SOCIETIES,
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
                                societyCode = socCode,
                                yearLabel = yearLabel,
                                appLanguage = settings.appLanguage,
                                onSelectLanguage = { rootSettingsVm.selectLanguage(it) },
                                onBack = { navController.popBackStack() },
                                onOpenSettings = { navController.navigate(Routes.settings(yearId)) },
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
