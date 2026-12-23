package com.fitraa.application.exercise;

import com.fitraa.application.exercise.port.ExerciseCatalogCachePort;
import com.fitraa.domain.repository.ExerciseRepository;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class GetExerciseFiltersUseCase {

    private final ExerciseRepository exerciseRepository;
    private final ExerciseCatalogCachePort catalogCache;
    private final TransactionTemplate readOnlyTransaction;

    public GetExerciseFiltersUseCase(
            ExerciseRepository exerciseRepository,
            ExerciseCatalogCachePort catalogCache,
            TransactionTemplate transactionTemplate
    ) {
        this.exerciseRepository = exerciseRepository;
        this.catalogCache = catalogCache;
        this.readOnlyTransaction = buildReadOnlyTemplate(transactionTemplate);
    }

    public ExerciseFiltersResult execute() {
        Optional<ExerciseFiltersResult> cached = catalogCache.getFilters();
        if (cached.isPresent()) {
            return cached.get();
        }

        ExerciseRepository.DistinctFilters filters = readOnlyTransaction.execute(
                status -> exerciseRepository.findDistinctFilters()
        );
        ExerciseFiltersResult result = new ExerciseFiltersResult(
                filters.bodyParts(),
                filters.targetMuscles(),
                filters.equipments()
        );
        catalogCache.putFilters(result);
        return result;
    }

    private static TransactionTemplate buildReadOnlyTemplate(TransactionTemplate base) {
        if (base.getTransactionManager() == null) {
            return base;
        }
        TransactionTemplate readOnly = new TransactionTemplate(base.getTransactionManager());
        readOnly.setReadOnly(true);
        return readOnly;
    }
}
