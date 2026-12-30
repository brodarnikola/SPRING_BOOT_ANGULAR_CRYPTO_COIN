package com.testcoin.demo.security;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtConfigTest {

    private static AuthProperties withSecret(String secret) {
        return new AuthProperties(secret, Duration.ofMinutes(2), Duration.ofDays(4), true);
    }

    @Test
    void rejectsShortSecret() {
        assertThatThrownBy(() -> new JwtConfig().jwtSigningKey(withSecret("too-short")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void usesDifferentRandomKeyEachTimeWhenNoSecretIsSet() {
        assertThat(new JwtConfig().jwtSigningKey(withSecret("")).getEncoded())
                .hasSize(32)
                .isNotEqualTo(new JwtConfig().jwtSigningKey(withSecret("")).getEncoded());
    }
}
