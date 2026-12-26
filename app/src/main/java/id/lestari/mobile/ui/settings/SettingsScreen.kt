package id.lestari.mobile.ui.settings

import android.app.LocaleManager
import android.os.LocaleList
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.lestari.mobile.BuildConfig
import id.lestari.mobile.R
import id.lestari.mobile.data.model.Account
import id.lestari.mobile.ui.Navigator
import id.lestari.mobile.ui.Place
import id.lestari.mobile.ui.common.AmountRow
import id.lestari.mobile.ui.common.ConfirmDialog
import id.lestari.mobile.ui.common.LocalContainer
import id.lestari.mobile.ui.common.Page
import id.lestari.mobile.ui.common.Panel
import id.lestari.mobile.ui.common.form
import id.lestari.mobile.ui.common.query
import id.lestari.mobile.ui.home.SyncViewModel
import id.lestari.mobile.ui.manage.ShopSettingsMenu

@Composable
fun SettingsRoute(navigator: Navigator, account: Account, sync: SyncViewModel) {
    val context = LocalContext.current
    val container = LocalContainer.current
    val unsent by query { syncStore.unsent().total }
    val printer by container.printer.settings.collectAsStateWithLifecycle()
    SettingsScreen(
        account, container.session.server, unsent ?: 0, printer.name, navigator::back,
        onLanguage = { context.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(it) },
        onPrinter = { navigator.open(Place.Printer) },
        onSignOut = { sync.signOut(); navigator.startOver() },
        shop = { if (account.role == "owner") Panel { ShopSettingsMenu(navigator) } },
    )
}

@Composable
fun SettingsScreen(account: Account, server: String, unsent: Int, printer: String, onBack: () -> Unit, onLanguage: (String) -> Unit, onPrinter: () -> Unit, onSignOut: () -> Unit, shop: @Composable () -> Unit = {}) = Page(stringResource(R.string.settings), onBack) { padding ->
    var isLeaving by remember { mutableStateOf(false) }
    val language = LocalConfiguration.current.locales[0].language
    val isIndonesian = language == "in" || language == "id"
    Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        Column(Modifier.form(), Arrangement.spacedBy(12.dp)) {
            Panel {
                Text(stringResource(R.string.language), style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(isIndonesian, { onLanguage("id") }, { Text("Bahasa Indonesia") })
                    FilterChip(!isIndonesian, { onLanguage("en") }, { Text("English") })
                }
            }
            Panel {
                Text(stringResource(R.string.printer), style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(printer.ifEmpty { stringResource(R.string.printer_none) }, Modifier.weight(1f))
                    TextButton(onPrinter) { Text(stringResource(if (printer.isEmpty()) R.string.printer_choose else R.string.settings)) }
                }
            }
            shop()
            Panel {
                AmountRow(stringResource(R.string.account), account.name)
                AmountRow(stringResource(R.string.login_email), account.email)
                AmountRow(stringResource(R.string.role), stringResource(if (account.role == "owner") R.string.role_owner else R.string.cashier))
                AmountRow(stringResource(R.string.branch), account.branchName)
                AmountRow(stringResource(R.string.login_server), server)
                AmountRow(stringResource(R.string.version), BuildConfig.VERSION_NAME)
            }
            OutlinedButton({ isLeaving = true }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.sign_out)) }
        }
    }
    if (isLeaving) {
        ConfirmDialog(
            stringResource(R.string.sign_out),
            if (unsent > 0) pluralStringResource(R.plurals.sign_out_unsent, unsent, unsent, account.email) else stringResource(R.string.sign_out_confirm),
            stringResource(R.string.sign_out), { isLeaving = false }, onSignOut,
        )
    }
}
