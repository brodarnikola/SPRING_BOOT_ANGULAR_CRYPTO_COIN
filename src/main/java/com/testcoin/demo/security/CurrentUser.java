package com.testcoin.demo.security;

import org.springframework.security.oauth2.jwt.Jwt;

public final class CurrentUser {

    private CurrentUser() {
    }

    /** The ID comes from the verified token, so the client can't choose it. */
    public static int id(Jwt jwt) {
        return Integer.parseInt(jwt.getSubject());
    }
}
