package com.fitraa.web.ailocal;

import com.fitraa.domain.model.ActivityLevel;
import com.fitraa.domain.model.EquipmentAccess;
import com.fitraa.domain.model.FitnessLevel;
import com.fitraa.domain.model.QuestionnaireMode;
import com.fitraa.domain.model.RecoveryCapacity;
import com.fitraa.domain.model.Sex;
import com.fitraa.domain.model.SplitType;
import com.fitraa.domain.model.StressLevel;
import com.fitraa.domain.model.TrainingGoal;
import com.fitraa.web.routine.SplitDayRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record LocalAiApplyRequest(
        @NotNull(message = "Peso é obrigatório.")
        @DecimalMin(value = "20.00", message = "Peso deve ser no mínimo 20 kg.")
        @DecimalMax(value = "400.00", message = "Peso deve ser no máximo 400 kg.")
        @Digits(integer = 3, fraction = 2, message = "Peso deve ter no máximo 3 dígitos inteiros e 2 decimais.")
        BigDecimal weightKg,

        @NotNull(message = "Altura é obrigatória.")
        @DecimalMin(value = "80.00", message = "Altura deve ser no mínimo 80 cm.")
        @DecimalMax(value = "260.00", message = "Altura deve ser no máximo 260 cm.")
        @Digits(integer = 3, fraction = 2, message = "Altura deve ter no máximo 3 dígitos inteiros e 2 decimais.")
        BigDecimal heightCm,

        @NotNull(message = "Idade é obrigatória.")
        @Min(value = 13, message = "Idade deve ser no mínimo 13 anos.")
        @Max(value = 120, message = "Idade deve ser no máximo 120 anos.")
        Integer age,

        @NotNull(message = "Sexo é obrigatório.")
        Sex sex,

        @NotNull(message = "Nível de condicionamento é obrigatório.")
        FitnessLevel fitnessLevel,

        @NotNull(message = "Tempo de treino por sessão é obrigatório.")
        @Min(value = 15, message = "Tempo de treino deve ser no mínimo 15 minutos.")
        @Max(value = 240, message = "Tempo de treino deve ser no máximo 240 minutos.")
        Integer sessionDurationMinutes,

        @Min(value = 1, message = "Dias por semana deve ser no mínimo 1.")
        @Max(value = 7, message = "Dias por semana deve ser no máximo 7.")
        Integer daysPerWeek,

        Boolean allowAdvancedSetModes,

        TrainingGoal primaryGoal,

        @Min(value = 0, message = "Experiência deve ser >= 0 meses.")
        @Max(value = 600, message = "Experiência deve ser <= 600 meses.")
        Integer trainingExperienceMonths,

        EquipmentAccess equipmentAccess,

        @DecimalMin(value = "3.0", message = "Sono deve ser >= 3.0 horas.")
        @DecimalMax(value = "14.0", message = "Sono deve ser <= 14.0 horas.")
        BigDecimal sleepHoursAvg,

        StressLevel stressLevel,

        RecoveryCapacity recoveryCapacity,

        ActivityLevel activityLevel,

        @Size(max = 30)
        List<@Size(max = 60) String> injuriesLimitations,

        @Size(max = 10)
        List<@Size(max = 60) String> priorityMuscleGroups,

        @Size(max = 60)
        List<@Size(max = 60) String> missingGymEquipment,

        @Size(max = 60)
        List<@Size(max = 60) String> homeEquipment,

        @Size(max = 5)
        List<@Size(max = 40) String> practicedSports,

        @Size(max = 40)
        String sportFocus,

        SplitType preferredSplitType,

        QuestionnaireMode questionnaireMode,

        Map<String, String> questionnaireAnswers,

        @Size(max = 10)
        String language,

        @Size(max = 120, message = "Nome do plano deve ter no máximo 120 caracteres.")
        String name,

        @Size(max = 1000, message = "Descrição deve ter no máximo 1000 caracteres.")
        String description,

        SplitType splitType,

        @Size(max = 4000, message = "Justificativa deve ter no máximo 4000 caracteres.")
        String rationale,

        @Valid
        List<SplitDayRequest> days,

        @Min(value = 2020, message = "Ano do calendário deve ser no mínimo 2020.")
        @Max(value = 2100, message = "Ano do calendário deve ser no máximo 2100.")
        Integer calendarYear,

        Boolean syncProfile
) {
    public boolean resolveAllowAdvancedSetModes() {
        return allowAdvancedSetModes == null || allowAdvancedSetModes;
    }

    public boolean resolveSyncProfile() {
        return Boolean.TRUE.equals(syncProfile);
    }
}
