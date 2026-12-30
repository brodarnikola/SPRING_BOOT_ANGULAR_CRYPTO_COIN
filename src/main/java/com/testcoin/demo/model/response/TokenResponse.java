package com.testcoin.demo.model.response;

public record TokenResponse(String accessToken, String tokenType, long expiresInSeconds) {

    /** Leaves out the token, because Spring can log response bodies. */
    @Override
    public String toString() {
        return "TokenResponse[expiresInSeconds=" + expiresInSeconds + "]";
    }
}
