package com.fitraa.application.exercise.port;

import com.fitraa.application.exercise.ExerciseDetailResult;
import com.fitraa.application.exercise.ExerciseFiltersResult;
import com.fitraa.application.exercise.ExerciseSummaryResult;
import com.fitraa.domain.model.PageResult;
import com.fitraa.domain.repository.ExerciseRepository;
import java.util.Optional;
import java.util.UUID;

public interface ExerciseCatalogCachePort {

    Optional<PageResult<ExerciseSummaryResult>> getPage(ExerciseRepository.SearchCriteria criteria);

    void putPage(ExerciseRepository.SearchCriteria criteria, PageResult<ExerciseSummaryResult> page);

    Optional<ExerciseDetailResult> getDetail(UUID exerciseId);

    void putDetail(UUID exerciseId, ExerciseDetailResult detail);

    Optional<ExerciseFiltersResult> getFilters();

    void putFilters(ExerciseFiltersResult filters);

    void invalidateAll();
}
