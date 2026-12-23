package com.fitraa.web.exercise;

import com.fitraa.application.exercise.ExerciseSummaryResult;
import com.fitraa.domain.model.PageResult;
import java.util.List;

public record ExercisePageResponse(
        List<ExerciseSummaryResult> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext,
        boolean hasPrevious
) {
    public static ExercisePageResponse from(PageResult<ExerciseSummaryResult> pageResult) {
        return new ExercisePageResponse(
                pageResult.content(),
                pageResult.page(),
                pageResult.size(),
                pageResult.totalElements(),
                pageResult.totalPages(),
                pageResult.hasNext(),
                pageResult.hasPrevious()
        );
    }
}
