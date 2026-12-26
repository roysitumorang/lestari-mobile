package id.lestari.mobile.ui.manage

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import id.lestari.mobile.R
import id.lestari.mobile.data.local.jsonOf
import id.lestari.mobile.ui.Navigator
import id.lestari.mobile.ui.Screen
import id.lestari.mobile.ui.common.BigButton
import id.lestari.mobile.ui.common.LocalContainer
import id.lestari.mobile.ui.common.Page
import id.lestari.mobile.ui.common.Panel
import id.lestari.mobile.ui.common.form
import org.json.JSONArray

/** Signing in with a code of an authenticator app as well: turning it on and off. */
@Composable
fun TwoFactorRoute(navigator: Navigator, screen: Screen) {
    val manage = LocalContainer.current.manage
    val context = LocalContext.current
    val messenger = rememberMessenger()
    val model = viewModel(key = "two-factor-" + screen.key) { RecordModel(manage, "/account/profile") }
    var secret by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var recovery by rememberSaveable { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    val code = remember { FormState(listOf(Field("code", R.string.m_6_digit_code, isRequired = true))) }
    val password = remember { FormState(listOf(Field("password", R.string.m_password, Kind.PASSWORD, isRequired = true))) }
    val required = stringResource(R.string.m_required)
    fun send(block: suspend () -> Unit) {
        isBusy = true
        messenger.attempt({ isBusy = false }, block)
    }
    Page(stringResource(R.string.m_two_step_verification), navigator::back) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            val error = model.error
            val profile = model.record
            Column(Modifier.form(), Arrangement.spacedBy(12.dp)) {
                when {
                    error != null -> Failure(error, onRetry = model::load)
                    profile == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    recovery.isNotEmpty() -> Panel {
                        Text(stringResource(R.string.m_two_step_verification_is_on), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.m_recovery_codes_keep_them_somewhere_safe))
                        SelectionContainer { Text(recovery, fontFamily = FontFamily.Monospace) }
                    }
                    profile.at("two_factor_enabled") == true -> Panel {
                        Text(stringResource(R.string.m_two_step_verification_is_on), style = MaterialTheme.typography.titleMedium)
                        FieldInput(password.fields.first(), password)
                        BigButton(stringResource(R.string.m_turn_off), enabled = !isBusy) {
                            if (password.check(required)) send { manage.write("POST", "/account/two-factor/disable", password.toJson()) }
                        }
                    }
                    secret.isEmpty() -> Panel {
                        Text(stringResource(R.string.m_two_step_verification_is_off), style = MaterialTheme.typography.titleMedium)
                        BigButton(stringResource(R.string.m_turn_on), enabled = !isBusy) {
                            send {
                                val setup = manage.write("POST", "/account/two-factor/setup")
                                secret = setup.getString("secret")
                                address = setup.optString("otpauth_url")
                            }
                        }
                    }
                    else -> Panel {
                        Text(stringResource(R.string.m_add_this_key_to_google_authenticator_or_a))
                        SelectionContainer { Text(secret, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.titleMedium) }
                        OutlinedButton({
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address)))
                            } catch (_: ActivityNotFoundException) {
                                // no such app: the key can be typed
                            }
                        }) { Text(stringResource(R.string.m_open_in_an_authenticator_app)) }
                        FieldInput(code.fields.first(), code)
                        BigButton(stringResource(R.string.m_turn_on), enabled = !isBusy) {
                            if (code.check(required)) {
                                send {
                                    val codes = manage.write("POST", "/account/two-factor/enable", jsonOf("code" to code.text("code").trim())).optJSONArray("recovery_codes") ?: JSONArray()
                                    recovery = List(codes.length()) { codes.getString(it) }.joinToString("\n")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
