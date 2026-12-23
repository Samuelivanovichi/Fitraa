package com.fitraa.web.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitraa.infrastructure.persistence.entity.RefreshTokenJpaEntity;
import com.fitraa.infrastructure.persistence.entity.UserJpaEntity;
import com.fitraa.infrastructure.persistence.repository.RefreshTokenJpaRepository;
import com.fitraa.infrastructure.persistence.repository.UserJpaRepository;
import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "fitraa.security.rate-limit.enabled=false"
})
class AuthAndSecurityIntegrationTest {

    private static final String REFRESH_COOKIE_NAME = "fitraa_refresh_token";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserJpaRepository userJpaRepository;

    @Autowired
    private RefreshTokenJpaRepository refreshTokenJpaRepository;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private final List<UUID> createdUserIds = new ArrayList<>();

    @AfterEach
    void cleanup() {
        for (UUID userId : createdUserIds) {
            userJpaRepository.deleteById(userId);
            redisTemplate.delete("fitraa:auth:revoked-before:" + userId);
        }
        createdUserIds.clear();

        Set<String> blacklistKeys = redisTemplate.keys("fitraa:auth:blacklist:*");
        if (blacklistKeys != null && !blacklistKeys.isEmpty()) {
            redisTemplate.delete(blacklistKeys);
        }
    }

