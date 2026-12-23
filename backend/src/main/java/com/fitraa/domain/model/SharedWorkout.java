package com.fitraa.domain.model;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public class SharedWorkout {

    private final UUID id;
    private final String shareCode;
    private final UUID creatorUserId;
    private final UUID sourceSplitId;
    private final String creatorDisplayName;
    private final String splitName;
    private final SplitType splitType;
    private final int daysPerWeek;
    private final SharedSplitSnapshot splitSnapshot;
    private int importCount;
    private boolean active;
    private final Instant createdAt;

    public SharedWorkout(
            UUID id,
            String shareCode,
            UUID creatorUserId,
            UUID sourceSplitId,
            String creatorDisplayName,
            String splitName,
            SplitType splitType,
            int daysPerWeek,
            SharedSplitSnapshot splitSnapshot,
            int importCount,
            boolean active,
            Instant createdAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.shareCode = normalizeCode(shareCode);
        this.creatorUserId = Objects.requireNonNull(creatorUserId, "creatorUserId must not be null");
        this.sourceSplitId = sourceSplitId;
        this.creatorDisplayName = requireNonBlank(creatorDisplayName, "creatorDisplayName");
        this.splitName = requireNonBlank(splitName, "splitName");
        this.splitType = Objects.requireNonNull(splitType, "splitType must not be null");
        if (daysPerWeek < 1 || daysPerWeek > 7) {
            throw new IllegalArgumentException("daysPerWeek must be between 1 and 7");
        }
        this.daysPerWeek = daysPerWeek;
        this.splitSnapshot = Objects.requireNonNull(splitSnapshot, "splitSnapshot must not be null");
        if (importCount < 0) {
            throw new IllegalArgumentException("importCount must be >= 0");
        }
        this.importCount = importCount;
        this.active = active;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public static SharedWorkout createNew(
            String shareCode,
            UUID creatorUserId,
            UUID sourceSplitId,
            String creatorDisplayName,
            String splitName,
            SplitType splitType,
            int daysPerWeek,
            SharedSplitSnapshot splitSnapshot,
            Instant now
    ) {
        return new SharedWorkout(
                UUID.randomUUID(),
                shareCode,
                creatorUserId,
                sourceSplitId,
                creatorDisplayName,
                splitName,
                splitType,
                daysPerWeek,
                splitSnapshot,
                0,
                true,
                now
        );
    }

    public static String normalizeCode(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new IllegalArgumentException("shareCode must not be blank");
        }
        return rawCode.trim().toUpperCase(Locale.ROOT);
    }

    public void incrementImportCount() {
        this.importCount += 1;
    }

    public void deactivate() {
        this.active = false;
    }

    private static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        return value.trim();
    }

    public UUID getId() {
        return id;
    }

    public String getShareCode() {
        return shareCode;
    }

    public UUID getCreatorUserId() {
        return creatorUserId;
    }

    public UUID getSourceSplitId() {
        return sourceSplitId;
    }

    public String getCreatorDisplayName() {
        return creatorDisplayName;
    }

    public String getSplitName() {
        return splitName;
    }

    public SplitType getSplitType() {
        return splitType;
    }

    public int getDaysPerWeek() {
        return daysPerWeek;
    }

    public SharedSplitSnapshot getSplitSnapshot() {
        return splitSnapshot;
    }

    public int getImportCount() {
        return importCount;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
