package com.fitraa.application.routine;

import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.TrainingTechnique;
import com.fitraa.domain.model.WorkoutItemRole;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record WorkoutItemView(
        UUID id,
        UUID splitDayId,
        UUID exerciseId,
        int orderIndex,
        SetMode setMode,
        TrainingTechnique trainingTechnique,
        WorkoutItemRole itemRole,
        String cadence,
        String supersetGroup,
        int setsCount,
        String repsTarget,
        Integer workSeconds,
        int restSeconds,
        Integer intraRestSeconds,
        Integer clustersPerSet,
        BigDecimal targetWeight,
        String notes,
        ExerciseSnapshot exercise
) {
    public record ExerciseSnapshot(
            UUID id,
            String externalId,
            String nameEn,
            String namePt,
            String nameEs,
            String bodyPart,
            String targetMuscle,
            List<String> secondaryMuscles,
            String equipment,
            List<String> instructionsPt,
            List<String> instructionsEn,
            List<String> instructionsEs,
            String explanationPt,
            String explanationEn,
            String explanationEs,
            String purposePt,
            String purposeEn,
            String purposeEs,
            String mediaUrl
    ) {
    }
}
