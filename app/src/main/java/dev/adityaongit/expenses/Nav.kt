package dev.adityaongit.expenses

import android.content.Intent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.ui.book.ActivityScreen
import dev.adityaongit.expenses.ui.book.BookCategoriesScreen
import dev.adityaongit.expenses.ui.book.BookScreen
import dev.adityaongit.expenses.ui.book.BookSettingsScreen
import dev.adityaongit.expenses.ui.book.EntryFormScreen
import dev.adityaongit.expenses.ui.book.PartyScreen
import dev.adityaongit.expenses.ui.entry.EntryEditScreen
import dev.adityaongit.expenses.ui.entry.EntryScreen
import dev.adityaongit.expenses.ui.home.HomeScreen
import dev.adityaongit.expenses.ui.kit.LocalAppBackdrop
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.Notifier
import dev.adityaongit.expenses.ui.kit.backdropSource
import dev.adityaongit.expenses.ui.kit.rememberBackdrop
import dev.adityaongit.expenses.ui.report.ReportScreen
import dev.adityaongit.expenses.ui.settings.AccountScreen
import dev.adityaongit.expenses.ui.settings.AccountsScreen
import dev.adityaongit.expenses.ui.settings.AppearanceScreen
import dev.adityaongit.expenses.ui.settings.AutoLogScreen
import dev.adityaongit.expenses.ui.settings.BackupScreen
import dev.adityaongit.expenses.ui.settings.GeneralScreen
import dev.adityaongit.expenses.ui.settings.OfferUpdate
import dev.adityaongit.expenses.ui.settings.RepeatsScreen
import dev.adityaongit.expenses.ui.settings.SettingsScreen
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable

@Serializable object HomeRoute

@Serializable data class BookRoute(val id: String)

@Serializable data class PartyRoute(val bookId: String, val partyId: String)

@Serializable data class BookSettingsRoute(val id: String)

@Serializable data class BookCategoriesRoute(val id: String)

@Serializable data class EntryFormRoute(val id: String)

@Serializable object AutoLogRoute

@Serializable object SettingsRoute

@Serializable object GeneralRoute

@Serializable object AppearanceRoute

@Serializable object BackupRoute

@Serializable object AccountsRoute

@Serializable data class AccountRoute(val name: String)

@Serializable object RepeatsRoute

@Serializable data class EntryRoute(val bookId: String, val entryId: String)

@Serializable data class ActivityRoute(val bookId: String)

@Serializable data class ReportRoute(val bookId: String)

/** Add an entry ([entryId] null) or edit one. [kind] is a Kind name. */
@Serializable
data class EntryEditRoute(
    val bookId: String,
    val entryId: String? = null,
    val kind: String = "OUT",
    val partyId: String? = null,
)

/** Goes back, unless it is on its way: a second tap would close the page below too. */
fun NavController.back() {
    if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) popBackStack()
}

@Composable
fun AppNav(asked: Intent?, done: () -> Unit) {
    val app = LocalApp.current
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()
    val notifier = remember { Notifier(SnackbarHostState(), scope) }
    // Pages push in from the right over the one below, which drifts a third as far, as iOS does.
    val ease = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
    val slide = tween<IntOffset>(420, easing = ease)
    val backdrop = rememberBackdrop()
    CompositionLocalProvider(LocalNotifier provides notifier, LocalAppBackdrop provides backdrop) {
        NavHost(
            nav,
            startDestination = HomeRoute,
            modifier = Modifier.backdropSource(backdrop),
            enterTransition = { slideInHorizontally(slide) { it } },
            exitTransition = {
                slideOutHorizontally(slide) { -it / 3 } + fadeOut(tween(420), 0.6f)
            },
            popEnterTransition = {
                slideInHorizontally(slide) { -it / 3 } + fadeIn(tween(420), 0.6f)
            },
            popExitTransition = { slideOutHorizontally(slide) { it } },
        ) {
            composable<HomeRoute> { HomeScreen(nav) }
            composable<SettingsRoute> { SettingsScreen(nav) }
            composable<GeneralRoute> { GeneralScreen(nav) }
            composable<AppearanceRoute> { AppearanceScreen(nav) }
            composable<BackupRoute> { BackupScreen(nav) }
            composable<AutoLogRoute> { AutoLogScreen(nav) }
            composable<AccountsRoute> { AccountsScreen(nav) }
            composable<AccountRoute> {
                val name = it.toRoute<AccountRoute>().name
                AccountScreen(name, nav)
            }
            composable<RepeatsRoute> { RepeatsScreen(nav) }
            composable<BookRoute> {
                val id = it.toRoute<BookRoute>().id
                BookScreen(id, nav)
            }
            composable<PartyRoute> {
                val r = it.toRoute<PartyRoute>()
                PartyScreen(r.bookId, r.partyId, nav)
            }
            composable<BookSettingsRoute> {
                val id = it.toRoute<BookSettingsRoute>().id
                BookSettingsScreen(id, nav)
            }
            composable<BookCategoriesRoute> {
                val id = it.toRoute<BookCategoriesRoute>().id
                BookCategoriesScreen(id, nav)
            }
            composable<EntryFormRoute> {
                val id = it.toRoute<EntryFormRoute>().id
                EntryFormScreen(id, nav)
            }
            composable<EntryRoute> {
                val r = it.toRoute<EntryRoute>()
                EntryScreen(r.bookId, r.entryId, nav)
            }
            composable<ActivityRoute> {
                val id = it.toRoute<ActivityRoute>().bookId
                ActivityScreen(id, nav)
            }
            composable<ReportRoute> {
                val id = it.toRoute<ReportRoute>().bookId
                ReportScreen(id, nav)
            }
            // The entry form is a sheet of its own: it comes up from the bottom and goes back down.
            composable<EntryEditRoute>(
                enterTransition = { slideInVertically(slide) { it } },
                popExitTransition = { slideOutVertically(slide) { it } },
            ) {
                val r = it.toRoute<EntryEditRoute>()
                EntryEditScreen(r, nav)
            }
        }
        val page by nav.currentBackStackEntryAsState()
        OfferUpdate(inForm = page?.destination?.hasRoute<EntryEditRoute>() == true)
    }
    // Reopen the last book, so someone with one book never sees the list.
    var reopened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(asked) {
        val book = asked?.getStringExtra(OPEN_BOOK)
        val entry = asked?.getStringExtra(OPEN_ENTRY)
        val forHome =
            when (asked?.action) {
                ADD_ENTRY -> {
                    val kind = asked.getStringExtra(ADD_KIND)
                    Asked.Add(Kind.entries.find { it.name == kind } ?: Kind.OUT)
                }
                SEARCH -> Asked.Search
                else -> null
            }
        if (forHome != null || book != null && entry != null) {
            reopened = true
            // A form that is open may be half filled in: an entry opens over it, and the rest
            // waits.
            val filling = nav.currentDestination?.hasRoute<EntryEditRoute>() == true
            if (forHome != null && !filling) {
                nav.popBackStack(HomeRoute, inclusive = false)
                app.asked = forHome
            } else if (forHome == null && app.store.entry(entry!!).first() != null)
                nav.navigate(EntryRoute(book!!, entry))
            // Last, as it restarts this effect.
            done()
            return@LaunchedEffect
        }
        if (reopened) return@LaunchedEffect
        reopened = true
        if (!app.prefs.reopenLast) return@LaunchedEffect
        val id = app.prefs.lastBook ?: return@LaunchedEffect
        if (app.store.book(id).first() != null) nav.navigate(BookRoute(id))
    }
}
