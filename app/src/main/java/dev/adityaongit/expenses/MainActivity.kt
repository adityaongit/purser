package dev.adityaongit.expenses

import android.app.Application
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import dev.adityaongit.expenses.data.AppDatabase
import dev.adityaongit.expenses.data.Store
import dev.adityaongit.expenses.ui.AppTheme
import dev.adityaongit.expenses.ui.PartyScreen
import dev.adityaongit.expenses.ui.ProjectScreen
import dev.adityaongit.expenses.ui.ProjectsScreen
import dev.adityaongit.expenses.ui.SettingsScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

class App : Application() {
    val store: Store by lazy { AppDatabase.open(this).store() }
    val prefs: SharedPreferences by lazy { getSharedPreferences("app", MODE_PRIVATE) }

    /** Writes run here, so closing a sheet or leaving a screen never cancels a save. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun write(block: suspend Store.() -> Unit) {
        scope.launch { store.block() }
    }
}

/** Key of the last opened project, reopened on launch. */
const val LAST_PROJECT = "lastProject"

val LocalApp = staticCompositionLocalOf<App> { error("App not provided") }

@Serializable object ProjectsRoute
@Serializable data class ProjectRoute(val id: String)
@Serializable data class PartyRoute(val projectId: String, val partyId: String)
@Serializable data class SettingsRoute(val id: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalApp provides application as App) { AppNav() }
            }
        }
    }
}

@Composable
private fun AppNav() {
    val app = LocalApp.current
    val nav = rememberNavController()
    NavHost(nav, startDestination = ProjectsRoute) {
        composable<ProjectsRoute> { ProjectsScreen(open = { nav.navigate(ProjectRoute(it)) }) }
        composable<ProjectRoute> { ProjectScreen(it.toRoute<ProjectRoute>().id, nav) }
        composable<PartyRoute> { val r = it.toRoute<PartyRoute>(); PartyScreen(r.projectId, r.partyId, nav) }
        composable<SettingsRoute> { SettingsScreen(it.toRoute<SettingsRoute>().id, nav) }
    }
    // Reopen the last project, so someone with one project never sees the list.
    var reopened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (reopened) return@LaunchedEffect
        reopened = true
        val id = app.prefs.getString(LAST_PROJECT, null) ?: return@LaunchedEffect
        if (app.store.project(id).first() != null) nav.navigate(ProjectRoute(id))
    }
}
