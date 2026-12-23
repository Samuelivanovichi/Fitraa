package com.fitraa.web.routine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import com.fitraa.infrastructure.persistence.repository.WorkoutSplitJpaRepository;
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
class RoutineCalendarWorkoutIntegrationTest {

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

    private UUID benchExerciseId;
    private UUID squatExerciseId;
    private UUID rowExerciseId;

    @BeforeEach
    void seedTestExercises() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        benchExerciseId = createTestExercise("it-bench-" + suffix, "Barbell Bench Press", "Supino Reto", "chest", "pectorals", "barbell");
        squatExerciseId = createTestExercise("it-squat-" + suffix, "Barbell Squat", "Agachamento Livre", "upper legs", "quads", "barbell");
        rowExerciseId = createTestExercise("it-row-" + suffix, "Seated Cable Row", "Remada Baixa", "back", "upper back", "cable");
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
    void shouldManageMultipleSplitsActivationDuplicationSetModesReorderingAndValidation() throws Exception {
        UserSession user = registerUser("routine-builder", "RoutinePass#2026", "Rafael Mendes");

        // 1. Create UPPER_LOWER split (active = true)
        JsonNode splitA = createSplit(user.accessToken(), """
                {
                  "name": "Upper/Lower 4x",
                  "description": "Hipertrofia intermediária",
                  "splitType": "UPPER_LOWER",
                  "daysPerWeek": 4,
                  "activate": true
                }
                """);
        UUID splitAId = UUID.fromString(splitA.get("id").asText());
        assertThat(splitA.get("active").asBoolean()).isTrue();
        assertThat(splitA.get("splitType").asText()).isEqualTo("UPPER_LOWER");
        assertThat(splitA.get("days")).hasSize(7);

        // 2. Create PUSH_PULL_LEGS split (active = false)
        JsonNode splitB = createSplit(user.accessToken(), """
                {
                  "name": "Push Pull Legs 6x",
                  "description": "Alto volume",
                  "splitType": "PUSH_PULL_LEGS",
                  "daysPerWeek": 6,
                  "activate": false
                }
                """);
        UUID splitBId = UUID.fromString(splitB.get("id").asText());
        assertThat(splitB.get("active").asBoolean()).isFalse();

        // 3. Create CUSTOM 5x split (active = false)
        JsonNode splitC = createSplit(user.accessToken(), """
                {
                  "name": "Custom 5x Força",
                  "description": "Personalizado 5 dias",
                  "splitType": "CUSTOM",
                  "daysPerWeek": 5,
                  "activate": false
                }
                """);
        UUID splitCId = UUID.fromString(splitC.get("id").asText());
        assertThat(splitC.get("splitType").asText()).isEqualTo("CUSTOM");
        assertThat(splitC.get("daysPerWeek").asInt()).isEqualTo(5);

        // 4. Activate split A (idempotent) then activate split B -> partial unique index uq_workout_splits_active_per_user never fails
        mockMvc.perform(post("/api/v1/splits/{splitId}/activate", splitAId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));

        mockMvc.perform(post("/api/v1/splits/{splitId}/activate", splitBId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(splitBId.toString()))
                .andExpect(jsonPath("$.active").value(true));

        // Verify only split B is active in list endpoint and in PostgreSQL
        MvcResult listResult = mockMvc.perform(get("/api/v1/splits")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andReturn();
        JsonNode splitsList = objectMapper.readTree(listResult.getResponse().getContentAsString());
        long activeCount = 0;
        for (JsonNode s : splitsList) {
            if (s.get("active").asBoolean()) {
                activeCount++;
                assertThat(s.get("id").asText()).isEqualTo(splitBId.toString());
            }
        }
        assertThat(activeCount).isEqualTo(1);
        assertThat(workoutSplitJpaRepository.findByUserIdAndActiveTrue(user.userId()))
                .isPresent()
                .get()
                .extracting("id")
                .isEqualTo(splitBId);

        // 5. Configure days on split B: day 1 training, day 7 explicit rest day
        MvcResult day1Res = mockMvc.perform(put("/api/v1/splits/{splitId}/days/{dayOfWeek}", splitBId, 1)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Push A - Peito & Ombros",
                                  "restDay": false,
                                  "notes": "Foco em progressão de carga"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dayOfWeek").value(1))
                .andExpect(jsonPath("$.restDay").value(false))
                .andReturn();
        UUID day1Id = UUID.fromString(objectMapper.readTree(day1Res.getResponse().getContentAsString()).get("id").asText());

        MvcResult day7Res = mockMvc.perform(put("/api/v1/splits/{splitId}/days/{dayOfWeek}", splitBId, 7)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Domingo - Recuperação",
                                  "restDay": true,
                                  "notes": "Mobilidade leve"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dayOfWeek").value(7))
                .andExpect(jsonPath("$.restDay").value(true))
                .andReturn();
        UUID day7Id = UUID.fromString(objectMapper.readTree(day7Res.getResponse().getContentAsString()).get("id").asText());

        // Invalid dayOfWeek (8) returns 400 RFC 7807
        mockMvc.perform(put("/api/v1/splits/{splitId}/days/{dayOfWeek}", splitBId, 8)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Dia Inválido",
                                  "restDay": false
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        // 6. Reject adding item to a rest day -> 422 RFC 7807
        mockMvc.perform(post("/api/v1/splits/{splitId}/days/{dayId}/items", splitBId, day7Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "exerciseId": "%s",
                                  "setMode": "STANDARD",
                                  "setsCount": 3,
                                  "repsTarget": "10",
                                  "restSeconds": 90
                                }
                                """.formatted(benchExerciseId)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://fitraa.app/errors/rest-day-cannot-have-items"));

        // 7. Reject invalid CLUSTER missing clustersPerSet/intraRestSeconds -> 422 RFC 7807
        mockMvc.perform(post("/api/v1/splits/{splitId}/days/{dayId}/items", splitBId, day1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "exerciseId": "%s",
                                  "setMode": "CLUSTER",
                                  "setsCount": 3,
                                  "repsTarget": "3x3",
                                  "restSeconds": 180
                                }
                                """.formatted(benchExerciseId)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://fitraa.app/errors/invalid-cluster-config"));

        // 8. Add all 7 SetModes to day 1
        UUID itemStandard = addItem(user.accessToken(), splitBId, day1Id, """
                {
                  "exerciseId": "%s",
                  "setMode": "STANDARD",
                  "setsCount": 4,
                  "repsTarget": "8-10",
                  "restSeconds": 90,
                  "targetWeight": 80.00,
                  "notes": "Padrão"
                }
                """.formatted(benchExerciseId));

        UUID itemCluster = addItem(user.accessToken(), splitBId, day1Id, """
                {
                  "exerciseId": "%s",
                  "setMode": "CLUSTER",
                  "setsCount": 3,
                  "repsTarget": "3x3",
                  "restSeconds": 180,
                  "intraRestSeconds": 20,
                  "clustersPerSet": 3,
                  "targetWeight": 100.00
                }
                """.formatted(squatExerciseId));

        UUID itemRestPause = addItem(user.accessToken(), splitBId, day1Id, """
                {
                  "exerciseId": "%s",
                  "setMode": "REST_PAUSE",
                  "setsCount": 3,
                  "repsTarget": "10+4+4",
                  "restSeconds": 120,
                  "intraRestSeconds": 15
                }
                """.formatted(rowExerciseId));

        UUID itemEmom = addItem(user.accessToken(), splitBId, day1Id, """
                {
                  "exerciseId": "%s",
                  "setMode": "EMOM",
                  "setsCount": 10,
                  "repsTarget": "5",
                  "workSeconds": 60,
                  "restSeconds": 0
                }
                """.formatted(benchExerciseId));

        UUID itemAmrap = addItem(user.accessToken(), splitBId, day1Id, """
                {
                  "exerciseId": "%s",
                  "setMode": "AMRAP",
                  "setsCount": 2,
                  "repsTarget": "AMRAP",
                  "workSeconds": 120,
                  "restSeconds": 90
                }
                """.formatted(squatExerciseId));

        UUID itemDropset = addItem(user.accessToken(), splitBId, day1Id, """
                {
                  "exerciseId": "%s",
                  "setMode": "DROPSET",
                  "setsCount": 3,
                  "repsTarget": "10+10+10",
                  "restSeconds": 90
                }
                """.formatted(rowExerciseId));

        UUID itemCustom = addItem(user.accessToken(), splitBId, day1Id, """
                {
                  "exerciseId": "%s",
                  "setMode": "CUSTOM",
                  "setsCount": 4,
                  "repsTarget": "6-8",
                  "workSeconds": 45,
                  "restSeconds": 75,
                  "notes": "Cadência 3-1-1"
                }
                """.formatted(benchExerciseId));

        // Update one item
        mockMvc.perform(put("/api/v1/splits/{splitId}/days/{dayId}/items/{itemId}", splitBId, day1Id, itemCustom)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "exerciseId": "%s",
                                  "setMode": "CUSTOM",
                                  "setsCount": 5,
                                  "repsTarget": "5-6",
                                  "workSeconds": 40,
                                  "restSeconds": 90,
                                  "notes": "Atualizado"
                                }
                                """.formatted(rowExerciseId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.setsCount").value(5))
                .andExpect(jsonPath("$.notes").value("Atualizado"));

        // 9. Reorder items on day 1 (reverse order)
        List<UUID> reorderedIds = List.of(
                itemCustom, itemDropset, itemAmrap, itemEmom, itemRestPause, itemCluster, itemStandard
        );
        mockMvc.perform(put("/api/v1/splits/{splitId}/days/{dayId}/items/reorder", splitBId, day1Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new SplitActionRequests.ReorderItemsRequest(reorderedIds)
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(7))
                .andExpect(jsonPath("$[0].id").value(itemCustom.toString()))
                .andExpect(jsonPath("$[0].orderIndex").value(0))
                .andExpect(jsonPath("$[6].id").value(itemStandard.toString()))
                .andExpect(jsonPath("$[6].orderIndex").value(6));

        // 10. Delete middle item (itemEmom at index 3) and verify compacted order 0..5
        mockMvc.perform(delete("/api/v1/splits/{splitId}/days/{dayId}/items/{itemId}", splitBId, day1Id, itemEmom)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken()))
                .andExpect(status().isNoContent());

        MvcResult splitBDetailRes = mockMvc.perform(get("/api/v1/splits/{splitId}", splitBId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken()))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode day1Items = objectMapper.readTree(splitBDetailRes.getResponse().getContentAsString())
                .get("days").get(0).get("items");
        assertThat(day1Items).hasSize(6);
        for (int i = 0; i < 6; i++) {
            assertThat(day1Items.get(i).get("orderIndex").asInt()).isEqualTo(i);
        }

        // 11. Duplicate split B (with custom name) and verify deep copy of days & items, inactive by default
        MvcResult dupResult = mockMvc.perform(post("/api/v1/splits/{splitId}/duplicate", splitBId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "PPL 6x - Bloco 2"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("PPL 6x - Bloco 2"))
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.days.length()").value(7))
                .andExpect(jsonPath("$.days[0].items.length()").value(6))
                .andReturn();
        UUID duplicatedSplitId = UUID.fromString(
                objectMapper.readTree(dupResult.getResponse().getContentAsString()).get("id").asText()
        );
        assertThat(duplicatedSplitId).isNotEqualTo(splitBId);

        // 12. Update & delete split C
        mockMvc.perform(put("/api/v1/splits/{splitId}", splitCId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Custom 5x Atualizado",
                                  "description": "Nova descrição",
                                  "splitType": "CUSTOM",
                                  "daysPerWeek": 5
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Custom 5x Atualizado"));

        mockMvc.perform(delete("/api/v1/splits/{splitId}", splitCId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/splits/{splitId}", splitCId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldGenerateAnnualCalendarExecuteDailyWorkoutAndPreserveCompletedOnRegeneration() throws Exception {
        UserSession user = registerUser("calendar-athlete", "CalendarPass#2026", "Beatriz Almeida");

        // Create active UPPER_LOWER split (training days: Mon=1, Tue=2, Thu=4, Fri=5; rest: Wed=3, Sat=6, Sun=7)
        JsonNode splitA = createSplit(user.accessToken(), """
                {
                  "name": "Upper/Lower 2026",
                  "description": "Plano anual 2026",
                  "splitType": "UPPER_LOWER",
                  "daysPerWeek": 4,
                  "activate": true
                }
                """);
        UUID splitAId = UUID.fromString(splitA.get("id").asText());
        UUID mondayDayId = UUID.fromString(splitA.get("days").get(0).get("id").asText());

        UUID itemId = addItem(user.accessToken(), splitAId, mondayDayId, """
                {
                  "exerciseId": "%s",
                  "setMode": "CLUSTER",
                  "setsCount": 3,
                  "repsTarget": "3x3",
                  "restSeconds": 180,
                  "intraRestSeconds": 20,
                  "clustersPerSet": 3,
                  "targetWeight": 90.00
                }
                """.formatted(benchExerciseId));

        // Also create a second split (FULL_BODY 3x) to test regeneration preserving completed days
        JsonNode splitB = createSplit(user.accessToken(), """
                {
                  "name": "Full Body Alternativo",
                  "description": "Troca de rotina no meio do ano",
                  "splitType": "FULL_BODY",
                  "daysPerWeek": 3,
                  "activate": false
                }
                """);
        UUID splitBId = UUID.fromString(splitB.get("id").asText());

        // 1. Generate full 2026 annual calendar
        mockMvc.perform(post("/api/v1/calendar/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .param("year", "2026")
                        .param("splitId", splitAId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.year").value(2026))
                .andExpect(jsonPath("$.months.length()").value(12));

        // 2. Verify GET /api/v1/calendar?year=2026 returns 12 months with 365 days across PLANNED and REST
        MvcResult calResult = mockMvc.perform(get("/api/v1/calendar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .param("year", "2026"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.year").value(2026))
                .andExpect(jsonPath("$.activeSplitId").value(splitAId.toString()))
                .andExpect(jsonPath("$.months.length()").value(12))
                .andReturn();

        JsonNode calendarJson = objectMapper.readTree(calResult.getResponse().getContentAsString());
        int totalPlanned = calendarJson.get("totalPlanned").asInt();
        int totalRest = calendarJson.get("totalRest").asInt();
        int totalCompleted = calendarJson.get("totalCompleted").asInt();
        int totalSkipped = calendarJson.get("totalSkipped").asInt();
        assertThat(totalPlanned).isGreaterThan(0);
        assertThat(totalRest).isGreaterThan(0);
        assertThat(totalCompleted).isZero();
        assertThat(totalSkipped).isZero();
        assertThat(totalPlanned + totalRest).isEqualTo(365);

        int countedDays = 0;
        for (JsonNode month : calendarJson.get("months")) {
            countedDays += month.get("days").size();
            for (JsonNode day : month.get("days")) {
                assertThat(day.get("status").asText()).isIn("PLANNED", "REST");
            }
        }
        assertThat(countedDays).isEqualTo(365);

        // 3. Test GET /api/v1/workouts/today
        mockMvc.perform(get("/api/v1/workouts/today")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value(LocalDate.now().toString()))
                .andExpect(jsonPath("$.logId").isNotEmpty());

        // 4. Test GET /api/v1/workouts/by-date?date=2026-06-01 (Monday -> training day with our item)
        MvcResult workoutRes = mockMvc.perform(get("/api/v1/workouts/by-date")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .param("date", "2026-06-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2026-06-01"))
                .andExpect(jsonPath("$.dayOfWeek").value(1))
                .andExpect(jsonPath("$.status").value("PLANNED"))
                .andExpect(jsonPath("$.restDay").value(false))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(itemId.toString()))
                .andReturn();
        UUID logId = UUID.fromString(objectMapper.readTree(workoutRes.getResponse().getContentAsString()).get("logId").asText());

        // 5. Record workout_set_logs (2 sets, delete 1, keep 1)
        MvcResult set1Res = mockMvc.perform(post("/api/v1/workouts/logs/{logId}/sets", logId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "workoutItemId": "%s",
                                  "exerciseId": "%s",
                                  "setNumber": 1,
                                  "setMode": "CLUSTER",
                                  "repsCompleted": 9,
                                  "weightUsed": 90.00,
                                  "workSecondsActual": 52,
                                  "restSecondsActual": 180,
                                  "intraRestSecondsActual": 20,
                                  "clustersCompleted": 3,
                                  "notes": "Série excelente"
                                }
                                """.formatted(itemId, benchExerciseId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.trainingLogId").value(logId.toString()))
                .andExpect(jsonPath("$.setNumber").value(1))
                .andExpect(jsonPath("$.clustersCompleted").value(3))
                .andReturn();
        UUID set1Id = UUID.fromString(objectMapper.readTree(set1Res.getResponse().getContentAsString()).get("id").asText());

        MvcResult set2Res = mockMvc.perform(post("/api/v1/workouts/logs/{logId}/sets", logId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "workoutItemId": "%s",
                                  "exerciseId": "%s",
                                  "setNumber": 2,
                                  "setMode": "CLUSTER",
                                  "repsCompleted": 8,
                                  "weightUsed": 90.00,
                                  "clustersCompleted": 3
                                }
                                """.formatted(itemId, benchExerciseId)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID set2Id = UUID.fromString(objectMapper.readTree(set2Res.getResponse().getContentAsString()).get("id").asText());

        mockMvc.perform(delete("/api/v1/workouts/logs/{logId}/sets/{setLogId}", logId, set2Id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken()))
                .andExpect(status().isNoContent());

        // 6. Complete the workout on 2026-06-01
        mockMvc.perform(post("/api/v1/workouts/logs/{logId}/complete", logId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "durationSeconds": 2700,
                                  "notes": "Treino concluído com ótimo ritmo"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.durationSeconds").value(2700))
                .andExpect(jsonPath("$.completedAt").isNotEmpty())
                .andExpect(jsonPath("$.completedSets.length()").value(1))
                .andExpect(jsonPath("$.completedSets[0].id").value(set1Id.toString()));

        // Verify COMPLETED in daily workout & annual calendar
        mockMvc.perform(get("/api/v1/workouts/by-date")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .param("date", "2026-06-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.durationSeconds").value(2700));

        MvcResult calAfterComplete = mockMvc.perform(get("/api/v1/calendar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .param("year", "2026"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCompleted").value(1))
                .andReturn();
        JsonNode june1BeforeRegen = findCalendarDay(
                objectMapper.readTree(calAfterComplete.getResponse().getContentAsString()), 6, "2026-06-01"
        );
        assertThat(june1BeforeRegen.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(june1BeforeRegen.get("workoutSplitId").asText()).isEqualTo(splitAId.toString());

        // 7. Regenerate 2026 calendar with split B -> COMPLETED day 2026-06-01 MUST remain intact!
        MvcResult regenRes = mockMvc.perform(post("/api/v1/calendar/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .param("year", "2026")
                        .param("splitId", splitBId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCompleted").value(1))
                .andReturn();

        JsonNode regenJson = objectMapper.readTree(regenRes.getResponse().getContentAsString());
        JsonNode june1AfterRegen = findCalendarDay(regenJson, 6, "2026-06-01");
        assertThat(june1AfterRegen.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(june1AfterRegen.get("workoutSplitId").asText()).isEqualTo(splitAId.toString());
        assertThat(june1AfterRegen.get("durationSeconds").asInt()).isEqualTo(2700);

        // Another PLANNED day (2026-06-03 Wednesday: rest in split A, training in split B FULL_BODY 3x) updated to split B
        JsonNode june3AfterRegen = findCalendarDay(regenJson, 6, "2026-06-03");
        assertThat(june3AfterRegen.get("workoutSplitId").asText()).isEqualTo(splitBId.toString());
        assertThat(june3AfterRegen.get("status").asText()).isEqualTo("PLANNED");

        // Also verify skip endpoint on 2026-06-03
        UUID june3LogId = UUID.fromString(june3AfterRegen.get("logId").asText());
        mockMvc.perform(post("/api/v1/workouts/logs/{logId}/skip", june3LogId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "notes": "Viagem a trabalho"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SKIPPED"))
                .andExpect(jsonPath("$.notes").value("Viagem a trabalho"));
    }

    @Test
    void shouldStrictlyEnforceOwnershipIsolationBetweenUserAAndUserB() throws Exception {
        UserSession userA = registerUser("owner-a", "OwnerAPass#2026", "Atleta A");
        UserSession userB = registerUser("owner-b", "OwnerBPass#2026", "Atleta B");

        // User A creates an active split, adds an item, generates calendar, and gets a training_log
        JsonNode splitA = createSplit(userA.accessToken(), """
                {
                  "name": "Rotina Privada A",
                  "description": "Somente Usuário A",
                  "splitType": "UPPER_LOWER",
                  "daysPerWeek": 4,
                  "activate": true
                }
                """);
        UUID splitAId = UUID.fromString(splitA.get("id").asText());
        UUID day1AId = UUID.fromString(splitA.get("days").get(0).get("id").asText());
        UUID itemAId = addItem(userA.accessToken(), splitAId, day1AId, """
                {
                  "exerciseId": "%s",
                  "setMode": "STANDARD",
                  "setsCount": 3,
                  "repsTarget": "10",
                  "restSeconds": 90
                }
                """.formatted(benchExerciseId));

        mockMvc.perform(post("/api/v1/calendar/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken())
                        .param("year", "2026")
                        .param("splitId", splitAId.toString()))
                .andExpect(status().isOk());

        MvcResult workoutARes = mockMvc.perform(get("/api/v1/workouts/by-date")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken())
                        .param("date", "2026-06-01"))
                .andExpect(status().isOk())
                .andReturn();
        UUID logAId = UUID.fromString(
                objectMapper.readTree(workoutARes.getResponse().getContentAsString()).get("logId").asText()
        );

        // User B cannot read User A's split -> 403 RFC 7807
        mockMvc.perform(get("/api/v1/splits/{splitId}", splitAId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://fitraa.app/errors/forbidden-operation"));

        // User B cannot update User A's split -> 403 RFC 7807
        mockMvc.perform(put("/api/v1/splits/{splitId}", splitAId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Hackeada",
                                  "splitType": "CUSTOM",
                                  "daysPerWeek": 3
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        // User B cannot activate User A's split -> 403 RFC 7807
        mockMvc.perform(post("/api/v1/splits/{splitId}/activate", splitAId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        // User B cannot duplicate User A's split -> 403 RFC 7807
        mockMvc.perform(post("/api/v1/splits/{splitId}/duplicate", splitAId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        // User B cannot delete User A's split -> 403 RFC 7807
        mockMvc.perform(delete("/api/v1/splits/{splitId}", splitAId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        // User B cannot modify days or items on User A's split -> 403 RFC 7807
        mockMvc.perform(put("/api/v1/splits/{splitId}/days/1", splitAId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Invadido",
                                  "restDay": false
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mockMvc.perform(delete("/api/v1/splits/{splitId}/days/{dayId}/items/{itemId}", splitAId, day1AId, itemAId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        // User B cannot generate calendar using User A's splitId -> 403 RFC 7807
        mockMvc.perform(post("/api/v1/calendar/generate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken())
                        .param("year", "2026")
                        .param("splitId", splitAId.toString()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        // User B cannot log sets on User A's training_log -> 403 RFC 7807
        mockMvc.perform(post("/api/v1/workouts/logs/{logId}/sets", logAId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "exerciseId": "%s",
                                  "setNumber": 1,
                                  "setMode": "STANDARD",
                                  "repsCompleted": 10,
                                  "weightUsed": 50.00
                                }
                                """.formatted(benchExerciseId)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        // User B cannot complete or skip User A's training_log -> 403 RFC 7807
        mockMvc.perform(post("/api/v1/workouts/logs/{logId}/complete", logAId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mockMvc.perform(post("/api/v1/workouts/logs/{logId}/skip", logAId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        // User B's split list is empty and User A's data remains untouched
        mockMvc.perform(get("/api/v1/splits")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/v1/workouts/by-date")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken())
                        .param("date", "2026-06-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PLANNED"))
                .andExpect(jsonPath("$.completedSets.length()").value(0));
    }

    @Test
    void shouldReconcileGhostLogsPreserveCompletedRejectMismatchedExerciseAndSyncDaysPerWeek() throws Exception {
        UserSession user = registerUser("reconcile-athlete", "ReconcilePass#2026", "Tiago Rocha");

        // Create Split A (UPPER_LOWER: Mon=1 training, Wed=3 rest)
        JsonNode splitA = createSplit(user.accessToken(), """
                {
                  "name": "Upper/Lower A",
                  "description": "Original",
                  "splitType": "UPPER_LOWER",
                  "daysPerWeek": 4,
                  "activate": true
                }
                """);
        UUID splitAId = UUID.fromString(splitA.get("id").asText());
        UUID splitAMondayId = UUID.fromString(splitA.get("days").get(0).get("id").asText());
        UUID splitAItemId = addItem(user.accessToken(), splitAId, splitAMondayId, """
                {
                  "exerciseId": "%s",
                  "setMode": "STANDARD",
                  "setsCount": 3,
                  "repsTarget": "10",
                  "restSeconds": 90
                }
                """.formatted(benchExerciseId));

        // Create Split B (FULL_BODY 3x: Mon=1, Wed=3, Fri=5 training; Tue=2 rest)
        JsonNode splitB = createSplit(user.accessToken(), """
                {
                  "name": "Full Body B",
                  "description": "Alternativa",
                  "splitType": "FULL_BODY",
                  "daysPerWeek": 3,
                  "activate": false
                }
                """);
        UUID splitBId = UUID.fromString(splitB.get("id").asText());

        // 1. Load 2026-06-08 (Monday) and 2026-06-10 (Wednesday, non-holiday week) under Split A
        MvcResult monLogRes = mockMvc.perform(get("/api/v1/workouts/by-date")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .param("date", "2026-06-08"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workoutSplitId").value(splitAId.toString()))
                .andExpect(jsonPath("$.status").value("PLANNED"))
                .andReturn();
        UUID monLogId = UUID.fromString(objectMapper.readTree(monLogRes.getResponse().getContentAsString()).get("logId").asText());

        // Reject recordSetLog when workoutItemId belongs to benchExerciseId but exerciseId is squatExerciseId -> 422
        mockMvc.perform(post("/api/v1/workouts/logs/{logId}/sets", monLogId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "workoutItemId": "%s",
                                  "exerciseId": "%s",
                                  "setNumber": 1,
                                  "setMode": "STANDARD",
                                  "repsCompleted": 10
                                }
                                """.formatted(splitAItemId, squatExerciseId)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://fitraa.app/errors/mismatched-exercise"));

        // Completing with 0 sets logged must be blocked by the ~20% minimum completion rule -> 422
        mockMvc.perform(post("/api/v1/workouts/logs/{logId}/complete", monLogId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "durationSeconds": 1800,
                                  "notes": "Tentativa sem séries"
                                }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.type").value("https://fitraa.app/errors/min-workout-progress-required"));

        // Log valid set (>= 20% progress) so completing Monday under Split A succeeds
        mockMvc.perform(post("/api/v1/workouts/logs/{logId}/sets", monLogId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "workoutItemId": "%s",
                                  "exerciseId": "%s",
                                  "setNumber": 1,
                                  "setMode": "STANDARD",
                                  "repsCompleted": 10,
                                  "weightUsed": 60.00
                                }
                                """.formatted(splitAItemId, benchExerciseId)))
                .andExpect(status().isCreated());

        // Complete Monday under Split A -> must NEVER be overwritten on split switch
        mockMvc.perform(post("/api/v1/workouts/logs/{logId}/complete", monLogId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "durationSeconds": 1800,
                                  "notes": "Concluído na rotina A"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Materialize Wednesday (2026-06-10) as REST under Split A
        mockMvc.perform(get("/api/v1/workouts/by-date")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .param("date", "2026-06-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workoutSplitId").value(splitAId.toString()))
                .andExpect(jsonPath("$.status").value("REST"));

        // 2. Switch active split to Split B (where Wednesday IS a training day)
        mockMvc.perform(post("/api/v1/splits/{splitId}/activate", splitBId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken()))
                .andExpect(status().isOk());

        // Wednesday ghost REST log reconciles immediately to Split B PLANNED
        mockMvc.perform(get("/api/v1/workouts/by-date")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .param("date", "2026-06-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workoutSplitId").value(splitBId.toString()))
                .andExpect(jsonPath("$.status").value("PLANNED"))
                .andExpect(jsonPath("$.restDay").value(false));

        // Monday COMPLETED log MUST remain attached to Split A and COMPLETED
        mockMvc.perform(get("/api/v1/workouts/by-date")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .param("date", "2026-06-08"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workoutSplitId").value(splitAId.toString()))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.durationSeconds").value(1800));

        // 3. Toggle Wednesday (day 3) on Split B to restDay=true -> syncs daysPerWeek to 2 & reconciles 2026-06-10 to REST
        mockMvc.perform(put("/api/v1/splits/{splitId}/days/3", splitBId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Quarta Descanso",
                                  "restDay": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.restDay").value(true));

        mockMvc.perform(get("/api/v1/splits/{splitId}", splitBId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.daysPerWeek").value(2));

        mockMvc.perform(get("/api/v1/workouts/by-date")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .param("date", "2026-06-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workoutSplitId").value(splitBId.toString()))
                .andExpect(jsonPath("$.status").value("REST"))
                .andExpect(jsonPath("$.restDay").value(true));

        // 4. Reject marking all 7 days as rest day on Split B (currently Mon=1 and Fri=5 are training)
        mockMvc.perform(put("/api/v1/splits/{splitId}/days/5", splitBId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Sexta Descanso",
                                  "restDay": true
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/splits/{splitId}/days/1", splitBId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Segunda Descanso",
                                  "restDay": true
                                }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.type").value("https://fitraa.app/errors/at-least-one-training-day"));

        // 5. Verify GET /api/v1/workouts/today?zone=America/Sao_Paulo and invalid zone handling
        mockMvc.perform(get("/api/v1/workouts/today")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .param("zone", "America/Sao_Paulo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.logId").isNotEmpty());

        mockMvc.perform(get("/api/v1/workouts/today")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                        .param("zone", "Invalid/Zone"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://fitraa.app/errors/invalid-timezone"));
    }

    private JsonNode createSplit(String accessToken, String payload) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/splits")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private UUID addItem(String accessToken, UUID splitId, UUID dayId, String payload) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/splits/{splitId}/days/{dayId}/items", splitId, dayId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
    }

    private JsonNode findCalendarDay(JsonNode calendarJson, int monthNumber, String isoDate) {
        JsonNode month = calendarJson.get("months").get(monthNumber - 1);
        for (JsonNode day : month.get("days")) {
            if (isoDate.equals(day.get("date").asText())) {
                return day;
            }
        }
        throw new AssertionError("Date " + isoDate + " not found in month " + monthNumber);
    }

    private UUID createTestExercise(
            String externalId,
            String nameEn,
            String namePt,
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
        entity.setBodyPart(bodyPart);
        entity.setTargetMuscle(targetMuscle);
        entity.setSecondaryMuscles(List.of("triceps"));
        entity.setEquipment(equipment);
        entity.setInstructionsPt(List.of("Execute com controle total do movimento."));
        entity.setExplanationPt("Exercício de teste de integração.");
        entity.setPurposePt("Validação de rotinas e logs.");
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        exerciseJpaRepository.saveAndFlush(entity);
        createdExerciseIds.add(id);
        return id;
    }

    private UserSession registerUser(String prefix, String password, String fullName) throws Exception {
        String email = prefix + "-" + UUID.randomUUID() + "@fitraa.test";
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
