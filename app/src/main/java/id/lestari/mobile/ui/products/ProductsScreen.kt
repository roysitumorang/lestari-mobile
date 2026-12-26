package id.lestari.mobile.ui.products

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.lestari.mobile.R
import id.lestari.mobile.data.model.Category
import id.lestari.mobile.data.model.Product
import id.lestari.mobile.domain.number
import id.lestari.mobile.domain.rupiah
import id.lestari.mobile.ui.Navigator
import id.lestari.mobile.ui.common.AmountRow
import id.lestari.mobile.ui.common.EmptyState
import id.lestari.mobile.ui.common.Page
import id.lestari.mobile.ui.common.query
import id.lestari.mobile.ui.common.scanBarcode
import id.lestari.mobile.ui.sell.CategoryChips
import id.lestari.mobile.ui.sell.ProductRow
import id.lestari.mobile.ui.sell.SearchBox
import id.lestari.mobile.ui.sell.rememberSay

data class ProductsData(val total: Int, val categories: List<Category>, val products: List<Pair<Product, List<Product>>>)

@Composable
fun ProductsRoute(navigator: Navigator) {
    var text by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    val data by query(text, category) {
        ProductsData(products.count(), meta.settings().categories, products.find(text, category).map { it to if (it.hasVariants) products.variantsOf(it.id) else emptyList() })
    }
    val context = LocalContext.current
    val say = rememberSay()
    ProductsScreen(data, text, category, { text = it }, { category = it }, { scanBarcode(context, { text = it }) { say(null) } }, navigator::back)
}

/** Prices and stock to look up; products are changed in the web back office. */
@Composable
fun ProductsScreen(data: ProductsData?, text: String, category: String?, onText: (String) -> Unit, onCategory: (String?) -> Unit, onScan: () -> Unit, onBack: () -> Unit) {
    var shown by remember { mutableStateOf<Pair<Product, List<Product>>?>(null) }
    Page(stringResource(R.string.products), onBack) { padding ->
        Column(Modifier.padding(padding).fillMaxSize(), Arrangement.spacedBy(8.dp)) {
            if (data == null) return@Column
            if (data.total == 0) {
                EmptyState(stringResource(R.string.products_none))
                return@Column
            }
            SearchBox(text, onText, {}, onScan, Modifier.padding(horizontal = 16.dp))
            CategoryChips(data.categories, category, onCategory)
            if (data.products.isEmpty()) EmptyState(stringResource(R.string.products_not_found))
            LazyColumn(Modifier.fillMaxSize()) {
                items(data.products, { it.first.id }) { item ->
                    ProductRow(item.first, item.second.size.takeIf { it > 0 }, 0.0, Modifier.clickable { shown = item })
                    HorizontalDivider(Modifier.padding(start = 72.dp), color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
    shown?.let { (product, variants) -> ProductDialog(product, variants) { shown = null } }
}

@Composable
private fun ProductDialog(product: Product, variants: List<Product>, onDismiss: () -> Unit) = AlertDialog(
    onDismiss,
    title = { Text(product.name) },
    text = {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(variants.ifEmpty { listOf(product) }, { it.id }) { item ->
                Column {
                    if (item.variantName != null) Text(item.variantName, style = MaterialTheme.typography.titleSmall)
                    AmountRow(stringResource(R.string.price), rupiah(item.sellingPrice))
                    item.wholesalePrices.forEach { AmountRow(stringResource(R.string.price_from_quantity, number(it.minQuantity)), rupiah(it.price)) }
                    if (item.trackStock) AmountRow(stringResource(R.string.stock), number(item.stock) + item.unit?.let { " $it" }.orEmpty())
                    AmountRow("SKU", item.sku)
                    item.barcode?.let { AmountRow(stringResource(R.string.barcode), it) }
                    if (!item.isAvailable) Text(stringResource(R.string.not_for_sale), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    },
    confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.close)) } },
)
