package com.fitraa.application.exercise;

import java.util.List;

public record ExerciseFiltersResult(
        List<String> bodyParts,
        List<String> targetMuscles,
        List<String> equipments
) {
}
