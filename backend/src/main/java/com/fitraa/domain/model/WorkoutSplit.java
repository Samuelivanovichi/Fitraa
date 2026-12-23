package com.fitraa.domain.model;

import com.fitraa.domain.exception.BusinessRuleException;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class WorkoutSplit {

    private final UUID id;
    private final UUID userId;
    private String name;
    private String description;
    private SplitType splitType;
    private int daysPerWeek;
    private boolean active;
    private final boolean generatedByLocalAi;
    private String aiRationale;
    private final Instant createdAt;
    private Instant updatedAt;

    public WorkoutSplit(
            UUID id,
            UUID userId,
            String name,
            String description,
            SplitType splitType,
            int daysPerWeek,
            boolean active,
            boolean generatedByLocalAi,
            String aiRationale,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.name = requireValidName(name);
        this.description = normalizeOptional(description);
        this.splitType = Objects.requireNonNull(splitType, "splitType must not be null");
        this.daysPerWeek = requireValidDaysPerWeek(daysPerWeek);
        this.active = active;
        this.generatedByLocalAi = generatedByLocalAi;
        this.aiRationale = normalizeOptional(aiRationale);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static WorkoutSplit createNew(
            UUID userId,
            String name,
            String description,
            SplitType splitType,
            int daysPerWeek,
            boolean active,
            boolean generatedByLocalAi,
            String aiRationale,
            Instant now
    ) {
        return new WorkoutSplit(
                UUID.randomUUID(),
                userId,
                name,
                description,
                splitType,
                daysPerWeek,
                active,
                generatedByLocalAi,
                aiRationale,
                now,
                now
        );
    }

    public void updateDetails(
            String name,
            String description,
            SplitType splitType,
            int daysPerWeek,
            Instant now
    ) {
        this.name = requireValidName(name);
        this.description = normalizeOptional(description);
        this.splitType = Objects.requireNonNull(splitType, "splitType must not be null");
        this.daysPerWeek = requireValidDaysPerWeek(daysPerWeek);
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void updateDaysPerWeek(int daysPerWeek, Instant now) {
        this.daysPerWeek = requireValidDaysPerWeek(daysPerWeek);
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void activate(Instant now) {
        this.active = true;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void deactivate(Instant now) {
        this.active = false;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    private static String requireValidName(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessRuleException("invalid-split-name", "Nome da rotina é obrigatório.");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 120) {
            throw new BusinessRuleException("invalid-split-name", "Nome da rotina deve ter no máximo 120 caracteres.");
        }
        return trimmed;
    }

    private static int requireValidDaysPerWeek(int days) {
        if (days < 1 || days > 7) {
            throw new BusinessRuleException("invalid-days-per-week", "A quantidade de dias por semana deve estar entre 1 e 7.");
        }
        return days;
    }

    private static String normalizeOptional(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim();
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public SplitType getSplitType() {
        return splitType;
    }

    public int getDaysPerWeek() {
        return daysPerWeek;
    }

    public boolean isActive() {
        return active;
    }

    public boolean isGeneratedByLocalAi() {
        return generatedByLocalAi;
    }

    public String getAiRationale() {
        return aiRationale;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
