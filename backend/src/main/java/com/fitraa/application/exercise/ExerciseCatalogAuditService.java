package com.fitraa.application.exercise;

import com.fitraa.application.exercise.ingestion.EnrichedExerciseData;
import com.fitraa.application.exercise.ingestion.ExerciseDbRecord;
import com.fitraa.application.exercise.ingestion.ExercisePtBrEnricher;
import com.fitraa.application.exercise.port.ExerciseCatalogCachePort;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.repository.ExerciseRepository;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Re-applies deep anatomical, naming, and step-by-step PT-BR instruction audits
 * to all existing exercises in the database once per audit version, preserving
 * every exercise UUID and media key intact.
 */
@Service
public class ExerciseCatalogAuditService {

    private static final Logger log = LoggerFactory.getLogger(ExerciseCatalogAuditService.class);
    private static final String AUDIT_META_KEY = "exercise_catalog_audit_version";
    private static final String CURRENT_AUDIT_VERSION = "v7_deep_audit_2026_12";

    private final ExerciseRepository exerciseRepository;
    private final ExercisePtBrEnricher enricher;
    private final ExerciseCatalogCachePort cachePort;
    private final JdbcTemplate jdbcTemplate;

    public ExerciseCatalogAuditService(
            ExerciseRepository exerciseRepository,
            ExercisePtBrEnricher enricher,
            ExerciseCatalogCachePort cachePort,
            JdbcTemplate jdbcTemplate
    ) {
        this.exerciseRepository = exerciseRepository;
        this.enricher = enricher;
        this.cachePort = cachePort;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void runAuditIfNeeded() {
        List<String> versions = jdbcTemplate.queryForList(
                "SELECT meta_value FROM system_metadata WHERE meta_key = ?",
                String.class,
                AUDIT_META_KEY
        );
        if (!versions.isEmpty() && CURRENT_AUDIT_VERSION.equals(versions.get(0))) {
            return;
        }

        List<Exercise> all = exerciseRepository.findAll();
        if (all.isEmpty()) {
            return;
        }

        Instant now = Instant.now();
        int updated = 0;
        for (Exercise existing : all) {
            ExerciseDbRecord source = new ExerciseDbRecord(
                    existing.getExternalId(),
                    existing.getNameEn(),
                    null,
                    existing.getBodyPart(),
                    existing.getTargetMuscle(),
                    existing.getSecondaryMuscles(),
                    existing.getEquipment(),
                    existing.getInstructionsEn(),
                    null,
                    null,
                    null,
                    existing.getSourceMediaUrl()
            );
            EnrichedExerciseData enriched = enricher.enrich(source);
            existing.updateFromIngestion(
                    enriched.nameEn(),
                    enriched.namePt(),
                    enriched.nameEs(),
                    enriched.bodyPart(),
                    enriched.targetMuscle(),
                    enriched.secondaryMuscles(),
                    enriched.equipment(),
                    enriched.instructionsPt(),
                    enriched.instructionsEn(),
                    enriched.instructionsEs(),
                    enriched.explanationPt(),
                    enriched.explanationEn(),
                    enriched.explanationEs(),
                    enriched.purposePt(),
                    enriched.purposeEn(),
                    enriched.purposeEs(),
                    existing.getMediaObjectKey(),
                    existing.getMediaContentType(),
                    existing.getSourceMediaUrl(),
                    now
            );
            exerciseRepository.save(existing);
            updated++;
        }

        jdbcTemplate.update(
                """
                INSERT INTO system_metadata (meta_key, meta_value, updated_at)
                VALUES (?, ?, NOW())
                ON CONFLICT (meta_key) DO UPDATE SET meta_value = EXCLUDED.meta_value, updated_at = NOW()
                """,
                AUDIT_META_KEY,
                CURRENT_AUDIT_VERSION
        );
        try {
            cachePort.invalidateAll();
        } catch (Exception ex) {
            log.warn("Could not evict exercise catalog cache after audit: {}", ex.getMessage());
        }
        log.info("Exercise catalog deep audit ({}) completed: {} exercises updated.", CURRENT_AUDIT_VERSION, updated);
    }
}
