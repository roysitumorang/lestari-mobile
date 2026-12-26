package id.lestari.mobile

import android.app.Application
import id.lestari.mobile.di.AppContainer

open class LestariApp : Application() {
    val container: AppContainer by lazy { createContainer() }

    protected open fun createContainer() = AppContainer(this)
}
