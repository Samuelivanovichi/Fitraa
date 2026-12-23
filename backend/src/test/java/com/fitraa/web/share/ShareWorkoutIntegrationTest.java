package com.fitraa.web.share;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitraa.infrastructure.persistence.entity.ExerciseJpaEntity;
import com.fitraa.infrastructure.persistence.repository.ExerciseJpaRepository;
import com.fitraa.infrastructure.persistence.repository.UserJpaRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "fitraa.security.rate-limit.enabled=false",
        "fitraa.ingestion.run-on-startup=false"
})
class ShareWorkoutIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserJpaRepository userJpaRepository;

    @Autowired
    private ExerciseJpaRepository exerciseJpaRepository;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private final List<UUID> createdUserIds = new ArrayList<>();
    private final List<UUID> createdExerciseIds = new ArrayList<>();

    private UUID benchExerciseId;
    private UUID rowExerciseId;

    @BeforeEach
    void seedExercises() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        benchExerciseId = createExercise("share-bench-" + suffix, "Barbell Bench Press", "Supino Reto com Barra", "Press de Banca Plano con Barra", "chest", "pectorals", "barbell");
        rowExerciseId = createExercise("share-row-" + suffix, "Cable Seated Row", "Remada Baixa Sentada na Polia", "Remo Sentado en Polea Baja", "back", "upper back", "cable");
    }

    @AfterEach
    void cleanup() {
        for (UUID userId : createdUserIds) {
            userJpaRepository.deleteById(userId);
            redisTemplate.delete("fitraa:auth:revoked-before:" + userId);
        }
        userJpaRepository.flush();
        createdUserIds.clear();

        for (UUID exerciseId : createdExerciseIds) {
            exerciseJpaRepository.deleteById(exerciseId);
        }
        exerciseJpaRepository.flush();
        createdExerciseIds.clear();

        Set<String> blacklistKeys = redisTemplate.keys("fitraa:auth:blacklist:*");
        if (blacklistKeys != null && !blacklistKeys.isEmpty()) {
            redisTemplate.delete(blacklistKeys);
        }
    }

    @Test
    void shouldShareWorkoutPubliclyWithoutLeakingPrivateDataAndImportIndependentCopyForUserB() throws Exception {
        UserSession userA = registerUser("share-creator", "CreatorPass#2026", "Marina Silva");
        UserSession userB = registerUser("share-importer", "ImporterPass#2026", "Lucas Pereira");

        // 1. User A creates a split with a workout item
        MvcResult splitRes = mockMvc.perform(post("/api/v1/splits")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Upper Lower Pro Marina",
                                  "description": "Hipertrofia biomecânica 4x",
                                  "splitType": "UPPER_LOWER",
                                  "daysPerWeek": 4,
                                  "activate": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode splitA = objectMapper.readTree(splitRes.getResponse().getContentAsString());
        UUID splitAId = UUID.fromString(splitA.get("id").asText());
        UUID day1AId = UUID.fromString(splitA.get("days").get(0).get("id").asText());

        mockMvc.perform(post("/api/v1/splits/{splitId}/days/{dayId}/items", splitAId, day1AId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "exerciseId": "%s",
                                  "setMode": "STANDARD",
                                  "trainingTechnique": "LENGTHENED_PARTIALS",
                                  "cadence": "3-1-1-0",
                                  "setsCount": 4,
                                  "repsTarget": "8-10",
                                  "restSeconds": 120,
                                  "targetWeight": 80.00,
                                  "notes": "Foco na fase alongada"
                                }
                                """.formatted(benchExerciseId)))
                .andExpect(status().isCreated());

        // 2. User B cannot share User A's split -> 403 Forbidden
        mockMvc.perform(post("/api/v1/splits/{splitId}/share", splitAId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        // 3. User A shares split -> 201 Created with FIT-XXXX-XXXX code
        MvcResult shareRes = mockMvc.perform(post("/api/v1/splits/{splitId}/share", splitAId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.creatorDisplayName").value("Marina Silva"))
                .andExpect(jsonPath("$.splitName").value("Upper Lower Pro Marina"))
                .andExpect(jsonPath("$.importCount").value(0))
                .andExpect(jsonPath("$.days.length()").value(7))
                .andExpect(jsonPath("$.days[0].items.length()").value(1))
                .andExpect(jsonPath("$.days[0].items[0].exercise.nameEs").value("Press de Banca Plano con Barra"))
                .andReturn();

        String shareCode = objectMapper.readTree(shareRes.getResponse().getContentAsString()).get("shareCode").asText();
        assertThat(shareCode).matches("^FIT-[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]{4}-[ABCDEFGHJKLMNPQRSTUVWXYZ23456789]{4}$");

        // 4. Anonymous public GET /api/v1/shares/{code} (even lowercase!) returns 200 without leaking creator email or userId
        MvcResult publicGetRes = mockMvc.perform(get("/api/v1/shares/{code}", shareCode.toLowerCase(Locale.ROOT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shareCode").value(shareCode))
                .andExpect(jsonPath("$.creatorDisplayName").value("Marina Silva"))
                .andExpect(jsonPath("$.splitName").value("Upper Lower Pro Marina"))
                .andExpect(jsonPath("$.days[0].items[0].trainingTechnique").value("LENGTHENED_PARTIALS"))
                .andExpect(jsonPath("$.days[0].items[0].exercise.namePt").value("Supino Reto com Barra"))
                .andExpect(jsonPath("$.days[0].items[0].exercise.nameEn").value("Barbell Bench Press"))
                .andExpect(jsonPath("$.days[0].items[0].exercise.nameEs").value("Press de Banca Plano con Barra"))
                .andReturn();

        String publicBody = publicGetRes.getResponse().getContentAsString();
        assertThat(publicBody).doesNotContain(userA.email());
        assertThat(publicBody).doesNotContain(userA.userId().toString());
        assertThat(publicBody).doesNotContain("creatorUserId");

        // 5. GET /api/v1/shares/mine requires authentication (401 anonymously, 200 for User A)
        mockMvc.perform(get("/api/v1/shares/mine"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/shares/mine")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].shareCode").value(shareCode));

        // 6. User B imports via POST /api/v1/shares/{code}/import -> 201 Created independent copy
        MvcResult importRes = mockMvc.perform(post("/api/v1/shares/{code}/import", shareCode)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customName": "Cópia do Lucas",
                                  "activate": true,
                                  "calendarYear": 2026
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Cópia do Lucas"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.days.length()").value(7))
                .andExpect(jsonPath("$.days[0].items.length()").value(1))
                .andExpect(jsonPath("$.days[0].items[0].trainingTechnique").value("LENGTHENED_PARTIALS"))
                .andReturn();

        JsonNode importedSplit = objectMapper.readTree(importRes.getResponse().getContentAsString());
        UUID splitBId = UUID.fromString(importedSplit.get("id").asText());
        UUID day1BId = UUID.fromString(importedSplit.get("days").get(0).get("id").asText());
        assertThat(splitBId).isNotEqualTo(splitAId);

        // 7. User B edits their imported copy -> User A's original split MUST remain completely unchanged!
        mockMvc.perform(post("/api/v1/splits/{splitId}/days/{dayId}/items", splitBId, day1BId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "exerciseId": "%s",
                                  "setMode": "STANDARD",
                                  "setsCount": 3,
                                  "repsTarget": "12",
                                  "restSeconds": 75
                                }
                                """.formatted(rowExerciseId)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/splits/{splitId}", splitAId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Upper Lower Pro Marina"))
                .andExpect(jsonPath("$.days[0].items.length()").value(1));

        // 8. importCount incremented to 1 on public view
        mockMvc.perform(get("/api/v1/shares/{code}", shareCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importCount").value(1));

        // 9. Non-existent share code returns 404 RFC 7807
        mockMvc.perform(get("/api/v1/shares/FIT-XXXX-9999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void shouldUpdateUserLanguageAndServeLocalizedCatalogsAndQuestionnaire() throws Exception {
        UserSession user = registerUser("i18n-user", "LangPass#2026", "Elena Gomez");

        // Default language is pt-BR
        mockMvc.perform(get("/api/v1/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.language").value("pt-BR"));

        // Update language to es
        mockMvc.perform(put("/api/v1/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "language": "es"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.language").value("es"));

        // Invalid language rejected with 400
        mockMvc.perform(put("/api/v1/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "language": "fr-FR"
                                }
                                """))
                .andExpect(status().isBadRequest());

        // Localized catalogs & questionnaire
        mockMvc.perform(get("/api/v1/catalog/techniques")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(28))
                .andExpect(jsonPath("$[0].namePt").value("Straight Sets"));

        mockMvc.perform(get("/api/v1/catalog/splits")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .param("lang", "es"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(14))
                .andExpect(jsonPath("$[0].namePt").value("Cuerpo Completo (Full Body)"));

        mockMvc.perform(get("/api/v1/ai-local/questionnaire")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .param("mode", "LONG")
                        .param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(30))
                .andExpect(jsonPath("$[0].id").value("q_goal"))
                .andExpect(jsonPath("$[0].category").value("Goal"));
    }

    private UUID createExercise(
            String externalId,
            String nameEn,
            String namePt,
            String nameEs,
            String bodyPart,
            String targetMuscle,
            String equipment
    ) {
        Instant now = Instant.now();
        UUID id = UUID.randomUUID();
        ExerciseJpaEntity entity = new ExerciseJpaEntity();
        entity.setId(id);
        entity.setExternalId(externalId);
        entity.setNameEn(nameEn);
        entity.setNamePt(namePt);
        entity.setNameEs(nameEs);
        entity.setBodyPart(bodyPart);
        entity.setTargetMuscle(targetMuscle);
        entity.setSecondaryMuscles(List.of("triceps"));
        entity.setEquipment(equipment);
        entity.setInstructionsPt(List.of("Passo 1 PT", "Passo 2 PT", "Passo 3 PT", "Passo 4 PT"));
        entity.setInstructionsEn(List.of("Step 1 EN", "Step 2 EN"));
        entity.setInstructionsEs(List.of("Paso 1 ES", "Paso 2 ES", "Paso 3 ES", "Paso 4 ES"));
        entity.setExplanationPt("Explicação PT");
        entity.setExplanationEn("Explanation EN");
        entity.setExplanationEs("Explicación ES");
        entity.setPurposePt("Objetivo PT");
        entity.setPurposeEn("Purpose EN");
        entity.setPurposeEs("Objetivo ES");
        entity.setMediaObjectKey("exercises/" + externalId + ".gif");
        entity.setMediaContentType("image/gif");
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        exerciseJpaRepository.saveAndFlush(entity);
        createdExerciseIds.add(id);
        return id;
    }

    private UserSession registerUser(String prefix, String password, String fullName) throws Exception {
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
        return new UserSession(userId, email, body.get("accessToken").asText());
    }

    private record UserSession(UUID userId, String email, String accessToken) {
    }
}
