package com.example.mvi_compose.network

import com.example.mvi_compose.network.data.ExchangeRatesResponse
import com.example.mvi_compose.network.data.UserResponse
import com.example.mvi_compose.network.data.WalletDetailsResponse
import com.example.mvi_compose.network.data.WalletResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query
import javax.inject.Singleton


@Singleton
interface WalletsApi {

    @GET("wallets/me")
    suspend fun getCurrentUserWallets(): Response<List<WalletResponse>>

    @GET("wallets/me/details")
    suspend fun getCurrentUserWalletInfo(): Response<WalletDetailsResponse>

    @GET("wallets")
    suspend fun getWallets(@Query("idUser") idUser: Int): Response<List<WalletResponse>>

    @GET("wallets/details")
    suspend fun getWalletInfoByUserId( @Query("idUser") idUser: Int ): Response<WalletDetailsResponse>
}