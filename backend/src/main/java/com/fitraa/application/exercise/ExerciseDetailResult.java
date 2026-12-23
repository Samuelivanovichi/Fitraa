package com.fitraa.application.exercise;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ExerciseDetailResult(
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
        String mediaUrl,
        String mediaContentType,
        Instant createdAt,
        Instant updatedAt
) {
}
