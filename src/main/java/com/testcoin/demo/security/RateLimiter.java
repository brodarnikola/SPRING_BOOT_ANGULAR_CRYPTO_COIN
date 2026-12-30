package com.testcoin.demo.security;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Protects the API against overload and scraping. Counts are kept in this instance only.
 * Password guessing is limited separately, and more strictly, by {@link LoginAttemptLimiter}.
 */
@Component
public class RateLimiter {

    static final int MAX_REQUESTS = 40;
    static final Duration WINDOW = Duration.ofMinutes(1);

    private final Clock clock;
    private final FixedWindowCounter requests = new FixedWindowCounter(MAX_REQUESTS, WINDOW);

    public RateLimiter() {
        this(Clock.systemUTC());
    }

    RateLimiter(Clock clock) {
        this.clock = clock;
    }

    /** Returns empty if the request is allowed, otherwise how long the client has to wait. */
    public synchronized Optional<Duration> tryRequest(String key) {
        Instant now = clock.instant();
        if (requests.isFull(key, now)) {
            return Optional.of(requests.untilReset(key, now));
        }
        requests.add(key, now);
        return Optional.empty();
    }
}
