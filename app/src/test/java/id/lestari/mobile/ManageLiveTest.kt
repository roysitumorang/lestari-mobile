package id.lestari.mobile

import android.app.Application
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import id.lestari.mobile.di.AppContainer
import id.lestari.mobile.ui.LestariContent
import id.lestari.mobile.ui.Place
import id.lestari.mobile.ui.Navigator
import id.lestari.mobile.ui.Screen
import id.lestari.mobile.ui.manage.Can
import id.lestari.mobile.ui.manage.FormState
import id.lestari.mobile.ui.manage.Resources
import id.lestari.mobile.ui.manage.SettingsPages
import id.lestari.mobile.ui.manage.at
import id.lestari.mobile.ui.manage.fill
import id.lestari.mobile.ui.rememberNavigator
import id.lestari.mobile.ui.theme.LestariTheme
import java.io.File
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The owner manages the demo store of a running server (LESTARI_SERVER). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "in-rID-w411dp-h891dp-xhdpi")
class ManageLiveTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val server = System.getProperty("lestari.server").orEmpty()
    private val container = AppContainer(ApplicationProvider.getApplicationContext<Application>(), null, server)
    private lateinit var navigator: Navigator

    @Before
    fun signIn() {
        assumeTrue("LESTARI_SERVER is not set", server.isNotEmpty())
        runBlocking { container.authRepository.signIn("demo@lestari.id", "demo12345", null) }
    }

    private fun start() = compose.setContent { LestariTheme(false) { navigator = rememberNavigator(); LestariContent(container, navigator) } }

    private fun show(name: String) {
        compose.waitForIdle()
        val folder = System.getProperty("lestari.screenshots").orEmpty().ifEmpty { return }
        val popups = compose.onAllNodes(isDialog())
        val node = if (popups.fetchSemanticsNodes().isEmpty()) compose.onAllNodes(isRoot()).onLast() else popups.onLast()
        File(folder, "owner-$name.png").outputStream().use { node.captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @OptIn(ExperimentalTestApi::class)
    private fun see(text: String): SemanticsNodeInteraction {
        compose.waitUntil(15_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
        return compose.onAllNodesWithText(text, substring = true).onLast()
    }

    private fun open(screen: Screen) {
        compose.runOnIdle { navigator.startOver(screen) }
        compose.waitForIdle()
    }

    /** Waits until the page has nothing left to load, and fails when it shows an error. */
    private fun loaded(name: String) {
        Thread.sleep(150)
        compose.waitUntil(15_000) { compose.onAllNodes(androidx.compose.ui.test.hasProgressBarRangeInfo(androidx.compose.ui.semantics.ProgressBarRangeInfo.Indeterminate)).fetchSemanticsNodes().isEmpty() }
        assertTrue("$name shows an error", compose.onAllNodesWithText("Coba lagi").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun everyPageOpens() {
        start()
        compose.onNodeWithContentDescription("Menu").performClick()
        see("Manajemen")
        show("menu")
        compose.onAllNodes(hasText("Manajemen") and hasClickAction()).onLast().performClick()
        see("Stok Opname").assertExists()
        show("manage")
        open(Screen(Place.Reports)); show("reports")
        open(Screen(Place.Settings)); show("settings")
        open(Screen(Place.Dashboard)); see("Penjualan per jam"); loaded("dashboard"); show("dashboard")
        val staff = runBlocking { container.manage.rows("/staff").rows.first() }.getString("id")
        val product = runBlocking { container.manage.rows("/products?q=knee").rows.first() }
        Resources.all.values.forEach { resource ->
            val parent = when (resource.id) {
                "stock-history" -> "/" + product.getJSONArray("variants").getJSONObject(0).getString("id")
                "staff-activity" -> "/$staff"
                else -> ""
            }
            open(Screen(Place.List, resource.id + parent))
            loaded(resource.id)
            show("list-" + resource.id)
            if (Can.CREATE in resource.can) {
                open(Screen(Place.Form, resource.id + "/")); loaded(resource.id + " (new)")
            }
            val row = runBlocking { container.manage.rows(resource.endpoint.replace("{parent}", parent.drop(1)) + "?per_page=1&start_date=2020-01-01&end_date=2030-01-01").rows.firstOrNull() } ?: return@forEach
            val id = row.at(resource.idKey)?.toString().orEmpty()
            if (Can.UPDATE in resource.can) {
                open(Screen(Place.Form, resource.id + "/" + id)); loaded(resource.id + " (edit)"); see("Simpan"); show("form-" + resource.id)
            } else if (resource.detailPath != null) {
                open(Screen(Place.Detail, resource.id + resource.detailPath.fill(row))); loaded(resource.id + " (detail)"); show("detail-" + resource.id)
            } else if (Can.READ in resource.can && resource.details.isNotEmpty()) {
                open(Screen(Place.Detail, resource.id + resource.endpoint + "/" + id)); loaded(resource.id + " (detail)"); show("detail-" + resource.id)
            }
        }
        SettingsPages.all.values.forEach { page -> open(Screen(Place.SettingsForm, page.id)); loaded(page.id); show("settings-" + page.id) }
        open(Screen(Place.TwoFactor)); see("Verifikasi dua langkah tidak aktif"); show("two-factor")
    }

    @Test
    fun goodsBoughtAreTypedOverTheStock() {
        start()
        val product = runBlocking { container.manage.rows("/products?q=knee").rows.first() }
        fun variant() = runBlocking { container.manage.get("/products/" + product.getString("id")) }.getJSONArray("variants").getJSONObject(0)
        val before = variant()
        open(Screen(Place.List, "products"))
        see("Elastic Knee Support").performScrollTo().performClick()
        see("Harga dan stok")
        val stock = before.getInt("stock")
        // the fields of the first variant
        compose.onAllNodes(hasSetTextAction() and hasText("Stok", substring = true))[0].performScrollTo().performTextClearance()
        compose.onAllNodes(hasSetTextAction() and hasText("Stok", substring = true))[0].performTextInput((stock + 10).toString())
        show("form-variants")
        // sold on another phone meanwhile
        runBlocking { container.manage.write("POST", "/sales", JSONObject("""{"payment_method": "cash", "items": [{"product_id": "${before.getString("id")}", "quantity": 1}]}""")) }
        see("Simpan").performClick()
        compose.waitUntil(15_000) { compose.runOnIdle { navigator.current.place } == Place.List }
        assertEquals(stock + 9, variant().getInt("stock"))
        // and it is for sale on this phone without tapping sync
        compose.waitUntil(15_000) { container.products.byId(before.getString("id"))?.stock == stock + 9.0 }
    }

    @Test
    fun whatTheServerRefusesIsUnderItsField() {
        start()
        open(Screen(Place.Form, "categories/"))
        see("Simpan").performClick()
        see("Wajib diisi")
        compose.onAllNodes(hasSetTextAction())[0].performTextInput("Kategori " + System.nanoTime())
        see("Simpan").performClick()
        compose.waitUntil(15_000) { compose.runOnIdle { navigator.current.place } == Place.Sell }
        open(Screen(Place.Form, "staff/"))
        listOf("Kasir Dua", "bukan email").forEachIndexed { i, text -> compose.onAllNodes(hasSetTextAction())[i].performTextInput(text) }
        see("Simpan").performClick()
        see("Wajib diisi") // said by the server: a new cashier needs a password
        show("form-refused")
        assertEquals(Place.Form, navigator.current.place)
    }

    /** Every editable record, read into its form and saved, comes back the same. */
    @Test
    fun formsGiveBackWhatTheyRead() = runBlocking {
        val manage = container.manage
        Resources.all.values.filter { Can.UPDATE in it.can }.forEach { resource ->
            manage.rows(resource.endpoint + "?per_page=20").rows.filter { resource.lockedBy == null || it.at(resource.lockedBy) == null }.forEach { row ->
                val path = resource.endpoint + "/" + row.getString("id")
                val record = manage.get(path)
                assertEquals(resource.id, "{}", FormState(resource.fields, record).toJson().toString())
            }
        }
        SettingsPages.all.values.forEach { page ->
            val before = manage.get(page.endpoint)
            val after = manage.write("PUT", page.endpoint, FormState(page.fields, before).toJson(isWhole = true))
            page.fields.filter { !it.isReadOnly && before.at(it.key) != null }.forEach { assertEquals(page.id + "." + it.key, before.at(it.key).toString(), manage.get(page.endpoint).at(it.key).toString()) }
            assertTrue(page.id, after.length() > 0)
        }
    }

    @Test
    fun filesAndPhotos() = runBlocking {
        val manage = container.manage
        val pdf = manage.download("/products/export?format=pdf", "products.pdf")
        assertEquals("application/pdf", pdf.type)
        assertTrue(pdf.bytes.decodeToString(0, 4) == "%PDF")
        val picture = java.io.ByteArrayOutputStream().also { Bitmap.createBitmap(80, 60, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        val url = manage.upload("/uploads", id.lestari.mobile.data.remote.ApiFile("a.png", "image/png", picture), mapOf("purpose" to "image_url")).getString("url")
        assertEquals(80, manage.picture(url)?.width)
    }

    @Test
    @Config(qualifiers = "in-w320dp-h470dp")
    fun aDeletionSaysWhy() {
        val name = "Hapus " + System.currentTimeMillis()
        val id = runBlocking {
            val id = container.manage.write("POST", "/categories", org.json.JSONObject().put("name", name)).getString("id")
            container.manage.write("PUT", "/categories/$id", org.json.JSONObject().put("sort_order", 7))
            id
        }
        start()
        open(Screen(Place.Form, "categories/$id"))
        loaded("category")
        compose.onNodeWithContentDescription("Lainnya").performClick()
        see("Hapus").performClick()
        compose.onNode(hasText("Hapus") and hasClickAction()).assertIsNotEnabled()
        compose.onNode(hasSetTextAction() and hasText("Alasan")).performTextInput("Tidak dipakai lagi")
        show("delete")
        compose.onNode(hasText("Hapus") and hasClickAction()).performClick()
        compose.waitUntil(15_000) { runBlocking { container.manage.rows("/categories?per_page=1000").rows.none { it.getString("id") == id } } }
        open(Screen(Place.List, "owner-activity"))
        loaded("activity")
        see("Alasan: Tidak dipakai lagi")
        see("– → 7")
        show("activity")
    }
}
