package com.example.shortener.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class RateLimiterTest {
    @Test
    void rejectsRequestsAboveConfiguredLimit() {
        RateLimiter limiter = new RateLimiter(2);
        limiter.check("client");
        limiter.check("client");

        ServiceException error = assertThrows(ServiceException.class, () -> limiter.check("client"));
        assertEquals("rate_limited", error.code);
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, error.status);
    }

    @Test
    void tracksClientsIndependentlyAndHandlesMissingAddress() {
        RateLimiter limiter = new RateLimiter(1);
        limiter.check("first");
        assertDoesNotThrow(() -> limiter.check("second"));
        assertDoesNotThrow(() -> limiter.check(null));
    }

    @Test
    void concurrentRequestsNeverExceedConfiguredLimit() throws Exception {
        int limit = 100;
        int requests = 400;
        RateLimiter limiter = new RateLimiter(limit);
        AtomicInteger accepted = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        CountDownLatch ready = new CountDownLatch(requests);
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> tasks = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                tasks.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        limiter.check("shared-client");
                        accepted.incrementAndGet();
                    } catch (ServiceException error) {
                        if (error.status == HttpStatus.TOO_MANY_REQUESTS) {
                            rejected.incrementAndGet();
                        } else {
                            throw error;
                        }
                    }
                    return null;
                }));
            }

            ready.await(5, TimeUnit.SECONDS);
            long startedAt = System.nanoTime();
            start.countDown();
            for (Future<?> task : tasks) {
                task.get(5, TimeUnit.SECONDS);
            }
            long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);

            assertEquals(limit, accepted.get());
            assertEquals(requests - limit, rejected.get());
            // A generous ceiling catches accidental blocking or serialization regressions without acting as a benchmark.
            org.junit.jupiter.api.Assertions.assertTrue(elapsedMillis < 5_000, "concurrency smoke test exceeded five seconds");
        }
    }
}
