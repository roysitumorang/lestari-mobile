package id.lestari.mobile.data.remote

import id.lestari.mobile.data.local.Session
import id.lestari.mobile.data.local.jsonOf
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.util.Base64
import java.util.zip.GZIPInputStream
import org.json.JSONException
import org.json.JSONObject

/** The server refused a request. [code] is its machine-readable reason, such as `two_factor_required`. */
class ApiException(val status: Int, val code: String, message: String) : IOException(message)

/** The session has ended: the cashier has to sign in again. */
class SessionExpiredException : IOException()

/**
 * The requests to lestari-backend, with Android's own HTTP client. Answers are `{"message", "data": …}`; [call] returns
 * `data`. An expired access token is renewed once with the refresh token. Blocking: call it from Dispatchers.IO.
 */
class Api(private val session: Session, private val language: () -> String) {

    fun login(server: String, email: String, password: String, otp: String?): JSONObject {
        val body = jsonOf(
            "email" to email, "password" to Base64.getEncoder().encodeToString(password.toByteArray()), "remember_me" to true, "otp" to otp.orEmpty(),
        )
        return send(server, "POST", "/auth/login", body, null)
    }

    fun logout() {
        send(session.server, "POST", "/auth/logout", JSONObject(), session.accessToken)
    }

    fun call(method: String, path: String, body: JSONObject? = null): JSONObject = try {
        send(session.server, method, path, body, session.accessToken)
    } catch (e: ApiException) {
        if (e.status != HttpURLConnection.HTTP_UNAUTHORIZED) throw e
        refresh()
        send(session.server, method, path, body, session.accessToken)
    }

    private fun refresh() {
        val data = try {
            send(session.server, "POST", "/auth/refresh", jsonOf("refresh_token" to session.refreshToken), null)
        } catch (e: ApiException) {
            // only a refusal ends the session: a server in trouble (5xx) may take the token later
            throw if (e.status in 400..499) SessionExpiredException() else e
        }
        session.saveTokens(data.getString("access_token"), data.getString("refresh_token"))
    }

    private fun send(server: String, method: String, path: String, body: JSONObject?, token: String?): JSONObject {
        val connection = URI(server.trimEnd('/') + path).toURL().openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 15_000
            connection.readTimeout = 60_000
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Accept-Language", language())
            if (token != null) {
                connection.setRequestProperty("Authorization", "Bearer $token")
            }
            if (body != null) {
                val bytes = body.toString().toByteArray()
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { it.write(bytes) }
            }
            val status = connection.responseCode
            val stream = if (status < 400) connection.inputStream else connection.errorStream
            val text = stream?.let { if (connection.contentEncoding == "gzip") GZIPInputStream(it) else it }?.use { it.readBytes().decodeToString() }.orEmpty()
            val json = try {
                if (text.isBlank()) JSONObject() else JSONObject(text)
            } catch (_: JSONException) {
                throw ApiException(if (status < 400) 0 else status, "not_lestari", "HTTP $status") // some other server
            }
            if (status >= 400) {
                throw ApiException(status, json.optJSONObject("data")?.optString("code").orEmpty(), json.optString("message", "HTTP $status"))
            }
            return json.optJSONObject("data") ?: JSONObject()
        } finally {
            connection.disconnect()
        }
    }
}
