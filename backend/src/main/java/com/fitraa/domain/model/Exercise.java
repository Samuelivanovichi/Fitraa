package com.fitraa.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public class Exercise {

    private final UUID id;
    private final String externalId;
    private String nameEn;
    private String namePt;
    private String nameEs;
    private String bodyPart;
    private String targetMuscle;
    private List<String> secondaryMuscles;
    private String equipment;
    private List<String> instructionsPt;
    private List<String> instructionsEn;
    private List<String> instructionsEs;
    private String explanationPt;
    private String explanationEn;
    private String explanationEs;
    private String purposePt;
    private String purposeEn;
    private String purposeEs;
    private String mediaObjectKey;
    private String mediaContentType;
    private String sourceMediaUrl;
    private final Instant createdAt;
    private Instant updatedAt;

    public Exercise(
            UUID id,
            String externalId,
            String nameEn,
            String namePt,
            String bodyPart,
            String targetMuscle,
            List<String> secondaryMuscles,
            String equipment,
            List<String> instructionsPt,
            String explanationPt,
            String purposePt,
            String mediaObjectKey,
            String mediaContentType,
            String sourceMediaUrl,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(
                id,
                externalId,
                nameEn,
                namePt,
                namePt,
                bodyPart,
                targetMuscle,
                secondaryMuscles,
                equipment,
                instructionsPt,
                List.of(),
                List.of(),
                explanationPt,
                "",
                "",
                purposePt,
                "",
                "",
                mediaObjectKey,
                mediaContentType,
                sourceMediaUrl,
                createdAt,
                updatedAt
        );
    }

    public Exercise(
            UUID id,
            String externalId,
            String nameEn,
            String namePt,
            String nameEs,
            String bodyPart,
            String targetMuscle,
            List<String> secondaryMuscles,
            String equipment,
            List<String> instructionsPt,
            List<String> instructionsEn,
            List<String> instructionsEs,
            String explanationPt,
            String explanationEn,
            String explanationEs,
            String purposePt,
            String purposeEn,
            String purposeEs,
            String mediaObjectKey,
            String mediaContentType,
            String sourceMediaUrl,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.externalId = requireNonBlank(externalId, "externalId");
        this.nameEn = requireNonBlank(nameEn, "nameEn");
        this.namePt = requireNonBlank(namePt, "namePt");
        this.nameEs = safeText(nameEs);
        this.bodyPart = normalizeCategory(bodyPart, "bodyPart");
        this.targetMuscle = normalizeCategory(targetMuscle, "targetMuscle");
        this.secondaryMuscles = secondaryMuscles == null ? List.of() : List.copyOf(secondaryMuscles);
        this.equipment = normalizeCategory(equipment, "equipment");
        this.instructionsPt = instructionsPt == null ? List.of() : List.copyOf(instructionsPt);
        this.instructionsEn = instructionsEn == null ? List.of() : List.copyOf(instructionsEn);
        this.instructionsEs = instructionsEs == null ? List.of() : List.copyOf(instructionsEs);
        this.explanationPt = requireNonBlank(explanationPt, "explanationPt");
        this.explanationEn = safeText(explanationEn);
        this.explanationEs = safeText(explanationEs);
        this.purposePt = requireNonBlank(purposePt, "purposePt");
        this.purposeEn = safeText(purposeEn);
        this.purposeEs = safeText(purposeEs);
        this.mediaObjectKey = mediaObjectKey;
        this.mediaContentType = mediaContentType;
        this.sourceMediaUrl = sourceMediaUrl;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static Exercise createNew(
            String externalId,
            String nameEn,
            String namePt,
            String nameEs,
            String bodyPart,
            String targetMuscle,
            List<String> secondaryMuscles,
            String equipment,
            List<String> instructionsPt,
            List<String> instructionsEn,
            List<String> instructionsEs,
            String explanationPt,
            String explanationEn,
            String explanationEs,
            String purposePt,
            String purposeEn,
            String purposeEs,
            String mediaObjectKey,
            String mediaContentType,
            String sourceMediaUrl,
            Instant now
    ) {
        return new Exercise(
                UUID.randomUUID(),
                externalId,
                nameEn,
                namePt,
                nameEs,
                bodyPart,
                targetMuscle,
                secondaryMuscles,
                equipment,
                instructionsPt,
                instructionsEn,
                instructionsEs,
                explanationPt,
                explanationEn,
                explanationEs,
                purposePt,
                purposeEn,
                purposeEs,
                mediaObjectKey,
                mediaContentType,
                sourceMediaUrl,
                now,
                now
        );
    }

    public void updateFromIngestion(
            String nameEn,
            String namePt,
            String nameEs,
            String bodyPart,
            String targetMuscle,
            List<String> secondaryMuscles,
            String equipment,
            List<String> instructionsPt,
            List<String> instructionsEn,
            List<String> instructionsEs,
            String explanationPt,
            String explanationEn,
            String explanationEs,
            String purposePt,
            String purposeEn,
            String purposeEs,
            String mediaObjectKey,
            String mediaContentType,
            String sourceMediaUrl,
            Instant now
    ) {
        this.nameEn = requireNonBlank(nameEn, "nameEn");
        this.namePt = requireNonBlank(namePt, "namePt");
        this.nameEs = safeText(nameEs);
        this.bodyPart = normalizeCategory(bodyPart, "bodyPart");
        this.targetMuscle = normalizeCategory(targetMuscle, "targetMuscle");
        this.secondaryMuscles = secondaryMuscles == null ? List.of() : List.copyOf(secondaryMuscles);
        this.equipment = normalizeCategory(equipment, "equipment");
        this.instructionsPt = instructionsPt == null ? List.of() : List.copyOf(instructionsPt);
        this.instructionsEn = instructionsEn == null ? List.of() : List.copyOf(instructionsEn);
        this.instructionsEs = instructionsEs == null ? List.of() : List.copyOf(instructionsEs);
        this.explanationPt = requireNonBlank(explanationPt, "explanationPt");
        this.explanationEn = safeText(explanationEn);
        this.explanationEs = safeText(explanationEs);
        this.purposePt = requireNonBlank(purposePt, "purposePt");
        this.purposeEn = safeText(purposeEn);
        this.purposeEs = safeText(purposeEs);
        if (mediaObjectKey != null && !mediaObjectKey.isBlank()) {
            this.mediaObjectKey = mediaObjectKey;
            this.mediaContentType = mediaContentType;
        }
        this.sourceMediaUrl = sourceMediaUrl;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public boolean hasRealMediaUploaded() {
        return mediaObjectKey != null
                && !mediaObjectKey.isBlank()
                && mediaContentType != null
                && !mediaContentType.equalsIgnoreCase("image/svg+xml");
    }

    /**
     * Resolves the best playable media URL for this exercise:
     * 1) Uploaded storage object key (via storageUrlResolver),
     * 2) Direct verified external sourceMediaUrl (e.g. Cloudflare ExerciseDB GIFs for curated mobility drills).
     */
    public String resolveMediaUrl(java.util.function.Function<String, String> storageUrlResolver) {
        if (mediaObjectKey != null && !mediaObjectKey.isBlank() && storageUrlResolver != null) {
            String resolved = storageUrlResolver.apply(mediaObjectKey);
            if (resolved != null && !resolved.isBlank()) {
                return resolved;
            }
        }
        return (sourceMediaUrl != null && !sourceMediaUrl.isBlank()) ? sourceMediaUrl : null;
    }

    private static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        return value.trim();
    }

    private static String safeText(String value) {
        return value == null ? "" : value.trim();
    }

    private static String normalizeCategory(String value, String fieldName) {
        return requireNonBlank(value, fieldName).toLowerCase(Locale.ROOT);
    }

    public UUID getId() {
        return id;
    }

    public String getExternalId() {
        return externalId;
    }

    public String getNameEn() {
        return nameEn;
    }

    public String getNamePt() {
        return namePt;
    }

    public String getNameEs() {
        return nameEs;
    }

    public String getBodyPart() {
        return bodyPart;
    }

    public String getTargetMuscle() {
        return targetMuscle;
    }

    public List<String> getSecondaryMuscles() {
        return secondaryMuscles;
    }

    public String getEquipment() {
        return equipment;
    }

    public List<String> getInstructionsPt() {
        return instructionsPt;
    }

    public List<String> getInstructionsEn() {
        return instructionsEn;
    }

    public List<String> getInstructionsEs() {
        return instructionsEs;
    }

    public String getExplanationPt() {
        return explanationPt;
    }

    public String getExplanationEn() {
        return explanationEn;
    }

    public String getExplanationEs() {
        return explanationEs;
    }

    public String getPurposePt() {
        return purposePt;
    }

    public String getPurposeEn() {
        return purposeEn;
    }

    public String getPurposeEs() {
        return purposeEs;
    }

    public String getMediaObjectKey() {
        return mediaObjectKey;
    }

    public String getMediaContentType() {
        return mediaContentType;
    }

    public String getSourceMediaUrl() {
        return sourceMediaUrl;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
