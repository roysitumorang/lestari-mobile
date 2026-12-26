package id.lestari.mobile

import android.Manifest
import android.app.Application
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import id.lestari.mobile.data.printer.BluetoothState
import id.lestari.mobile.data.printer.EscPos
import id.lestari.mobile.data.printer.PrintResult
import id.lestari.mobile.data.printer.PrinterSettings
import id.lestari.mobile.data.printer.ReceiptLine
import id.lestari.mobile.data.printer.ReceiptPrinter
import id.lestari.mobile.ui.printer.testLines
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowBluetoothDevice
import org.robolectric.shadows.ShadowBluetoothSocket

/** A printer: keeps what it was sent, or doesn't answer the first [refusals] times. */
@Implements(BluetoothSocket::class)
class FakePrinter : ShadowBluetoothSocket() {
    @Implementation
    override fun connect() {
        connections++
        if (refusals-- > 0) throw IOException("read failed, socket might closed or timeout")
    }

    @Implementation
    override fun getOutputStream(): OutputStream = paper

    companion object {
        val paper = ByteArrayOutputStream()
        var refusals = 0
        var connections = 0

        fun reset() {
            paper.reset()
            refusals = 0
            connections = 0
        }

        /** The text on the paper, without the commands between the lines. */
        fun text(): String = paper.toByteArray().toString(Charsets.US_ASCII).replace(Regex("\u001B(@|E.|d.)|\u001DV..", RegexOption.DOT_MATCHES_ALL), "")

        /** Pairs two devices with the phone, one of them a printer, and lets the app use them. */
        fun pair(app: Application) {
            shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_CONNECT)
            val adapter = app.getSystemService(BluetoothManager::class.java).adapter
            shadowOf(adapter).setEnabled(true)
            shadowOf(adapter).setBondedDevices(linkedSetOf(device("00:11:22:33:44:55", "Speaker"), device(ADDRESS, "RPP02N")))
        }

        private fun device(address: String, name: String): BluetoothDevice = ShadowBluetoothDevice.newInstance(address).also { shadowOf(it).setName(name) }

        const val ADDRESS = "66:22:33:44:55:66"
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35, 36], shadows = [FakePrinter::class])
class PrinterTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val printer = ReceiptPrinter(app as Context, settleMillis = 0)

    @Before
    fun reset() = FakePrinter.reset()

    private fun printAndWait(): PrintResult = runBlocking {
        printer.print(listOf(ReceiptLine("Toko", isBold = true), ReceiptLine("Kopi")))
        withTimeout(10_000) { printer.results.first() }
    }

    @Test
    fun commandsOfAReceipt() {
        val lines = listOf(ReceiptLine("A", isBold = true), ReceiptLine("b"))
        val start = byteArrayOf(0x1B, '@'.code.toByte(), 0x1B, 'E'.code.toByte(), 1, 'A'.code.toByte(), 10, 0x1B, 'E'.code.toByte(), 0, 'b'.code.toByte(), 10, 0x1B, 'd'.code.toByte(), 4)
        assertArrayEquals(start, EscPos.encode(lines, canCut = false))
        assertArrayEquals(start + byteArrayOf(0x1D, 'V'.code.toByte(), 66, 0), EscPos.encode(lines, canCut = true))
    }

    @Test
    fun everyCharacterStaysOneColumn() {
        val text = "Teh é – “Ñandú” 2×3… \u001B 茶"
        assertEquals("Teh e - \"Nandu\" 2x3. ? ?", EscPos.ascii(text))
        assertEquals(text.length, EscPos.ascii(text).length)
    }

    @Test
    fun aRulerFillsThePaper() {
        for (columns in listOf(PrinterSettings.NARROW, PrinterSettings.WIDE)) {
            assertEquals(columns, testLines("Lestari", "OK", columns).maxOf { it.text.length })
        }
    }

    @Test
    fun printsOnThePairedPrinter() {
        FakePrinter.pair(app)
        val devices = printer.paired()
        assertEquals(setOf("Speaker", "RPP02N"), devices.map { it.name }.toSet())
        val chosen = devices.first { it.name == "RPP02N" }
        assertEquals(FakePrinter.ADDRESS, chosen.address)
        printer.save(PrinterSettings(chosen.address, chosen.name))
        assertEquals(PrintResult.SENT, printAndWait())
        assertEquals("Toko\nKopi\n", FakePrinter.text())
        assertEquals(0, printer.pending.value)
        // the choice outlives the app
        assertEquals(PrinterSettings(chosen.address, "RPP02N"), ReceiptPrinter(app).settings.value)
    }

    @Test
    fun printsOnceWhenTheFirstConnectionFails() {
        FakePrinter.pair(app)
        printer.save(PrinterSettings(FakePrinter.ADDRESS, "RPP02N"))
        FakePrinter.refusals = 1
        assertEquals(PrintResult.SENT, printAndWait())
        assertEquals("Toko\nKopi\n", FakePrinter.text())
        assertEquals(2, FakePrinter.connections)
    }

    @Test
    fun tellsWhyItDidNotPrint() {
        printer.save(PrinterSettings(FakePrinter.ADDRESS, "RPP02N"))
        assertEquals(BluetoothState.NOT_ALLOWED, printer.bluetoothState())
        assertTrue(printer.paired().isEmpty())
        assertEquals(PrintResult.NOT_ALLOWED, printAndWait())
        FakePrinter.pair(app)
        FakePrinter.refusals = 2
        assertEquals(PrintResult.UNREACHABLE, printAndWait())
        shadowOf(app.getSystemService(BluetoothManager::class.java).adapter).setEnabled(false)
        assertEquals(PrintResult.BLUETOOTH_OFF, printAndWait())
        assertEquals("", FakePrinter.text())
    }
}
