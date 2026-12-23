package com.fitraa.domain.engine;

import com.fitraa.domain.model.ExerciseTypeCategory;
import com.fitraa.domain.model.FitnessLevel;
import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.TechniqueCategory;
import com.fitraa.domain.model.TimeEfficiency;
import com.fitraa.domain.model.TrainingTechnique;
import java.util.Set;

public record SetTechniqueProfile(
        TrainingTechnique code,
        String namePt,
        TechniqueCategory category,
        String howItWorksPt,
        String purposePt,
        FitnessLevel minLevel,
        int fatigueCost,
        TimeEfficiency timeEfficiency,
        Set<ExerciseTypeCategory> allowedExerciseTypes,
        SetMode timerMode,
        int defaultSets,
        String defaultReps,
        int defaultRestSeconds,
        Integer defaultIntraRestSeconds,
        Integer defaultClustersPerSet,
        Integer defaultWorkSeconds,
        String defaultCadence
) {
    public SetTechniqueProfile {
        allowedExerciseTypes = allowedExerciseTypes == null ? Set.of() : Set.copyOf(allowedExerciseTypes);
    }

    public boolean allows(ExerciseTypeCategory exerciseType) {
        return exerciseType != null && allowedExerciseTypes.contains(exerciseType);
    }
}
