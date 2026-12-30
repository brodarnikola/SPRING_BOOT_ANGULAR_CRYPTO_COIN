package com.example.mvi_compose.auth

import android.util.Log
import com.example.mvi_compose.network.AuthApi
import com.example.mvi_compose.network.data.LoginRequest
import com.example.mvi_compose.network.data.RegisterRequest
import com.example.mvi_compose.network.data.TokenResponse
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Cookie
import okio.ByteString.Companion.decodeBase64
import retrofit2.Response
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

enum class LoginState { LOGGED_OUT, USER, ADMIN }

/**
 * Holds the tokens: the access token only in memory, the refresh token also in [SessionStorage].
 *
 * All calls block and run one at a time. The backend ends the login if a refresh token is used
 * twice, so two requests must never refresh in parallel.
 */
@Singleton
class AuthSession @Inject constructor(
    private val authApi: AuthApi,
    private val storage: SessionStorage
) {
    private val lock = Any()
    private var refreshToken: String?

    @Volatile
    var accessToken: String? = null
        private set

    private val _loginState: MutableStateFlow<LoginState>
    val loginState: StateFlow<LoginState>

    init {
        val stored = storage.load()
        refreshToken = stored?.refreshToken
        _loginState = MutableStateFlow(if (stored == null) LoginState.LOGGED_OUT else stateFor(stored.isAdmin))
        loginState = _loginState.asStateFlow()
    }

    fun login(request: LoginRequest): Response<TokenResponse> = synchronized(lock) {
        authApi.login(request).execute().also(::saveTokens)
    }

    fun register(request: RegisterRequest): Response<TokenResponse> = synchronized(lock) {
        authApi.register(request).execute().also(::saveTokens)
    }

    /**
     * Returns an access token other than [rejectedToken], or null if there is none. The user is
     * logged out only if the backend rejects the refresh token, not if it can't be reached.
     */
    fun refresh(rejectedToken: String?): String? = synchronized(lock) {
        val current = accessToken
        if (current != null && current != rejectedToken) {
            return current // Another request has already refreshed it
        }
        val token = refreshToken ?: return null
        val response = authApi.refresh(cookieHeader(token)).execute()
        saveTokens(response)
        if (response.code() == 401) {
            forgetTokens()
        }
        return if (response.isSuccessful) accessToken else null
    }

    /** Always logs out on this device, even if the backend can't be reached. */
    fun logout() = synchronized(lock) {
        val token = refreshToken
        forgetTokens()
        if (token != null) {
            try {
                authApi.logout(cookieHeader(token)).execute()
            } catch (e: IOException) {
                Log.w("AUTH", "The backend was not told about the logout", e)
            }
        }
    }

    private fun saveTokens(response: Response<TokenResponse>) {
        val body = response.body() ?: return
        val newRefreshToken = Cookie.parseAll(response.raw().request.url, response.headers())
            .firstOrNull { it.name == REFRESH_COOKIE }?.value
            ?: throw IOException("The login response has no refresh token")
        val isAdmin = isAdmin(body.accessToken)

        storage.save(StoredSession(newRefreshToken, isAdmin))
        refreshToken = newRefreshToken
        accessToken = body.accessToken
        _loginState.value = stateFor(isAdmin)
    }

    private fun forgetTokens() {
        storage.clear()
        refreshToken = null
        accessToken = null
        _loginState.value = LoginState.LOGGED_OUT
    }

    private fun stateFor(isAdmin: Boolean) = if (isAdmin) LoginState.ADMIN else LoginState.USER

    private fun cookieHeader(token: String) = "$REFRESH_COOKIE=$token"

    /** Reads the role without checking the signature, because it only decides which screen to show. */
    private fun isAdmin(accessToken: String): Boolean {
        val claims = accessToken.split(".").getOrNull(1)?.decodeBase64()?.utf8()
            ?: throw IOException("The access token is not a JWT")
        return Gson().fromJson(claims, JsonObject::class.java)["role"]?.asString == "ADMIN"
    }

    private companion object {
        const val REFRESH_COOKIE = "refreshToken"
    }
}
