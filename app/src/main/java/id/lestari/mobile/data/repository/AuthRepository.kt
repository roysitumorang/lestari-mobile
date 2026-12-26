package id.lestari.mobile.data.repository

import id.lestari.mobile.data.local.Session
import id.lestari.mobile.data.local.SyncStore
import id.lestari.mobile.data.local.obj
import id.lestari.mobile.data.local.text
import id.lestari.mobile.data.model.Account
import id.lestari.mobile.data.remote.Api
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The phone still has records of someone else: they would be sent under the wrong name, or to the wrong shop. */
class UnsentRecordsException(val email: String) : IOException()

class AuthRepository(private val api: Api, private val session: Session, private val syncStore: SyncStore) {

    suspend fun signIn(server: String, email: String, password: String, otp: String?) = withContext(Dispatchers.IO) {
        val url = serverUrl(server)
        val data = api.login(url, email.trim(), password, otp)
        val user = data.obj("user")
        val account = Account(
            user.text("id"), user.text("name"), user.text("email"), user.text("role"),
            user.obj("store").text("name"), user.obj("branch").text("id"), user.obj("branch").text("name"),
        )
        if (session.userId != null && session.userId != account.userId) {
            if (syncStore.unsent().total > 0) throw UnsentRecordsException(session.email)
            syncStore.clear()
        }
        session.server = url
        session.signIn(account, data.getString("access_token"), data.getString("refresh_token"))
    }

    /** Ends the session here, and on the server when it can be reached. */
    suspend fun signOut() = withContext(Dispatchers.IO) {
        runCatching { api.logout() }
        session.signOut()
    }

    companion object {
        /** Completes what people type: `shop.example.com` becomes `https://shop.example.com/api/v1`. */
        internal fun serverUrl(text: String): String {
            val url = text.trim().trimEnd('/').let { if ("://" in it) it else "https://$it" }
            return if (url.substringAfter("://").contains('/')) url else "$url/api/v1"
        }
    }
}
