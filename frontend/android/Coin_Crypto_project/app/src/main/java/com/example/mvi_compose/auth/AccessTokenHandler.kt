package com.example.mvi_compose.auth

import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import javax.inject.Inject

/** Adds the access token to API requests. After a 401 it refreshes the token and retries once. */
class AccessTokenHandler @Inject constructor(
    private val session: AuthSession
) : Interceptor, Authenticator {

    override fun intercept(chain: Interceptor.Chain): Response {
        val token = session.accessToken ?: return chain.proceed(chain.request())
        return chain.proceed(chain.request().withToken(token))
    }

    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.priorResponse != null) return null

        val rejectedToken = response.request.header(HEADER)?.removePrefix(PREFIX)
        return session.refresh(rejectedToken)?.let { response.request.withToken(it) }
    }

    private fun Request.withToken(token: String) = newBuilder().header(HEADER, PREFIX + token).build()

    private companion object {
        const val HEADER = "Authorization"
        const val PREFIX = "Bearer "
    }
}
