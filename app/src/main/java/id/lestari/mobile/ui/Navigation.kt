package id.lestari.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.lestari.mobile.data.model.Account
import id.lestari.mobile.di.AppContainer
import id.lestari.mobile.ui.auth.LoginRoute
import id.lestari.mobile.ui.common.LocalContainer
import id.lestari.mobile.ui.common.LocalMenu
import id.lestari.mobile.ui.common.LocalScope
import id.lestari.mobile.ui.common.LocalSnackbar
import id.lestari.mobile.ui.common.query
import id.lestari.mobile.ui.home.DrawerData
import id.lestari.mobile.ui.home.DrawerMenu
import id.lestari.mobile.ui.home.SyncViewModel
import id.lestari.mobile.ui.manage.DashboardRoute
import id.lestari.mobile.ui.manage.DetailRoute
import id.lestari.mobile.ui.manage.FormRoute
import id.lestari.mobile.ui.manage.ListRoute
import id.lestari.mobile.ui.manage.ManageMenu
import id.lestari.mobile.ui.manage.ReportsMenu
import id.lestari.mobile.ui.manage.SettingsFormRoute
import id.lestari.mobile.ui.manage.TwoFactorRoute
import id.lestari.mobile.ui.printer.PrintMessages
import id.lestari.mobile.ui.printer.PrinterRoute
import id.lestari.mobile.ui.products.ProductsRoute
import id.lestari.mobile.ui.sales.ReceiptRoute
import id.lestari.mobile.ui.sales.ReturnRoute
import id.lestari.mobile.ui.sales.SalesRoute
import id.lestari.mobile.ui.sell.CartRoute
import id.lestari.mobile.ui.sell.PayRoute
import id.lestari.mobile.ui.sell.SellRoute
import id.lestari.mobile.ui.sell.SellViewModel
import id.lestari.mobile.ui.settings.SettingsRoute
import id.lestari.mobile.ui.shift.ShiftCloseRoute
import id.lestari.mobile.ui.shift.ShiftRoute
import kotlin.random.Random
import kotlinx.coroutines.launch

enum class Place { Sell, Cart, Pay, Receipt, Sales, Return, Shift, ShiftClose, Products, Settings, Printer, Manage, Reports, Dashboard, List, Detail, Form, SettingsForm, TwoFactor }

/** A screen, and the record it shows. [key]: opened again it starts empty, and doesn't show what was typed the last time. */
data class Screen(val place: Place, val id: String = "", val isNew: Boolean = false, val key: Long = Random.nextLong())

/** The open screens, the last one on top. */
class Navigator(internal val stack: SnapshotStateList<Screen>) {
    val current: Screen get() = stack.last()
    val depth: Int get() = stack.size
    val canGoBack: Boolean get() = stack.size > 1

    fun open(place: Place, id: String = "") {
        stack += Screen(place, id)
    }

    fun back() {
        if (canGoBack) stack.removeAt(stack.lastIndex)
    }

    /** Closes [screen] when it is still the one on top. */
    fun close(screen: Screen) {
        if (current.key == screen.key) back()
    }

    /** Leaves only a new sales page below [screen]. */
    fun startOver(screen: Screen? = null) {
        stack.clear()
        stack += Screen(Place.Sell)
        if (screen != null && screen.place != Place.Sell) stack += screen
    }
}

@Composable
fun rememberNavigator(): Navigator {
    val saver = listSaver<SnapshotStateList<Screen>, String>(
        save = { stack -> stack.map { "${it.place.name}|${it.id}|${it.isNew}|${it.key}" } },
        restore = { saved -> saved.map { it.split('|').let { (place, id, isNew, key) -> Screen(Place.valueOf(place), id, isNew.toBoolean(), key.toLong()) } }.toMutableStateList() },
    )
    val stack = rememberSaveable(saver = saver) { listOf(Screen(Place.Sell)).toMutableStateList() }
    return remember(stack) { Navigator(stack) }
}

