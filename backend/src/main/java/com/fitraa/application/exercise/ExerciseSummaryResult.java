package com.fitraa.application.exercise;

import java.util.List;
import java.util.UUID;

public record ExerciseSummaryResult(
        UUID id,
        String externalId,
        String nameEn,
        String namePt,
        String nameEs,
        String bodyPart,
        String targetMuscle,
        List<String> secondaryMuscles,
        String equipment,
        String explanationPt,
        String explanationEn,
        String explanationEs,
        String purposePt,
        String purposeEn,
        String purposeEs,
        String mediaUrl
) {
}
