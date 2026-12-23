package com.fitraa.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class TrainingLog {

    private final UUID id;
    private final UUID userId;
    private UUID workoutSplitId;
    private UUID splitDayId;
    private final LocalDate scheduledDate;
    private TrainingLogStatus status;
    private Instant startedAt;
    private Instant completedAt;
    private Integer durationSeconds;
    private String notes;
    private TrainingSessionMode sessionMode;
    private String customTitle;
    private List<CustomWorkoutItemSpec> customItems;
    private String holidayName;
    private String rescheduledNote;
    private final Instant createdAt;
    private Instant updatedAt;

    public TrainingLog(
            UUID id,
            UUID userId,
            UUID workoutSplitId,
            UUID splitDayId,
            LocalDate scheduledDate,
            TrainingLogStatus status,
            Instant startedAt,
            Instant completedAt,
            Integer durationSeconds,
            String notes,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(
                id, userId, workoutSplitId, splitDayId, scheduledDate, status,
                startedAt, completedAt, durationSeconds, notes,
                TrainingSessionMode.STANDARD, null, null, null, null,
                createdAt, updatedAt
        );
    }

    public TrainingLog(
            UUID id,
            UUID userId,
            UUID workoutSplitId,
            UUID splitDayId,
            LocalDate scheduledDate,
            TrainingLogStatus status,
            Instant startedAt,
            Instant completedAt,
            Integer durationSeconds,
            String notes,
            TrainingSessionMode sessionMode,
            String customTitle,
            List<CustomWorkoutItemSpec> customItems,
            String holidayName,
            String rescheduledNote,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.workoutSplitId = workoutSplitId;
        this.splitDayId = splitDayId;
        this.scheduledDate = Objects.requireNonNull(scheduledDate, "scheduledDate must not be null");
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.startedAt = startedAt;
        this.completedAt = completedAt;
        this.durationSeconds = durationSeconds;
        this.notes = normalizeOptional(notes);
        this.sessionMode = sessionMode != null ? sessionMode : TrainingSessionMode.STANDARD;
        this.customTitle = normalizeOptional(customTitle);
        this.customItems = customItems == null ? List.of() : List.copyOf(customItems);
        this.holidayName = normalizeOptional(holidayName);
        this.rescheduledNote = normalizeOptional(rescheduledNote);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static TrainingLog createScheduled(
            UUID userId,
            UUID workoutSplitId,
            UUID splitDayId,
            LocalDate scheduledDate,
            TrainingLogStatus status,
            Instant now
    ) {
        return createScheduled(userId, workoutSplitId, splitDayId, scheduledDate, status, null, null, now);
    }

    public static TrainingLog createScheduled(
            UUID userId,
            UUID workoutSplitId,
            UUID splitDayId,
            LocalDate scheduledDate,
            TrainingLogStatus status,
            String holidayName,
            String rescheduledNote,
            Instant now
    ) {
        return new TrainingLog(
                UUID.randomUUID(),
                userId,
                workoutSplitId,
                splitDayId,
                scheduledDate,
                status,
                null,
                null,
                null,
                null,
                TrainingSessionMode.STANDARD,
                null,
                List.of(),
                holidayName,
                rescheduledNote,
                now,
                now
        );
    }

    public boolean rescheduleFromSplit(UUID workoutSplitId, UUID splitDayId, TrainingLogStatus newStatus, Instant now) {
        return rescheduleFromSplit(workoutSplitId, splitDayId, newStatus, this.holidayName, this.rescheduledNote, now);
    }

    public boolean rescheduleFromSplit(
            UUID workoutSplitId,
            UUID splitDayId,
            TrainingLogStatus newStatus,
            String holidayName,
            String rescheduledNote,
            Instant now
    ) {
        if (this.status == TrainingLogStatus.COMPLETED || this.status == TrainingLogStatus.SKIPPED) {
            return false;
        }
        if (this.sessionMode == TrainingSessionMode.HOME_CALISTHENICS
                || this.sessionMode == TrainingSessionMode.CUSTOM_AI_DAY) {
            return false;
        }
        Objects.requireNonNull(newStatus, "newStatus must not be null");
        String normHoliday = normalizeOptional(holidayName);
        String normReschedule = normalizeOptional(rescheduledNote);
        if (Objects.equals(this.workoutSplitId, workoutSplitId)
                && Objects.equals(this.splitDayId, splitDayId)
                && this.status == newStatus
                && Objects.equals(this.holidayName, normHoliday)
                && Objects.equals(this.rescheduledNote, normReschedule)) {
            return false;
        }
        this.workoutSplitId = workoutSplitId;
        this.splitDayId = splitDayId;
        this.status = newStatus;
        this.holidayName = normHoliday;
        this.rescheduledNote = normReschedule;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
        return true;
    }

    public void activateHomeCalisthenics(String title, List<CustomWorkoutItemSpec> items, String notes, Instant now) {
        this.sessionMode = TrainingSessionMode.HOME_CALISTHENICS;
        this.customTitle = normalizeOptional(title);
        this.customItems = items == null ? List.of() : List.copyOf(items);
        if (notes != null) {
            this.notes = normalizeOptional(notes);
        }
        if (this.status == TrainingLogStatus.REST) {
            this.status = TrainingLogStatus.PLANNED;
        }
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void activateCustomAiDay(String title, List<CustomWorkoutItemSpec> items, String rationaleNotes, Instant now) {
        this.sessionMode = TrainingSessionMode.CUSTOM_AI_DAY;
        this.customTitle = normalizeOptional(title);
        this.customItems = items == null ? List.of() : List.copyOf(items);
        this.notes = normalizeOptional(rationaleNotes);
        if (this.status != TrainingLogStatus.COMPLETED) {
            this.status = TrainingLogStatus.PLANNED;
        }
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void revertToStandardMode(TrainingLogStatus restoredStatus, Instant now) {
        this.sessionMode = TrainingSessionMode.STANDARD;
        this.customTitle = null;
        this.customItems = List.of();
        if (restoredStatus != null && this.status != TrainingLogStatus.COMPLETED) {
            this.status = restoredStatus;
        }
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    /**
     * Recovers an orphaned empty log (e.g. from a deleted split with zero logged sets)
     * so it can be cleanly reconciled with the user's current active routine or swapped.
     */
    public void resetOrphanedEmptyLog(Instant now) {
        this.status = TrainingLogStatus.REST;
        this.sessionMode = TrainingSessionMode.STANDARD;
        this.customTitle = null;
        this.customItems = List.of();
        this.startedAt = null;
        this.completedAt = null;
        this.durationSeconds = null;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void markStartedIfNeeded(Instant now) {
        if (this.startedAt == null) {
            this.startedAt = Objects.requireNonNull(now, "now must not be null");
            this.updatedAt = now;
        }
    }

    public void complete(Integer explicitDurationSeconds, String notes, Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        if (this.startedAt == null || this.startedAt.isAfter(now)) {
            this.startedAt = now;
        }
        this.completedAt = now;
        this.status = TrainingLogStatus.COMPLETED;

        if (explicitDurationSeconds != null && explicitDurationSeconds >= 0) {
            this.durationSeconds = explicitDurationSeconds;
        } else {
            long elapsed = Math.max(0L, Duration.between(this.startedAt, this.completedAt).toSeconds());
            this.durationSeconds = (int) Math.min(Integer.MAX_VALUE, elapsed);
        }

        if (notes != null) {
            this.notes = normalizeOptional(notes);
        }
        this.updatedAt = now;
    }

    public void skip(String notes, Instant now) {
        this.status = TrainingLogStatus.SKIPPED;
        this.completedAt = null;
        this.durationSeconds = null;
        if (notes != null) {
            this.notes = normalizeOptional(notes);
        }
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    private static String normalizeOptional(String raw) {
        return (raw == null || raw.isBlank()) ? null : raw.trim();
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getWorkoutSplitId() {
        return workoutSplitId;
    }

    public UUID getSplitDayId() {
        return splitDayId;
    }

    public LocalDate getScheduledDate() {
        return scheduledDate;
    }

    public TrainingLogStatus getStatus() {
        return status;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public Integer getDurationSeconds() {
        return durationSeconds;
    }

    public String getNotes() {
        return notes;
    }

    public TrainingSessionMode getSessionMode() {
        return sessionMode;
    }

    public String getCustomTitle() {
        return customTitle;
    }

    public List<CustomWorkoutItemSpec> getCustomItems() {
        return customItems;
    }

    public String getHolidayName() {
        return holidayName;
    }

    public String getRescheduledNote() {
        return rescheduledNote;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
