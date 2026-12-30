package com.example.mvi_compose.ui.auth

import androidx.lifecycle.viewModelScope
import com.example.mvi_compose.network.NetworkResult
import com.example.mvi_compose.network.data.TokenResponse
import com.example.mvi_compose.repositories.AuthRepo
import com.example.mvi_compose.ui.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Used by the login screen and by the log out button. */
@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepo: AuthRepo
) : BaseViewModel<AuthState, AuthEvents>() {

    val loginState = authRepo.loginState

    override fun initialState() = AuthState()

    override fun onEvent(event: AuthEvents) {
        when (event) {
            is AuthEvents.Login -> submit { authRepo.login(event.email.trim(), event.password) }
            is AuthEvents.Register -> submit {
                authRepo.register(event.fullName.trim(), event.email.trim(), event.password)
            }
            AuthEvents.Logout -> viewModelScope.launch { authRepo.logout() }
            AuthEvents.ClearError -> _state.update { it.copy(error = "") }
        }
    }

    private fun submit(request: suspend () -> NetworkResult<TokenResponse>) {
        if (state.value.loading) return
        _state.update { AuthState(loading = true) }
        viewModelScope.launch {
            val error = when (val result = request()) {
                is NetworkResult.Success -> ""
                is NetworkResult.Error -> result.message
                is NetworkResult.Exception -> "The server can't be reached. Check your connection and try again."
            }
            _state.update { AuthState(error = error) }
        }
    }
}

sealed class AuthEvents {
    class Login(val email: String, val password: String) : AuthEvents()
    class Register(val fullName: String, val email: String, val password: String) : AuthEvents()
    object Logout : AuthEvents()
    object ClearError : AuthEvents()
}

data class AuthState(
    val loading: Boolean = false,
    val error: String = ""
)
