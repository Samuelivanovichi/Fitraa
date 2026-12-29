package com.fitraa.web.user;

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
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

public record UpdateProfileRequest(
        @Size(min = 2, max = 120, message = "Nome completo deve ter entre 2 e 120 caracteres.")
        @Pattern(regexp = ".*\\S.*", message = "Nome completo não pode conter apenas espaços.")
        String fullName,

        @DecimalMin(value = "20.00", message = "Peso deve ser no mínimo 20 kg.")
        @DecimalMax(value = "400.00", message = "Peso deve ser no máximo 400 kg.")
        @Digits(integer = 3, fraction = 2, message = "Peso deve ter no máximo 3 dígitos inteiros e 2 decimais.")
        BigDecimal weightKg,

        @DecimalMin(value = "80.00", message = "Altura deve ser no mínimo 80 cm.")
        @DecimalMax(value = "260.00", message = "Altura deve ser no máximo 260 cm.")
        @Digits(integer = 3, fraction = 2, message = "Altura deve ter no máximo 3 dígitos inteiros e 2 decimais.")
        BigDecimal heightCm,

        @Min(value = 13, message = "Idade deve ser no mínimo 13 anos.")
        @Max(value = 120, message = "Idade deve ser no máximo 120 anos.")
        Integer age,

        Sex sex,

        FitnessLevel fitnessLevel,

        @Min(value = 15, message = "Tempo de treino deve ser no mínimo 15 minutos.")
        @Max(value = 240, message = "Tempo de treino deve ser no máximo 240 minutos.")
        Integer sessionDurationMinutes,

        WeightUnit weightUnit,

        Boolean soundEnabled,

        SoundProfile soundProfile,

        AccentColor accentColor,

        ThemeMode themeMode,

        ThemePreset themePreset,

        @Pattern(regexp = "^(pt-BR|en|es)$", message = "Idioma deve ser pt-BR, en ou es.")
        String language,

        Boolean onboardingCompleted,

        TrainingGoal primaryGoal,

        @Min(value = 0, message = "Tempo de experiência deve ser no mínimo 0 meses.")
        @Max(value = 600, message = "Tempo de experiência deve ser no máximo 600 meses.")
        Integer trainingExperienceMonths,

        @Min(value = 1, message = "Dias disponíveis por semana deve estar entre 1 e 7.")
        @Max(value = 7, message = "Dias disponíveis por semana deve estar entre 1 e 7.")
        Integer daysPerWeekAvailable,

        EquipmentAccess equipmentAccess,

        @DecimalMin(value = "3.0", message = "Média de sono deve ser no mínimo 3.0 horas.")
        @DecimalMax(value = "14.0", message = "Média de sono deve ser no máximo 14.0 horas.")
        @Digits(integer = 2, fraction = 1, message = "Média de sono inválida.")
        BigDecimal sleepHoursAvg,

        StressLevel stressLevel,

        RecoveryCapacity recoveryCapacity,

        @DecimalMin(value = "3.0", message = "Percentual de gordura deve ser no mínimo 3.0%.")
        @DecimalMax(value = "65.0", message = "Percentual de gordura deve ser no máximo 65.0%.")
        @Digits(integer = 2, fraction = 1, message = "Percentual de gordura inválido.")
        BigDecimal bodyFatPercentage,

        ActivityLevel activityLevel,

        @Size(max = 30, message = "Máximo de 30 limitações/lesões permitidas.")
        List<@Size(max = 60) String> injuriesLimitations,

        @Size(max = 10, message = "Máximo de 10 grupos musculares prioritários permitidos.")
        List<@Size(max = 60) String> priorityMuscleGroups,

        @Size(max = 60, message = "Máximo de 60 aparelhos ausentes permitidos.")
        List<@Size(max = 60) String> missingGymEquipment,

        @Size(max = 60, message = "Máximo de 60 equipamentos de casa permitidos.")
        List<@Size(max = 60) String> homeEquipment,

        @Size(max = 5, message = "Máximo de 5 esportes permitidos.")
        List<@Size(max = 40) String> practicedSports,

        @Size(max = 40, message = "Foco esportivo inválido.")
        String sportFocus,

        SplitType preferredSplitType
) {
    public UpdateProfileRequest {
        fullName = fullName != null ? fullName.trim() : null;
        language = language != null && !language.isBlank() ? language.trim() : null;
    }
}
