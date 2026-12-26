package id.lestari.mobile.ui.manage

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.lestari.mobile.R
import id.lestari.mobile.ui.Navigator
import id.lestari.mobile.ui.Place
import id.lestari.mobile.ui.common.LestariIcons
import id.lestari.mobile.ui.common.Page

@Composable
fun ManageMenu(navigator: Navigator) = MenuPage(R.string.m_management, navigator) {
    ListEntry(LestariIcons.Box, Resources.PRODUCTS, navigator)
    ListEntry(LestariIcons.Grid, Resources.CATEGORIES, navigator)
    ListEntry(Icons.Default.ShoppingCart, Resources.SALES, navigator)
    ListEntry(LestariIcons.Receipt, Resources.SALES_RETURNS, navigator)
    ListEntry(LestariIcons.Layers, Resources.STOCK, navigator)
    ListEntry(Icons.Default.Edit, Resources.STOCK_OPNAMES, navigator)
    ListEntry(LestariIcons.Drawer, Resources.FINANCE, navigator)
    ListEntry(LestariIcons.Percent, Resources.DISCOUNTS, navigator)
    ListEntry(LestariIcons.Percent, Resources.TAXES, navigator)
    ListEntry(LestariIcons.Percent, Resources.FEES, navigator)
}

@Composable
fun ReportsMenu(navigator: Navigator) = MenuPage(R.string.m_reports, navigator) {
    MenuEntry(LestariIcons.Chart, stringResource(R.string.m_summary)) { navigator.open(Place.Dashboard) }
    val icon = Icons.AutoMirrored.Filled.List
    listOf(
        LestariIcons.Chart to Resources.REPORT_PROFIT_LOSS, LestariIcons.Drawer to Resources.REPORT_CASH_FLOW, Icons.Default.DateRange to Resources.REPORT_DAILY_SALES, icon to Resources.REPORT_SALES_TRANSACTIONS,
        LestariIcons.Box to Resources.REPORT_SALES_BY_PRODUCT, LestariIcons.Grid to Resources.REPORT_SALES_BY_CATEGORY, LestariIcons.Layers to Resources.REPORT_CAPITAL, Icons.Default.Person to Resources.REPORT_SHIFTS,
        LestariIcons.Percent to Resources.REPORT_TAXES, LestariIcons.Receipt to Resources.REPORT_FEES_SALES,
    ).forEach { (icon, report) -> ListEntry(icon, report, navigator) }
}

/** The settings of the shop, under those of the phone. */
@Composable
fun ShopSettingsMenu(navigator: Navigator) = Column {
    @Composable
    fun Settings(icon: ImageVector, page: SettingsPage) = MenuEntry(icon, stringResource(page.title)) { navigator.open(Place.SettingsForm, page.id) }
    Settings(Icons.Default.AccountCircle, SettingsPages.PROFILE)
    ListEntry(Icons.Default.Person, Resources.STAFF, navigator)
    Settings(Icons.Default.Home, SettingsPages.STORE)
    Settings(LestariIcons.Receipt, SettingsPages.RECEIPT)
    ListEntry(LestariIcons.Card, Resources.PAYMENT_METHODS, navigator)
    ListEntry(LestariIcons.Drawer, Resources.CASH_DRAWERS, navigator)
    Settings(LestariIcons.Percent, SettingsPages.DEFAULT_TAX)
    Settings(LestariIcons.Percent, SettingsPages.SERVICE_CHARGE)
    Settings(LestariIcons.Percent, SettingsPages.ROUNDING)
    Settings(Icons.Default.Info, SettingsPages.DISPLAY)
    Settings(Icons.Default.Delete, SettingsPages.RESET_DATA)
}

@Composable
private fun MenuPage(title: Int, navigator: Navigator, entries: @Composable () -> Unit) = Page(stringResource(title), navigator::back) { padding ->
    Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) { entries() }
}

@Composable
private fun ListEntry(icon: ImageVector, resource: Resource, navigator: Navigator) = MenuEntry(icon, stringResource(resource.title)) { navigator.open(Place.List, resource.id) }

@Composable
fun MenuEntry(icon: ImageVector, text: String, onClick: () -> Unit) = Column(Modifier.clickable(onClick = onClick)) {
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 20.dp), Arrangement.spacedBy(24.dp), Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
    HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
}
