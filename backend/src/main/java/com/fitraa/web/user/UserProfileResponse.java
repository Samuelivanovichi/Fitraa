package com.fitraa.web.user;

import com.fitraa.application.user.UserProfileResult;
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
import com.fitraa.domain.model.WeightUnit;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record UserProfileResponse(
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
    public static UserProfileResponse from(UserProfileResult result) {
        return new UserProfileResponse(
                result.id(),
                result.email(),
                result.fullName(),
                result.weightKg(),
                result.heightCm(),
                result.age(),
                result.sex(),
                result.fitnessLevel(),
                result.sessionDurationMinutes(),
                result.weightUnit(),
                result.soundEnabled(),
                result.soundProfile(),
                result.accentColor(),
                result.themeMode(),
                result.themePreset(),
                result.avatarUrl(),
                result.language(),
                result.onboardingCompleted(),
                result.primaryGoal(),
                result.trainingExperienceMonths(),
                result.daysPerWeekAvailable(),
                result.equipmentAccess(),
                result.sleepHoursAvg(),
                result.stressLevel(),
                result.recoveryCapacity(),
                result.bodyFatPercentage(),
                result.activityLevel(),
                result.injuriesLimitations(),
                result.priorityMuscleGroups(),
                result.missingGymEquipment(),
                result.homeEquipment(),
                result.practicedSports(),
                result.sportFocus(),
                result.preferredSplitType(),
                result.lgpdConsentAcceptedAt(),
                result.lgpdConsentVersion(),
                result.healthDataConsentAcceptedAt(),
                result.createdAt(),
                result.updatedAt()
        );
    }
}
