package com.fitraa.web.v5;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitraa.application.auth.port.EmailSenderPort;
import com.fitraa.application.auth.port.RefreshTokenGeneratorPort;
import com.fitraa.infrastructure.persistence.entity.ExerciseJpaEntity;
import com.fitraa.infrastructure.persistence.entity.PasswordResetTokenJpaEntity;
import com.fitraa.infrastructure.persistence.repository.ExerciseJpaRepository;
import com.fitraa.infrastructure.persistence.repository.PasswordResetTokenJpaRepository;
import com.fitraa.infrastructure.persistence.repository.UserJpaRepository;
import jakarta.servlet.http.Cookie;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "fitraa.security.rate-limit.enabled=false",
        "fitraa.ingestion.run-on-startup=false"
})
class BackendV5FeaturesIntegrationTest {

    private static final String REFRESH_COOKIE_NAME = "fitraa_refresh_token";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserJpaRepository userJpaRepository;

    @Autowired
    private PasswordResetTokenJpaRepository passwordResetTokenJpaRepository;

    @Autowired
    private RefreshTokenGeneratorPort tokenGenerator;

    @Autowired
    private ExerciseJpaRepository exerciseJpaRepository;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @MockitoSpyBean
    private EmailSenderPort emailSenderPort;

    private final List<UUID> createdUserIds = new ArrayList<>();
    private final List<UUID> createdExerciseIds = new ArrayList<>();

    @AfterEach
    void cleanup() {
        for (UUID userId : createdUserIds) {
            userJpaRepository.deleteById(userId);
            redisTemplate.delete("fitraa:auth:revoked-before:" + userId);
        }
        userJpaRepository.flush();
        createdUserIds.clear();

        for (UUID exId : createdExerciseIds) {
            exerciseJpaRepository.deleteById(exId);
        }
        exerciseJpaRepository.flush();
        createdExerciseIds.clear();

        Set<String> blacklistKeys = redisTemplate.keys("fitraa:auth:blacklist:*");
        if (blacklistKeys != null && !blacklistKeys.isEmpty()) {
            redisTemplate.delete(blacklistKeys);
        }
    }

    @Test
    void shouldCompletePasswordResetFlowRevokeOldSessionsAndRejectReusedOrExpiredTokens() throws Exception {
        RegisteredSession session = registerUser("reset-v5", "InitialPass#2026", "Rafael Reset");

        // 1. Non-existent email returns identical 200 OK (anti-enumeration)
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "nobody-%s@fitraa.test" }
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").isNotEmpty());

