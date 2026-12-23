package com.fitraa.application.exercise.ingestion;

import java.util.List;

public record ExerciseDbRecord(
        String externalId,
        String nameEn,
        String namePtOverride,
        String bodyPart,
        String targetMuscle,
        List<String> secondaryMuscles,
        String equipment,
        List<String> instructionsEn,
        List<String> instructionsPtOverride,
        String explanationPtOverride,
        String purposePtOverride,
        String sourceMediaUrl
) {
}
