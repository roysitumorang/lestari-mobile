package id.lestari.mobile

import android.app.Activity
import android.os.Looper
import id.lestari.mobile.ui.common.scanBarcode
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScannerTest {
    /** The app says so and goes on, on a phone without Google Play services. */
    @Test
    fun scannerThatIsNotThere() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        var errors = 0
        scanBarcode(activity, onCode = { throw AssertionError("scanned $it") }, onError = { errors++ })
        val end = System.currentTimeMillis() + 5000
        while (errors == 0 && System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        assertEquals(1, errors)
    }
}
