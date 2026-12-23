package com.fitraa.web.exercise;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitraa.application.exercise.IngestExercisesUseCase;
import com.fitraa.application.exercise.ingestion.ExerciseDbRecord;
import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.infrastructure.persistence.entity.ExerciseJpaEntity;
import com.fitraa.infrastructure.persistence.repository.ExerciseJpaRepository;
import com.fitraa.infrastructure.persistence.repository.UserJpaRepository;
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
        "fitraa.security.rate-limit.enabled=false",
        "fitraa.ingestion.run-on-startup=false",
        "fitraa.ingestion.media-timeout-seconds=2"
})
class ExerciseCatalogIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private IngestExercisesUseCase ingestExercisesUseCase;

    @Autowired
    private ExerciseJpaRepository exerciseJpaRepository;

    @Autowired
    private UserJpaRepository userJpaRepository;

    @Autowired
    private MediaStoragePort mediaStoragePort;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private final List<String> createdExternalIds = new ArrayList<>();
    private final List<UUID> createdUserIds = new ArrayList<>();

    @AfterEach
    void cleanup() {
        for (String externalId : createdExternalIds) {
            exerciseJpaRepository.findByExternalId(externalId)
                    .ifPresent(entity -> exerciseJpaRepository.deleteById(entity.getId()));
        }
        createdExternalIds.clear();

        for (UUID userId : createdUserIds) {
            userJpaRepository.deleteById(userId);
        }
        createdUserIds.clear();

        Set<String> cacheKeys = redisTemplate.keys("fitraa:exercises:*");
        if (cacheKeys != null && !cacheKeys.isEmpty()) {
            redisTemplate.delete(cacheKeys);
        }
    }

    @Test
    void shouldIngestIdempotentlyWithMinioFallbackAndServeCachedFilteredCatalog() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String exBenchId = "test-bench-" + suffix;
        String exSquatId = "test-squat-" + suffix;
        String exRowId = "test-row-" + suffix;
        createdExternalIds.addAll(List.of(exBenchId, exSquatId, exRowId));

        List<ExerciseDbRecord> batch = List.of(
                new ExerciseDbRecord(
                        exBenchId,
                        "barbell bench press " + suffix,
                        "Supino Reto Teste " + suffix,
                        "chest",
                        "pectorals",
                        List.of("triceps", "anterior deltoids"),
                        "barbell",
                        List.of("Step:1 Lie flat on a bench.", "Step:2 Press upward under control."),
                        null,
                        null,
                        null,
                        "http://127.0.0.1:1/unreachable-gif.gif"
                ),
                new ExerciseDbRecord(
                        exSquatId,
                        "barbell full squat " + suffix,
                        "Agachamento Livre Teste " + suffix,
                        "upper legs",
                        "quads",
                        List.of("glutes", "hamstrings"),
                        "barbell",
                        List.of("Step:1 Brace core and squat smoothly."),
                        null,
                        null,
                        null,
                        "http://127.0.0.1:1/unreachable-squat.gif"
                ),
                new ExerciseDbRecord(
                        exRowId,
                        "cable seated row " + suffix,
                        "Remada Baixa Teste " + suffix,
                        "back",
                        "upper back",
                        List.of("lats", "biceps"),
                        "cable",
                        List.of("Step:1 Pull handle to lower ribcage."),
                        null,
                        null,
                        null,
                        null
                )
        );

        // 1. First ingestion creates 3 exercises and stores fallback SVGs in MinIO
        IngestExercisesUseCase.IngestionReport firstReport = ingestExercisesUseCase.ingest(batch);
        assertThat(firstReport.totalRead()).isEqualTo(3);
        assertThat(firstReport.created()).isEqualTo(3);
        assertThat(firstReport.updated()).isEqualTo(0);
        assertThat(firstReport.mediaFallbackUsed()).isEqualTo(3);
        assertThat(firstReport.failed()).isEqualTo(0);

        ExerciseJpaEntity persistedBench = exerciseJpaRepository.findByExternalId(exBenchId).orElseThrow();
        UUID originalBenchUuid = persistedBench.getId();
        assertThat(persistedBench.getMediaObjectKey()).isEqualTo("exercises/" + exBenchId + ".svg");
        assertThat(mediaStoragePort.exists(persistedBench.getMediaObjectKey())).isTrue();

        // 2. Second ingestion is strictly idempotent (same UUID, 0 created, 3 updated, existing MinIO media kept)
        IngestExercisesUseCase.IngestionReport secondReport = ingestExercisesUseCase.ingest(batch);
        assertThat(secondReport.created()).isEqualTo(0);
        assertThat(secondReport.updated()).isEqualTo(3);
        assertThat(secondReport.mediaSkippedExisting()).isEqualTo(3);
        assertThat(exerciseJpaRepository.findByExternalId(exBenchId).orElseThrow().getId())
                .isEqualTo(originalBenchUuid);

        // 3. Unauthenticated request is rejected with 401 RFC 7807
        mockMvc.perform(get("/api/v1/exercises"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        String accessToken = registerAndGetAccessToken();

        // 4. Filter by name (PT-BR), bodyPart, targetMuscle, equipment
        mockMvc.perform(get("/api/v1/exercises")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .param("name", suffix)
                        .param("bodyPart", "chest")
                        .param("targetMuscle", "pectorals")
                        .param("equipment", "barbell")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(originalBenchUuid.toString()))
                .andExpect(jsonPath("$.content[0].namePt").value("Supino Reto Teste " + suffix))
                .andExpect(jsonPath("$.content[0].mediaUrl").value(
                        org.hamcrest.Matchers.containsString("/media/exercises/" + exBenchId + ".svg")
                ));

        // 4b. Verify same-origin media streaming endpoint serves stored SVG with CORP and cache headers
        mockMvc.perform(get("/api/v1/media/exercises/{filename}", exBenchId + ".svg"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("image/svg+xml"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Cross-Origin-Resource-Policy", "cross-origin"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string(HttpHeaders.CACHE_CONTROL, org.hamcrest.Matchers.containsString("max-age=604800")));

        // Invalid filename is rejected with 400
        mockMvc.perform(get("/api/v1/media/exercises/{filename}", "bad..file.exe"))
                .andExpect(status().isBadRequest());

        // Verify Redis page cache entry was written
        Set<String> pageCacheKeys = redisTemplate.keys("fitraa:exercises:page:*");
        assertThat(pageCacheKeys).isNotEmpty();

        // 5. Filter by English name substring across all 3 items with pagination (size=2)
        mockMvc.perform(get("/api/v1/exercises")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .param("name", suffix)
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.content.length()").value(2));

        // 6. Get full detail by ID & verify Redis detail cache
        mockMvc.perform(get("/api/v1/exercises/{id}", originalBenchUuid)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(originalBenchUuid.toString()))
                .andExpect(jsonPath("$.externalId").value(exBenchId))
                .andExpect(jsonPath("$.explanationPt").isNotEmpty())
                .andExpect(jsonPath("$.explanationEn").isNotEmpty())
                .andExpect(jsonPath("$.explanationEs").isNotEmpty())
                .andExpect(jsonPath("$.purposePt").isNotEmpty())
                .andExpect(jsonPath("$.purposeEn").isNotEmpty())
                .andExpect(jsonPath("$.purposeEs").isNotEmpty())
                .andExpect(jsonPath("$.nameEs").isNotEmpty())
                .andExpect(jsonPath("$.instructionsPt").isArray())
                .andExpect(jsonPath("$.instructionsPt.length()").value(4))
                .andExpect(jsonPath("$.instructionsEn").isArray())
                .andExpect(jsonPath("$.instructionsEn.length()").value(2))
                .andExpect(jsonPath("$.instructionsEs").isArray())
                .andExpect(jsonPath("$.instructionsEs.length()").value(4))
                .andExpect(jsonPath("$.mediaContentType").value("image/svg+xml"))
                .andExpect(jsonPath("$.mediaUrl").value(
                        org.hamcrest.Matchers.containsString("/media/exercises/" + exBenchId + ".svg")
                ));

        Set<String> detailCacheKeys = redisTemplate.keys("fitraa:exercises:detail:*");
        assertThat(detailCacheKeys).isNotEmpty();

        // 7. Re-ingestion with updated name invalidates Redis cache immediately
        List<ExerciseDbRecord> updatedBatch = List.of(
                new ExerciseDbRecord(
                        exBenchId,
                        "barbell bench press " + suffix,
                        "Supino Reto Atualizado " + suffix,
                        "chest",
                        "pectorals",
                        List.of("triceps"),
                        "barbell",
                        List.of("Step:1 Press smoothly."),
                        null,
                        null,
                        null,
                        "http://127.0.0.1:1/unreachable-gif.gif"
                )
        );
        ingestExercisesUseCase.ingest(updatedBatch);

        mockMvc.perform(get("/api/v1/exercises/{id}", originalBenchUuid)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.namePt").value("Supino Reto Atualizado " + suffix));

        // 8. Missing exercise returns 404 RFC 7807
        mockMvc.perform(get("/api/v1/exercises/{id}", UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://fitraa.app/errors/resource-not-found"));

        // 9. Invalid pagination params return 400 RFC 7807
        mockMvc.perform(get("/api/v1/exercises")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .param("page", "-1")
                        .param("size", "500"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        // 10. GET /api/v1/exercises/filters returns distinct sorted bodyParts, targetMuscles, equipments and caches in Redis
        MvcResult filtersRes = mockMvc.perform(get("/api/v1/exercises/filters")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bodyParts").isArray())
                .andExpect(jsonPath("$.targetMuscles").isArray())
                .andExpect(jsonPath("$.equipments").isArray())
                .andReturn();

        JsonNode filtersJson = objectMapper.readTree(filtersRes.getResponse().getContentAsString());
        List<String> bodyParts = new ArrayList<>();
        filtersJson.get("bodyParts").forEach(n -> bodyParts.add(n.asText()));
        List<String> targetMuscles = new ArrayList<>();
        filtersJson.get("targetMuscles").forEach(n -> targetMuscles.add(n.asText()));
        List<String> equipments = new ArrayList<>();
        filtersJson.get("equipments").forEach(n -> equipments.add(n.asText()));

        assertThat(bodyParts).contains("chest", "upper legs", "back").isSorted().doesNotHaveDuplicates();
        assertThat(targetMuscles).contains("pectorals", "quads", "upper back").isSorted().doesNotHaveDuplicates();
        assertThat(equipments).contains("barbell", "cable").isSorted().doesNotHaveDuplicates();

        Set<String> filterCacheKeys = redisTemplate.keys("fitraa:exercises:filters:*");
        assertThat(filterCacheKeys).isNotEmpty();

        // Second call serves cleanly from Redis cache
        mockMvc.perform(get("/api/v1/exercises/filters")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bodyParts.length()").value(bodyParts.size()));
    }

    private String registerAndGetAccessToken() throws Exception {
        String email = "catalog-" + UUID.randomUUID() + "@fitraa.test";
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "CatalogPassword#2026",
                                  "fullName": "Atleta Catalogo"
                                }
                                """.formatted(email)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        createdUserIds.add(UUID.fromString(json.get("user").get("id").asText()));
        return json.get("accessToken").asText();
    }
}
