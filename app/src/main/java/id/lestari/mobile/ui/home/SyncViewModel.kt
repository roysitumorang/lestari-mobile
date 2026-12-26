package id.lestari.mobile.ui.home

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.lestari.mobile.R
import id.lestari.mobile.data.remote.ApiException
import id.lestari.mobile.data.remote.SessionExpiredException
import id.lestari.mobile.di.AppContainer
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SyncUiState(val isBusy: Boolean = false, @param:StringRes val error: Int? = null, val message: String? = null)

/** Syncs when the cashier asks for it, and once after signing in on an empty phone. */
class SyncViewModel(private val container: AppContainer) : ViewModel() {
    private val mutableState = MutableStateFlow(SyncUiState())
    val state: StateFlow<SyncUiState> = mutableState.asStateFlow()

    /** Something changed while a sync was running. */
    private var isAskedAgain = false

    init {
        if (container.session.account.value?.branchId != container.meta.branchId) sync()
    }

    fun sync() {
        if (state.value.isBusy) {
            isAskedAgain = true
            return
        }
        mutableState.value = SyncUiState(isBusy = true)
        viewModelScope.launch {
            mutableState.value = try {
                container.syncRepository.sync()
                SyncUiState()
            } catch (_: SessionExpiredException) {
                SyncUiState() // the sign-in screen is showing now
            } catch (e: ApiException) {
                SyncUiState(message = e.message)
            } catch (_: IOException) {
                SyncUiState(error = R.string.no_connection)
            }
            if (isAskedAgain) {
                isAskedAgain = false
                sync()
            }
        }
    }

    fun signOut() {
        viewModelScope.launch { container.authRepository.signOut() }
    }
}
