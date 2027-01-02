package com.fitraa.infrastructure.ingestion;

import com.fitraa.application.exercise.ExerciseCatalogAuditService;
import com.fitraa.application.exercise.IngestExercisesUseCase;
import com.fitraa.application.exercise.ingestion.ExerciseDbRecord;
import com.fitraa.domain.repository.ExerciseRepository;
import com.fitraa.infrastructure.config.ExerciseIngestionProperties;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

@Component
public class ExerciseIngestionCliRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ExerciseIngestionCliRunner.class);

    private final ExerciseIngestionProperties properties;
    private final ExerciseDbSourceParser sourceParser;
    private final IngestExercisesUseCase ingestExercisesUseCase;
    private final ExerciseRepository exerciseRepository;
    private final ExerciseCatalogAuditService exerciseCatalogAuditService;
    private final ConfigurableApplicationContext applicationContext;

    public ExerciseIngestionCliRunner(
            ExerciseIngestionProperties properties,
            ExerciseDbSourceParser sourceParser,
            IngestExercisesUseCase ingestExercisesUseCase,
            ExerciseRepository exerciseRepository,
            ExerciseCatalogAuditService exerciseCatalogAuditService,
            ConfigurableApplicationContext applicationContext
    ) {
        this.properties = properties;
        this.sourceParser = sourceParser;
        this.ingestExercisesUseCase = ingestExercisesUseCase;
        this.exerciseRepository = exerciseRepository;
        this.exerciseCatalogAuditService = exerciseCatalogAuditService;
        this.applicationContext = applicationContext;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (!properties.runOnStartup()) {
            Thread.ofVirtual().name("fitraa-catalog-seed").start(() -> {
                try {
                    // Let Spring Boot finish startup & pass Render health checks before warming RAM cache
                    Thread.sleep(10_000L);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
                runAutoSeedIfEmpty();
                try {
                    exerciseCatalogAuditService.runAuditIfNeeded();
                } catch (Exception ex) {
                    log.warn("Exercise catalog deep audit skipped: {}", ex.getMessage());
                }
                try {
                    int warmed = exerciseRepository.findAll().size();
                    log.info("Exercise catalog RAM cache pre-warmed with {} exercises.", warmed);
                } catch (Exception ex) {
                    log.warn("Exercise catalog RAM pre-warm skipped: {}", ex.getMessage());
                }
                // Compact one-time Spring/Flyway/Hibernate boot garbage and return pages to Linux OS
                System.gc();
            });
            return;
        }

        List<ExerciseDbRecord> records;
        if (properties.sourceUrl() != null && !properties.sourceUrl().isBlank()) {
            log.info("Starting ExerciseDB ingestion from API URL: {}", properties.sourceUrl());
            records = sourceParser.fetchFromApiUrl(
                    properties.sourceUrl(),
                    properties.apiKeyHeader(),
                    properties.apiKey(),
                    properties.maxItems()
            );
        } else {
            Path filePath = Path.of(properties.sourceFile()).toAbsolutePath().normalize();
            if (!Files.exists(filePath)) {
                throw new IllegalStateException("Exercise ingestion source file not found: " + filePath);
            }
            log.info("Starting ExerciseDB ingestion from local file: {}", filePath);
            records = readFromLocalFile(filePath);
        }

        IngestExercisesUseCase.IngestionReport report = ingestExercisesUseCase.ingest(records);
        logReport("ExerciseDB ingestion completed", report);

        if (properties.exitAfterRun()) {
            int exitCode = SpringApplication.exit(applicationContext, () -> report.failed() == 0 ? 0 : 1);
            System.exit(exitCode);
        }
    }

    private void runAutoSeedIfEmpty() {
        if (!properties.seedWhenEmpty()) {
            return;
        }
        if (exerciseRepository.count() > 0) {
            return;
        }
        if (properties.sourceFile() == null || properties.sourceFile().isBlank()) {
            log.warn("Exercise catalog is empty, but fitraa.ingestion.source-file is blank; skipping auto-seed.");
            return;
        }

        Path filePath = Path.of(properties.sourceFile()).toAbsolutePath().normalize();
        if (!Files.exists(filePath)) {
            log.warn("Exercise catalog is empty, but auto-seed source file does not exist: {}", filePath);
            return;
        }

        try {
            log.info("Exercise catalog is empty; auto-seeding once from local file: {}", filePath);
            List<ExerciseDbRecord> records = readFromLocalFile(filePath);
            IngestExercisesUseCase.IngestionReport report = ingestExercisesUseCase.ingest(records);
            logReport("Exercise catalog auto-seed completed", report);
        } catch (Exception ex) {
            log.error("Failed to auto-seed exercise catalog from {}: {}", filePath, ex.getMessage(), ex);
        }
    }

    private List<ExerciseDbRecord> readFromLocalFile(Path filePath) throws Exception {
        List<ExerciseDbRecord> all = sourceParser.readFromFile(filePath);
        return (properties.maxItems() > 0 && all.size() > properties.maxItems())
                ? all.subList(0, properties.maxItems())
                : all;
    }

    private void logReport(String prefix, IngestExercisesUseCase.IngestionReport report) {
        log.info(
                "{}: totalRead={}, created={}, updated={}, mediaFromSource={}, mediaFallback={}, mediaKeptExisting={}, failed={}",
                prefix,
                report.totalRead(),
                report.created(),
                report.updated(),
                report.mediaUploadedFromSource(),
                report.mediaFallbackUsed(),
                report.mediaSkippedExisting(),
                report.failed()
        );
    }
}
