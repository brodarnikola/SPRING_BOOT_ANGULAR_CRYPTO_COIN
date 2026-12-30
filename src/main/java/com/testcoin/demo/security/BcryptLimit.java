package com.testcoin.demo.security;

import java.nio.charset.StandardCharsets;

/** BCrypt uses at most 72 bytes. That can be fewer than 72 characters, because letters such as "č" take two. */
public final class BcryptLimit {

    public static final int MAX_BYTES = 72;

    private BcryptLimit() {
    }

    public static boolean isExceededBy(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES;
    }
}
