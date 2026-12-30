package com.testcoin.demo.security;

import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/** Counts events per key. A key's window starts with its first event. Not thread-safe: the caller synchronizes. */
class FixedWindowCounter {

    private static final int MAX_KEYS = 10_000;

    private record Window(int count, Instant end) {
    }

    private final int limit;
    private final Duration length;
    // Ordered by the start of the window, so expired windows are normally first.
    private final Map<String, Window> windows = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Window> eldest) {
            return size() > MAX_KEYS;
        }
    };

    FixedWindowCounter(int limit, Duration length) {
        this.limit = limit;
        this.length = length;
    }

    boolean isFull(String key, Instant now) {
        removeExpired(key, now);
        Window window = windows.get(key);
        return window != null && window.count() >= limit;
    }

    void add(String key, Instant now) {
        removeExpired(key, now);
        windows.merge(key, new Window(1, now.plus(length)),
                (current, first) -> new Window(current.count() + 1, current.end()));
    }

    void takeBack(String key) {
        windows.computeIfPresent(key, (k, current) ->
                current.count() <= 1 ? null : new Window(current.count() - 1, current.end()));
    }

    void clear(String key) {
        windows.remove(key);
    }

    Duration untilReset(String key, Instant now) {
        Window window = windows.get(key);
        return window == null ? Duration.ZERO : Duration.between(now, window.end());
    }

    private void removeExpired(String key, Instant now) {
        // Check the key itself too: the order below is not exact if the system clock was moved back.
        Window window = windows.get(key);
        if (window != null && !now.isBefore(window.end())) {
            windows.remove(key);
        }
        Iterator<Window> iterator = windows.values().iterator();
        while (iterator.hasNext() && !now.isBefore(iterator.next().end())) {
            iterator.remove();
        }
    }
}
