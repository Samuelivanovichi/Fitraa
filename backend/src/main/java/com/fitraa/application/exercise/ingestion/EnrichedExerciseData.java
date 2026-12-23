package com.fitraa.application.exercise.ingestion;

import java.util.List;

public record EnrichedExerciseData(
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
        String purposeEs
) {
}