/** The pages of the side menu. */
private val MAIN = setOf(Place.Sell, Place.Manage, Place.Reports, Place.Shift, Place.Sales, Place.Products, Place.Settings)

@Composable
fun LestariContent(container: AppContainer, navigator: Navigator = rememberNavigator()) {
    val scope = rememberCoroutineScope()
    CompositionLocalProvider(LocalContainer provides container, LocalSnackbar provides remember { SnackbarHostState() }, LocalScope provides scope) {
        val account by container.session.account.collectAsStateWithLifecycle()
        val signedIn = account
        if (signedIn == null) {
            LoginRoute()
            return@CompositionLocalProvider
        }
        // both outlive their screens: a sync goes on, and the cart stays, while the cashier looks at something else
        val sync = viewModel(key = "sync") { SyncViewModel(container) }
        val sell = viewModel(key = "sell-" + signedIn.userId) { SellViewModel(container) }
        PrintMessages(container.printer)
        LaunchedEffect(container.manage) {
            // what the owner changed is for sale on this phone at once
            container.manage.changes.collect { if (it > 0) sync.sync() }
        }
        val screen = navigator.current
        val isMain = navigator.depth == 1 || navigator.depth == 2 && (screen.place in MAIN || screen.id == "notifications")
        val drawer = rememberDrawerState(DrawerValue.Closed)
        ModalNavigationDrawer(
            {
                val data by query { DrawerData(syncStore.unsent(), syncStore.failures(), meta.lastSync) }
                val state by sync.state.collectAsStateWithLifecycle()
                DrawerMenu(signedIn, data, state, screen, { chosen -> scope.launch { drawer.close() }; navigator.startOver(chosen) }, sync::sync)
            },
            drawerState = drawer, gesturesEnabled = isMain || drawer.isOpen,
        ) {
            BackHandler(navigator.canGoBack, navigator::back)
            BackHandler(drawer.isOpen) { scope.launch { drawer.close() } }
            val states = rememberSaveableStateHolder()
            ForgetClosedScreens(navigator, states)
            CompositionLocalProvider(LocalMenu provides if (isMain) ({ scope.launch { drawer.open() } }) else null) {
                states.SaveableStateProvider(screen.key) { ScreenContent(navigator, screen, signedIn, sync, sell) }
            }
        }
    }
}

@Composable
private fun ScreenContent(navigator: Navigator, screen: Screen, account: Account, sync: SyncViewModel, sell: SellViewModel) = when (screen.place) {
    Place.Sell -> SellRoute(navigator, sell)
    Place.Cart -> CartRoute(navigator, sell)
    Place.Pay -> PayRoute(navigator, sell)
    Place.Receipt -> ReceiptRoute(navigator, screen.id, screen.isNew)
    Place.Sales -> SalesRoute(navigator)
    Place.Return -> ReturnRoute(navigator, screen.id)
    Place.Shift -> ShiftRoute(navigator)
    Place.ShiftClose -> ShiftCloseRoute(navigator)
    Place.Products -> ProductsRoute(navigator)
    Place.Settings -> SettingsRoute(navigator, account, sync)
    Place.Printer -> PrinterRoute(navigator)
    Place.Manage -> ManageMenu(navigator)
    Place.Reports -> ReportsMenu(navigator)
    Place.Dashboard -> DashboardRoute(navigator, screen)
    Place.List -> ListRoute(navigator, screen)
    Place.Detail -> DetailRoute(navigator, screen)
    Place.Form -> FormRoute(navigator, screen)
    Place.SettingsForm -> SettingsFormRoute(navigator, screen)
    Place.TwoFactor -> TwoFactorRoute(navigator, screen)
}

/** Drops what was typed on screens that are closed. */
@Composable
private fun ForgetClosedScreens(navigator: Navigator, states: SaveableStateHolder) {
    val known = remember { mutableSetOf<Long>() }
    val open = navigator.stack.map(Screen::key).toSet()
    SideEffect {
        (known - open).forEach(states::removeState)
        known.clear()
        known += open
    }
}
