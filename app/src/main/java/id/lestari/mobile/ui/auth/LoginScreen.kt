package id.lestari.mobile.ui.auth

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import id.lestari.mobile.R
import id.lestari.mobile.data.remote.ApiException
import id.lestari.mobile.data.repository.AuthRepository
import id.lestari.mobile.data.repository.UnsentRecordsException
import id.lestari.mobile.ui.common.BigButton
import id.lestari.mobile.ui.common.LocalContainer
import id.lestari.mobile.ui.common.form
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LoginState(val isBusy: Boolean = false, val needsCode: Boolean = false, val message: String? = null, @param:StringRes val error: Int? = null, val otherEmail: String = "")

class LoginViewModel(private val repository: AuthRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(LoginState())
    val state: StateFlow<LoginState> = mutableState.asStateFlow()

    fun signIn(server: String, email: String, password: String, code: String) {
        if (state.value.isBusy) return
        val needsCode = state.value.needsCode
        mutableState.value = LoginState(isBusy = true, needsCode = needsCode)
        viewModelScope.launch {
            mutableState.value = try {
                repository.signIn(server, email, password, code.ifBlank { null })
                LoginState()
            } catch (e: ApiException) {
                when (e.code) {
                    "two_factor_required" -> LoginState(needsCode = true, message = e.message.takeIf { needsCode })
                    "not_lestari" -> LoginState(needsCode = needsCode, error = R.string.login_not_lestari)
                    else -> LoginState(needsCode = needsCode, message = e.message)
                }
            } catch (e: UnsentRecordsException) {
                LoginState(error = R.string.login_unsent, otherEmail = e.email)
            } catch (_: IOException) {
                LoginState(needsCode = needsCode, error = R.string.no_connection)
            } catch (_: IllegalArgumentException) {
                LoginState(needsCode = needsCode, error = R.string.login_not_lestari) // not an address
            }
        }
    }
}

@Composable
fun LoginRoute() {
    val container = LocalContainer.current
    val viewModel = viewModel(key = "login") { LoginViewModel(container.authRepository) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LoginScreen(state, container.session.server, container.session.email, viewModel::signIn)
}

@Composable
fun LoginScreen(state: LoginState, savedServer: String, savedEmail: String, onSignIn: (server: String, email: String, password: String, code: String) -> Unit) {
    var server by rememberSaveable { mutableStateOf(savedServer) }
    var email by rememberSaveable { mutableStateOf(savedEmail) }
    var password by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var isPasswordShown by rememberSaveable { mutableStateOf(false) }
    // asked until somebody signed in once
    var isServerShown by rememberSaveable { mutableStateOf(savedEmail.isEmpty()) }
    val canSignIn = !state.isBusy && server.isNotBlank() && email.isNotBlank() && password.isNotEmpty()
    val submit = { if (canSignIn) onSignIn(server, email, password, code) }
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
            Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
        ) {
            Column(Modifier.form(), Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.app_name), Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(stringResource(R.string.login_intro), Modifier.fillMaxWidth().padding(bottom = 12.dp), textAlign = TextAlign.Center)
                PillField(
                    email, { email = it }, stringResource(R.string.login_email),
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                )
                PillField(
                    password, { password = it }, stringResource(R.string.login_password),
                    visualTransformation = if (isPasswordShown) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = { TextButton({ isPasswordShown = !isPasswordShown }) { Text(stringResource(if (isPasswordShown) R.string.hide else R.string.show)) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = if (state.needsCode) ImeAction.Next else ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { submit() }),
                )
                if (isServerShown) {
                    PillField(
                        server, { server = it }, stringResource(R.string.login_server), supportingText = stringResource(R.string.login_server_help),
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                    )
                } else {
                    TextButton({ isServerShown = true }, Modifier.align(Alignment.End)) { Text(stringResource(R.string.m_server_1_s, server.substringAfter("://").substringBefore('/'))) }
                }
                if (state.needsCode) {
                    PillField(
                        code, { code = it }, stringResource(R.string.login_code), supportingText = stringResource(R.string.login_code_help),
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { submit() }),
                    )
                }
                val error = state.message ?: state.error?.let { stringResource(it, state.otherEmail) }
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
                if (state.isBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
                BigButton(stringResource(R.string.login_action), enabled = canSignIn) { submit() }
            }
        }
    }
}

@Composable
private fun PillField(
    value: String, onChange: (String) -> Unit, label: String, supportingText: String? = null, visualTransformation: VisualTransformation = VisualTransformation.None, trailingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions, keyboardActions: KeyboardActions = KeyboardActions.Default,
) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleSmall)
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth().semantics { contentDescription = label }, placeholder = { Text(label) }, supportingText = supportingText?.let { { Text(it) } }, singleLine = true, shape = CircleShape,
        visualTransformation = visualTransformation, trailingIcon = trailingIcon, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
    )
}
