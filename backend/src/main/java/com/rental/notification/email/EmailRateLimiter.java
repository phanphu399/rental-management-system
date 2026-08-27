package com.rental.notification.email;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Simple in-memory per-user rate limiter for manual email sending. Guards
 * against an authenticated landlord accidentally (or maliciously) sending an
 * unbounded number of emails. Per-instance only; sufficient for a manual
 * ad-hoc endpoint, not a hard quota across a fleet.
 */
@Component
public class EmailRateLimiter {

    private final int maxPerWindow;
    private final Duration window;
    private final Map<Long, Deque<Instant>> sentAt = new ConcurrentHashMap<>();

    public EmailRateLimiter(@Value("${app.mail.rate-limit:10}") int maxPerWindow,
            @Value("${app.mail.rate-window:1m}") Duration window) {
        this.maxPerWindow = maxPerWindow;
        this.window = window;
    }

    /**
     * Records an attempt for the user. Returns false when the user has
     * already sent the maximum allowed in the current window.
     */
    public boolean tryAcquire(Long userId) {
        Instant now = Instant.now();
        Deque<Instant> stamps = sentAt.computeIfAbsent(userId, ignored -> new ArrayDeque<>());
        synchronized (stamps) {
            while (!stamps.isEmpty() && stamps.peekFirst().isBefore(now.minus(window))) {
                stamps.pollFirst();
            }
            if (stamps.size() >= maxPerWindow) {
                return false;
            }
            stamps.addLast(now);
            return true;
        }
    }
}