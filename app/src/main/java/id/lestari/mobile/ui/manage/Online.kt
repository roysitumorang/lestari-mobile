package id.lestari.mobile.ui.manage

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.res.Resources as AndroidResources
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import id.lestari.mobile.R
import id.lestari.mobile.data.remote.ApiException
import id.lestari.mobile.data.remote.ApiFile
import id.lestari.mobile.data.remote.SessionExpiredException
import id.lestari.mobile.ui.common.LocalScope
import id.lestari.mobile.ui.common.LocalSnackbar
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Why a request failed, in words. */
fun AndroidResources.reason(e: IOException): String = when (e) {
    is ApiException -> e.message ?: getString(R.string.no_connection)
    is SessionExpiredException -> ""
    else -> getString(R.string.m_managing_needs_the_internet)
}

/** Shows short messages, and runs requests whose failure is told that way. */
class Messenger(private val scope: CoroutineScope, private val snackbar: SnackbarHostState, private val resources: () -> AndroidResources) {
    fun say(text: String) {
        if (text.isEmpty()) return
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text)
        }
    }

    fun say(text: Int, vararg values: Any) = say(resources().getString(text, *values))

    fun attempt(onEnd: () -> Unit = {}, block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
            } catch (e: IOException) {
                say(resources().reason(e))
            } finally {
                onEnd()
            }
        }
    }
}

@Composable
fun rememberMessenger(): Messenger {
    // a save goes on, and is told, also when its page is closed
    val scope = LocalScope.current
    val snackbar = LocalSnackbar.current
    val resources = rememberUpdatedState(LocalResources.current)
    return remember(scope, snackbar) { Messenger(scope, snackbar) { resources.value } }
}

/** Puts a file in the Downloads folder and opens it. */
suspend fun saveAndOpen(context: Context, file: ApiFile) {
    val uri = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, file.name)
            put(MediaStore.Downloads.MIME_TYPE, file.type)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: throw IOException("no Downloads folder")
        (resolver.openOutputStream(uri) ?: throw IOException("no Downloads folder")).use { it.write(file.bytes) }
        uri
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, file.type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    } catch (_: ActivityNotFoundException) {
        // no app for it: it is in Downloads
    }
}

/** A photo of the phone, made small enough to send. */
suspend fun readPhoto(context: Context, uri: Uri): ApiFile = withContext(Dispatchers.IO) {
    val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val scale = MAX_PHOTO / maxOf(info.size.width, info.size.height).toDouble()
        if (scale < 1) decoder.setTargetSize(maxOf(1, (info.size.width * scale).toInt()), maxOf(1, (info.size.height * scale).toInt()))
    }
    val bytes = ByteArrayOutputStream()
    // a logo keeps what is transparent
    val isPng = context.contentResolver.getType(uri) == "image/png"
    bitmap.compress(if (isPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 85, bytes)
    if (isPng) ApiFile("photo.png", "image/png", bytes.toByteArray()) else ApiFile("photo.jpg", "image/jpeg", bytes.toByteArray())
}

suspend fun readFile(context: Context, uri: Uri): ApiFile = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IOException("unreadable file")
    ApiFile(name ?: "import.xlsx", resolver.getType(uri) ?: "application/octet-stream", bytes)
}

private const val MAX_PHOTO = 1280
