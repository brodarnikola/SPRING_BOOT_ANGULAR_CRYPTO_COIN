package com.example.mvi_compose.auth

import com.example.mvi_compose.general.utils.NetworkModule
import com.example.mvi_compose.network.AuthApi
import com.example.mvi_compose.network.NetworkResult
import com.example.mvi_compose.repositories.AuthRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.Callable
import java.util.concurrent.Executors

class AuthSessionTest {

    private val backend = FakeBackend()
    private val storage = MemoryStorage()

    @After
    fun closeBackend() = backend.close()

    @Test
    fun loginKeepsAccessTokenInMemoryAndStoresRefreshToken() {
        val app = App()

        assertTrue(app.logIn() is NetworkResult.Success)

        assertEquals(StoredSession("session.secret1", isAdmin = false), storage.session)
        assertEquals(LoginState.USER, app.session.loginState.value)
        assertEquals(200, app.get("wallets/me"))
        assertEquals("Bearer ${app.session.accessToken}", backend.last("wallets/me").headers["authorization"])
        assertNull(backend.last("auth/login").headers["authorization"])
    }

    @Test
    fun wrongPasswordShowsTheBackendMessage() {
        val app = App()

        val result = app.logIn("wrong") as NetworkResult.Error

        assertEquals("Invalid email or password.", result.message)
        assertEquals(LoginState.LOGGED_OUT, app.session.loginState.value)
        assertNull(storage.session)
    }

    @Test
    fun registeringLogsTheUserIn() {
        val app = App()

        val result = runBlocking { app.repo.register("Ana", "ana@example.com", "long-password") }

        assertTrue(result is NetworkResult.Success) // The status is 201, not 200
        assertEquals(LoginState.USER, app.session.loginState.value)
        assertTrue(backend.last("auth/register").body.contains("\"fullName\":\"Ana\""))
    }

    @Test
    fun adminRoleComesFromTheAccessToken() {
        backend.role = "ADMIN"
        val app = App()

        app.logIn()

        assertEquals(LoginState.ADMIN, app.session.loginState.value)
        assertEquals(LoginState.ADMIN, App().session.loginState.value) // Also after a restart
    }

    @Test
    fun expiredAccessTokenIsRefreshedAndTheRequestRepeated() {
        val app = App()
        app.logIn()
        backend.expireAccessToken()

        assertEquals(200, app.get("wallets/me"))

        assertEquals(1, backend.count("auth/refresh"))
        assertEquals("session.secret2", storage.session?.refreshToken)
        assertNull(backend.last("auth/refresh").headers["authorization"])
    }

    @Test
    fun restartedAppContinuesTheSession() {
        App().logIn()

        val restarted = App()

        assertEquals(LoginState.USER, restarted.session.loginState.value)
        assertEquals(200, restarted.get("wallets/me"))
    }

    @Test
    fun parallelRequestsRefreshOnlyOnce() {
        val app = App()
        app.logIn()
        backend.expireAccessToken()
        val threads = Executors.newFixedThreadPool(8)

        val codes = threads.invokeAll(List(8) { Callable { app.get("wallets/me") } }).map { it.get() }

        threads.shutdown()
        assertEquals(List(8) { 200 }, codes)
        assertEquals(1, backend.count("auth/refresh"))
    }

    @Test
    fun rejectedRefreshTokenLogsOut() {
        val app = App()
        app.logIn()
        backend.expireAccessToken()
        backend.refreshStatus = 401

        assertEquals(401, app.get("wallets/me"))

        assertEquals(LoginState.LOGGED_OUT, app.session.loginState.value)
        assertNull(storage.session)
        assertNull(app.session.accessToken)
    }

    @Test
    fun rateLimitedRefreshKeepsTheSession() {
        val app = App()
        app.logIn()
        backend.expireAccessToken()
        backend.refreshStatus = 429

        assertEquals(401, app.get("wallets/me"))
        assertEquals(LoginState.USER, app.session.loginState.value)

        backend.refreshStatus = null
        assertEquals(200, app.get("wallets/me"))
    }

    @Test
    fun unreachableBackendKeepsTheSession() {
        val app = App()
        app.logIn()
        backend.close()

        val result = runCatching { app.get("wallets/me") }

        assertTrue(result.exceptionOrNull() is IOException)
        assertEquals(LoginState.USER, app.session.loginState.value)
        assertEquals("session.secret1", storage.session?.refreshToken)
    }

    @Test
    fun logoutTellsTheBackendAndForgetsTheTokens() {
        val app = App()
        app.logIn()

        runBlocking { app.repo.logout() }

        assertEquals("refreshToken=session.secret1", backend.last("auth/logout").headers["cookie"])
        assertEquals(LoginState.LOGGED_OUT, app.session.loginState.value)
        assertNull(storage.session)
        assertEquals(401, app.get("wallets/me"))
        assertEquals(0, backend.count("auth/refresh"))
    }

    @Test
    fun logoutWorksWithoutTheBackend() {
        val app = App()
        app.logIn()
        backend.close()

        runBlocking { app.repo.logout() }

        assertEquals(LoginState.LOGGED_OUT, app.session.loginState.value)
        assertNull(storage.session)
    }

    @Test
    fun secretsAreNotInToString() {
        val app = App()
        val token = (app.logIn("my-secret-password") as NetworkResult.Success).data

        assertFalse(token.toString().contains(token.accessToken))
        assertFalse(storage.session.toString().contains("secret1"))
        assertFalse(
            com.example.mvi_compose.network.data.LoginRequest("a@example.com", "my-secret-password")
                .toString().contains("my-secret-password")
        )
    }

    /** One run of the app. A second instance is a restart, because only [storage] is shared. */
    private inner class App {
        val session = AuthSession(
            Retrofit.Builder().baseUrl(backend.url).addConverterFactory(GsonConverterFactory.create())
                .build().create(AuthApi::class.java),
            storage
        )
        val repo = AuthRepo(session, NetworkModule().provideMoshi(), Dispatchers.IO)

        private val client = AccessTokenHandler(session).let {
            OkHttpClient.Builder().addInterceptor(it).authenticator(it).build()
        }

        fun logIn(password: String = "long-password") =
            runBlocking { repo.login("ana@example.com", password) }

        fun get(path: String): Int =
            client.newCall(Request.Builder().url(backend.url + path).build()).execute().use { it.code }
    }

    private class MemoryStorage : SessionStorage {
        var session: StoredSession? = null
        override fun load() = session
        override fun save(session: StoredSession) {
            this.session = session
        }
        override fun clear() {
            session = null
        }
    }
}
