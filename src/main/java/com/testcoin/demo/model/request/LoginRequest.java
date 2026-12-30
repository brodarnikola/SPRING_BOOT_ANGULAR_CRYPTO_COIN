package com.testcoin.demo.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Size(max = 254) String email,
        @NotBlank @Size(max = 200) String password) {

    /** Leaves out the password, because Spring can log request bodies. */
    @Override
    public String toString() {
        return "LoginRequest[email=" + email + "]";
    }
}
