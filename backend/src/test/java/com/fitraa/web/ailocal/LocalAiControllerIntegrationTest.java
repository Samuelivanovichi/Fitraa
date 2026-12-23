package com.fitraa.web.ailocal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fitraa.infrastructure.persistence.entity.ExerciseJpaEntity;
import com.fitraa.infrastructure.persistence.repository.ExerciseJpaRepository;
import com.fitraa.infrastructure.persistence.repository.UserJpaRepository;
import com.fitraa.infrastructure.persistence.repository.WorkoutSplitJpaRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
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
class LocalAiControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserJpaRepository userJpaRepository;

    @Autowired
    private ExerciseJpaRepository exerciseJpaRepository;

    @Autowired
    private WorkoutSplitJpaRepository workoutSplitJpaRepository;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private final List<UUID> createdUserIds = new ArrayList<>();
    private final List<UUID> createdExerciseIds = new ArrayList<>();

    @BeforeEach
    void ensureCatalogPopulated() {
        if (exerciseJpaRepository.count() == 0) {
            String suffix = UUID.randomUUID().toString().substring(0, 8);
            seedFallbackExercise("ai-chest-" + suffix, "lever chest press", "Supino Máquina", "chest", "pectorals", "leverage machine");
            seedFallbackExercise("ai-back-" + suffix, "cable seated row", "Remada Sentada", "back", "upper back", "cable");
            seedFallbackExercise("ai-quads-" + suffix, "sled 45 degrees leg press", "Leg Press 45", "upper legs", "quads", "sled machine");
            seedFallbackExercise("ai-hams-" + suffix, "lever lying leg curl", "Mesa Flexora", "upper legs", "hamstrings", "leverage machine");
            seedFallbackExercise("ai-shld-" + suffix, "dumbbell lateral raise", "Elevação Lateral", "shoulders", "delts", "dumbbell");
            seedFallbackExercise("ai-core-" + suffix, "plank", "Prancha", "waist", "abs", "body weight");
        }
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
    void shouldPreviewEnrichedPlanApplyDirectAndEditedPreviewAndUpdateCalendarAndProfile() throws Exception {
        UserSession user = registerUser("ai-local-athlete", "LocalAiPass#2026", "Camila Ferreira");

        // 0. Create a prior active split to confirm apply deactivates it cleanly
        MvcResult priorSplitRes = mockMvc.perform(post("/api/v1/splits")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Rotina Manual Anterior",
                                  "description": "Será substituída pelo plano da IA local",
                                  "splitType": "FULL_BODY",
                                  "daysPerWeek": 3,
                                  "activate": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.active").value(true))
                .andReturn();
        UUID priorSplitId = UUID.fromString(
                objectMapper.readTree(priorSplitRes.getResponse().getContentAsString()).get("id").asText()
        );

        // 1. POST /api/v1/ai-local/preview -> 200 OK with enriched ExerciseSnapshot & MinIO mediaUrl
        MvcResult previewRes = mockMvc.perform(post("/api/v1/ai-local/preview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "weightKg": 78.50,
                                  "heightCm": 178.00,
                                  "age": 31,
                                  "sex": "MALE",
                                  "fitnessLevel": "INTERMEDIATE",
                                  "sessionDurationMinutes": 60,
                                  "allowAdvancedSetModes": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.splitType").value("UPPER_LOWER"))
                .andExpect(jsonPath("$.daysPerWeek").value(4))
                .andExpect(jsonPath("$.rationale").isNotEmpty())
                .andExpect(jsonPath("$.days.length()").value(7))
                .andReturn();

        JsonNode previewJson = objectMapper.readTree(previewRes.getResponse().getContentAsString());
        assertThat(previewJson.get("estimatedSessionMinutes").asInt()).isLessThanOrEqualTo(60);

        JsonNode firstTrainingDay = previewJson.get("days").get(0);
        assertThat(firstTrainingDay.get("restDay").asBoolean()).isFalse();
        assertThat(firstTrainingDay.get("items").size()).isGreaterThan(0);

        JsonNode firstItem = firstTrainingDay.get("items").get(0);
        JsonNode exerciseSnapshot = firstItem.get("exercise");
        assertThat(exerciseSnapshot).isNotNull();
        assertThat(exerciseSnapshot.get("namePt").asText()).isNotBlank();
        assertThat(exerciseSnapshot.get("explanationPt").asText()).isNotBlank();
        assertThat(exerciseSnapshot.get("purposePt").asText()).isNotBlank();
        assertThat(exerciseSnapshot.get("instructionsPt").isArray()).isTrue();
        assertThat(exerciseSnapshot.get("mediaUrl").asText()).contains("/media/exercises/");

        // 2. POST /api/v1/ai-local/apply (DIRECT mode + syncProfile=true) -> 201 Created
        MvcResult directApplyRes = mockMvc.perform(post("/api/v1/ai-local/apply")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "weightKg": 85.00,
                                  "heightCm": 182.00,
                                  "age": 29,
                                  "sex": "MALE",
                                  "fitnessLevel": "ADVANCED",
                                  "sessionDurationMinutes": 75,
                                  "allowAdvancedSetModes": true,
                                  "calendarYear": 2026,
                                  "syncProfile": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.split.active").value(true))
                .andExpect(jsonPath("$.split.generatedByLocalAi").value(true))
                .andExpect(jsonPath("$.split.splitType").value("FIVE_DAYS"))
                .andExpect(jsonPath("$.split.daysPerWeek").value(5))
                .andExpect(jsonPath("$.split.aiRationale").isNotEmpty())
                .andExpect(jsonPath("$.calendar.year").value(2026))
                .andExpect(jsonPath("$.calendar.months.length()").value(12))
                .andReturn();

        JsonNode directJson = objectMapper.readTree(directApplyRes.getResponse().getContentAsString());
        UUID directSplitId = UUID.fromString(directJson.get("split").get("id").asText());
        assertThat(directSplitId).isNotEqualTo(priorSplitId);

        // Verify annual calendar covers all 365 days of 2026
        int directPlanned = directJson.get("calendar").get("totalPlanned").asInt();
        int directRest = directJson.get("calendar").get("totalRest").asInt();
        assertThat(directPlanned).isGreaterThan(200);
        assertThat(directRest).isGreaterThan(80);
        assertThat(directPlanned + directRest).isEqualTo(365);

        // Verify prior split was deactivated and only directSplitId is active in PostgreSQL
        assertThat(workoutSplitJpaRepository.findByUserIdAndActiveTrue(user.userId()))
                .isPresent()
                .get()
                .extracting("id")
                .isEqualTo(directSplitId);

        // Verify user profile biometrics were synced
        mockMvc.perform(get("/api/v1/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weightKg").value(85.0))
                .andExpect(jsonPath("$.heightCm").value(182.0))
                .andExpect(jsonPath("$.age").value(29))
                .andExpect(jsonPath("$.fitnessLevel").value("ADVANCED"))
                .andExpect(jsonPath("$.sessionDurationMinutes").value(75));

        // 3. POST /api/v1/ai-local/apply (EDITED-PREVIEW mode) -> 201 Created
        ObjectNode editedApplyPayload = objectMapper.createObjectNode();
        editedApplyPayload.put("weightKg", 78.50);
        editedApplyPayload.put("heightCm", 178.00);
        editedApplyPayload.put("age", 31);
        editedApplyPayload.put("sex", "MALE");
        editedApplyPayload.put("fitnessLevel", "INTERMEDIATE");
        editedApplyPayload.put("sessionDurationMinutes", 60);
        editedApplyPayload.put("allowAdvancedSetModes", true);
        editedApplyPayload.put("name", "Meu Upper/Lower Editado IA");
        editedApplyPayload.put("description", "Versão ajustada a partir da prévia local");
        editedApplyPayload.put("splitType", "UPPER_LOWER");
        editedApplyPayload.put("rationale", previewJson.get("rationale").asText());
        editedApplyPayload.put("calendarYear", 2026);
        editedApplyPayload.put("syncProfile", false);

        ArrayNode editedDays = objectMapper.createArrayNode();
        for (JsonNode previewDay : previewJson.get("days")) {
            ObjectNode dayReq = objectMapper.createObjectNode();
            dayReq.put("dayOfWeek", previewDay.get("dayOfWeek").asInt());
            dayReq.put("name", previewDay.get("name").asText());
            dayReq.put("restDay", previewDay.get("restDay").asBoolean());
            dayReq.put("notes", previewDay.get("notes").asText());

            ArrayNode itemsArr = objectMapper.createArrayNode();
            for (JsonNode item : previewDay.get("items")) {
                ObjectNode itemReq = objectMapper.createObjectNode();
                itemReq.put("exerciseId", item.get("exerciseId").asText());
                itemReq.put("setMode", item.get("setMode").asText());
                // User edited first day's sets to 4 on preview
                itemReq.put("setsCount", previewDay.get("dayOfWeek").asInt() == 1 ? 4 : item.get("setsCount").asInt());
                itemReq.put("repsTarget", item.get("repsTarget").asText());
                if (!item.get("workSeconds").isNull()) {
                    itemReq.put("workSeconds", item.get("workSeconds").asInt());
                }
                itemReq.put("restSeconds", item.get("restSeconds").asInt());
                if (!item.get("intraRestSeconds").isNull()) {
                    itemReq.put("intraRestSeconds", item.get("intraRestSeconds").asInt());
                }
                if (!item.get("clustersPerSet").isNull()) {
                    itemReq.put("clustersPerSet", item.get("clustersPerSet").asInt());
                }
                if (!item.get("notes").isNull()) {
                    itemReq.put("notes", item.get("notes").asText());
                }
                itemsArr.add(itemReq);
            }
            dayReq.set("items", itemsArr);
            editedDays.add(dayReq);
        }
        editedApplyPayload.set("days", editedDays);

        MvcResult editedApplyRes = mockMvc.perform(post("/api/v1/ai-local/apply")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(editedApplyPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.split.name").value("Meu Upper/Lower Editado IA"))
                .andExpect(jsonPath("$.split.active").value(true))
                .andExpect(jsonPath("$.split.generatedByLocalAi").value(true))
                .andExpect(jsonPath("$.split.daysPerWeek").value(4))
                .andExpect(jsonPath("$.split.days[0].items[0].setsCount").value(4))
                .andExpect(jsonPath("$.calendar.year").value(2026))
                .andExpect(jsonPath("$.calendar.months.length()").value(12))
                .andReturn();

        JsonNode editedJson = objectMapper.readTree(editedApplyRes.getResponse().getContentAsString());
        UUID editedSplitId = UUID.fromString(editedJson.get("split").get("id").asText());
        assertThat(editedSplitId).isNotEqualTo(directSplitId);

        int editedPlanned = editedJson.get("calendar").get("totalPlanned").asInt();
        int editedRest = editedJson.get("calendar").get("totalRest").asInt();
        assertThat(editedPlanned + editedRest).isEqualTo(365);
        assertThat(editedJson.get("calendar").get("activeSplitId").asText()).isEqualTo(editedSplitId.toString());

        // Previous AI split is deactivated, edited split is the single active one
        assertThat(workoutSplitJpaRepository.findByUserIdAndActiveTrue(user.userId()))
                .isPresent()
                .get()
                .extracting("id")
                .isEqualTo(editedSplitId);
    }

    @Test
    void shouldRejectInvalidValidationInputsAndUnauthenticatedRequests() throws Exception {
        // 401 Unauthenticated on /preview and /apply
        mockMvc.perform(post("/api/v1/ai-local/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "weightKg": 75.00,
                                  "heightCm": 175.00,
                                  "age": 30,
                                  "sex": "MALE",
                                  "fitnessLevel": "BEGINNER",
                                  "sessionDurationMinutes": 45
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mockMvc.perform(post("/api/v1/ai-local/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "weightKg": 75.00,
                                  "heightCm": 175.00,
                                  "age": 30,
                                  "sex": "MALE",
                                  "fitnessLevel": "BEGINNER",
                                  "sessionDurationMinutes": 45
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        UserSession user = registerUser("ai-local-validation", "ValidPass#2026", "Diego Costa");

        // 400 Bad Request on invalid biometrics (weight < 20, height < 80, age < 13, duration < 15, daysPerWeek > 7)
        mockMvc.perform(post("/api/v1/ai-local/preview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "weightKg": 12.00,
                                  "heightCm": 50.00,
                                  "age": 10,
                                  "sex": "MALE",
                                  "fitnessLevel": "BEGINNER",
                                  "sessionDurationMinutes": 10,
                                  "daysPerWeek": 9
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.weightKg").isNotEmpty())
                .andExpect(jsonPath("$.errors.heightCm").isNotEmpty())
                .andExpect(jsonPath("$.errors.age").isNotEmpty())
                .andExpect(jsonPath("$.errors.sessionDurationMinutes").isNotEmpty())
                .andExpect(jsonPath("$.errors.daysPerWeek").isNotEmpty());

        // 400 Bad Request on invalid calendarYear in /apply
        mockMvc.perform(post("/api/v1/ai-local/apply")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "weightKg": 75.00,
                                  "heightCm": 175.00,
                                  "age": 30,
                                  "sex": "MALE",
                                  "fitnessLevel": "BEGINNER",
                                  "sessionDurationMinutes": 45,
                                  "calendarYear": 1999
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.calendarYear").isNotEmpty());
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

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        UUID userId = UUID.fromString(json.get("user").get("id").asText());
        createdUserIds.add(userId);
        return new UserSession(userId, json.get("accessToken").asText());
    }

    private void seedFallbackExercise(
            String externalId,
            String nameEn,
            String namePt,
            String bodyPart,
            String targetMuscle,
            String equipment
    ) {
        Instant now = Instant.now();
        ExerciseJpaEntity entity = new ExerciseJpaEntity();
        entity.setId(UUID.randomUUID());
        entity.setExternalId(externalId);
        entity.setNameEn(nameEn);
        entity.setNamePt(namePt);
        entity.setBodyPart(bodyPart);
        entity.setTargetMuscle(targetMuscle);
        entity.setSecondaryMuscles(List.of());
        entity.setEquipment(equipment);
        entity.setInstructionsPt(List.of("Execute o movimento com controle."));
        entity.setExplanationPt("Explicação PT-BR de teste.");
        entity.setPurposePt("Objetivo PT-BR de teste.");
        entity.setMediaObjectKey("exercises/" + externalId + ".svg");
        entity.setMediaContentType("image/svg+xml");
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        ExerciseJpaEntity saved = exerciseJpaRepository.saveAndFlush(entity);
        createdExerciseIds.add(saved.getId());
    }

    private record UserSession(UUID userId, String accessToken) {
    }
}
