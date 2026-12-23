package com.fitraa.web.auth;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "fitraa.security.rate-limit.enabled=true",
        "fitraa.security.rate-limit.trust-proxy-headers=false",
        "fitraa.security.rate-limit.login-max-requests=3",
        "fitraa.security.rate-limit.login-window-seconds=60",
        "fitraa.security.rate-limit.register-max-requests=2",
        "fitraa.security.rate-limit.register-window-seconds=60",
        "fitraa.security.rate-limit.refresh-max-requests=2",
        "fitraa.security.rate-limit.refresh-window-seconds=60",
        "fitraa.security.rate-limit.share-lookup-max-requests=2",
        "fitraa.security.rate-limit.share-lookup-window-seconds=60"
})
class AuthRateLimitIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @BeforeEach
    @AfterEach
    void clearRateLimitBuckets() {
        Set<String> keys = redisTemplate.keys("fitraa:ratelimit:*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }

    @Test
    void shouldEnforceRedisRateLimitOnLoginAndIgnoreSpoofedForwardedForHeader() throws Exception {
        String payload = """
                {
                  "email": "ratelimit-%s@fitraa.test",
                  "password": "InvalidPassword123"
                }
                """.formatted(UUID.randomUUID());

        // First 3 attempts consume the bucket (returning 401 from auth logic)
        for (int attempt = 1; attempt <= 3; attempt++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .header("X-Forwarded-For", "198.51.100." + attempt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string("X-RateLimit-Limit", "3"))
                    .andExpect(header().string("X-RateLimit-Remaining", String.valueOf(3 - attempt)));
        }

        // 4th attempt from same socket IP is blocked with 429 even with different X-Forwarded-For
        mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Forwarded-For", "203.0.113.99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(header().string("X-RateLimit-Remaining", "0"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://fitraa.app/errors/rate-limit-exceeded"))
                .andExpect(jsonPath("$.status").value(429));
    }

    @Test
    void shouldEnforceRedisRateLimitOnRegister() throws Exception {
        // Invalid payload still counts against rate limit on register route
        String invalidPayload = """
                {
                  "email": "not-an-email",
                  "password": "short",
                  "fullName": "A"
                }
                """;

        for (int attempt = 1; attempt <= 2; attempt++) {
            mockMvc.perform(post("/api/v1/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(invalidPayload))
                    .andExpect(status().isBadRequest())
                    .andExpect(header().string("X-RateLimit-Limit", "2"))
                    .andExpect(header().string("X-RateLimit-Remaining", String.valueOf(2 - attempt)));
        }

        // 3rd attempt hits 429 Too Many Requests
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://fitraa.app/errors/rate-limit-exceeded"))
                .andExpect(jsonPath("$.status").value(429));
    }

    @Test
    void shouldEnforceRedisRateLimitOnRefreshAndExposeCorsRateLimitHeaders() throws Exception {
        for (int attempt = 1; attempt <= 2; attempt++) {
            mockMvc.perform(post("/api/v1/auth/refresh")
                            .header(HttpHeaders.ORIGIN, "http://localhost:3000"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string("X-RateLimit-Limit", "2"))
                    .andExpect(header().string("X-RateLimit-Remaining", String.valueOf(2 - attempt)))
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, containsString("Retry-After")))
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, containsString("X-RateLimit-Limit")))
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, containsString("X-RateLimit-Remaining")));
        }

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .header(HttpHeaders.ORIGIN, "http://localhost:3000"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, containsString("Retry-After")))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://fitraa.app/errors/rate-limit-exceeded"));

        mockMvc.perform(options("/api/v1/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000"));
    }

    @Test
    void shouldEnforceRedisRateLimitOnPublicShareLookupEndpoint() throws Exception {
        for (int attempt = 1; attempt <= 2; attempt++) {
            mockMvc.perform(get("/api/v1/shares/NONEXISTENT" + attempt))
                    .andExpect(status().isNotFound())
                    .andExpect(header().string("X-RateLimit-Limit", "2"))
                    .andExpect(header().string("X-RateLimit-Remaining", String.valueOf(2 - attempt)));
        }

        mockMvc.perform(get("/api/v1/shares/NONEXISTENT3"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://fitraa.app/errors/rate-limit-exceeded"));
    }
}
