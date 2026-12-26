package id.lestari.mobile.ui.manage

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import id.lestari.mobile.ui.common.Initials
import id.lestari.mobile.ui.common.LocalContainer

/** A picture of the server, and the first letters of [name] until it is here or when there is none. */
@Composable
fun Picture(url: String, name: String, modifier: Modifier = Modifier) {
    val manage = LocalContainer.current.manage
    val bitmap by produceState<Bitmap?>(null, url) { value = if (url.isEmpty()) null else manage.picture(url) }
    val shown = bitmap
    if (shown == null) Initials(name, modifier) else Image(shown.asImageBitmap(), name, modifier.clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
}
