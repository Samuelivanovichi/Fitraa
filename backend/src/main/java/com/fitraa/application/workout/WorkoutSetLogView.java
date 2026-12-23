package com.fitraa.application.workout;

import com.fitraa.domain.engine.ProgressionCoachEngine.InstantSetFeedback;
import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.TrainingTechnique;
import com.fitraa.domain.model.WorkoutSetLog;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record WorkoutSetLogView(
        UUID id,
        UUID trainingLogId,
        UUID workoutItemId,
        UUID exerciseId,
        int setNumber,
        SetMode setMode,
        TrainingTechnique trainingTechnique,
        Integer repsCompleted,
        BigDecimal weightUsed,
        Integer workSecondsActual,
        Integer restSecondsActual,
        Integer intraRestSecondsActual,
        Integer clustersCompleted,
        boolean completedToEnd,
        Integer rpe,
        Instant completedAt,
        String notes,
        InstantSetFeedback instantFeedback
) {
    public static WorkoutSetLogView from(WorkoutSetLog setLog) {
        return from(setLog, null);
    }

    public static WorkoutSetLogView from(WorkoutSetLog setLog, InstantSetFeedback instantFeedback) {
        return new WorkoutSetLogView(
                setLog.getId(),
                setLog.getTrainingLogId(),
                setLog.getWorkoutItemId(),
                setLog.getExerciseId(),
                setLog.getSetNumber(),
                setLog.getSetMode(),
                setLog.getTrainingTechnique(),
                setLog.getRepsCompleted(),
                setLog.getWeightUsed(),
                setLog.getWorkSecondsActual(),
                setLog.getRestSecondsActual(),
                setLog.getIntraRestSecondsActual(),
                setLog.getClustersCompleted(),
                setLog.isCompletedToEnd(),
                setLog.getRpe(),
                setLog.getCompletedAt(),
                setLog.getNotes(),
                instantFeedback
        );
    }
}
