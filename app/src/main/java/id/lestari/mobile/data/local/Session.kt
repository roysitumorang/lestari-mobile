package id.lestari.mobile.data.local

import android.content.Context
import androidx.core.content.edit
import id.lestari.mobile.data.model.Account
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Who is signed in, and at which server. Kept in the app's private storage, which is not backed up. */
class Session(context: Context) {

    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)
    private val mutableAccount = MutableStateFlow(readAccount())

    /** Null when nobody is signed in. */
    val account: StateFlow<Account?> = mutableAccount.asStateFlow()

    var server: String
        get() = prefs.getString("server", null) ?: DEFAULT_SERVER
        set(value) = prefs.edit { putString("server", value) }

    /** The last one, for the sign-in form. */
    val email: String get() = prefs.getString("email", null).orEmpty()

    /** The user whose records are on the phone; stays after the session expired. */
    val userId: String? get() = prefs.getString("user_id", null)

    val accessToken: String get() = prefs.getString("access_token", null).orEmpty()

    val refreshToken: String get() = prefs.getString("refresh_token", null).orEmpty()

    fun saveTokens(access: String, refresh: String) = prefs.edit(commit = true) {
        putString("access_token", access)
        putString("refresh_token", refresh)
    }

    fun signIn(account: Account, access: String, refresh: String) {
        prefs.edit(commit = true) {
            putString("access_token", access)
            putString("refresh_token", refresh)
            putString("user_id", account.userId)
            putString("name", account.name)
            putString("email", account.email)
            putString("role", account.role)
            putString("store_name", account.storeName)
            putString("branch_id", account.branchId)
            putString("branch_name", account.branchName)
        }
        mutableAccount.value = account
    }

    /** Forgets the tokens; the records of the phone and whose they are stay. */
    fun signOut() {
        prefs.edit(commit = true) {
            remove("access_token")
            remove("refresh_token")
        }
        mutableAccount.value = null
    }

    private fun readAccount(): Account? {
        if (prefs.getString("refresh_token", null) == null) return null
        fun text(key: String) = prefs.getString(key, null).orEmpty()
        return Account(text("user_id"), text("name"), text("email"), text("role"), text("store_name"), text("branch_id"), text("branch_name"))
    }

    companion object {
        /** The computer that runs the Android emulator. */
        const val DEFAULT_SERVER = "http://10.0.2.2:8080/api/v1"
    }
}
