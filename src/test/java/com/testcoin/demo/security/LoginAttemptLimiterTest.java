package com.testcoin.demo.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LoginAttemptLimiterTest {

    private static final Instant START = Instant.parse("2026-01-01T12:00:00Z");

    private final Clock clock = mock(Clock.class);
    private final LoginAttemptLimiter limiter = new LoginAttemptLimiter(clock);

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(START);
    }

    @Test
    void limitsOneAddressThatTriesManyEmails() {
        for (int i = 0; i < 50; i++) {
            assertThat(limiter.tryAttempt("user" + i + "@example.com", "10.0.0.1")).isTrue();
        }

        assertThat(limiter.tryAttempt("another@example.com", "10.0.0.1")).isFalse();
        assertThat(limiter.tryAttempt("another@example.com", "10.0.0.2")).isTrue();
    }

    @Test
    void blockEndsFifteenMinutesAfterTheFirstAttempt() {
        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryAttempt("ana@example.com", "10.0.0.1")).isTrue();
        }

        when(clock.instant()).thenReturn(START.plusSeconds(15 * 60 - 1));
        assertThat(limiter.tryAttempt("ana@example.com", "10.0.0.1")).isFalse();
        when(clock.instant()).thenReturn(START.plusSeconds(15 * 60));
        assertThat(limiter.tryAttempt("ana@example.com", "10.0.0.1")).isTrue();
    }

    @Test
    void successfulLoginsDoNotUseUpTheAddressLimit() {
        for (int i = 0; i < 100; i++) {
            assertThat(limiter.tryAttempt("ana@example.com", "10.0.0.1")).isTrue();
            limiter.recordSuccess("ana@example.com", "10.0.0.1");
        }
    }
}
