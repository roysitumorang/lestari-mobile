package id.lestari.mobile

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.filterToOne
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
import id.lestari.mobile.data.model.CashDrawer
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

    /** The side menu is there while it is closed, out of sight. */
    private val isDisplayed = SemanticsMatcher("is displayed") { it.boundsInRoot.width > 0 && it.boundsInRoot.right > 0 }

    /** Opens the side menu, and a page of it. */
    private fun menu(page: String? = null) {
        compose.onNodeWithContentDescription("Menu").performClick()
        see("Pembaruan data terakhir")
        if (page != null) compose.onAllNodes(hasText(page) and hasClickAction()).onLast().performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun count(value: String, times: String) = compose.onNodeWithContentDescription(value).performScrollTo().performTextInput(times)

    @Test
    fun sortedListStartsAtItsTop() {
        val products = (1..60).joinToString(",", "[", "]") { StoreTest.product("p$it", "Obat %02d".format(it), """"sku":"P$it","stock":${100 - it}""") }
        container.syncStore.saveDownload(StoreTest.download(products = products), "branch", Instant.now())
        container.shifts.start(CashDrawer("d", "Main"), emptyMap(), Instant.now())
        compose.setContent { LestariTheme(false) { LestariContent(container) } }
        see("Obat 01")
        compose.onNodeWithContentDescription("Urutkan").performClick()
        tap("Stok")
        see("Obat 60").assertIsDisplayed()
        compose.onNodeWithContentDescription("Urutkan").performClick()
        tap("Nama")
        see("Obat 01").assertIsDisplayed()
    }

    @Test
    fun aCashiersDay() {
        compose.setContent { LestariTheme(false) { LestariContent(container) } }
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
        compose.onAllNodes(hasText("Jual") and hasClickAction()).filterToOne(isDisplayed).performClick()

        see("Kopi susu gula aren").performClick()
        see("LANJUT")
        show("sell")
        for (order in listOf("Harga", "Stok", "Nama")) {
            compose.onNodeWithContentDescription("Urutkan").performClick()
            tap(order)
            compose.waitForIdle()
            see("Kopi susu gula aren")
        }
        // a scanner that works as a keyboard: the code of a variant
        compose.onNode(hasSetTextAction()).performTextInput("2000000000022")
        compose.onNode(hasSetTextAction()).performImeAction()
        see("Rp 67.000")
        compose.onNode(hasSetTextAction()).performTextInput("kaos")
        tap("Kaos polos")
        see("Pilih varian")
        see("Merah / M")
        show("variants")
        tap("Merah / M")
        see("Rp 117.000")
        tap("LANJUT")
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
        // the next sale starts without the cash of this one
        tap("Kopi susu gula aren")
        tap("LANJUT")
        tap("Bayar Rp 12.000")
        see("Uang pas")
        compose.onNode(hasSetTextAction() and hasText("120.000", substring = true)).assertDoesNotExist()
        repeat(2) { compose.onNodeWithContentDescription("Kembali").performClick() }
        menu()
        see("2 data belum terkirim")
        show("menu")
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
        compose.onNodeWithContentDescription("Kembali").performClick()

        menu("Produk")
        see("Teh")
        show("products")
        tap("Kaos polos")
        see("2000000000015")
        show("product")
        tap("Tutup")

        // 200.000 + 112.150 - 55.000 - 15.000 = 242.150
        menu("Shift")
        see("Tutup shift").performScrollTo().performClick()
        see("Rp 242.150")
        count("Rp 100.000", "2")
        see("-Rp 42.150")
        see("Alasan selisih").performScrollTo().performTextInput("Salah kembalian")
        show("shift-close")
        compose.onNode(hasText("Tutup shift") and hasClickAction()).performScrollTo().performClick()
        see("Shift yang sudah ditutup").performScrollTo()
        show("shift-closed")
        menu("Pengaturan")
        see("Bahasa Indonesia")
        show("settings")
        tap("Keluar")
        see("hanya kasir@lestari.id yang bisa masuk")
    }

    @Test
    fun aPrinter() {
        compose.setContent { LestariTheme(false) { LestariContent(container) } }
        menu("Pengaturan")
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
        compose.onNodeWithContentDescription("Kembali").performClick()

        // the receipt of a sale comes out by itself, once
        FakePrinter.reset()
        container.shifts.start(container.meta.settings().cashDrawers.first(), mapOf(100_000L to 1L), Instant.now())
        menu("Jual")
        tap("Kopi susu gula aren")
        tap("LANJUT")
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
        menu("Shift")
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
        see("Open a shift before you sell")
        show("tablet")
    }
}
