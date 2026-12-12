package com.mockmate.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.mockmate.common.ApiException;

/** In-memory brute-force protection. Resets when the app restarts (fine for this MVP). */
@Component
public class LoginRateLimiter {
    private static final Duration PURGE_EVERY = Duration.ofMinutes(1);

    private static final class Counter {
        int failures;
        Instant windowStart;
        Instant lockedUntil;
    }

    private final Clock clock;
    private final int maxPerAccount;
    private final int maxPerIp;
    private final Duration lockout;
    private final Map<String, Counter> counters = new HashMap<>();
    private Instant nextPurge;

    public LoginRateLimiter(Clock clock,
                            @Value("${mockmate.auth.max-failures-per-account:5}") int maxPerAccount,
                            @Value("${mockmate.auth.max-failures-per-ip:20}") int maxPerIp,
                            @Value("${mockmate.auth.lockout-minutes:15}") long lockoutMinutes) {
        this.clock = clock;
        this.maxPerAccount = maxPerAccount;
        this.maxPerIp = maxPerIp;
        this.lockout = Duration.ofMinutes(lockoutMinutes);
        this.nextPurge = clock.instant().plus(PURGE_EVERY);
    }

    /** Call before checking the password. Throws 429 if the account or the IP is locked. */
    public synchronized void checkAllowed(String email, String ip) {
        Instant now = clock.instant();
        purgeIfDue(now);
        if (isLocked(accountKey(email), now) || isLocked(ipKey(ip), now)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "too_many_attempts",
                    "Too many attempts. Please wait a few minutes and try again.");
        }
    }

    public synchronized void recordFailure(String email, String ip) {
        Instant now = clock.instant();
        hit(accountKey(email), maxPerAccount, now);
        hit(ipKey(ip), maxPerIp, now);
    }

    public synchronized void recordSuccess(String email) {
        counters.remove(accountKey(email));
    }

    private void hit(String key, int limit, Instant now) {
        Counter c = counters.computeIfAbsent(key, k -> new Counter());
        if (isExpired(c, now)) {
            c.failures = 0;
            c.windowStart = now;
            c.lockedUntil = null;
        }
        if (c.windowStart == null) {
            c.windowStart = now;
        }
        c.failures++;
        if (c.failures >= limit) {
            c.lockedUntil = now.plus(lockout);
        }
    }

    private boolean isLocked(String key, Instant now) {
        Counter c = counters.get(key);
        return c != null && c.lockedUntil != null && now.isBefore(c.lockedUntil);
    }

    private boolean isExpired(Counter c, Instant now) {
        if (c.lockedUntil != null) {
            return !now.isBefore(c.lockedUntil);
        }
        return c.windowStart != null && !now.isBefore(c.windowStart.plus(lockout));
    }

    private void purgeIfDue(Instant now) {
        if (now.isBefore(nextPurge)) {
            return;
        }
        counters.values().removeIf(c -> isExpired(c, now));
        nextPurge = now.plus(PURGE_EVERY);
    }

    private static String accountKey(String email) {
        return "acct:" + (email == null ? "" : email.trim().toLowerCase(Locale.ROOT));
    }

    private static String ipKey(String ip) {
        return "ip:" + (ip == null ? "unknown" : ip);
    }
}