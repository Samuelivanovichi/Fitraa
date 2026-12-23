package com.fitraa.domain.model;

import com.fitraa.domain.exception.BusinessRuleException;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class SplitDay {

    private final UUID id;
    private final UUID workoutSplitId;
    private final int dayOfWeek;
    private String name;
    private boolean restDay;
    private String notes;
    private final Instant createdAt;
    private Instant updatedAt;

    public SplitDay(
            UUID id,
            UUID workoutSplitId,
            int dayOfWeek,
            String name,
            boolean restDay,
            String notes,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.workoutSplitId = Objects.requireNonNull(workoutSplitId, "workoutSplitId must not be null");
        this.dayOfWeek = requireValidDayOfWeek(dayOfWeek);
        this.name = requireValidName(name);
        this.restDay = restDay;
        this.notes = normalizeOptional(notes);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static SplitDay createNew(
            UUID workoutSplitId,
            int dayOfWeek,
            String name,
            boolean restDay,
            String notes,
            Instant now
    ) {
        return new SplitDay(
                UUID.randomUUID(),
                workoutSplitId,
                dayOfWeek,
                name,
                restDay,
                notes,
                now,
                now
        );
    }

    public void update(String name, boolean restDay, String notes, Instant now) {
        this.name = requireValidName(name);
        this.restDay = restDay;
        this.notes = normalizeOptional(notes);
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    private static int requireValidDayOfWeek(int dayOfWeek) {
        if (dayOfWeek < 1 || dayOfWeek > 7) {
            throw new BusinessRuleException("invalid-day-of-week", "Dia da semana deve estar entre 1 (segunda) e 7 (domingo).");
        }
        return dayOfWeek;
    }

    private static String requireValidName(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessRuleException("invalid-day-name", "Nome do dia de treino é obrigatório.");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 120) {
            throw new BusinessRuleException("invalid-day-name", "Nome do dia deve ter no máximo 120 caracteres.");
        }
        return trimmed;
    }

    private static String normalizeOptional(String raw) {
        return (raw == null || raw.isBlank()) ? null : raw.trim();
    }

    public UUID getId() {
        return id;
    }

    public UUID getWorkoutSplitId() {
        return workoutSplitId;
    }

    public int getDayOfWeek() {
        return dayOfWeek;
    }

    public String getName() {
        return name;
    }

    public boolean isRestDay() {
        return restDay;
    }

    public String getNotes() {
        return notes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
