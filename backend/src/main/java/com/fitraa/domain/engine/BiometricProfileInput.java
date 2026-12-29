package com.fitraa.domain.engine;

import com.fitraa.domain.model.ActivityLevel;
import com.fitraa.domain.model.EquipmentAccess;
import com.fitraa.domain.model.FitnessLevel;
import com.fitraa.domain.model.QuestionnaireMode;
import com.fitraa.domain.model.RecoveryCapacity;
import com.fitraa.domain.model.Sex;
import com.fitraa.domain.model.SplitType;
import com.fitraa.domain.model.StressLevel;
import com.fitraa.domain.model.TrainingGoal;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record BiometricProfileInput(
        BigDecimal weightKg,
        BigDecimal heightCm,
        int age,
        Sex sex,
        FitnessLevel fitnessLevel,
        int sessionDurationMinutes,
        Integer daysPerWeek,
        boolean allowAdvancedSetModes,
        TrainingGoal primaryGoal,
        Integer trainingExperienceMonths,
        EquipmentAccess equipmentAccess,
        BigDecimal sleepHoursAvg,
        StressLevel stressLevel,
        RecoveryCapacity recoveryCapacity,
        ActivityLevel activityLevel,
        List<String> injuriesLimitations,
        List<String> priorityMuscleGroups,
        SplitType preferredSplitType,
        QuestionnaireMode questionnaireMode,
        Map<String, String> questionnaireAnswers,
        List<String> missingGymEquipment,
        List<String> homeEquipment,
        List<String> practicedSports,
        String sportFocus
) {
    public BiometricProfileInput {
        injuriesLimitations = injuriesLimitations == null ? List.of() : List.copyOf(injuriesLimitations);
        priorityMuscleGroups = priorityMuscleGroups == null ? List.of() : List.copyOf(priorityMuscleGroups);
        questionnaireAnswers = questionnaireAnswers == null ? Map.of() : Map.copyOf(questionnaireAnswers);
        missingGymEquipment = missingGymEquipment == null ? List.of() : List.copyOf(missingGymEquipment);
        homeEquipment = homeEquipment == null ? List.of() : List.copyOf(homeEquipment);
        practicedSports = practicedSports == null ? List.of() : List.copyOf(practicedSports);
    }

    public BiometricProfileInput(
            BigDecimal weightKg,
            BigDecimal heightCm,
            int age,
            Sex sex,
            FitnessLevel fitnessLevel,
            int sessionDurationMinutes,
            Integer daysPerWeek,
            boolean allowAdvancedSetModes,
            TrainingGoal primaryGoal,
            Integer trainingExperienceMonths,
            EquipmentAccess equipmentAccess,
            BigDecimal sleepHoursAvg,
            StressLevel stressLevel,
            RecoveryCapacity recoveryCapacity,
            ActivityLevel activityLevel,
            List<String> injuriesLimitations,
            List<String> priorityMuscleGroups,
            SplitType preferredSplitType,
            QuestionnaireMode questionnaireMode,
            Map<String, String> questionnaireAnswers,
            List<String> missingGymEquipment,
            List<String> homeEquipment
    ) {
        this(
                weightKg,
                heightCm,
                age,
                sex,
                fitnessLevel,
                sessionDurationMinutes,
                daysPerWeek,
                allowAdvancedSetModes,
                primaryGoal,
                trainingExperienceMonths,
                equipmentAccess,
                sleepHoursAvg,
                stressLevel,
                recoveryCapacity,
                activityLevel,
                injuriesLimitations,
                priorityMuscleGroups,
                preferredSplitType,
                questionnaireMode,
                questionnaireAnswers,
                missingGymEquipment,
                homeEquipment,
                List.of(),
                null
        );
    }

    public BiometricProfileInput(
            BigDecimal weightKg,
            BigDecimal heightCm,
            int age,
            Sex sex,
            FitnessLevel fitnessLevel,
            int sessionDurationMinutes,
            Integer daysPerWeek,
            boolean allowAdvancedSetModes,
            TrainingGoal primaryGoal,
            Integer trainingExperienceMonths,
            EquipmentAccess equipmentAccess,
            BigDecimal sleepHoursAvg,
            StressLevel stressLevel,
            RecoveryCapacity recoveryCapacity,
            ActivityLevel activityLevel,
            List<String> injuriesLimitations,
            List<String> priorityMuscleGroups,
            SplitType preferredSplitType,
            QuestionnaireMode questionnaireMode,
            Map<String, String> questionnaireAnswers
    ) {
        this(
                weightKg,
                heightCm,
                age,
                sex,
                fitnessLevel,
                sessionDurationMinutes,
                daysPerWeek,
                allowAdvancedSetModes,
                primaryGoal,
                trainingExperienceMonths,
                equipmentAccess,
                sleepHoursAvg,
                stressLevel,
                recoveryCapacity,
                activityLevel,
                injuriesLimitations,
                priorityMuscleGroups,
                preferredSplitType,
                questionnaireMode,
                questionnaireAnswers,
                List.of(),
                List.of()
        );
    }

    public BiometricProfileInput(
            BigDecimal weightKg,
            BigDecimal heightCm,
            int age,
            Sex sex,
            FitnessLevel fitnessLevel,
            int sessionDurationMinutes,
            Integer daysPerWeek,
            boolean allowAdvancedSetModes
    ) {
        this(
                weightKg,
                heightCm,
                age,
                sex,
                fitnessLevel,
                sessionDurationMinutes,
                daysPerWeek,
                allowAdvancedSetModes,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(),
                List.of(),
                null,
                null,
                Map.of(),
                List.of(),
                List.of()
        );
    }
}
