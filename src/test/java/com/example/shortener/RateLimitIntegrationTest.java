package com.example.shortener;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:ratelimitdb;DB_CLOSE_DELAY=-1",
        "shortener.rate-limit-per-minute=2"
})
@AutoConfigureMockMvc
class RateLimitIntegrationTest {
    @Autowired MockMvc mvc;

    @Test
    void createEndpointReturnsTooManyRequestsAfterLimit() throws Exception {
        create().andExpect(status().isCreated());
        create().andExpect(status().isCreated());
        create().andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error.code").value("rate_limited"));
    }

    private org.springframework.test.web.servlet.ResultActions create() throws Exception {
        return mvc.perform(post("/api/v1/links").contentType(MediaType.APPLICATION_JSON)
                .content("{\"url\":\"https://example.com/rate-limited\"}"));
    }
}
