package com.example.mvi_compose.repositories

import com.example.mvi_compose.auth.AuthSession
import com.example.mvi_compose.di.IODispatcher
import com.example.mvi_compose.network.NetworkResult
import com.example.mvi_compose.network.data.LoginRequest
import com.example.mvi_compose.network.data.RegisterRequest
import com.example.mvi_compose.network.data.TokenResponse
import com.example.mvi_compose.util.handleNetworkRequest
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepo @Inject constructor(
    private val session: AuthSession,
    private val moshi: Moshi,
    @IODispatcher private val ioDispatcher: CoroutineDispatcher
) {
    val loginState = session.loginState

    suspend fun login(email: String, password: String): NetworkResult<TokenResponse> = withContext(ioDispatcher) {
        handleNetworkRequest({ session.login(LoginRequest(email, password)) }, moshi)
    }

    suspend fun register(fullName: String, email: String, password: String): NetworkResult<TokenResponse> =
        withContext(ioDispatcher) {
            handleNetworkRequest({ session.register(RegisterRequest(fullName, email, password)) }, moshi)
        }

    suspend fun logout() = withContext(ioDispatcher) { session.logout() }
}
