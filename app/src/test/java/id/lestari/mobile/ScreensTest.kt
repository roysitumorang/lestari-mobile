package id.lestari.mobile

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import id.lestari.mobile.data.model.Account
import id.lestari.mobile.di.AppContainer
import id.lestari.mobile.ui.LestariContent
import id.lestari.mobile.ui.sales.receiptText
import id.lestari.mobile.ui.theme.LestariTheme
import java.io.File
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A cashier's day through the screens, in Indonesian. With LESTARI_SCREENSHOTS set to a folder it saves what it sees. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "in-rID-w411dp-h891dp-xhdpi", shadows = [FakePrinter::class])
class ScreensTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val container = AppContainer(ApplicationProvider.getApplicationContext<Context>(), null)
    private var shot = 0

    @Before
    fun signIn() {
        FakePrinter.reset()
        container.session.signIn(Account("u", "Vina Pazary", "kasir@lestari.id", "cashier", "Toko Lestari", "branch", "Pusat"), "a", "r")
        container.syncStore.saveDownload(StoreTest.download(), "branch", Instant.now())
    }

    private fun show(name: String) {
        compose.waitForIdle()
        val folder = System.getProperty("lestari.screenshots").orEmpty().ifEmpty { return }
        val popups = compose.onAllNodes(isDialog())
        val node = if (popups.fetchSemanticsNodes().isEmpty()) compose.onAllNodes(isRoot()).onLast() else popups.onLast()
        val bitmap = node.captureToImage().asAndroidBitmap()
        File(folder, "%02d-%s.png".format(++shot, name)).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Waits for what the database answers on its own thread. */
    @OptIn(ExperimentalTestApi::class)
    private fun see(text: String): SemanticsNodeInteraction {
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
        return compose.onAllNodesWithText(text, substring = true).onLast()
    }

    private fun tap(text: String) = see(text).performClick()

    private fun count(value: String, times: String) = compose.onNodeWithContentDescription(value).performScrollTo().performTextInput(times)

    @Test
    fun aCashiersDay() {
        compose.setContent { LestariTheme(false) { LestariContent(container) } }
        see("belum buka shift")
        show("home")
        tap("Jual")
        see("Buka shift sebelum berjualan")
        show("sell-without-shift")
        tap("Buka shift")
        see("Hitung uang kertas dan koin")
        count("Rp 100.000", "2")
        show("shift-open")
        see("Buka shift dengan Rp 200.000").performScrollTo().performClick()
        see("Uang seharusnya")

        // Robolectric hangs on a dialog with a text field on a screen of this size; anExpense uses a small one
        container.shifts.addExpense(container.shifts.open()!!.id, 15_000.0, "Es batu", Instant.now())
        see("Rp 185.000")
        show("shift")
        see("Jual").performScrollTo().performClick()

        see("Kopi susu gula aren").performClick()
        see("Keranjang: 1")
        show("sell")
        // a scanner that works as a keyboard: the code of a variant
        compose.onNode(hasSetTextAction()).performTextInput("2000000000022")
        compose.onNode(hasSetTextAction()).performImeAction()
        see("Keranjang: 2")
        compose.onNode(hasSetTextAction()).performTextInput("kaos")
        tap("Kaos polos")
        see("Pilih varian")
        see("Merah / M")
        show("variants")
        tap("Merah / M")
        tap("Keranjang: 3")
        see("Kaos polos / Merah / L")
        show("cart")
        compose.onNode(hasScrollToNodeAction()).let { list ->
            list.performScrollToNode(hasText("5% off"))
            tap("5% off")
            list.performScrollToNode(hasText("Packaging"))
            tap("Packaging")
        }
        // 12.000 + 55.000 + 50.000 - 5% + 1.000
        tap("Bayar Rp 112.150")
        compose.onNode(hasSetTextAction()).performTextInput("100000")
        see("Kurang dari total belanja")
        compose.onNodeWithText("Selesaikan penjualan").assertIsNotEnabled()
        tap("Rp 120.000")
        see("Rp 7.850")
        show("pay")
        compose.onNodeWithText("Selesaikan penjualan").assertIsEnabled().performClick()
        see("Kembalian")
        see("Terima kasih")
        show("receipt")
        val sale = container.sales.find(LocalDate.now()).single()
        assertEquals(112_150.0, sale.grandTotal, 0.0)
        assertEquals(container.shifts.open()?.id, sale.shiftId)
        val text = receiptText(compose.activity, sale, container.meta.settings().store)
        println(text)
        assertTrue(text.lines().all { it.length <= 32 })

        compose.onNodeWithContentDescription("Kembali").performClick()
        see("2 data belum terkirim")
        show("home-unsent")
        tap("Transaksi")
        tap("Kopi susu gula aren")
        see("Retur barang").performScrollTo().performClick()
        see("bisa diretur")
        compose.onAllNodes(hasContentDescription("Tambah"))[1].performClick()
        show("return")
        tap("Kembalikan Rp 55.000 tunai")
        see("Diretur").performScrollTo()
        show("receipt-returned")
        assertEquals(8.0, container.products.byId("shirt-l")!!.stock, 0.0)
        repeat(2) { compose.onNodeWithContentDescription("Kembali").performClick() }

        tap("Produk")
        see("Teh")
        show("products")
        tap("Kaos polos")
        see("2000000000015")
        show("product")
        tap("Tutup")
        compose.onNodeWithContentDescription("Kembali").performClick()

        // 200.000 + 112.150 - 55.000 - 15.000 = 242.150
        see("Shift")
        compose.onAllNodesWithText("Shift")[0].performClick()
        see("Tutup shift").performScrollTo().performClick()
        see("Rp 242.150")
        count("Rp 100.000", "2")
        see("-Rp 42.150")
        see("Alasan selisih").performScrollTo().performTextInput("Salah kembalian")
        show("shift-close")
        compose.onNode(hasText("Tutup shift") and hasClickAction()).performScrollTo().performClick()
        see("Shift yang sudah ditutup").performScrollTo()
        show("shift-closed")
        compose.onNodeWithContentDescription("Kembali").performClick()
        compose.onNodeWithContentDescription("Pengaturan").performClick()
        see("Bahasa Indonesia")
        show("settings")
        tap("Keluar")
        see("hanya kasir@lestari.id yang bisa masuk")
    }

    @Test
    fun aPrinter() {
        compose.setContent { LestariTheme(false) { LestariContent(container) } }
        see("Transaksi")
        compose.onNodeWithContentDescription("Pengaturan").performClick()
        see("Belum ada printer")
        tap("Pilih")
        see("perangkat Bluetooth di sekitar")
        show("printer-not-allowed")
        compose.onNodeWithContentDescription("Kembali").performClick()
        // allowed and paired meanwhile
        FakePrinter.pair(ApplicationProvider.getApplicationContext())
        tap("Pilih")
        tap("RPP02N")
        tap("Cetak setelah setiap penjualan")
        show("printer")
        tap("Tes cetak")
        see("Terkirim ke printer.")
        assertTrue(FakePrinter.text().contains("Printer berfungsi.\n12345678901234567890123456789012\n"))
        repeat(2) { compose.onNodeWithContentDescription("Kembali").performClick() }

        // the receipt of a sale comes out by itself, once
        FakePrinter.reset()
        container.shifts.start(container.meta.settings().cashDrawers.first(), mapOf(100_000L to 1L), Instant.now())
        tap("Jual")
        tap("Kopi susu gula aren")
        tap("Keranjang: 1")
        tap("Bayar Rp 12.000")
        tap("Selesaikan penjualan")
        see("Terima kasih")
        compose.waitUntil(10_000) { FakePrinter.text().contains("Terima kasih") && container.printer.pending.value == 0 }
        val receipt = FakePrinter.text()
        assertEquals(receiptText(compose.activity, container.sales.find(LocalDate.now()).single(), container.meta.settings().store) + "\n", receipt)
        compose.waitForIdle()
        assertEquals(1, FakePrinter.connections)
        compose.onNodeWithContentDescription("Cetak").performClick()
        compose.waitUntil(10_000) { FakePrinter.text() == receipt + receipt }
        show("printed")
    }

    @Test
    @Config(qualifiers = "in-rID-w320dp-h470dp-mdpi")
    fun anExpense() {
        val settings = container.meta.settings()
        container.shifts.start(settings.cashDrawers.first(), mapOf(100_000L to 2L), Instant.now())
        compose.setContent { LestariTheme(false) { LestariContent(container) } }
        see("Transaksi")
        compose.onAllNodesWithText("Shift")[0].performScrollTo().performClick()
        see("Tambah pengeluaran").performScrollTo().performClick()
        compose.onNodeWithText("Simpan").assertIsNotEnabled()
        compose.onNode(hasText("Jumlah") and hasSetTextAction()).performTextInput("15000")
        compose.onNode(hasText("Untuk apa") and hasSetTextAction()).performTextInput("Es batu")
        show("expense-small")
        tap("Simpan")
        see("Rp 185.000")
        assertEquals(15_000.0, container.shifts.open()!!.expenseTotal, 0.0)
    }

    @Test
    fun signedOut() {
        container.session.signOut()
        compose.setContent { LestariTheme(true) { LestariContent(container) } }
        see("Masuk sebagai pemilik atau kasir")
        show("login-dark")
        compose.onNodeWithText("Masuk").assertIsNotEnabled()
    }

    @Test
    @Config(qualifiers = "en-rUS-w800dp-h1280dp-land-mdpi")
    fun tabletInEnglish() {
        compose.setContent { LestariTheme(false) { LestariContent(container) } }
        see("no open shift")
        show("tablet")
    }
}
