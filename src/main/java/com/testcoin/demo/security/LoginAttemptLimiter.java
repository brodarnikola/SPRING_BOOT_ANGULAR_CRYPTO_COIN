package com.testcoin.demo.security;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Limits login attempts in two ways: per email and client address, so that an attacker can't lock the
 * real user out from elsewhere, and per address, so that one client can't try many emails.
 * Counts are kept in this instance only.
 */
@Component
public class LoginAttemptLimiter {

    static final int MAX_PER_EMAIL = 5;
    static final int MAX_PER_ADDRESS = 50;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private final Clock clock;
    // Separate counters, so that made-up emails can't push an address out.
    private final Counter byEmail = new Counter(MAX_PER_EMAIL);
    private final Counter byAddress = new Counter(MAX_PER_ADDRESS);

    public LoginAttemptLimiter() {
        this(Clock.systemUTC());
    }

    LoginAttemptLimiter(Clock clock) {
        this.clock = clock;
    }

    /** Counts the attempt before the password is checked, so parallel requests can't get around the limit. */
    public synchronized boolean tryAttempt(String email, String clientAddress) {
        Instant now = clock.instant();
        String emailKey = emailKey(email, clientAddress);
        if (byAddress.isFull(clientAddress, now) || byEmail.isFull(emailKey, now)) {
            return false;
        }
        byAddress.add(clientAddress, now);
        byEmail.add(emailKey, now);
        return true;
    }

    /** A successful login clears the count for its email and takes back its own attempt for the address. */
    public synchronized void recordSuccess(String email, String clientAddress) {
        byEmail.clear(emailKey(email, clientAddress));
        byAddress.takeBack(clientAddress);
    }

    private static String emailKey(String email, String clientAddress) {
        return clientAddress + "|" + email;
    }

    private record Attempts(int count, Instant windowEnd) {
    }

    private static final class Counter {
        private static final int MAX_KEYS = 10_000;

        private final int limit;
        private final Map<String, Attempts> attemptsByKey = new LinkedHashMap<>() {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Attempts> eldest) {
                return size() > MAX_KEYS;
            }
        };

        private Counter(int limit) {
            this.limit = limit;
        }

        private boolean isFull(String key, Instant now) {
            Attempts attempts = attemptsByKey.get(key);
            if (attempts != null && !now.isBefore(attempts.windowEnd())) {
                attemptsByKey.remove(key);
                return false;
            }
            return attempts != null && attempts.count() >= limit;
        }

        private void add(String key, Instant now) {
            attemptsByKey.merge(key, new Attempts(1, now.plus(WINDOW)),
                    (current, first) -> new Attempts(current.count() + 1, current.windowEnd()));
        }

        private void takeBack(String key) {
            attemptsByKey.computeIfPresent(key, (k, current) ->
                    current.count() <= 1 ? null : new Attempts(current.count() - 1, current.windowEnd()));
        }

        private void clear(String key) {
            attemptsByKey.remove(key);
        }
    }
}
