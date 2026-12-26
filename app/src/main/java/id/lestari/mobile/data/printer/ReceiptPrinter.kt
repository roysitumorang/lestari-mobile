package id.lestari.mobile.data.printer

import android.Manifest.permission.BLUETOOTH_CONNECT
import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.edit
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The printer of this phone. [columns]: characters in a line, 32 on 58 mm paper and 48 on 80 mm. */
data class PrinterSettings(val address: String? = null, val name: String = "", val columns: Int = NARROW, val printsAfterSale: Boolean = false) {
    companion object {
        const val NARROW = 32
        const val WIDE = 48
    }
}

data class PairedDevice(val address: String, val name: String, val isPrinter: Boolean)

enum class BluetoothState { MISSING, NOT_ALLOWED, OFF, ON }

enum class PrintResult { SENT, NOT_ALLOWED, BLUETOOTH_OFF, UNREACHABLE }

/** Prints on a receipt printer paired with the phone. It goes on while the cashier starts the next sale. */
class ReceiptPrinter(private val context: Context, private val settleMillis: Long = 1_000) {

    private val prefs = context.getSharedPreferences("printer", Context.MODE_PRIVATE)
    private val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val oneAtATime = Mutex()

    private val mutableSettings = MutableStateFlow(
        PrinterSettings(prefs.getString("address", null), prefs.getString("name", null).orEmpty(), prefs.getInt("columns", PrinterSettings.NARROW), prefs.getBoolean("after_sale", false)),
    )
    val settings: StateFlow<PrinterSettings> = mutableSettings.asStateFlow()

    /** Receipts that wait or are being printed. */
    private val mutablePending = MutableStateFlow(0)
    val pending: StateFlow<Int> = mutablePending.asStateFlow()

    private val mutableResults = Channel<PrintResult>(Channel.UNLIMITED)
    val results: Flow<PrintResult> = mutableResults.receiveAsFlow()

    fun save(settings: PrinterSettings) {
        prefs.edit {
            putString("address", settings.address)
            putString("name", settings.name)
            putInt("columns", settings.columns)
            putBoolean("after_sale", settings.printsAfterSale)
        }
        mutableSettings.value = settings
    }

    fun bluetoothState(): BluetoothState = when {
        adapter == null -> BluetoothState.MISSING
        context.checkSelfPermission(BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED -> BluetoothState.NOT_ALLOWED
        !adapter.isEnabled -> BluetoothState.OFF
        else -> BluetoothState.ON
    }

    /** The devices paired in Android's settings, printers first. */
    @SuppressLint("MissingPermission") // bluetoothState checks it
    fun paired(): List<PairedDevice> {
        if (bluetoothState() != BluetoothState.ON) return emptyList()
        return adapter?.bondedDevices.orEmpty()
            .map { PairedDevice(it.address, it.alias ?: it.name ?: it.address, it.bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.IMAGING) }
            .sortedWith(compareByDescending(PairedDevice::isPrinter).thenBy(PairedDevice::name))
    }

    /** Prints in the background; [results] tells how it went. */
    fun print(lines: List<ReceiptLine>) {
        val printer = settings.value
        val address = printer.address ?: return
        val bytes = EscPos.encode(lines, canCut = printer.columns == PrinterSettings.WIDE)
        mutablePending.update { it + 1 }
        scope.launch {
            val result = oneAtATime.withLock { send(address, bytes) }
            mutablePending.update { it - 1 }
            mutableResults.send(result)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun send(address: String, bytes: ByteArray): PrintResult {
        when (bluetoothState()) {
            BluetoothState.ON -> Unit
            BluetoothState.NOT_ALLOWED -> return PrintResult.NOT_ALLOWED
            else -> return PrintResult.BLUETOOTH_OFF
        }
        return try {
            connect(adapter!!.getRemoteDevice(address)).use { socket ->
                socket.outputStream.write(bytes)
                socket.outputStream.flush()
                // closing at once would drop what the printer has not taken yet
                delay(settleMillis)
            }
            PrintResult.SENT
        } catch (_: IOException) {
            PrintResult.UNREACHABLE
        } catch (_: SecurityException) {
            // taken away in Android's settings just now
            PrintResult.NOT_ALLOWED
        }
    }

    /** Some printers refuse an encrypted connection, so the second try is without. */
    @SuppressLint("MissingPermission")
    private fun connect(device: BluetoothDevice): BluetoothSocket = try {
        open(device.createRfcommSocketToServiceRecord(SERIAL_PORT))
    } catch (_: IOException) {
        open(device.createInsecureRfcommSocketToServiceRecord(SERIAL_PORT))
    }

    @SuppressLint("MissingPermission")
    private fun open(socket: BluetoothSocket): BluetoothSocket {
        try {
            socket.connect()
        } catch (e: IOException) {
            socket.close()
            throw e
        }
        return socket
    }

    private companion object {
        /** The Serial Port Profile. */
        val SERIAL_PORT: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
