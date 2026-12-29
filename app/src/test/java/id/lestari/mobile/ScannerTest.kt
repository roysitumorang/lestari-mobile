package id.lestari.mobile

import android.app.Activity
import android.os.Looper
import com.google.mlkit.common.internal.MlKitInitProvider
import id.lestari.mobile.ui.common.scanBarcode
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScannerTest {
    /** The app says so and goes on, on a phone without Google Play services. */
    @Test
    fun scannerThatIsNotThere() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        // Android does this when the app starts, and Robolectric doesn't
        Robolectric.setupContentProvider(MlKitInitProvider::class.java, "${activity.packageName}.mlkitinitprovider")
        var errors = 0
        scanBarcode(activity, onCode = { throw AssertionError("scanned $it") }, onError = { errors++ })
        val end = System.currentTimeMillis() + 5000
        while (errors == 0 && System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        assertEquals(1, errors)
        // the library started, and found no Play services
        assertEquals(listOf("The camera scanner failed"), ShadowLog.getLogsForTag("Scanner").map { it.msg })
    }
}
