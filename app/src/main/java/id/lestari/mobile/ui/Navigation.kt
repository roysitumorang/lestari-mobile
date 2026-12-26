package id.lestari.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.lestari.mobile.di.AppContainer
import id.lestari.mobile.ui.auth.LoginRoute
import id.lestari.mobile.ui.common.LocalContainer
import id.lestari.mobile.ui.common.LocalSnackbar
import id.lestari.mobile.ui.home.HomeRoute
import id.lestari.mobile.ui.home.SyncViewModel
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

enum class Place { Home, Sell, Cart, Pay, Receipt, Sales, Return, Shift, ShiftClose, Products, Settings, Printer }

/** A screen, and the record it shows. */
data class Screen(val place: Place, val id: String = "", val isNew: Boolean = false)

/** The open screens, the last one on top. */
class Navigator(private val stack: SnapshotStateList<Screen>) {
    val current: Screen get() = stack.last()
    val canGoBack: Boolean get() = stack.size > 1

    fun open(place: Place, id: String = "") {
        stack += Screen(place, id)
    }

    fun back() {
        if (canGoBack) stack.removeAt(stack.lastIndex)
    }

    /** Leaves only the home screen below [screen]. */
    fun startOver(screen: Screen? = null) {
        stack.removeRange(1, stack.size)
        if (screen != null) stack += screen
    }
}

@Composable
fun rememberNavigator(): Navigator {
    val saver = listSaver<SnapshotStateList<Screen>, String>(
        save = { stack -> stack.map { "${it.place.name}|${it.id}|${it.isNew}" } },
        restore = { saved -> saved.map { it.split('|').let { (place, id, isNew) -> Screen(Place.valueOf(place), id, isNew.toBoolean()) } }.toMutableStateList() },
    )
    val stack = rememberSaveable(saver = saver) { listOf(Screen(Place.Home)).toMutableStateList() }
    return remember(stack) { Navigator(stack) }
}

@Composable
fun LestariContent(container: AppContainer, navigator: Navigator = rememberNavigator()) {
    CompositionLocalProvider(LocalContainer provides container, LocalSnackbar provides remember { SnackbarHostState() }) {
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
        BackHandler(navigator.canGoBack, navigator::back)
        val screen = navigator.current
        rememberSaveableStateHolder().SaveableStateProvider(screen.toString()) {
            when (screen.place) {
                Place.Home -> HomeRoute(navigator, signedIn, sync)
                Place.Sell -> SellRoute(navigator, sell)
                Place.Cart -> CartRoute(navigator, sell)
                Place.Pay -> PayRoute(navigator, sell)
                Place.Receipt -> ReceiptRoute(navigator, screen.id, screen.isNew)
                Place.Sales -> SalesRoute(navigator)
                Place.Return -> ReturnRoute(navigator, screen.id)
                Place.Shift -> ShiftRoute(navigator)
                Place.ShiftClose -> ShiftCloseRoute(navigator)
                Place.Products -> ProductsRoute(navigator)
                Place.Settings -> SettingsRoute(navigator, signedIn, sync)
                Place.Printer -> PrinterRoute(navigator)
            }
        }
    }
}
