package com.testcoin.demo.security;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class FixedWindowCounterTest {

    @Test
    void windowEndsOnTimeEvenIfTheClockMovedBackBefore() {
        Instant later = Instant.parse("2026-01-01T12:00:00Z");
        Instant now = later.minus(Duration.ofHours(1));
        FixedWindowCounter counter = new FixedWindowCounter(1, Duration.ofMinutes(15));
        counter.add("other", later);

        counter.add("ana", now);

        assertThat(counter.isFull("ana", now.plus(Duration.ofMinutes(14)))).isTrue();
        assertThat(counter.isFull("ana", now.plus(Duration.ofMinutes(15)))).isFalse();
    }
}