        // 2. Existing email triggers token generation & EmailSenderPort dispatch
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s" }
                                """.formatted(session.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").isNotEmpty());

        ArgumentCaptor<String> tokenCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailSenderPort, atLeastOnce()).sendPasswordResetEmail(
                org.mockito.ArgumentMatchers.eq(session.email()),
                any(),
                tokenCaptor.capture(),
                any()
        );
        String rawResetToken = tokenCaptor.getValue();
        assertThat(rawResetToken).isNotBlank();

        // 3. Reset password succeeds
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "%s",
                                  "newPassword": "BrandNewPassword#2026"
                                }
                                """.formatted(rawResetToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").isNotEmpty());

        // 4. Old refresh token & old access token are immediately revoked!
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie(REFRESH_COOKIE_NAME, session.refreshToken())))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken()))
                .andExpect(status().isUnauthorized());

        // 5. Old password fails, new password succeeds
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "InitialPass#2026"
                                }
                                """.formatted(session.email())))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "BrandNewPassword#2026"
                                }
                                """.formatted(session.email())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());

        // 6. Reusing the already-used reset token is rejected (400)
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "%s",
                                  "newPassword": "AnotherPassword#2026"
                                }
                                """.formatted(rawResetToken)))
                .andExpect(status().isBadRequest());

        // 7. Expired reset token is rejected (400)
        String expiredRawToken = tokenGenerator.generateOpaqueToken();
        PasswordResetTokenJpaEntity expiredEntity = new PasswordResetTokenJpaEntity();
        expiredEntity.setId(UUID.randomUUID());
        expiredEntity.setUserId(session.userId());
        expiredEntity.setTokenHash(tokenGenerator.hashToken(expiredRawToken));
        expiredEntity.setCreatedAt(Instant.now().minusSeconds(3600));
        expiredEntity.setExpiresAt(Instant.now().minusSeconds(60));
        passwordResetTokenJpaRepository.saveAndFlush(expiredEntity);

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "%s",
                                  "newPassword": "ExpiredAttempt#2026"
                                }
                                """.formatted(expiredRawToken)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldChangePasswordAndLogoutAllDevicesCleanly() throws Exception {
        RegisteredSession session = registerUser("changepw-v5", "CurrentPass#2026", "Julia Senha");

        // Wrong current password rejected with 401
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "WrongCurrent#2026",
                                  "newPassword": "UpdatedPass#2026"
                                }
                                """))
                .andExpect(status().isUnauthorized());

        // Valid change password succeeds and revokes prior tokens
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "CurrentPass#2026",
                                  "newPassword": "UpdatedPass#2026"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie(REFRESH_COOKIE_NAME, session.refreshToken())))
                .andExpect(status().isUnauthorized());

        // Login with new password -> then test logout-all
        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "UpdatedPass#2026"
                                }
                                """.formatted(session.email())))
                .andExpect(status().isOk())
                .andReturn();

        String newAccessToken = objectMapper.readTree(loginRes.getResponse().getContentAsString()).get("accessToken").asText();
        String newRefreshToken = extractCookieValue(loginRes.getResponse().getHeader(HttpHeaders.SET_COOKIE), REFRESH_COOKIE_NAME);

        mockMvc.perform(post("/api/v1/auth/logout-all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + newAccessToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie(REFRESH_COOKIE_NAME, newRefreshToken)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldValidateAvatarMagicBytesUploadStreamAndDeleteAvatar() throws Exception {
        RegisteredSession session = registerUser("avatar-v5", "AvatarPass#2026", "Camila Avatar");

        // 1. Fake .jpg with plain text bytes -> rejected with 400
        MockMultipartFile fakeJpg = new MockMultipartFile(
                "file",
                "evil.jpg",
                "image/jpeg",
                "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/v1/me/avatar")
                        .file(fakeJpg)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken()))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        // 2. Real PNG image -> accepted, re-encoded, uploaded, and streamable via /api/v1/media/avatars/**
        byte[] realPngBytes = createTestImageBytes("png");
        MockMultipartFile realPng = new MockMultipartFile("file", "profile.png", "image/png", realPngBytes);

        MvcResult uploadRes = mockMvc.perform(multipart("/api/v1/me/avatar")
                        .file(realPng)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl").value(
                        org.hamcrest.Matchers.startsWith("/media/avatars/" + session.userId() + "/")
                ))
                .andReturn();

        String avatarUrl = objectMapper.readTree(uploadRes.getResponse().getContentAsString()).get("avatarUrl").asText();
        String filename = avatarUrl.substring(avatarUrl.lastIndexOf('/') + 1);
        assertThat(filename).endsWith(".png");

        mockMvc.perform(get("/api/v1/media/avatars/{userId}/{filename}", session.userId(), filename))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.IMAGE_PNG))
                .andExpect(header().string("Cross-Origin-Resource-Policy", "cross-origin"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, org.hamcrest.Matchers.containsString("max-age=86400")));

        // 3. Real JPEG replaces previous avatar cleanly
        byte[] realJpgBytes = createTestImageBytes("jpg");
        MockMultipartFile realJpg = new MockMultipartFile("file", "photo.jpg", "image/jpeg", realJpgBytes);

        MvcResult jpgRes = mockMvc.perform(multipart("/api/v1/me/avatar")
                        .file(realJpg)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl").value(org.hamcrest.Matchers.endsWith(".jpg")))
                .andReturn();
        assertThat(objectMapper.readTree(jpgRes.getResponse().getContentAsString()).get("avatarUrl").asText())
                .isNotEqualTo(avatarUrl);

        // 4. DELETE /api/v1/me/avatar clears avatarUrl
        mockMvc.perform(delete("/api/v1/me/avatar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatarUrl").doesNotExist());
    }

    @Test
    void shouldReturnMonthlyAndDailyConsistencyStravaWorkoutSummariesAndUserDataExport() throws Exception {
        RegisteredSession session = registerUser("v5-progress", "ProgressV5#2026", "Diego Consistência");

        // Seed 1 exercise
        UUID benchId = seedExercise("v5-bench-" + UUID.randomUUID().toString().substring(0, 8));

        // Create active 7-day split
        MvcResult splitRes = mockMvc.perform(post("/api/v1/splits")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Rotina V5 Consistência",
                                  "splitType": "CUSTOM",
                                  "daysPerWeek": 7,
                                  "activate": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode splitJson = objectMapper.readTree(splitRes.getResponse().getContentAsString());
        UUID splitId = UUID.fromString(splitJson.get("id").asText());

        // Add bench exercise to today's day of week
        LocalDate today = LocalDate.now();
        int dow = today.getDayOfWeek().getValue();
        UUID todaySplitDayId = null;
        for (JsonNode d : splitJson.get("days")) {
            if (d.get("dayOfWeek").asInt() == dow) {
                todaySplitDayId = UUID.fromString(d.get("id").asText());
                break;
            }
        }
        assertThat(todaySplitDayId).isNotNull();

        MvcResult itemRes = mockMvc.perform(post("/api/v1/splits/{splitId}/days/{dayId}/items", splitId, todaySplitDayId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "exerciseId": "%s",
                                  "setMode": "STANDARD",
                                  "setsCount": 3,
                                  "repsTarget": "8-10",
                                  "restSeconds": 90
                                }
                                """.formatted(benchId)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID workoutItemId = UUID.fromString(objectMapper.readTree(itemRes.getResponse().getContentAsString()).get("id").asText());

        // Get today's workout, record 2 sets, complete workout -> verify Strava share summary fields!
        MvcResult todayRes = mockMvc.perform(get("/api/v1/workouts/by-date")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken())
                        .param("date", today.toString()))
                .andExpect(status().isOk())
                .andReturn();
        UUID logId = UUID.fromString(objectMapper.readTree(todayRes.getResponse().getContentAsString()).get("logId").asText());

        mockMvc.perform(post("/api/v1/workouts/logs/{logId}/sets", logId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "workoutItemId": "%s",
                                  "exerciseId": "%s",
                                  "setNumber": 1,
                                  "setMode": "STANDARD",
                                  "weightUsed": 80.0,
                                  "repsCompleted": 10
                                }
                                """.formatted(workoutItemId, benchId)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/workouts/logs/{logId}/sets", logId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "workoutItemId": "%s",
                                  "exerciseId": "%s",
                                  "setNumber": 2,
                                  "setMode": "STANDARD",
                                  "weightUsed": 85.0,
                                  "repsCompleted": 8
                                }
                                """.formatted(workoutItemId, benchId)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/workouts/logs/{logId}/complete", logId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "durationSeconds": 2700 }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedAt").isNotEmpty())
                .andExpect(jsonPath("$.durationMinutes").value(45))
                .andExpect(jsonPath("$.currentStreakDays").value(1))
                .andExpect(jsonPath("$.itemSummaries.length()").value(1))
                .andExpect(jsonPath("$.itemSummaries[0].loggedSetsCount").value(2))
                .andExpect(jsonPath("$.itemSummaries[0].maxWeightUsed").value(85.0))
                .andExpect(jsonPath("$.itemSummaries[0].totalRepsDone").value(18));

        // Verify GET /api/v1/progress/overview?year=...&month=...
        int year = today.getYear();
        int month = today.getMonthValue();
        int daysInMonth = YearMonth.of(year, month).lengthOfMonth();

        mockMvc.perform(get("/api/v1/progress/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken())
                        .param("year", String.valueOf(year))
                        .param("month", String.valueOf(month)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedYear").value(year))
                .andExpect(jsonPath("$.selectedMonth").value(month))
                .andExpect(jsonPath("$.monthlyConsistency.length()").value(12))
                .andExpect(jsonPath("$.dailyConsistency.length()").value(daysInMonth))
                .andExpect(jsonPath("$.dailyConsistency[" + (today.getDayOfMonth() - 1) + "].status").value("COMPLETED"))
                .andExpect(jsonPath("$.dailyConsistency[" + (today.getDayOfMonth() - 1) + "].setsCompleted").value(2))
                .andExpect(jsonPath("$.dailyConsistency[" + (today.getDayOfMonth() - 1) + "].durationMinutes").value(45));

        // Verify GET /api/v1/me/export
        mockMvc.perform(get("/api/v1/me/export")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exportedAt").isNotEmpty())
                .andExpect(jsonPath("$.profile.id").value(session.userId().toString()))
                .andExpect(jsonPath("$.splits.length()").value(1))
                .andExpect(jsonPath("$.trainingSummary.totalWorkoutsCompleted").value(1));
    }

    private byte[] createTestImageBytes(String format) throws Exception {
        BufferedImage img = new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, 32, 32);
        g.dispose();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, format, baos);
        return baos.toByteArray();
    }

    private UUID seedExercise(String externalId) {
        Instant now = Instant.now();
        ExerciseJpaEntity entity = new ExerciseJpaEntity();
        entity.setId(UUID.randomUUID());
        entity.setExternalId(externalId);
        entity.setNameEn("barbell bench press");
        entity.setNamePt("Supino Reto V5");
        entity.setNameEs("Press de Banca V5");
        entity.setBodyPart("chest");
        entity.setTargetMuscle("pectorals");
        entity.setSecondaryMuscles(List.of("triceps"));
        entity.setEquipment("barbell");
        entity.setInstructionsPt(List.of("Execute com postura firme."));
        entity.setInstructionsEn(List.of("Execute with firm posture."));
        entity.setInstructionsEs(List.of("Ejecuta con postura firme."));
        entity.setExplanationPt("Explicação V5.");
        entity.setExplanationEn("Explanation V5.");
        entity.setExplanationEs("Explicación V5.");
        entity.setPurposePt("Objetivo V5.");
        entity.setPurposeEn("Purpose V5.");
        entity.setPurposeEs("Objetivo V5.");
        entity.setMediaObjectKey("exercises/" + externalId + ".svg");
        entity.setMediaContentType("image/svg+xml");
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        ExerciseJpaEntity saved = exerciseJpaRepository.saveAndFlush(entity);
        createdExerciseIds.add(saved.getId());
        return saved.getId();
    }

    private RegisteredSession registerUser(String prefix, String password, String fullName) throws Exception {
        String email = prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@fitraa.test";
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
