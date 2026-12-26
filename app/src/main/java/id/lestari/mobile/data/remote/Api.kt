package id.lestari.mobile.data.remote

import id.lestari.mobile.data.local.Session
import id.lestari.mobile.data.local.jsonOf
import id.lestari.mobile.domain.newId
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.util.Base64
import java.util.zip.GZIPInputStream
import org.json.JSONException
import org.json.JSONObject

/** The server refused a request. [code] is its machine-readable reason, such as `two_factor_required`; [fields] says what is wrong with which attribute. */
class ApiException(val status: Int, val code: String, message: String, val fields: Map<String, String> = emptyMap()) : IOException(message)

/** A file to send or one that was downloaded. */
class ApiFile(val name: String, val type: String, val bytes: ByteArray)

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

    fun call(method: String, path: String, body: JSONObject? = null): JSONObject = renewing { send(session.server, method, path, body, it) }

    /** Sends a form with a file. */
    fun upload(path: String, file: ApiFile, fields: Map<String, String> = emptyMap()): JSONObject = renewing { token ->
        val boundary = "lestari-" + newId()
        val body = ByteArrayOutputStream().apply {
            fun part(headers: String, content: ByteArray) {
                write("--$boundary\r\nContent-Disposition: form-data; $headers\r\n\r\n".toByteArray())
                write(content)
                write("\r\n".toByteArray())
            }
            fields.forEach { (name, value) -> part("name=\"$name\"", value.toByteArray()) }
            part("name=\"file\"; filename=\"${file.name.replace('"', '_')}\"\r\nContent-Type: ${file.type}", file.bytes)
            write("--$boundary--\r\n".toByteArray())
        }.toByteArray()
        json(request(session.server, "POST", path, body, "multipart/form-data; boundary=$boundary", token))
    }

    fun download(path: String, name: String): ApiFile = renewing { token ->
        val answer = request(session.server, "GET", path, null, null, token)
        if (answer.status >= 400) json(answer) // throws
        ApiFile(name, answer.type.substringBefore(';').ifEmpty { "application/octet-stream" }, answer.bytes)
    }

    /** A picture of the shop. Its address names the server as the shop knows it; the phone may reach it by another name. */
    fun picture(url: String): ByteArray {
        val server = URI(session.server)
        val place = if (url.contains("/uploads/")) "${server.scheme}://${server.rawAuthority}/uploads/" + url.substringAfter("/uploads/") else url
        val answer = request(place, "GET", "", null, null, null)
        if (answer.status >= 400) throw ApiException(answer.status, "", "HTTP ${answer.status}")
        return answer.bytes
    }

    /** Runs a request, and once more with a new access token when the old one has expired. */
    private fun <T> renewing(request: (token: String) -> T): T = try {
        request(session.accessToken)
    } catch (e: ApiException) {
        if (e.status != HttpURLConnection.HTTP_UNAUTHORIZED) throw e
        refresh()
        request(session.accessToken)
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

    private fun send(server: String, method: String, path: String, body: JSONObject?, token: String?): JSONObject =
        json(request(server, method, path, body?.toString()?.toByteArray(), "application/json", token))

    private class Answer(val status: Int, val type: String, val bytes: ByteArray)

    private fun request(server: String, method: String, path: String, body: ByteArray?, type: String?, token: String?): Answer {
        val connection = URI(server.trimEnd('/') + path).toURL().openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 15_000
            connection.readTimeout = 60_000
            connection.setRequestProperty("Accept", "application/json, */*")
            connection.setRequestProperty("Accept-Language", language())
            if (token != null) {
                connection.setRequestProperty("Authorization", "Bearer $token")
            }
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", type)
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use { it.write(body) }
            }
            val status = connection.responseCode
            val stream = if (status < 400) connection.inputStream else connection.errorStream
            val bytes = stream?.let { if (connection.contentEncoding == "gzip") GZIPInputStream(it) else it }?.use { it.readBytes() } ?: ByteArray(0)
            return Answer(status, connection.contentType.orEmpty(), bytes)
        } finally {
            connection.disconnect()
        }
    }

    /** `data` of an answer; a list becomes `{"rows": […]}`. */
    private fun json(answer: Answer): JSONObject {
        val text = answer.bytes.decodeToString()
        val json = try {
            if (text.isBlank()) JSONObject() else JSONObject(text)
        } catch (_: JSONException) {
            throw ApiException(if (answer.status < 400) 0 else answer.status, "not_lestari", "HTTP ${answer.status}") // some other server
        }
        if (answer.status >= 400) {
            val data = json.optJSONObject("data")
            val fields = data?.optJSONObject("fields")
            throw ApiException(
                answer.status, data?.optString("code").orEmpty(), json.optString("message", "HTTP ${answer.status}"),
                fields?.keys()?.asSequence()?.associateWith { key -> fields.optJSONArray(key)?.join(" ")?.replace("\"", "") ?: fields.optString(key) }.orEmpty(),
            )
        }
        return json.optJSONObject("data") ?: json.optJSONArray("data")?.let { JSONObject().put("rows", it) } ?: JSONObject()
    }
}
