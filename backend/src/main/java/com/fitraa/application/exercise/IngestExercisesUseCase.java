package com.fitraa.application.exercise;

import com.fitraa.application.exercise.ingestion.EnrichedExerciseData;
import com.fitraa.application.exercise.ingestion.ExerciseDbRecord;
import com.fitraa.application.exercise.ingestion.ExercisePtBrEnricher;
import com.fitraa.application.exercise.ingestion.FallbackExerciseSvgGenerator;
import com.fitraa.application.exercise.port.ExerciseCatalogCachePort;
import com.fitraa.application.exercise.port.MediaDownloaderPort;
import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.repository.ExerciseRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class IngestExercisesUseCase {

    private static final Logger log = LoggerFactory.getLogger(IngestExercisesUseCase.class);
    private static final int MEDIA_CONCURRENCY_LIMIT = 16;

    private final ExerciseRepository exerciseRepository;
    private final ExercisePtBrEnricher enricher;
    private final MediaDownloaderPort mediaDownloader;
    private final MediaStoragePort mediaStorage;
    private final FallbackExerciseSvgGenerator fallbackSvgGenerator;
    private final ExerciseCatalogCachePort catalogCache;

    public IngestExercisesUseCase(
            ExerciseRepository exerciseRepository,
            ExercisePtBrEnricher enricher,
            MediaDownloaderPort mediaDownloader,
            MediaStoragePort mediaStorage,
            FallbackExerciseSvgGenerator fallbackSvgGenerator,
            ExerciseCatalogCachePort catalogCache
    ) {
        this.exerciseRepository = exerciseRepository;
        this.enricher = enricher;
        this.mediaDownloader = mediaDownloader;
        this.mediaStorage = mediaStorage;
        this.fallbackSvgGenerator = fallbackSvgGenerator;
        this.catalogCache = catalogCache;
    }

    public IngestionReport ingest(List<ExerciseDbRecord> records) {
        if (records == null || records.isEmpty()) {
            return new IngestionReport(0, 0, 0, 0, 0, 0, 0);
        }

        // Phase 1: Snapshot existing exercises on main thread to avoid concurrent JPA access
        Map<String, Exercise> existingByExternalId = new HashMap<>();
        for (Exercise existing : exerciseRepository.findAll()) {
            existingByExternalId.put(existing.getExternalId(), existing);
        }

        // Phase 2: Parallelize PT-BR enrichment + media download/MinIO upload with bounded virtual threads
        Semaphore semaphore = new Semaphore(MEDIA_CONCURRENCY_LIMIT);
        List<PreparedRecord> preparedRecords = new ArrayList<>(records.size());

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<PreparedRecord>> futures = new ArrayList<>(records.size());
            for (ExerciseDbRecord record : records) {
                Exercise existingSnapshot = existingByExternalId.get(record.externalId());
                futures.add(executor.submit(() -> prepareRecord(record, existingSnapshot, semaphore)));
            }

            for (int i = 0; i < futures.size(); i++) {
                ExerciseDbRecord record = records.get(i);
                try {
                    preparedRecords.add(futures.get(i).get());
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    preparedRecords.add(PreparedRecord.failed(record, ex));
                } catch (ExecutionException ex) {
                    preparedRecords.add(PreparedRecord.failed(record, ex.getCause() != null ? ex.getCause() : ex));
                }
            }
        }

        // Phase 3: Clean, thread-safe sequential DB upserts
        int created = 0;
        int updated = 0;
        int mediaUploadedFromSource = 0;
        int mediaFallbackUsed = 0;
        int mediaSkippedExisting = 0;
        int failed = 0;

        for (PreparedRecord prepared : preparedRecords) {
            if (prepared.error() != null) {
                failed++;
                log.warn(
                        "Failed to prepare exercise externalId='{}': {}",
                        prepared.record().externalId(),
                        prepared.error().getMessage()
                );
                continue;
            }

            try {
                ExerciseDbRecord record = prepared.record();
                EnrichedExerciseData enriched = prepared.enriched();
                MediaOutcome mediaOutcome = prepared.mediaOutcome();
                Instant now = Instant.now();

                switch (mediaOutcome.source()) {
                    case DOWNLOADED_FROM_SOURCE -> mediaUploadedFromSource++;
                    case FALLBACK_GENERATED -> mediaFallbackUsed++;
                    case KEPT_EXISTING -> mediaSkippedExisting++;
                }

                Exercise existing = existingByExternalId.get(record.externalId());
                if (existing != null) {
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
                            mediaOutcome.objectKey(),
                            mediaOutcome.contentType(),
                            record.sourceMediaUrl(),
                            now
                    );
                    Exercise saved = exerciseRepository.save(existing);
                    existingByExternalId.put(saved.getExternalId(), saved);
                    updated++;
                } else {
                    Exercise createdExercise = Exercise.createNew(
                            record.externalId(),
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
                            mediaOutcome.objectKey(),
                            mediaOutcome.contentType(),
                            record.sourceMediaUrl(),
                            now
                    );
                    Exercise saved = exerciseRepository.save(createdExercise);
                    existingByExternalId.put(saved.getExternalId(), saved);
                    created++;
                }
            } catch (Exception ex) {
                failed++;
                log.warn(
                        "Failed to persist exercise externalId='{}': {}",
                        prepared.record().externalId(),
                        ex.getMessage()
                );
            }
        }

        if (created > 0 || updated > 0) {
            catalogCache.invalidateAll();
        }

        return new IngestionReport(
                records.size(),
                created,
                updated,
                mediaUploadedFromSource,
                mediaFallbackUsed,
                mediaSkippedExisting,
                failed
        );
    }

    private PreparedRecord prepareRecord(ExerciseDbRecord record, Exercise existing, Semaphore semaphore) {
        boolean acquired = false;
        try {
            semaphore.acquire();
            acquired = true;
            EnrichedExerciseData enriched = enricher.enrich(record);
            MediaOutcome mediaOutcome = resolveAndStoreMedia(record, enriched, existing);
            return new PreparedRecord(record, enriched, mediaOutcome, null);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return PreparedRecord.failed(record, ex);
        } catch (Exception ex) {
            return PreparedRecord.failed(record, ex);
        } finally {
            if (acquired) {
                semaphore.release();
            }
        }
    }

    private MediaOutcome resolveAndStoreMedia(
            ExerciseDbRecord record,
            EnrichedExerciseData enriched,
            Exercise existing
    ) {
        if (existing != null && existing.hasRealMediaUploaded() && mediaStorage.exists(existing.getMediaObjectKey())) {
            return new MediaOutcome(
                    existing.getMediaObjectKey(),
                    existing.getMediaContentType(),
                    MediaSource.KEPT_EXISTING
            );
        }

        String sanitizedId = sanitizeKeySegment(record.externalId());
        Optional<MediaDownloaderPort.DownloadedMedia> downloadedOpt = mediaDownloader.download(record.sourceMediaUrl());

        if (downloadedOpt.isPresent()) {
            MediaDownloaderPort.DownloadedMedia media = downloadedOpt.get();
            String objectKey = "exercises/" + sanitizedId + "." + media.extension();
            mediaStorage.upload(objectKey, media.bytes(), media.contentType());
            return new MediaOutcome(objectKey, media.contentType(), MediaSource.DOWNLOADED_FROM_SOURCE);
        }

        // Reuse existing fallback in MinIO if already present to keep re-runs fast & idempotent
        if (existing != null && existing.getMediaObjectKey() != null && mediaStorage.exists(existing.getMediaObjectKey())) {
            return new MediaOutcome(
                    existing.getMediaObjectKey(),
                    existing.getMediaContentType(),
                    MediaSource.KEPT_EXISTING
            );
        }

        String fallbackKey = "exercises/" + sanitizedId + ".svg";
        byte[] svgBytes = fallbackSvgGenerator.generate(
                enriched.namePt(),
                enriched.bodyPart(),
                enriched.targetMuscle(),
                enriched.equipment()
        );
        try {
            mediaStorage.upload(fallbackKey, svgBytes, "image/svg+xml");
            return new MediaOutcome(fallbackKey, "image/svg+xml", MediaSource.FALLBACK_GENERATED);
        } catch (Exception ex) {
            log.warn("Fallback SVG upload skipped for '{}': {}", sanitizedId, ex.getMessage());
            return new MediaOutcome(null, null, MediaSource.FALLBACK_GENERATED);
        }
    }

    private static String sanitizeKeySegment(String externalId) {
        return externalId.trim().replaceAll("[^a-zA-Z0-9_-]", "_");
    }

    private enum MediaSource {
        DOWNLOADED_FROM_SOURCE,
        FALLBACK_GENERATED,
        KEPT_EXISTING
    }

    private record MediaOutcome(String objectKey, String contentType, MediaSource source) {
    }

    private record PreparedRecord(
            ExerciseDbRecord record,
            EnrichedExerciseData enriched,
            MediaOutcome mediaOutcome,
            Throwable error
    ) {
        static PreparedRecord failed(ExerciseDbRecord record, Throwable error) {
            return new PreparedRecord(record, null, null, error);
        }
    }

    public record IngestionReport(
            int totalRead,
            int created,
            int updated,
            int mediaUploadedFromSource,
            int mediaFallbackUsed,
            int mediaSkippedExisting,
            int failed
    ) {
    }
}
