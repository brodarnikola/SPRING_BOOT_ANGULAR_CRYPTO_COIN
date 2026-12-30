package com.example.mvi_compose.network

import com.example.mvi_compose.network.data.LoginRequest
import com.example.mvi_compose.network.data.RegisterRequest
import com.example.mvi_compose.network.data.TokenResponse
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

/**
 * The backend sends the refresh token only as a cookie, so refresh and logout need it as a header.
 * These are blocking calls, because [com.example.mvi_compose.auth.AuthSession] runs one at a time.
 */
interface AuthApi {

    @POST("auth/login")
    fun login(@Body request: LoginRequest): Call<TokenResponse>

    @POST("auth/register")
    fun register(@Body request: RegisterRequest): Call<TokenResponse>

    @POST("auth/refresh")
    fun refresh(@Header("Cookie") refreshCookie: String): Call<TokenResponse>

    @POST("auth/logout")
    fun logout(@Header("Cookie") refreshCookie: String): Call<Void>
}
