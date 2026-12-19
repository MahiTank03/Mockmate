package com.mockmate.jd;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Lets each user do at most `limit` things in any `window`. It forgets everything when the server restarts. */
final class RecentCalls {
    private final int limit;
    private final Duration window;
    private final Map<UUID, Deque<Instant>> calls = new HashMap<>();

    RecentCalls(int limit, Duration window) {
        this.limit = limit;
        this.window = window;
    }

    synchronized boolean tryAcquire(UUID user, Instant now) {
        Deque<Instant> times = calls.computeIfAbsent(user, k -> new ArrayDeque<>());
        while (!times.isEmpty() && !times.peekFirst().plus(window).isAfter(now)) {
            times.pollFirst();
        }
        if (times.size() >= limit) {
            return false;
        }
        times.addLast(now);
        return true;
    }
}