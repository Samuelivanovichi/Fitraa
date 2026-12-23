package com.fitraa.web.progress;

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
import java.time.LocalDate;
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
class ProgressControllerIntegrationTest {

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

    private UUID benchId;
    private UUID squatId;

    @BeforeEach
    void seedExercises() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        benchId = seedExercise("prog-bench-" + suffix, "barbell bench press", "Supino Reto Prog", "chest", "pectorals", "barbell");
        squatId = seedExercise("prog-squat-" + suffix, "barbell full squat", "Agachamento Livre Prog", "upper legs", "quads", "barbell");
    }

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
    void shouldTrackPersonalProgressionMetricsStreaksE1RmAndEnforceStrictUserIsolation() throws Exception {
        // 0. Unauthenticated requests rejected with 401
        mockMvc.perform(get("/api/v1/progress/overview"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mockMvc.perform(get("/api/v1/catalog/techniques"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/catalog/splits"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/ai-local/questionnaire"))
                .andExpect(status().isUnauthorized());

        UserSession userA = registerUser("prog-user-a", "ProgressPass#2026", "Atleta Progresso A");
        UserSession userB = registerUser("prog-user-b", "ProgressPass#2026", "Atleta Progresso B");

        // 1. Verify scientific catalog & questionnaire endpoints
        mockMvc.perform(get("/api/v1/catalog/techniques")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(28));

        mockMvc.perform(get("/api/v1/catalog/splits")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(14));

        mockMvc.perform(get("/api/v1/ai-local/questionnaire")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken())
                        .param("mode", "SHORT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(10));

        mockMvc.perform(get("/api/v1/ai-local/questionnaire")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken())
                        .param("mode", "LONG"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(30));

        // 2. Update User A's Ficha Técnica scientific profile and verify onboardingCompleted auto-set
        mockMvc.perform(put("/api/v1/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "weightKg": 80.00,
                                  "heightCm": 178.00,
                                  "age": 30,
                                  "sex": "MALE",
                                  "fitnessLevel": "INTERMEDIATE",
                                  "sessionDurationMinutes": 55,
                                  "primaryGoal": "HYPERTROPHY",
                                  "trainingExperienceMonths": 24,
                                  "daysPerWeekAvailable": 4,
                                  "equipmentAccess": "FULL_GYM",
                                  "sleepHoursAvg": 7.5,
                                  "stressLevel": "LOW",
                                  "recoveryCapacity": "HIGH",
                                  "bodyFatPercentage": 14.5,
                                  "activityLevel": "ACTIVE",
                                  "injuriesLimitations": ["ombro direito"],
                                  "priorityMuscleGroups": ["chest", "back"],
                                  "preferredSplitType": "TORSO_LIMBS"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.onboardingCompleted").value(true))
                .andExpect(jsonPath("$.primaryGoal").value("HYPERTROPHY"))
                .andExpect(jsonPath("$.equipmentAccess").value("FULL_GYM"))
                .andExpect(jsonPath("$.preferredSplitType").value("TORSO_LIMBS"))
                .andExpect(jsonPath("$.injuriesLimitations[0]").value("ombro direito"))
                .andExpect(jsonPath("$.priorityMuscleGroups.length()").value(2));

        // 3. Create an active 7-day split for User A so any date resolves to a training log cleanly
        MvcResult splitRes = mockMvc.perform(post("/api/v1/splits")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Torso Limbs Progresso",
                                  "description": "Rotina de evolução",
                                  "splitType": "CUSTOM",
                                  "daysPerWeek": 7,
                                  "activate": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode splitJson = objectMapper.readTree(splitRes.getResponse().getContentAsString());
        UUID splitId = UUID.fromString(splitJson.get("id").asText());
        UUID day1Id = UUID.fromString(splitJson.get("days").get(0).get("id").asText());

        // Add item with trainingTechnique + cadence + supersetGroup
        mockMvc.perform(post("/api/v1/splits/{splitId}/days/{dayId}/items", splitId, day1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "exerciseId": "%s",
                                  "setMode": "STANDARD",
                                  "trainingTechnique": "TEMPO_TRAINING",
                                  "cadence": "3-1-1-0",
                                  "supersetGroup": "SS-1",
                                  "setsCount": 3,
                                  "repsTarget": "8-10",
                                  "restSeconds": 90
                                }
                                """.formatted(benchId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.trainingTechnique").value("TEMPO_TRAINING"))
                .andExpect(jsonPath("$.cadence").value("3-1-1-0"))
                .andExpect(jsonPath("$.supersetGroup").value("SS-1"));

        // 4. Log sets across 3 dates (2 days ago, yesterday, today) to verify streaks + progressive overload
        LocalDate today = LocalDate.now();
        LocalDate day1 = today.minusDays(2);
        LocalDate day2 = today.minusDays(1);
        LocalDate day3 = today;

        UUID log1 = getWorkoutLogId(userA.accessToken(), day1);
        UUID log2 = getWorkoutLogId(userA.accessToken(), day2);
        UUID log3 = getWorkoutLogId(userA.accessToken(), day3);

        // Day 1: Bench 60kg x 10 (completedToEnd=true, RPE 7), Squat 80kg x 8 (completedToEnd=true)
        recordSet(userA.accessToken(), log1, benchId, 1, "STRAIGHT_SETS", 60.0, 10, true, 7);
        recordSet(userA.accessToken(), log1, squatId, 1, "STRAIGHT_SETS", 80.0, 8, true, 8);
        completeWorkout(userA.accessToken(), log1);

        // Day 2: Bench 70kg x 10 (completedToEnd=false, RPE 9)
        recordSet(userA.accessToken(), log2, benchId, 1, "TEMPO_TRAINING", 70.0, 10, false, 9);
        completeWorkout(userA.accessToken(), log2);

        // Day 3: Bench 80kg x 10 (completedToEnd=true, RPE 8) -> e1RM = 80 * (1 + 10/30) = 106.67, delta = +20kg (+33.3%)
        recordSet(userA.accessToken(), log3, benchId, 1, "STRAIGHT_SETS", 80.0, 10, true, 8);
        completeWorkout(userA.accessToken(), log3);

        // 5. Verify GET /api/v1/progress/overview for User A
        MvcResult overviewRes = mockMvc.perform(get("/api/v1/progress/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalWorkoutsCompleted").value(3))
                .andExpect(jsonPath("$.totalSetsCompleted").value(4))
                .andExpect(jsonPath("$.totalRepsCompleted").value(38))
                .andExpect(jsonPath("$.totalVolumeLifted").value(2740.0))
                .andExpect(jsonPath("$.completionToEndRatePct").value(75.0))
                .andExpect(jsonPath("$.currentStreakDays").value(3))
                .andExpect(jsonPath("$.longestStreakDays").value(3))
                .andExpect(jsonPath("$.monthlyWorkouts.length()").value(12))
                .andExpect(jsonPath("$.trackedExercises.length()").value(2))
                .andExpect(jsonPath("$.topProgressedExercises[0].exerciseId").value(benchId.toString()))
                .andReturn();

        JsonNode overviewJson = objectMapper.readTree(overviewRes.getResponse().getContentAsString());
        assertThat(overviewJson.get("workoutsThisYear").asInt()).isGreaterThanOrEqualTo(1);

        // 6. Verify GET /api/v1/progress/exercises/{benchId} for User A
        mockMvc.perform(get("/api/v1/progress/exercises/{exerciseId}", benchId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exerciseId").value(benchId.toString()))
                .andExpect(jsonPath("$.namePt").value("Supino Reto Prog"))
                .andExpect(jsonPath("$.sessionsCount").value(3))
                .andExpect(jsonPath("$.totalSets").value(3))
                .andExpect(jsonPath("$.personalRecordWeight").value(80.0))
                .andExpect(jsonPath("$.bestEstimated1Rm").value(106.67))
                .andExpect(jsonPath("$.lastWeight").value(80.0))
                .andExpect(jsonPath("$.lastReps").value(10))
                .andExpect(jsonPath("$.lastCompletedToEnd").value(true))
                .andExpect(jsonPath("$.completionToEndRatePct").value(66.7))
                .andExpect(jsonPath("$.weightProgressionDelta").value(20.0))
                .andExpect(jsonPath("$.weightProgressionPct").value(33.3))
                .andExpect(jsonPath("$.history.length()").value(3))
                .andExpect(jsonPath("$.history[1].completedToEnd").value(false))
                .andExpect(jsonPath("$.history[1].rpe").value(9))
                .andExpect(jsonPath("$.history[1].trainingTechnique").value("TEMPO_TRAINING"))
                .andExpect(jsonPath("$.sessionTrend.length()").value(3))
                .andExpect(jsonPath("$.sessionTrend[0].maxWeight").value(60.0))
                .andExpect(jsonPath("$.sessionTrend[2].maxWeight").value(80.0))
                .andExpect(jsonPath("$.sessionTrend[2].bestEstimated1Rm").value(106.67))
                .andExpect(jsonPath("$.loadSafety.exerciseRole").value("UPPER_COMPOUND"))
                .andExpect(jsonPath("$.loadSafety.safeProgressionCeiling").value(100.0))
                .andExpect(jsonPath("$.loadSafety.highRiskThresholdWeight").value(120.0));

        // 6b. Verify POST /api/v1/progress/exercises/{benchId}/evaluate-load flags huge jumps and passes safe ones
        mockMvc.perform(post("/api/v1/progress/exercises/{exerciseId}/evaluate-load", benchId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "weight": 85.0 }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.riskLevel").value("SAFE"));

        mockMvc.perform(post("/api/v1/progress/exercises/{exerciseId}/evaluate-load", benchId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "weight": 180.0 }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.riskLevel").value("HIGH_RISK"));

        // 7. Strict User A vs User B isolation: User B must see ZERO workouts, ZERO sets, ZERO exercise history!
        mockMvc.perform(get("/api/v1/progress/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalWorkoutsCompleted").value(0))
                .andExpect(jsonPath("$.totalSetsCompleted").value(0))
                .andExpect(jsonPath("$.totalRepsCompleted").value(0))
                .andExpect(jsonPath("$.totalVolumeLifted").value(0.0))
                .andExpect(jsonPath("$.currentStreakDays").value(0))
                .andExpect(jsonPath("$.longestStreakDays").value(0))
                .andExpect(jsonPath("$.trackedExercises.length()").value(0))
                .andExpect(jsonPath("$.topProgressedExercises.length()").value(0));

        mockMvc.perform(get("/api/v1/progress/exercises/{exerciseId}", benchId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionsCount").value(0))
                .andExpect(jsonPath("$.totalSets").value(0))
                .andExpect(jsonPath("$.personalRecordWeight").doesNotExist())
                .andExpect(jsonPath("$.bestEstimated1Rm").doesNotExist())
                .andExpect(jsonPath("$.history.length()").value(0))
                .andExpect(jsonPath("$.sessionTrend.length()").value(0));
    }

    private UUID getWorkoutLogId(String token, LocalDate date) throws Exception {
        MvcResult res = mockMvc.perform(get("/api/v1/workouts/by-date")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("date", date.toString()))
                .andExpect(status().isOk())
                .andReturn();
        return UUID.fromString(objectMapper.readTree(res.getResponse().getContentAsString()).get("logId").asText());
    }

    private void recordSet(
            String token,
            UUID logId,
            UUID exerciseId,
            int setNumber,
            String technique,
            double weight,
            int reps,
            boolean completedToEnd,
            int rpe
    ) throws Exception {
        mockMvc.perform(post("/api/v1/workouts/logs/{logId}/sets", logId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "exerciseId": "%s",
                                  "setNumber": %d,
                                  "setMode": "STANDARD",
                                  "trainingTechnique": "%s",
                                  "weightUsed": %s,
                                  "repsCompleted": %d,
                                  "completedToEnd": %s,
                                  "rpe": %d
                                }
                                """.formatted(exerciseId, setNumber, technique, weight, reps, completedToEnd, rpe)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.trainingTechnique").value(technique))
                .andExpect(jsonPath("$.completedToEnd").value(completedToEnd))
                .andExpect(jsonPath("$.rpe").value(rpe));
    }

    private void completeWorkout(String token, UUID logId) throws Exception {
        mockMvc.perform(post("/api/v1/workouts/logs/{logId}/complete", logId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "durationSeconds": 2400
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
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

    private UUID seedExercise(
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
        entity.setInstructionsPt(List.of("Execute com postura controlada."));
        entity.setExplanationPt("Explicação PT-BR de teste.");
        entity.setPurposePt("Objetivo PT-BR de teste.");
        entity.setMediaObjectKey("exercises/" + externalId + ".svg");
        entity.setMediaContentType("image/svg+xml");
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        ExerciseJpaEntity saved = exerciseJpaRepository.saveAndFlush(entity);
        createdExerciseIds.add(saved.getId());
        return saved.getId();
    }

    private record UserSession(UUID userId, String accessToken) {
    }
}
