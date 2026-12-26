package id.lestari.mobile.di

import android.content.Context
import id.lestari.mobile.BuildConfig
import id.lestari.mobile.LestariApp
import id.lestari.mobile.data.local.Database
import id.lestari.mobile.data.local.MetaStore
import id.lestari.mobile.data.local.ProductStore
import id.lestari.mobile.data.local.SaleStore
import id.lestari.mobile.data.local.Session
import id.lestari.mobile.data.local.ShiftStore
import id.lestari.mobile.data.local.SyncStore
import id.lestari.mobile.data.printer.ReceiptPrinter
import id.lestari.mobile.data.remote.Api
import id.lestari.mobile.data.remote.ManageApi
import id.lestari.mobile.data.repository.AuthRepository
import id.lestari.mobile.data.repository.SyncRepository

/** Composition root (manual dependency injection): the app's singletons, created once in [LestariApp]. */
class AppContainer(context: Context, databaseName: String? = "lestari.db", server: String = BuildConfig.API_BASE_URL) {
    val database = Database(context, databaseName)
    val session = Session(context, server)
    val meta = MetaStore(database)
    val products = ProductStore(database)
    val sales = SaleStore(database, meta)
    val shifts = ShiftStore(database)
    val syncStore = SyncStore(database)
    val printer = ReceiptPrinter(context)
    private val api = Api(session) { context.resources.configuration.locales[0].language.let { if (it == "in" || it == "id") "id" else "en" } }
    val authRepository = AuthRepository(api, session, syncStore)
    val manage = ManageApi(api, session)
    val syncRepository = SyncRepository(api, session, meta, shifts, sales, syncStore)

    companion object {
        fun from(context: Context): AppContainer = (context.applicationContext as LestariApp).container
    }
}
