package id.lestari.mobile.ui.shift

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.lestari.mobile.R
import id.lestari.mobile.data.model.DENOMINATIONS
import id.lestari.mobile.data.model.Denominations
import id.lestari.mobile.data.model.total
import id.lestari.mobile.domain.rupiah
import id.lestari.mobile.ui.common.AmountRow
import id.lestari.mobile.ui.common.LestariIcons
import id.lestari.mobile.ui.common.Panel

/** Counts the notes and coins in the drawer; their total is the cash. */
@Composable
fun DenominationForm(counts: Denominations, onChange: (Denominations) -> Unit) = Panel {
    Text(stringResource(R.string.count_cash), style = MaterialTheme.typography.titleSmall)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        DENOMINATIONS.forEach { value ->
            val count = counts[value] ?: 0
            fun set(new: Long) = onChange(if (new > 0) counts + (value to new) else counts - value)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(rupiah(value.toDouble()), style = MaterialTheme.typography.bodyLarge)
                    if (count > 0) Text(rupiah((value * count).toDouble()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton({ set(count - 1) }, enabled = count > 0) { Icon(LestariIcons.Minus, stringResource(R.string.less)) }
                val name = rupiah(value.toDouble())
                OutlinedTextField(
                    if (count == 0L) "" else count.toString(), { text -> set(text.filter(Char::isDigit).take(5).toLongOrNull() ?: 0) },
                    Modifier.width(80.dp).semantics { contentDescription = name }, placeholder = { Text("0", Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }, singleLine = true,
                    textStyle = TextStyle(textAlign = TextAlign.Center), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                )
                IconButton({ set(count + 1) }) { Icon(Icons.Default.Add, stringResource(R.string.more)) }
            }
        }
    }
    AmountRow(stringResource(R.string.total), rupiah(counts.total()), isStrong = true)
}

/** For rememberSaveable: value, count, value, count… */
val DenominationsSaver = listSaver<Denominations, Long>(
    save = { counts -> counts.flatMap { listOf(it.key, it.value) } }, restore = { saved -> saved.chunked(2).associate { it[0] to it[1] } },
)
