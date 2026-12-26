package id.lestari.mobile

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import id.lestari.mobile.ui.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The app as it starts on a phone: its own application class, theme and activity. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35, 36], qualifiers = "in-rID-w411dp-h891dp-xhdpi")
class LaunchTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun startsAtSignIn() {
        assertEquals(LestariApp::class.java, compose.activity.application.javaClass)
        compose.onNodeWithText("Masuk sebagai pemilik atau kasir.").assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Masuk sebagai pemilik atau kasir.").assertIsDisplayed()
    }
}
