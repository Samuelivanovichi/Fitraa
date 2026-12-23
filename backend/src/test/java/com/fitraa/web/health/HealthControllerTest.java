package com.fitraa.web.health;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fitraa.application.auth.port.AccessTokenPort;
import com.fitraa.application.auth.port.RateLimiterPort;
import com.fitraa.application.auth.port.TokenBlacklistPort;
import com.fitraa.application.health.ComponentHealth;
import com.fitraa.application.health.GetSystemHealthUseCase;
import com.fitraa.application.health.SystemHealth;
import com.fitraa.infrastructure.config.CorsProperties;
import com.fitraa.infrastructure.config.SecurityConfig;
import com.fitraa.infrastructure.config.SecurityProperties;
import com.fitraa.infrastructure.security.ClientIpResolver;
import com.fitraa.web.exception.GlobalExceptionHandler;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = HealthController.class)
@Import({
        SecurityConfig.class,
        ClientIpResolver.class,
        GlobalExceptionHandler.class,
        HealthControllerTest.TestPropsConfig.class
})
class HealthControllerTest {

    @EnableConfigurationProperties({CorsProperties.class, SecurityProperties.class})
    static class TestPropsConfig {
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GetSystemHealthUseCase getSystemHealthUseCase;

    @MockitoBean
    private AccessTokenPort accessTokenPort;

    @MockitoBean
    private TokenBlacklistPort tokenBlacklistPort;

    @MockitoBean
    private RateLimiterPort rateLimiterPort;

    @Test
    void shouldReturnOkWhenAllDependenciesAreUp() throws Exception {
        Map<String, ComponentHealth> components = new LinkedHashMap<>();
        components.put("database", ComponentHealth.up("PostgreSQL reachable"));
        components.put("redis", ComponentHealth.up("Redis reachable"));
        components.put("storage", ComponentHealth.up("Bucket 'exercise-media' accessible"));

        when(getSystemHealthUseCase.execute())
                .thenReturn(new SystemHealth("UP", Instant.parse("2026-12-16T19:00:00Z"), components));

        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("fitraa-backend"))
                .andExpect(jsonPath("$.components.database.status").value("UP"))
                .andExpect(jsonPath("$.components.database.up").doesNotExist())
                .andExpect(jsonPath("$.components.redis.status").value("UP"))
                .andExpect(jsonPath("$.components.storage.status").value("UP"));
    }

    @Test
    void shouldReturnServiceUnavailableWhenAnyDependencyIsDown() throws Exception {
        Map<String, ComponentHealth> components = new LinkedHashMap<>();
        components.put("database", ComponentHealth.up("PostgreSQL reachable"));
        components.put("redis", ComponentHealth.down("Redis unavailable"));
        components.put("storage", ComponentHealth.up("Bucket 'exercise-media' accessible"));

        when(getSystemHealthUseCase.execute())
                .thenReturn(new SystemHealth("DEGRADED", Instant.parse("2026-12-16T19:00:00Z"), components));

        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("DEGRADED"))
                .andExpect(jsonPath("$.components.redis.status").value("DOWN"));
    }

    @Test
    void shouldReturnRfc7807UnauthorizedForProtectedEndpoints() throws Exception {
        mockMvc.perform(get("/api/v1/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://fitraa.app/errors/unauthorized"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.instance").value("/api/v1/me"));
    }
}
