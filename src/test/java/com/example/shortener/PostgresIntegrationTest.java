package com.example.shortener;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.shortener.domain.ClickRepository;
import com.example.shortener.domain.LinkRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "RUN_POSTGRES_TESTS", matches = "true")
class PostgresIntegrationTest {
    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("POSTGRES_TEST_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("POSTGRES_TEST_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("POSTGRES_TEST_PASSWORD"));
    }

    @Autowired MockMvc mvc;
    @Autowired ClickRepository clicks;
    @Autowired LinkRepository links;

    @BeforeEach
    void clean() {
        clicks.deleteAll();
        links.deleteAll();
    }

    @Test
    void productionMigrationAndLifecycleWorkOnPostgres() throws Exception {
        mvc.perform(post("/api/v1/links")
                        .header("Idempotency-Key", "postgres-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.com/postgres\",\"customAlias\":\"postgres_link\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.alias").value("postgres_link"));

        mvc.perform(post("/api/v1/links")
                        .header("Idempotency-Key", "postgres-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.com/postgres\",\"customAlias\":\"postgres_link\"}"))
                .andExpect(status().isOk());

        mvc.perform(get("/postgres_link"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com/postgres"));
    }
}
