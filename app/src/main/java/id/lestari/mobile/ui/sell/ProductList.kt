package id.lestari.mobile.ui.sell

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.lestari.mobile.R
import id.lestari.mobile.data.model.Category
import id.lestari.mobile.data.model.Product
import id.lestari.mobile.domain.number
import id.lestari.mobile.domain.rupiah
import id.lestari.mobile.ui.common.Initials
import id.lestari.mobile.ui.common.LestariIcons

/**
 * The search box. A barcode scanner that works as a keyboard types the code and presses Enter: that is [onEnter], as is the
 * search key of the phone's keyboard.
 */
@Composable
fun SearchBox(text: String, onChange: (String) -> Unit, onEnter: (String) -> Unit, onScan: (() -> Unit)?, modifier: Modifier = Modifier, hint: String = stringResource(R.string.search_products)) = OutlinedTextField(
    value = text,
    onValueChange = onChange,
    modifier = modifier.fillMaxWidth().onPreviewKeyEvent { event ->
        val isEnter = event.key == Key.Enter || event.key == Key.NumPadEnter
        if (isEnter && event.type == KeyEventType.KeyDown) onEnter(text)
        isEnter
    },
    placeholder = { Text(hint, maxLines = 1) },
    leadingIcon = { Icon(Icons.Default.Search, null) },
    trailingIcon = {
        Row {
            if (text.isNotEmpty()) IconButton({ onChange("") }) { Icon(Icons.Default.Clear, stringResource(R.string.clear)) }
            if (onScan != null) IconButton(onScan) { Icon(LestariIcons.Scan, stringResource(R.string.scan)) }
        }
    },
    singleLine = true,
    shape = MaterialTheme.shapes.extraLarge,
    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
    keyboardActions = KeyboardActions(onSearch = { onEnter(text) }),
)

@Composable
fun CategoryChips(categories: List<Category>, selected: String?, onSelect: (String?) -> Unit) {
    if (categories.isEmpty()) return
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
        FilterChip(selected == null, { onSelect(null) }, { Text(stringResource(R.string.all)) })
        categories.forEach { category -> FilterChip(selected == category.id, { onSelect(category.id) }, { Text(category.name) }) }
    }
}

@Composable
fun ProductRow(product: Product, variantCount: Int?, inCart: Double, modifier: Modifier = Modifier) {
    val isOut = product.trackStock && product.stock <= 0 || !product.isAvailable
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).alpha(if (isOut) 0.5f else 1f), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        Initials(product.name)
        Column(Modifier.weight(1f)) {
            Text(product.variantName ?: product.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val price = rupiah(product.sellingPrice)
            Text(
                listOfNotNull(
                    if (product.trackStock) stringResource(R.string.m_left_1_s, number(product.stock) + product.unit?.let { " $it" }.orEmpty()) else null,
                    if (product.hasVariants) stringResource(R.string.price_from, price) else price,
                    variantCount?.let { pluralStringResource(R.plurals.variants_count, it, it) },
                    if (product.isAvailable) null else stringResource(R.string.not_for_sale),
                ).joinToString("  •  "),
                style = MaterialTheme.typography.bodyMedium, color = if (product.isLow && !isOut) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (inCart > 0) Badge(containerColor = MaterialTheme.colorScheme.primary) { Text(number(inCart), Modifier.padding(4.dp), style = MaterialTheme.typography.labelLarge) }
    }
}

