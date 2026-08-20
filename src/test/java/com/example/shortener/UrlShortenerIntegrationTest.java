package com.example.shortener;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.shortener.domain.ClickRepository;
import com.example.shortener.domain.LinkRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest @AutoConfigureMockMvc
class UrlShortenerIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ClickRepository clicks;
    @Autowired LinkRepository links;
    @BeforeEach void clean() { clicks.deleteAll(); links.deleteAll(); }

    @Test void completeLifecycle() throws Exception {
        mvc.perform(post("/api/v1/links").contentType(MediaType.APPLICATION_JSON).header("Idempotency-Key", "lifecycle-1")
                .content("{\"url\":\"https://example.com/long/path\",\"customAlias\":\"demo_link\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.alias").value("demo_link"));
        mvc.perform(post("/api/v1/links").contentType(MediaType.APPLICATION_JSON).header("Idempotency-Key", "lifecycle-1")
                .content("{\"url\":\"https://example.com/long/path\",\"customAlias\":\"demo_link\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/demo_link").header("User-Agent", "integration-test"))
                .andExpect(status().isFound()).andExpect(header().string("Location", "https://example.com/long/path"));
        waitForClick();
        mvc.perform(get("/api/v1/links/demo_link/analytics")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalClicks").value(1)).andExpect(jsonPath("$.recentClicks", hasSize(1)));
        mvc.perform(delete("/api/v1/links/demo_link").header("X-API-Key", "secret")).andExpect(status().isNoContent());
        mvc.perform(get("/demo_link")).andExpect(status().isGone());
    }
    @Test void rejectsUnsafeAndMalformedRequests() throws Exception {
        for (String url : new String[]{"ftp://example.com", "http://localhost/x", "http://127.0.0.1/x", "https://u:p@example.com"})
            mvc.perform(post("/api/v1/links").contentType(MediaType.APPLICATION_JSON).content("{\"url\":\"" + url + "\"}"))
                    .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/links").contentType(MediaType.APPLICATION_JSON).content("{broken")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/links").contentType(MediaType.APPLICATION_JSON)
                .content("{\"url\":\"https://example.com\",\"unknown\":true}")).andExpect(status().isBadRequest());
    }
    @Test void conflictsAreConsistent() throws Exception {
        create("same_alias", "one");
        mvc.perform(post("/api/v1/links").contentType(MediaType.APPLICATION_JSON)
                .content("{\"url\":\"https://example.org\",\"customAlias\":\"same_alias\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("alias_conflict"));
        mvc.perform(post("/api/v1/links").header("Idempotency-Key", "one").contentType(MediaType.APPLICATION_JSON)
                .content("{\"url\":\"https://different.example\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("idempotency_conflict"));
        mvc.perform(post("/api/v1/links").header("Idempotency-Key", "x".repeat(129)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"url\":\"https://example.com\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("invalid_idempotency_key"));
    }
    @Test void protectsDeletionAndExposesHealth() throws Exception {
        create("protected", null);
        mvc.perform(delete("/api/v1/links/protected")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
        mvc.perform(get("/missing_alias").header("X-Request-ID", "review-123")).andExpect(status().isNotFound())
                .andExpect(header().string("X-Request-ID", "review-123")).andExpect(jsonPath("$.error.requestId").value("review-123"));
    }

    @Test void expiredLinkReturnsGone() throws Exception {
        Instant expiresAt = Instant.now().plusSeconds(1).truncatedTo(ChronoUnit.MICROS);
        mvc.perform(post("/api/v1/links").contentType(MediaType.APPLICATION_JSON)
                .content("{\"url\":\"https://example.com/expiring\",\"customAlias\":\"expires_soon\",\"expiresAt\":\""
                        + expiresAt + "\"}"))
                .andExpect(status().isCreated());

        long deadline = System.nanoTime() + Duration.ofSeconds(3).toNanos();
        int responseStatus;
        do {
            responseStatus = mvc.perform(get("/expires_soon")).andReturn().getResponse().getStatus();
            if (responseStatus != 410) Thread.sleep(25);
        } while (responseStatus != 410 && System.nanoTime() < deadline);

        assertEquals(410, responseStatus);
        mvc.perform(get("/api/v1/links/expires_soon")).andExpect(status().isOk())
                .andExpect(jsonPath("$.expiresAt").value(expiresAt.toString()));
    }

    @Test void concurrentIdempotentRequestsCreateOnceAndReplay() throws Exception {
        List<Integer> statuses = concurrentPosts(8, "concurrent-key",
                "{\"url\":\"https://example.com/concurrent\",\"customAlias\":\"idempotent_alias\"}");

        assertEquals(1, statuses.stream().filter(status -> status == 201).count());
        assertEquals(7, statuses.stream().filter(status -> status == 200).count());
        assertEquals(1, links.count());
    }

    @Test void concurrentCustomAliasCollisionCreatesOnlyOneLink() throws Exception {
        List<Integer> statuses = concurrentPosts(8, null,
                "{\"url\":\"https://example.com/collision\",\"customAlias\":\"collision_alias\"}");

        assertEquals(1, statuses.stream().filter(status -> status == 201).count());
        assertEquals(7, statuses.stream().filter(status -> status == 409).count());
        assertEquals(1, links.count());
    }

    @Test void enforcesDestinationSecurityPartitions() throws Exception {
        for (String url : new String[]{"http://10.0.0.1/x", "http://169.254.1.1/x", "http://192.168.1.1/x",
                "http://[::1]/x", "file:///etc/passwd", "https:///missing-host"}) {
            mvc.perform(post("/api/v1/links").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"url\":\"" + url + "\"}"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("invalid_url"));
        }
        mvc.perform(post("/api/v1/links").contentType(MediaType.APPLICATION_JSON)
                .content("{\"url\":\"https://8.8.8.8/public\",\"customAlias\":\"public_ip\"}"))
                .andExpect(status().isCreated());
    }

    private List<Integer> concurrentPosts(int requests, String key, String body) throws Exception {
        CountDownLatch ready = new CountDownLatch(requests);
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Integer>> tasks = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                tasks.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    MockHttpServletRequestBuilder call = post("/api/v1/links").contentType(MediaType.APPLICATION_JSON).content(body);
                    if (key != null) call.header("Idempotency-Key", key);
                    return mvc.perform(call).andReturn().getResponse().getStatus();
                }));
            }
            ready.await(5, TimeUnit.SECONDS);
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> task : tasks) statuses.add(task.get(10, TimeUnit.SECONDS));
            return statuses;
        }
    }

    private void create(String alias, String key) throws Exception {
        MockHttpServletRequestBuilder call = post("/api/v1/links").contentType(MediaType.APPLICATION_JSON)
                .content("{\"url\":\"https://example.com\",\"customAlias\":\"" + alias + "\"}");
        if (key != null) call.header("Idempotency-Key", key);
        mvc.perform(call).andExpect(status().isCreated());
    }
    private void waitForClick() throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(2).toNanos();
        while (clicks.count() == 0 && System.nanoTime() < deadline) Thread.sleep(20);
    }
}
