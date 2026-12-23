package com.fitraa.domain.repository;

import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.PageResult;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExerciseRepository {

    Exercise save(Exercise exercise);

    Optional<Exercise> findById(UUID id);

    List<Exercise> findAllById(Collection<UUID> ids);

    Optional<Exercise> findByExternalId(String externalId);

    PageResult<Exercise> search(SearchCriteria criteria);

    List<Exercise> findAll();

    long count();

    DistinctFilters findDistinctFilters();

    record SearchCriteria(
            String name,
            String bodyPart,
            String targetMuscle,
            String equipment,
            int page,
            int size
    ) {
    }

    record DistinctFilters(
            List<String> bodyParts,
            List<String> targetMuscles,
            List<String> equipments
    ) {
    }
}
