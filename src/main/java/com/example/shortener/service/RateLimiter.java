package com.example.shortener.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class RateLimiter {
    private final int limit;
    private final Map<String, Deque<Instant>> all = new ConcurrentHashMap<>();
    public RateLimiter(@Value("${shortener.rate-limit-per-minute:60}") int limit) { this.limit = limit; }

    public void check(String key) {
        if (key == null || key.isBlank()) key = "unknown";
        Deque<Instant> events = all.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (events) {
            Instant cutoff = Instant.now().minus(1, ChronoUnit.MINUTES);
            while (!events.isEmpty() && events.peekFirst().isBefore(cutoff)) events.removeFirst();
            if (events.size() >= limit) {
                throw new ServiceException("rate_limited", "Too many requests", HttpStatus.TOO_MANY_REQUESTS);
            }
            events.addLast(Instant.now());
        }
        if (all.size() > 10_000) removeInactiveBuckets();
    }

    private void removeInactiveBuckets() {
        Instant cutoff = Instant.now().minus(1, ChronoUnit.MINUTES);
        all.entrySet().removeIf(entry -> {
            Deque<Instant> events = entry.getValue();
            synchronized (events) {
                return events.isEmpty() || events.peekLast().isBefore(cutoff);
            }
        });
    }
}
