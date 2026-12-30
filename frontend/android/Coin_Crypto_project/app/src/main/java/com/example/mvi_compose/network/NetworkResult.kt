package com.example.mvi_compose.network

sealed class NetworkResult<T : Any> {
    class Success<T: Any>(val data: T) : NetworkResult<T>()
    class Error<T: Any>(val code: Int, val message: String, val apiError: ApiError?) : NetworkResult<T>()
    class Exception<T: Any>(val e: Throwable) : NetworkResult<T>()
}

/** The part of the backend's ProblemDetail that the app shows. */
data class ApiError(val detail: String?)
