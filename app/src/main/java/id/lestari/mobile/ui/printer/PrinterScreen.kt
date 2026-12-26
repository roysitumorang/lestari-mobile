package id.lestari.mobile.ui.printer

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.lestari.mobile.R
import id.lestari.mobile.data.printer.BluetoothState
import id.lestari.mobile.data.printer.PairedDevice
import id.lestari.mobile.data.printer.PrintResult
import id.lestari.mobile.data.printer.PrinterSettings
import id.lestari.mobile.data.printer.ReceiptLine
import id.lestari.mobile.data.printer.ReceiptPrinter
import id.lestari.mobile.ui.Navigator
import id.lestari.mobile.ui.common.BigButton
import id.lestari.mobile.ui.common.LocalContainer
import id.lestari.mobile.ui.common.LocalSnackbar
import id.lestari.mobile.ui.common.Page
import id.lestari.mobile.ui.common.Panel
import id.lestari.mobile.ui.common.form
import kotlinx.coroutines.launch

/** Tells how a print went, on whatever screen the cashier is by then. */
@Composable
fun PrintMessages(printer: ReceiptPrinter) {
    val resources by rememberUpdatedState(LocalResources.current)
    val snackbar = LocalSnackbar.current
    LaunchedEffect(printer) {
        printer.results.collect { result ->
            val message = when (result) {
                PrintResult.SENT -> R.string.print_sent
                PrintResult.NOT_ALLOWED -> R.string.print_not_allowed
                PrintResult.BLUETOOTH_OFF -> R.string.print_bluetooth_off
                PrintResult.UNREACHABLE -> R.string.print_failed
            }
            snackbar.currentSnackbarData?.dismiss()
            launch { snackbar.showSnackbar(resources.getString(message)) }
        }
    }
}

@Composable
fun PrinterRoute(navigator: Navigator) {
    val activity = LocalActivity.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val printer = LocalContainer.current.printer
    val settings by printer.settings.collectAsStateWithLifecycle()
    val pending by printer.pending.collectAsStateWithLifecycle()
    var state by remember { mutableStateOf(printer.bluetoothState()) }
    var devices by remember { mutableStateOf(printer.paired()) }
    fun refresh() {
        state = printer.bluetoothState()
        devices = printer.paired()
    }
    // also when the cashier comes back from pairing in Android's settings
    LifecycleResumeEffect(printer) {
        refresh()
        onPauseOrDispose {}
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isAllowed ->
        refresh()
        // refused for good: Android doesn't ask again, only its settings can change it
        if (!isAllowed && activity?.shouldShowRequestPermissionRationale(Manifest.permission.BLUETOOTH_CONNECT) == false) {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
        }
    }
    val turnOn = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { refresh() }
    PrinterScreen(
        state, devices, settings, isPrinting = pending > 0, navigator::back,
        onAllow = { permission.launch(Manifest.permission.BLUETOOTH_CONNECT) },
        onTurnOn = { turnOn.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) },
        onPair = { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
        onSave = printer::save,
        onTest = { printer.print(testLines(resources.getString(R.string.app_name), resources.getString(R.string.printer_test_line), settings.columns)) },
    )
}

/** A ruler as wide as the paper: when it breaks into two lines, the paper is narrower than chosen. */
internal fun testLines(title: String, text: String, columns: Int): List<ReceiptLine> =
    listOf(ReceiptLine(title, isBold = true), ReceiptLine(text), ReceiptLine("1234567890".repeat(5).take(columns)), ReceiptLine("-".repeat(columns)))

@Composable
fun PrinterScreen(
    state: BluetoothState,
    devices: List<PairedDevice>,
    settings: PrinterSettings,
    isPrinting: Boolean,
    onBack: () -> Unit,
    onAllow: () -> Unit,
    onTurnOn: () -> Unit,
    onPair: () -> Unit,
    onSave: (PrinterSettings) -> Unit,
    onTest: () -> Unit,
) = Page(stringResource(R.string.printer), onBack) { padding ->
    Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        Column(Modifier.form(), Arrangement.spacedBy(12.dp)) {
            Panel {
                when (state) {
                    BluetoothState.MISSING -> Text(stringResource(R.string.printer_missing))
                    BluetoothState.NOT_ALLOWED -> {
                        Text(stringResource(R.string.printer_allow_help))
                        Button(onAllow) { Text(stringResource(R.string.printer_allow)) }
                    }
                    BluetoothState.OFF -> {
                        Text(stringResource(R.string.printer_off))
                        Button(onTurnOn) { Text(stringResource(R.string.printer_turn_on)) }
                    }
                    BluetoothState.ON -> {
                        Text(stringResource(R.string.printer_help), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        devices.forEach { device ->
                            val isChosen = device.address == settings.address
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(isChosen, role = Role.RadioButton) { onSave(settings.copy(address = device.address, name = device.name)) },
                                Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                            ) {
                                RadioButton(isChosen, null)
                                Text(device.name)
                            }
                        }
                        OutlinedButton(onPair) { Text(stringResource(R.string.printer_pair)) }
                    }
                }
            }
            if (settings.address != null) {
                Panel {
                    Text(stringResource(R.string.printer_paper), style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(PrinterSettings.NARROW to "58 mm", PrinterSettings.WIDE to "80 mm").forEach { (columns, paper) ->
                            FilterChip(settings.columns == columns, { onSave(settings.copy(columns = columns)) }, { Text(paper) })
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(settings.printsAfterSale, role = Role.Switch) { onSave(settings.copy(printsAfterSale = it)) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.printer_after_sale), Modifier.weight(1f))
                        Switch(settings.printsAfterSale, null)
                    }
                }
                BigButton(stringResource(R.string.printer_test), enabled = !isPrinting, onClick = onTest)
            }
        }
    }
}
