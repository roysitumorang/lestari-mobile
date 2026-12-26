package id.lestari.mobile.data.local

import org.json.JSONArray
import org.json.JSONObject

internal fun JSONObject.textOrNull(key: String): String? = if (isNull(key)) null else getString(key).ifBlank { null }

internal fun JSONObject.text(key: String): String = textOrNull(key).orEmpty()

internal fun JSONObject.doubleOrNull(key: String): Double? = if (isNull(key)) null else getDouble(key)

internal fun JSONObject.obj(key: String): JSONObject = optJSONObject(key) ?: JSONObject()

internal fun <T> JSONArray?.map(transform: (JSONObject) -> T): List<T> = if (this == null) emptyList() else List(length()) { transform(getJSONObject(it)) }

internal fun jsonOf(vararg pairs: Pair<String, Any?>) = JSONObject().apply { pairs.forEach { (key, value) -> put(key, value ?: JSONObject.NULL) } }

internal fun <T> List<T>.toJson(transform: (T) -> JSONObject) = JSONArray().also { array -> forEach { array.put(transform(it)) } }
