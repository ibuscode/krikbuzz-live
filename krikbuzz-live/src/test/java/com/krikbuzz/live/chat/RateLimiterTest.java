package com.krikbuzz.live.chat;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimiterTest {

    private static class MutableClock extends Clock {
        private Instant current;

        MutableClock(Instant start) {
            this.current = start;
        }

        void advanceMillis(long ms) {
            this.current = this.current.plusMillis(ms);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }

    @Test
    void allowsFiveMessagesThenRejectsSixthAndRecoversAfterWindow() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-22T12:00:00Z"));
        RateLimiter limiter = new RateLimiter(clock);

        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryAcquire(1L).allowed()).isTrue();
            clock.advanceMillis(500);
        }

        RateLimiter.Decision sixth = limiter.tryAcquire(1L);
        assertThat(sixth.allowed()).isFalse();
        assertThat(sixth.retryAfterSeconds()).isGreaterThanOrEqualTo(1L);

        // Other users have their own independent bucket.
        assertThat(limiter.tryAcquire(2L).allowed()).isTrue();

        // Advance past the 10-second window for all attempts including the rejected 6th.
        clock.advanceMillis(10_500);
        assertThat(limiter.tryAcquire(1L).allowed()).isTrue();
    }
}
