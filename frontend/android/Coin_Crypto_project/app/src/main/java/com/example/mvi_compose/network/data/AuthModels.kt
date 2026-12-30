package com.example.mvi_compose.network.data

/** Leaves the password out of toString, so it can't end up in a log. */
data class LoginRequest(val email: String, val password: String) {
    override fun toString() = "LoginRequest(email=$email)"
}

data class RegisterRequest(val fullName: String, val email: String, val password: String) {
    override fun toString() = "RegisterRequest(fullName=$fullName, email=$email)"
}

data class TokenResponse(val accessToken: String, val expiresInSeconds: Long) {
    override fun toString() = "TokenResponse(expiresInSeconds=$expiresInSeconds)"
}