    @Test
    void shouldRegisterWithArgon2idHashAndSecureHttpOnlyStrictCookie() throws Exception {
        String email = uniqueEmail("argon2");
        String rawPassword = "StrongPassword#2026";

        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "  %s  ",
                                  "password": "%s",
                                  "fullName": "  Ana Silva  "
                                }
                                """.formatted(email.toUpperCase(), rawPassword)))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresInSeconds").value(900))
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.fullName").value("Ana Silva"))
                .andExpect(jsonPath("$.user.weightUnit").value("KG"))
                .andExpect(jsonPath("$.user.soundEnabled").value(true))
                .andExpect(jsonPath("$.user.soundProfile").value("TACTICAL_BEEP"))
                .andExpect(jsonPath("$.user.accentColor").value("CRIMSON"))
                .andExpect(jsonPath("$.user.themeMode").value("DARK"))
                .andExpect(jsonPath("$.user.themePreset").value("DEFAULT"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                .andExpect(header().string("Permissions-Policy", "camera=(), microphone=(), geolocation=()"))
                .andExpect(header().string("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        UUID userId = UUID.fromString(body.get("user").get("id").asText());
        createdUserIds.add(userId);

        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertThat(setCookie).isNotNull();
        assertThat(setCookie).contains(REFRESH_COOKIE_NAME + "=");
        assertThat(setCookie).contains("HttpOnly");
        assertThat(setCookie).contains("SameSite=Strict");
        assertThat(setCookie).contains("Path=/api/v1/auth");

        // Verify Argon2id hash in PostgreSQL
        UserJpaEntity persistedUser = userJpaRepository.findById(userId).orElseThrow();
        assertThat(persistedUser.getPasswordHash()).startsWith("$argon2id$");
        assertThat(persistedUser.getPasswordHash()).doesNotContain(rawPassword);

        // Verify refresh token is stored as SHA-256 hex digest, never plaintext
        String rawCookieValue = extractCookieValue(setCookie, REFRESH_COOKIE_NAME);
        List<RefreshTokenJpaEntity> tokens = refreshTokenJpaRepository.findAll().stream()
                .filter(rt -> rt.getUserId().equals(userId))
                .toList();
        assertThat(tokens).hasSize(1);
        assertThat(tokens.get(0).getTokenHash()).hasSize(64);
        assertThat(tokens.get(0).getTokenHash()).isNotEqualTo(rawCookieValue);

        // Duplicate registration (different casing) returns 409 RFC 7807
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "%s",
                                  "fullName": "Outra Ana"
                                }
                                """.formatted(email.toUpperCase(), rawPassword)))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://fitraa.app/errors/resource-conflict"));
    }

    @Test
    void shouldRotateRefreshTokenAndRevokeEntireFamilyOnReuseAttack() throws Exception {
        RegisteredSession session = registerUser("rotation", "RotationPass#2026", "Carlos Souza");
        String refreshToken1 = session.refreshToken();

        // 1. Legitimate refresh rotates refreshToken1 -> refreshToken2
        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie(REFRESH_COOKIE_NAME, refreshToken1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.id").value(session.userId().toString()))
                .andReturn();

        JsonNode refreshedBody = objectMapper.readTree(refreshResult.getResponse().getContentAsString());
        String accessToken2 = refreshedBody.get("accessToken").asText();
        String refreshToken2 = extractCookieValue(
                refreshResult.getResponse().getHeader(HttpHeaders.SET_COOKIE),
                REFRESH_COOKIE_NAME
        );
        assertThat(refreshToken2).isNotEqualTo(refreshToken1);

        // Confirm accessToken2 currently works
        mockMvc.perform(get("/api/v1/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken2))
                .andExpect(status().isOk());

        // 2. Attack simulation: replay old refreshToken1
        MvcResult reuseResult = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie(REFRESH_COOKIE_NAME, refreshToken1)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn();

        assertThat(reuseResult.getResponse().getHeader(HttpHeaders.SET_COOKIE)).contains("Max-Age=0");

        // 3. The entire family must now be revoked in PostgreSQL: refreshToken2 MUST FAIL
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie(REFRESH_COOKIE_NAME, refreshToken2)))
                .andExpect(status().isUnauthorized());

        // 4. Previously issued accessToken2 must ALSO be rejected via Redis revoked-before marker
        mockMvc.perform(get("/api/v1/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken2))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldBlacklistAccessTokenInRedisAndRevokeRefreshTokenOnLogout() throws Exception {
        RegisteredSession session = registerUser("logout", "LogoutPass#2026", "Marina Costa");

        // Access token works before logout
        mockMvc.perform(get("/api/v1/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken()))
                .andExpect(status().isOk());

        // Logout revokes both refresh token (Postgres + Redis) and access token jti (Redis)
        MvcResult logoutResult = mockMvc.perform(post("/api/v1/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken())
                        .cookie(new Cookie(REFRESH_COOKIE_NAME, session.refreshToken())))
                .andExpect(status().isNoContent())
                .andReturn();

        assertThat(logoutResult.getResponse().getHeader(HttpHeaders.SET_COOKIE)).contains("Max-Age=0");

        // Access token is immediately rejected even though 15 min have not elapsed
        mockMvc.perform(get("/api/v1/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        // Refresh token is also rejected
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie(REFRESH_COOKIE_NAME, session.refreshToken())))
                .andExpect(status().isUnauthorized());

        // Malformed Bearer token is rejected with 401 RFC 7807
        mockMvc.perform(get("/api/v1/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer malformed.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void shouldStrictlyIsolateUserAAndUserBDataAndSessions() throws Exception {
        RegisteredSession userA = registerUser("user-a", "UserAPassword#2026", "Usuário A");
        RegisteredSession userB = registerUser("user-b", "UserBPassword#2026", "Usuário B");

        // User A updates biometric profile
        mockMvc.perform(put("/api/v1/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Usuário A Atualizado",
                                  "weightKg": 84.50,
                                  "heightCm": 181.00,
                                  "age": 31,
                                  "sex": "MALE",
                                  "fitnessLevel": "ADVANCED",
                                  "sessionDurationMinutes": 60,
                                  "weightUnit": "KG",
                                  "soundEnabled": true,
                                  "soundProfile": "ZEN_GONG",
                                  "accentColor": "TEAL",
                                  "themeMode": "LIGHT",
                                  "themePreset": "EMERALD_REALM"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userA.userId().toString()))
                .andExpect(jsonPath("$.weightKg").value(84.5))
                .andExpect(jsonPath("$.fitnessLevel").value("ADVANCED"))
                .andExpect(jsonPath("$.soundProfile").value("ZEN_GONG"))
                .andExpect(jsonPath("$.accentColor").value("TEAL"))
                .andExpect(jsonPath("$.themeMode").value("LIGHT"))
                .andExpect(jsonPath("$.themePreset").value("EMERALD_REALM"));

        // User B updates own biometric profile
        mockMvc.perform(put("/api/v1/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Usuário B Atualizado",
                                  "weightKg": 59.20,
                                  "heightCm": 164.00,
                                  "age": 26,
                                  "sex": "FEMALE",
                                  "fitnessLevel": "BEGINNER",
                                  "sessionDurationMinutes": 45,
                                  "weightUnit": "LB",
                                  "soundEnabled": false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userB.userId().toString()))
                .andExpect(jsonPath("$.weightUnit").value("LB"))
                .andExpect(jsonPath("$.soundEnabled").value(false));

        // User B tries to inject User A's userId into PUT /api/v1/me payload -> rejected (400)
        mockMvc.perform(put("/api/v1/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userId": "%s",
                                  "weightKg": 120.00
                                }
                                """.formatted(userA.userId())))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        // User A's profile remains completely intact and isolated from User B
        mockMvc.perform(get("/api/v1/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userA.userId().toString()))
                .andExpect(jsonPath("$.email").value(userA.email()))
                .andExpect(jsonPath("$.fullName").value("Usuário A Atualizado"))
                .andExpect(jsonPath("$.weightKg").value(84.5))
                .andExpect(jsonPath("$.heightCm").value(181.0))
                .andExpect(jsonPath("$.age").value(31))
                .andExpect(jsonPath("$.sex").value("MALE"))
                .andExpect(jsonPath("$.fitnessLevel").value("ADVANCED"))
                .andExpect(jsonPath("$.sessionDurationMinutes").value(60))
                .andExpect(jsonPath("$.weightUnit").value("KG"))
                .andExpect(jsonPath("$.soundEnabled").value(true));

        // User B only sees User B's data
        mockMvc.perform(get("/api/v1/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userB.userId().toString()))
                .andExpect(jsonPath("$.email").value(userB.email()))
                .andExpect(jsonPath("$.fullName").value("Usuário B Atualizado"))
                .andExpect(jsonPath("$.weightKg").value(59.2));

        // Direct DB verification that User A was not modified by User B
        UserJpaEntity persistedA = userJpaRepository.findById(userA.userId()).orElseThrow();
        assertThat(persistedA.getWeightKg()).isEqualByComparingTo(new BigDecimal("84.50"));

        // Logging out User B does NOT affect User A's active session
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken())
                        .cookie(new Cookie(REFRESH_COOKIE_NAME, userB.refreshToken())))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userA.userId().toString()));
    }

    @Test
    void shouldRejectInvalidLoginCredentialsAndInvalidProfilePayload() throws Exception {
        RegisteredSession session = registerUser("login-check", "ValidPass#2026", "Lucas Lima");

        // Wrong password
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "WrongPassword#2026"
                                }
                                """.formatted(session.email())))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        // Non-existent email
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "missing-%s@fitraa.test",
                                  "password": "WrongPassword#2026"
                                }
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        // Valid login succeeds
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "ValidPass#2026"
                                }
                                """.formatted(session.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.id").value(session.userId().toString()));

        // Out-of-range biometric validation returns 400 with field errors
        mockMvc.perform(put("/api/v1/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "weightKg": 10.00,
                                  "heightCm": 50.00,
                                  "age": 9,
                                  "sessionDurationMinutes": 5
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.weightKg").exists())
                .andExpect(jsonPath("$.errors.heightCm").exists())
                .andExpect(jsonPath("$.errors.age").exists())
                .andExpect(jsonPath("$.errors.sessionDurationMinutes").exists());
    }

    private RegisteredSession registerUser(String prefix, String password, String fullName) throws Exception {
        String email = uniqueEmail(prefix);
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "%s",
                                  "fullName": "%s"
                                }
                                """.formatted(email, password, fullName)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        UUID userId = UUID.fromString(body.get("user").get("id").asText());
        createdUserIds.add(userId);

        String accessToken = body.get("accessToken").asText();
        String refreshToken = extractCookieValue(
                result.getResponse().getHeader(HttpHeaders.SET_COOKIE),
                REFRESH_COOKIE_NAME
        );
        return new RegisteredSession(userId, email, accessToken, refreshToken);
    }

    private String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@fitraa.test";
    }

    private String extractCookieValue(String setCookieHeader, String cookieName) {
        assertThat(setCookieHeader).isNotNull();
        for (String part : setCookieHeader.split(";")) {
            String trimmed = part.trim();
            if (trimmed.startsWith(cookieName + "=")) {
                return trimmed.substring((cookieName + "=").length());
            }
        }
        throw new AssertionError("Cookie '" + cookieName + "' not found in Set-Cookie: " + setCookieHeader);
    }

    private record RegisteredSession(UUID userId, String email, String accessToken, String refreshToken) {
    }
}
