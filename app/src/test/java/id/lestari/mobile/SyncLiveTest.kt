package id.lestari.mobile

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import id.lestari.mobile.data.model.ReturnItem
import id.lestari.mobile.data.model.Sale
import id.lestari.mobile.data.model.SaleReturn
import id.lestari.mobile.data.remote.ApiException
import id.lestari.mobile.di.AppContainer
import id.lestari.mobile.domain.CartLine
import id.lestari.mobile.domain.newId
import id.lestari.mobile.domain.totalsOf
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The whole way to a running lestari-backend with the demo store: `LESTARI_SERVER=http://127.0.0.1:8080/api/v1 ./gradlew testDebugUnitTest`. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SyncLiveTest {
    private val server = System.getProperty("lestari.server").orEmpty()

    @Test
    fun aCashiersDay() = runBlocking {
        assumeTrue("LESTARI_SERVER isn't set", server.isNotEmpty())
        val app = AppContainer(ApplicationProvider.getApplicationContext<Context>(), null)
        val wrong = runCatching { app.authRepository.signIn(server, "kasir@lestari.id", "wrong", null) }.exceptionOrNull()
        assertEquals(401, (wrong as ApiException).status)
        app.authRepository.signIn(server, "kasir@lestari.id", "kasir12345", null)
        assertEquals("cashier", app.session.account.value?.role)
        assertEquals(0, app.syncRepository.sync())
        assertTrue(app.products.count() > 10)
        val settings = app.meta.settings()
        val variant = app.products.byCode(app.products.find("elastic").single { it.hasVariants }.let { app.products.variantsOf(it.id).first() }.barcode!!)!!
        val other = app.products.find("paracetamol").single()

        val now = Instant.now()
        val shiftId = app.shifts.start(settings.cashDrawers.first(), mapOf(50_000L to 2L), now)
        val lines = listOf(CartLine(variant, 2.0), CartLine(other, 3.0))
        val totals = totalsOf(lines, settings.discounts.first(), settings.fees.take(1), settings)
        val sale = app.sales.create(now) { number ->
            Sale(
                newId(), number, now, shiftId, "cash", lines.map { it.toSaleItem() }, totals.subtotal, totals.discount, totals.serviceCharge, totals.taxName, totals.taxRate,
                totals.taxIsInclusive, totals.tax, totals.fees, totals.rounding, totals.total, totals.total + 5000, "", "Vina",
            )
        }
        app.shifts.addExpense(shiftId, 15_000.0, "Es batu", now)
        val item = app.sales.returnable(sale).first()
        app.sales.createReturn(SaleReturn(newId(), sale.id, now, shiftId, "cash", "size", listOf(ReturnItem(item.productId, item.name, 1.0, item.unitPrice))))
        val stock = app.products.byId(variant.id)!!.stock
        assertEquals(variant.stock - 1, stock, 0.0)

        assertEquals(app.syncStore.failures().toString(), 0, app.syncRepository.sync())
        assertEquals(0, app.syncStore.unsent().total)
        assertEquals("the server counted the same stock", stock, app.products.byId(variant.id)!!.stock, 0.0)

        // closed later, with a difference
        val shift = app.shifts.open()!!
        app.shifts.close(shift, mapOf(100_000L to 1L), "Test", Instant.now())
        assertEquals(app.syncStore.failures().toString(), 0, app.syncRepository.sync())
        assertEquals(0, app.syncStore.unsent().total)
        println("LIVE shift=$shiftId sale=${sale.id} total=${totals.total} expected=${shift.expectedCash} refund=${item.unitPrice}")

        // an expired access token is renewed; a refused refresh token ends the session, and the records stay
        app.session.saveTokens("expired", app.session.refreshToken)
        assertEquals(0, app.syncRepository.sync())
        app.session.saveTokens("expired", "gone")
        assertTrue(runCatching { app.syncRepository.sync() }.isFailure)
        assertEquals(null, app.session.account.value)
        assertEquals(sale.id, app.sales.byId(sale.id)?.id)
    }
}
