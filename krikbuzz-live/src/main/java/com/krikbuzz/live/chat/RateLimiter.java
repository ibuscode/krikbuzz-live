package com.krikbuzz.live.chat;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory sliding window rate limiter: 5 attempts per 10 seconds per user.
 * Every attempt (including rejected ones) is recorded so spam cannot probe for free.
 */
@Component
public class RateLimiter {

    public static final int MAX_REQUESTS = 5;
    public static final long WINDOW_MS = 10_000L;

    private final ConcurrentHashMap<Long, Deque<Long>> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    public RateLimiter() {
        this(Clock.systemUTC());
    }

    public RateLimiter(Clock clock) {
        this.clock = clock;
    }

    public record Decision(boolean allowed, long retryAfterSeconds) {}

    public Decision tryAcquire(Long userId) {
        long now = clock.millis();
        long cutoff = now - WINDOW_MS;
        Deque<Long> timestamps = windows.computeIfAbsent(userId, k -> new ArrayDeque<>());

        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= MAX_REQUESTS) {
                long oldest = timestamps.peekFirst();
                long waitMs = Math.max(1000L, (oldest + WINDOW_MS) - now);
                long retryAfterSeconds = (waitMs + 999L) / 1000L;
                // Record rejected attempt as well so spam cannot probe the filter for free.
                timestamps.addLast(now);
                return new Decision(false, retryAfterSeconds);
            }
            timestamps.addLast(now);
            return new Decision(true, 0L);
        }
    }
}
