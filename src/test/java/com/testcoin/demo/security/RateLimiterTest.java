package com.testcoin.demo.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RateLimiterTest {

    private static final Instant START = Instant.parse("2026-01-01T12:00:00Z");

    private final Clock clock = mock(Clock.class);
    private final RateLimiter limiter = new RateLimiter(clock);

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(START);
    }

    @Test
    void allowsFortyRequestsPerMinuteAndKey() {
        for (int i = 0; i < 40; i++) {
            assertThat(limiter.tryRequest("a")).isEmpty();
        }

        assertThat(limiter.tryRequest("a")).contains(Duration.ofMinutes(1));
        assertThat(limiter.tryRequest("b")).isEmpty();

        when(clock.instant()).thenReturn(START.plusSeconds(59));
        assertThat(limiter.tryRequest("a")).contains(Duration.ofSeconds(1));
        when(clock.instant()).thenReturn(START.plusSeconds(60));
        assertThat(limiter.tryRequest("a")).isEmpty();
    }
}
