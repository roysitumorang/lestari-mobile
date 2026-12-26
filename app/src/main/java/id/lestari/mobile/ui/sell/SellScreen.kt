package id.lestari.mobile.ui.sell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.lestari.mobile.R
import id.lestari.mobile.data.model.Category
import id.lestari.mobile.data.model.Product
import id.lestari.mobile.domain.number
import id.lestari.mobile.domain.rupiah
import id.lestari.mobile.ui.Navigator
import id.lestari.mobile.ui.Place
import id.lestari.mobile.ui.common.EmptyState
import id.lestari.mobile.ui.common.LocalSnackbar
import id.lestari.mobile.ui.common.Page
import id.lestari.mobile.ui.common.query
import id.lestari.mobile.ui.common.scanBarcode
import kotlinx.coroutines.launch

data class Catalog(val hasShift: Boolean, val total: Int, val categories: List<Category>, val products: List<Pair<Product, Int?>>)

@Composable
fun SellRoute(navigator: Navigator, viewModel: SellViewModel) {
    var text by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var parent by remember { mutableStateOf<Product?>(null) }
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val catalog by query(text, category) {
        val found = products.find(text, category).filter { it.isAvailable }
        Catalog(shifts.open() != null, products.count(), meta.settings().categories, found.map { it to if (it.hasVariants) products.variantsOf(it.id).size else null })
    }
    val variants by query(parent?.id) { parent?.let { products.variantsOf(it.id).filter(Product::isAvailable) }.orEmpty() }
    val say = rememberSay()
    val context = LocalContext.current
    val show = { result: AddResult ->
        if (result is AddResult.ChooseVariant) parent = result.parent else say(result)
    }
    val onCode = { code: String ->
        if (code.isNotBlank()) {
            viewModel.addCode(code) { result ->
                if (result !is AddResult.Unknown) {
                    text = ""
                    show(result)
                } else if (code.all(Char::isDigit)) {
                    show(result) // a scanned code; words stay a search
                }
            }
        }
    }
    SellScreen(
        catalog, cart, text, category,
        onText = { text = it }, onCategory = { category = it }, onEnter = onCode,
        onScan = { scanBarcode(context, onCode) { say(null) } },
        onAdd = { show(viewModel.add(it)) },
        onBack = navigator::back, onCart = { navigator.open(Place.Cart) }, onShift = { navigator.open(Place.Shift) },
    )
    val chosen = parent
    if (chosen != null) VariantSheet(chosen, variants.orEmpty(), cart, { parent = null }) { parent = null; say(viewModel.add(it)) }
}

/** Shows what went wrong with a product; null: the camera scanner isn't there. */
@Composable
fun rememberSay(): (AddResult?) -> Unit {
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    return { result ->
        val message = when (result) {
            null -> resources.getString(R.string.scan_unavailable)
            is AddResult.NotEnough -> resources.getString(R.string.only_left, number(result.product.stock), result.product.displayName)
            is AddResult.NotForSale -> resources.getString(R.string.product_not_for_sale, result.product.displayName)
            is AddResult.Unknown -> resources.getString(R.string.unknown_code, result.code)
            is AddResult.Added, is AddResult.ChooseVariant -> null
        }
        if (message != null) {
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(message)
            }
        }
    }
}

@Composable
fun SellScreen(
    catalog: Catalog?,
    cart: Cart,
    text: String,
    category: String?,
    onText: (String) -> Unit,
    onCategory: (String?) -> Unit,
    onEnter: (String) -> Unit,
    onScan: () -> Unit,
    onAdd: (Product) -> Unit,
    onBack: () -> Unit,
    onCart: () -> Unit,
    onShift: () -> Unit,
) = Page(stringResource(R.string.sell), onBack, bottomBar = { if (cart.lines.isNotEmpty()) CartBar(cart, onCart) }) { padding ->
    Column(Modifier.padding(padding).fillMaxSize(), Arrangement.spacedBy(8.dp)) {
        when {
            catalog == null -> Unit
            !catalog.hasShift -> EmptyState(stringResource(R.string.sell_needs_shift)) { Button(onShift) { Text(stringResource(R.string.shift_open)) } }
            catalog.total == 0 -> EmptyState(stringResource(R.string.products_none))
            else -> {
                SearchBox(text, onText, onEnter, onScan, Modifier.padding(horizontal = 16.dp).focusRequester(remember { FocusRequester() }))
                CategoryChips(catalog.categories, category, onCategory)
                if (catalog.products.isEmpty()) EmptyState(stringResource(R.string.products_not_found))
                LazyColumn(Modifier.fillMaxSize()) {
                    items(catalog.products, { it.first.id }) { (product, variantCount) ->
                        ProductRow(product, variantCount, cart.quantityOf(product), Modifier.clickable { onAdd(product) })
                        HorizontalDivider(Modifier.padding(start = 72.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun CartBar(cart: Cart, onCart: () -> Unit) = Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shadowElevation = 8.dp) {
    Button(onCart, Modifier.navigationBarsPadding().padding(16.dp).fillMaxWidth().heightIn(min = 56.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(stringResource(R.string.cart_items, number(cart.quantity)), style = MaterialTheme.typography.titleSmall)
            Text(rupiah(cart.totals.total), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VariantSheet(parent: Product, variants: List<Product>, cart: Cart, onDismiss: () -> Unit, onAdd: (Product) -> Unit) = ModalBottomSheet(onDismiss) {
    VariantList(parent, variants, cart, onAdd)
}

@Composable
fun VariantList(parent: Product, variants: List<Product>, cart: Cart, onAdd: (Product) -> Unit) = Column(Modifier.padding(bottom = 24.dp)) {
    Text(parent.name, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.titleLarge)
    Text(stringResource(R.string.choose_variant), Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    LazyColumn {
        items(variants, { it.id }) { variant -> ProductRow(variant, null, cart.quantityOf(variant), Modifier.clickable { onAdd(variant) }) }
    }
}
