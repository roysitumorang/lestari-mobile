package id.lestari.mobile.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.lestari.mobile.R
import id.lestari.mobile.di.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val LocalContainer = staticCompositionLocalOf<AppContainer> { error("no container") }

val LocalSnackbar = staticCompositionLocalOf<SnackbarHostState> { error("no snackbar") }

/** What [read] finds in the phone's database, read again after every write and when a key changes; null until then. */
@Composable
fun <T> query(vararg keys: Any?, read: AppContainer.() -> T): State<T?> {
    val container = LocalContainer.current
    val changes by container.database.changes.collectAsState()
    return produceState(null, changes, *keys) { value = withContext(Dispatchers.IO) { container.read() } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Page(
    title: String,
    onBack: (() -> Unit)?,
    actions: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) = Scaffold(
    topBar = {
        TopAppBar(
            title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = {
                if (onBack != null) {
                    IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                }
            },
            actions = { actions() },
        )
    },
    bottomBar = bottomBar,
    snackbarHost = { SnackbarHost(LocalSnackbar.current) },
    content = content,
)

@Composable
fun Panel(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surfaceContainerLow, content: @Composable ColumnScope.() -> Unit) =
    Card(modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = color)) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp), content = content)
    }

/** A name on the left and an amount on the right. */
@Composable
fun AmountRow(label: String, value: String, modifier: Modifier = Modifier, isStrong: Boolean = false, color: Color = Color.Unspecified) =
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        val style = if (isStrong) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium
        val weight = if (isStrong) FontWeight.Bold else null
        Text(label, Modifier.weight(1f), color, style = style, fontWeight = weight)
        Text(value, color = color, style = style, fontWeight = weight, textAlign = TextAlign.End)
    }

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) =
    Column(modifier.fillMaxSize().padding(32.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        action()
    }

@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 52.dp), enabled) { Text(text, style = MaterialTheme.typography.titleMedium) }

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = { TextButton({ onDismiss(); onConfirm() }) { Text(confirm) } },
    dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
)

/** The first letters of a name on a colour of its own, where other apps show a photo. */
@Composable
fun Initials(name: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val (background, text) = listOf(
        colors.primaryContainer to colors.onPrimaryContainer, colors.secondaryContainer to colors.onSecondaryContainer, colors.tertiaryContainer to colors.onTertiaryContainer,
    )[Math.floorMod(name.hashCode(), 3)]
    Box(modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(background), Alignment.Center) {
        Text(name.split(' ').filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1).uppercase() }, color = text, fontWeight = FontWeight.Bold)
    }
}

/** An amount in whole rupiah: [value] is its digits, shown with dots between the thousands. */
@Composable
fun MoneyField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, isError: Boolean = false, supporting: String? = null) = OutlinedTextField(
    value = value,
    onValueChange = { text -> onChange(text.filter(Char::isDigit).trimStart('0').take(12)) },
    modifier = modifier.fillMaxWidth(),
    label = { Text(label) },
    prefix = { Text("Rp ") },
    singleLine = true,
    isError = isError,
    supportingText = supporting?.let { { Text(it) } },
    visualTransformation = ThousandsTransformation,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
)

/** Draws the dots without putting them in the text, so the cursor stays where it is typed. */
internal object ThousandsTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val length = text.length
        // a dot goes before every digit that has a multiple of three digits from it to the end
        fun dotsBefore(offset: Int) = (1 until offset).count { (length - it) % 3 == 0 }
        val shown = buildString { text.forEachIndexed { i, digit -> if (i > 0 && (length - i) % 3 == 0) append('.'); append(digit) } }
        return TransformedText(
            AnnotatedString(shown),
            object : OffsetMapping {
                override fun originalToTransformed(offset: Int) = offset + dotsBefore(offset)

                override fun transformedToOriginal(offset: Int) = shown.take(offset).count { it != '.' }
            },
        )
    }
}

/** Keeps forms readable on a tablet. */
fun Modifier.form(): Modifier = this.widthIn(max = 560.dp).fillMaxWidth()
