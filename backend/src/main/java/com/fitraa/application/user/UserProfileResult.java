package com.fitraa.application.user;

import com.fitraa.domain.model.AccentColor;
import com.fitraa.domain.model.ActivityLevel;
import com.fitraa.domain.model.EquipmentAccess;
import com.fitraa.domain.model.FitnessLevel;
import com.fitraa.domain.model.RecoveryCapacity;
import com.fitraa.domain.model.Sex;
import com.fitraa.domain.model.SoundProfile;
import com.fitraa.domain.model.SplitType;
import com.fitraa.domain.model.StressLevel;
import com.fitraa.domain.model.ThemeMode;
import com.fitraa.domain.model.ThemePreset;
import com.fitraa.domain.model.TrainingGoal;
import com.fitraa.domain.model.User;
import com.fitraa.domain.model.WeightUnit;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record UserProfileResult(
        UUID id,
        String email,
        String fullName,
        BigDecimal weightKg,
        BigDecimal heightCm,
        Integer age,
        Sex sex,
        FitnessLevel fitnessLevel,
        Integer sessionDurationMinutes,
        WeightUnit weightUnit,
        boolean soundEnabled,
        SoundProfile soundProfile,
        AccentColor accentColor,
        ThemeMode themeMode,
        ThemePreset themePreset,
        String avatarUrl,
        String language,
        boolean onboardingCompleted,
        TrainingGoal primaryGoal,
        Integer trainingExperienceMonths,
        Integer daysPerWeekAvailable,
        EquipmentAccess equipmentAccess,
        BigDecimal sleepHoursAvg,
        StressLevel stressLevel,
        RecoveryCapacity recoveryCapacity,
        BigDecimal bodyFatPercentage,
        ActivityLevel activityLevel,
        List<String> injuriesLimitations,
        List<String> priorityMuscleGroups,
        List<String> missingGymEquipment,
        List<String> homeEquipment,
        List<String> practicedSports,
        String sportFocus,
        SplitType preferredSplitType,
        Instant lgpdConsentAcceptedAt,
        String lgpdConsentVersion,
        Instant healthDataConsentAcceptedAt,
        Instant createdAt,
        Instant updatedAt
) {
    public static UserProfileResult from(User user) {
        return from(user, null);
    }

    public static UserProfileResult from(User user, String avatarUrl) {
        return new UserProfileResult(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getWeightKg(),
                user.getHeightCm(),
                user.getAge(),
                user.getSex(),
                user.getFitnessLevel(),
                user.getSessionDurationMinutes(),
                user.getWeightUnit(),
                user.isSoundEnabled(),
                user.getSoundProfile(),
                user.getAccentColor(),
                user.getThemeMode(),
                user.getThemePreset(),
                avatarUrl,
                user.getLanguage(),
                user.isOnboardingCompleted(),
                user.getPrimaryGoal(),
                user.getTrainingExperienceMonths(),
                user.getDaysPerWeekAvailable(),
                user.getEquipmentAccess(),
                user.getSleepHoursAvg(),
                user.getStressLevel(),
                user.getRecoveryCapacity(),
                user.getBodyFatPercentage(),
                user.getActivityLevel(),
                user.getInjuriesLimitations(),
                user.getPriorityMuscleGroups(),
                user.getMissingGymEquipment(),
                user.getHomeEquipment(),
                user.getPracticedSports(),
                user.getSportFocus(),
                user.getPreferredSplitType(),
                user.getLgpdConsentAcceptedAt(),
                user.getLgpdConsentVersion(),
                user.getHealthDataConsentAcceptedAt(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
