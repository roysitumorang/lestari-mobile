package id.lestari.mobile.ui.sell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.lestari.mobile.R
import id.lestari.mobile.data.model.PaymentMethod
import id.lestari.mobile.domain.rupiah
import id.lestari.mobile.ui.Navigator
import id.lestari.mobile.ui.Place
import id.lestari.mobile.ui.Screen
import id.lestari.mobile.ui.common.AmountRow
import id.lestari.mobile.ui.common.BigButton
import id.lestari.mobile.ui.common.MoneyField
import id.lestari.mobile.ui.common.Page
import id.lestari.mobile.ui.common.Panel
import id.lestari.mobile.ui.common.form
import kotlin.math.ceil

@Composable
fun PayRoute(navigator: Navigator, viewModel: SellViewModel) {
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    PayScreen(cart, navigator::back) { method, paid -> viewModel.pay(method, paid) { navigator.startOver(Screen(Place.Receipt, it, true)) } }
}

/** The amounts a customer is likely to hand over: the total, and the next round ones above it. */
internal fun cashSuggestions(total: Double): List<Double> =
    listOf(1_000.0, 5_000.0, 10_000.0, 20_000.0, 50_000.0, 100_000.0).map { ceil(total / it) * it }.filter { it > total }.distinct().take(4)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PayScreen(cart: Cart, onBack: () -> Unit, onPay: (method: String, paid: Double) -> Unit) {
    val total = cart.totals.total
    // a shop without its own list still takes cash
    val methods = cart.settings.paymentMethods.ifEmpty { listOf(PaymentMethod("", stringResource(R.string.cash), "cash")) }
    var methodId by rememberSaveable { mutableStateOf(methods.first().id) }
    var paidText by rememberSaveable { mutableStateOf("") }
    val method = methods.find { it.id == methodId } ?: methods.first()
    val isCash = method.type == "cash"
    // an empty field: the exact amount
    val paid = if (isCash) paidText.toDoubleOrNull() ?: total else total
    val isEnough = paid >= total
    Page(
        stringResource(R.string.pay), onBack,
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shadowElevation = 8.dp) {
                BigButton(stringResource(R.string.pay_finish), Modifier.navigationBarsPadding().imePadding().padding(16.dp), isEnough && cart.lines.isNotEmpty()) { onPay(method.type, paid) }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
            Column(Modifier.form(), Arrangement.spacedBy(16.dp)) {
                Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(stringResource(R.string.total), color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(rupiah(total), color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                }
                Text(stringResource(R.string.payment_method), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    methods.forEach { FilterChip(it.id == method.id, { methodId = it.id }, { Text(it.name) }) }
                }
                if (isCash) {
                    MoneyField(
                        paidText, { paidText = it }, stringResource(R.string.cash_received), isError = !isEnough,
                        supporting = stringResource(if (isEnough) R.string.cash_received_help else R.string.cash_too_little),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SuggestionChip({ paidText = "" }, { Text(stringResource(R.string.cash_exact)) })
                        cashSuggestions(total).forEach { amount -> SuggestionChip({ paidText = amount.toLong().toString() }, { Text(rupiah(amount)) }) }
                    }
                    Panel { AmountRow(stringResource(R.string.change), rupiah(maxOf(paid - total, 0.0)), isStrong = true) }
                }
            }
        }
    }
}
