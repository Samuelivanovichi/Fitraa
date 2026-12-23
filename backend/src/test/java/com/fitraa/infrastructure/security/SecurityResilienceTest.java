package com.fitraa.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitraa.application.auth.port.AccessTokenPort;
import com.fitraa.application.auth.port.RateLimiterPort;
import com.fitraa.application.auth.port.TokenBlacklistPort;
import com.fitraa.infrastructure.config.SecurityProperties;
import jakarta.servlet.FilterChain;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

class SecurityResilienceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void clientIpResolverShouldPickRightmostNonBlankForwardedIpWhenTrusted() {
        SecurityProperties props = buildSecurityProperties(true);
        ClientIpResolver resolver = new ClientIpResolver(props);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", "198.51.100.10, 203.0.113.55, ");

        assertThat(resolver.resolve(request)).isEqualTo("203.0.113.55");
    }

    @Test
    void jwtFilterShouldFailClosedWithRfc7807503WhenRedisThrowsDataAccessException() throws Exception {
        AccessTokenPort accessTokenPort = mock(AccessTokenPort.class);
        TokenBlacklistPort blacklistPort = mock(TokenBlacklistPort.class);
        FilterChain chain = mock(FilterChain.class);

        UUID userId = UUID.randomUUID();
        Instant now = Instant.now();
        when(accessTokenPort.parseAndVerify("valid-jwt")).thenReturn(Optional.of(
                new AccessTokenPort.VerifiedAccessToken(userId, "user@fitraa.test", "jti-123", now, now.plusSeconds(900))
        ));
        when(blacklistPort.isAccessTokenBlacklisted("jti-123"))
                .thenThrow(new QueryTimeoutException("Redis connection timed out"));

        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(accessTokenPort, blacklistPort, objectMapper);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/me");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer valid-jwt");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        verifyNoInteractions(chain);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        JsonNode body = objectMapper.readTree(response.getContentAsByteArray());
        assertThat(body.get("status").asInt()).isEqualTo(503);
        assertThat(body.get("type").asText()).isEqualTo("https://fitraa.app/errors/service-unavailable");
    }

    @Test
    void authRateLimitFilterShouldFailOpenCleanlyWhenRedisThrowsDataAccessException() throws Exception {
        RateLimiterPort rateLimiter = mock(RateLimiterPort.class);
        FilterChain chain = mock(FilterChain.class);
        when(rateLimiter.checkAndConsume(anyString(), anyInt(), any()))
                .thenThrow(new QueryTimeoutException("Redis unavailable"));

        SecurityProperties props = buildSecurityProperties(false);
        AuthRateLimitFilter filter = new AuthRateLimitFilter(
                rateLimiter,
                props,
                new ClientIpResolver(props),
                objectMapper
        );

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        request.setRemoteAddr("127.0.0.1");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertThat(response.getStatus()).isEqualTo(200);
    }

    private SecurityProperties buildSecurityProperties(boolean trustProxy) {
        return new SecurityProperties(
                new SecurityProperties.Jwt("01234567890123456789012345678901", "fitraa-api", 15, 30),
                new SecurityProperties.Cookie("fitraa_refresh_token", "/api/v1/auth", false, "Strict"),
                new SecurityProperties.Argon2(16, 32, 1, 19456, 2),
                new SecurityProperties.RateLimit(true, trustProxy, 10, 60, 5, 60, 30, 60, 60, 60)
        );
    }
}
