package id.lestari.mobile.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import id.lestari.mobile.di.AppContainer
import id.lestari.mobile.ui.theme.LestariTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = AppContainer.from(this)
        setContent { LestariTheme { LestariContent(container) } }
    }
}
