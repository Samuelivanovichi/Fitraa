package com.fitraa.application.user;

import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.domain.exception.ResourceNotFoundException;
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
import com.fitraa.domain.moderation.ContentModerationEngine;
import com.fitraa.domain.repository.UserRepository;
import com.fitraa.domain.security.OwnershipGuard;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UpdateUserProfileUseCase {

    private final UserRepository userRepository;
    private final MediaStoragePort mediaStoragePort;

    public UpdateUserProfileUseCase(UserRepository userRepository, MediaStoragePort mediaStoragePort) {
        this.userRepository = userRepository;
        this.mediaStoragePort = mediaStoragePort;
    }

    @Transactional
    public UserProfileResult execute(UUID authenticatedUserId, UpdateUserProfileCommand command) {
        User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        OwnershipGuard.assertOwnedBy(user.getId(), authenticatedUserId);

        if (command.fullName() != null && !command.fullName().isBlank()) {
            ContentModerationEngine.assertTextAllowed(command.fullName());
        }
        // LGPD Art. 11º I enforcement: only persist sensitive health/biometric fields when health-data consent is active
        boolean healthAllowed = user.getHealthDataConsentAcceptedAt() != null;

        user.updateProfile(
                command.fullName(),
                healthAllowed ? command.weightKg() : null,
                healthAllowed ? command.heightCm() : null,
                command.age(),
                healthAllowed ? command.sex() : null,
                command.fitnessLevel(),
                command.sessionDurationMinutes(),
                command.weightUnit(),
                command.soundEnabled(),
                command.soundProfile(),
                command.accentColor(),
                command.themeMode(),
                command.themePreset(),
                command.language(),
                command.onboardingCompleted(),
                command.primaryGoal(),
                command.trainingExperienceMonths(),
                command.daysPerWeekAvailable(),
                command.equipmentAccess(),
                healthAllowed ? command.sleepHoursAvg() : null,
                healthAllowed ? command.stressLevel() : null,
                healthAllowed ? command.recoveryCapacity() : null,
                healthAllowed ? command.bodyFatPercentage() : null,
                command.activityLevel(),
                healthAllowed ? command.injuriesLimitations() : null,
                command.priorityMuscleGroups(),
                command.preferredSplitType(),
                Instant.now()
        );
        if (command.missingGymEquipment() != null || command.homeEquipment() != null) {
            user.updateEquipmentConfiguration(
                    command.missingGymEquipment(),
                    command.homeEquipment(),
                    Instant.now()
            );
        }
        if (command.practicedSports() != null || command.sportFocus() != null) {
            user.updateSportsProfile(
                    command.practicedSports(),
                    command.sportFocus(),
                    Instant.now()
            );
        }

        User saved = userRepository.save(user);
        return UserProfileResult.from(saved, mediaStoragePort.resolveUrl(saved.getAvatarObjectKey()));
    }

    public record UpdateUserProfileCommand(
            String fullName,
            BigDecimal weightKg,
            BigDecimal heightCm,
            Integer age,
            Sex sex,
            FitnessLevel fitnessLevel,
            Integer sessionDurationMinutes,
            WeightUnit weightUnit,
            Boolean soundEnabled,
            SoundProfile soundProfile,
            AccentColor accentColor,
            ThemeMode themeMode,
            ThemePreset themePreset,
            String language,
            Boolean onboardingCompleted,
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
            SplitType preferredSplitType,
            List<String> missingGymEquipment,
            List<String> homeEquipment,
            List<String> practicedSports,
            String sportFocus
    ) {
        public UpdateUserProfileCommand(
                String fullName,
                BigDecimal weightKg,
                BigDecimal heightCm,
                Integer age,
                Sex sex,
                FitnessLevel fitnessLevel,
                Integer sessionDurationMinutes,
                WeightUnit weightUnit,
                Boolean soundEnabled,
                SoundProfile soundProfile,
                AccentColor accentColor,
                ThemeMode themeMode,
                ThemePreset themePreset,
                String language,
                Boolean onboardingCompleted,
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
                SplitType preferredSplitType,
                List<String> missingGymEquipment,
                List<String> homeEquipment
        ) {
            this(
                    fullName,
                    weightKg,
                    heightCm,
                    age,
                    sex,
                    fitnessLevel,
                    sessionDurationMinutes,
                    weightUnit,
                    soundEnabled,
                    soundProfile,
                    accentColor,
                    themeMode,
                    themePreset,
                    language,
                    onboardingCompleted,
                    primaryGoal,
                    trainingExperienceMonths,
                    daysPerWeekAvailable,
                    equipmentAccess,
                    sleepHoursAvg,
                    stressLevel,
                    recoveryCapacity,
                    bodyFatPercentage,
                    activityLevel,
                    injuriesLimitations,
                    priorityMuscleGroups,
                    preferredSplitType,
                    missingGymEquipment,
                    homeEquipment,
                    null,
                    null
            );
        }
        public UpdateUserProfileCommand(
                String fullName,
                BigDecimal weightKg,
                BigDecimal heightCm,
                Integer age,
                Sex sex,
                FitnessLevel fitnessLevel,
                Integer sessionDurationMinutes,
                WeightUnit weightUnit,
                Boolean soundEnabled,
                SoundProfile soundProfile,
                AccentColor accentColor,
                ThemeMode themeMode,
                ThemePreset themePreset,
                String language,
                Boolean onboardingCompleted,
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
                SplitType preferredSplitType
        ) {
            this(
                    fullName,
                    weightKg,
                    heightCm,
                    age,
                    sex,
                    fitnessLevel,
                    sessionDurationMinutes,
                    weightUnit,
                    soundEnabled,
                    soundProfile,
                    accentColor,
                    themeMode,
                    themePreset,
                    language,
                    onboardingCompleted,
                    primaryGoal,
                    trainingExperienceMonths,
                    daysPerWeekAvailable,
                    equipmentAccess,
                    sleepHoursAvg,
                    stressLevel,
                    recoveryCapacity,
                    bodyFatPercentage,
                    activityLevel,
                    injuriesLimitations,
                    priorityMuscleGroups,
                    preferredSplitType,
                    null,
                    null
            );
        }
        public UpdateUserProfileCommand(
                String fullName,
                BigDecimal weightKg,
                BigDecimal heightCm,
                Integer age,
                Sex sex,
                FitnessLevel fitnessLevel,
                Integer sessionDurationMinutes,
                WeightUnit weightUnit,
                Boolean soundEnabled
        ) {
            this(
                    fullName,
                    weightKg,
                    heightCm,
                    age,
                    sex,
                    fitnessLevel,
                    sessionDurationMinutes,
                    weightUnit,
                    soundEnabled,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null
            );
        }

        public UpdateUserProfileCommand(
                String fullName,
                BigDecimal weightKg,
                BigDecimal heightCm,
                Integer age,
                Sex sex,
                FitnessLevel fitnessLevel,
                Integer sessionDurationMinutes,
                WeightUnit weightUnit,
                Boolean soundEnabled,
                Boolean onboardingCompleted,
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
                SplitType preferredSplitType
        ) {
            this(
                    fullName,
                    weightKg,
                    heightCm,
                    age,
                    sex,
                    fitnessLevel,
                    sessionDurationMinutes,
                    weightUnit,
                    soundEnabled,
                    null,
                    null,
                    null,
                    null,
                    null,
                    onboardingCompleted,
                    primaryGoal,
                    trainingExperienceMonths,
                    daysPerWeekAvailable,
                    equipmentAccess,
                    sleepHoursAvg,
                    stressLevel,
                    recoveryCapacity,
                    bodyFatPercentage,
                    activityLevel,
                    injuriesLimitations,
                    priorityMuscleGroups,
                    preferredSplitType
            );
        }
    }
}
