package com.example.mvi_compose.repositories

import com.example.mvi_compose.network.NetworkResult
import com.example.mvi_compose.network.data.UserResponse
import com.example.mvi_compose.network.data.WalletDetailsResponse
import com.example.mvi_compose.network.data.WalletResponse

interface WalletRepo {

    // Both use the logged-in user if userId is null. Only admins may pass an ID.
    suspend fun getWallets(userId: Int?): NetworkResult<List<WalletResponse>>
    suspend fun getWalletInfoByUserId(userId: Int?): NetworkResult<WalletDetailsResponse>
}