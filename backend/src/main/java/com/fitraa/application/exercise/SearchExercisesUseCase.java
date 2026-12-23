package com.fitraa.application.exercise;

import com.fitraa.application.exercise.port.ExerciseCatalogCachePort;
import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.PageResult;
import com.fitraa.domain.repository.ExerciseRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class SearchExercisesUseCase {

    private final ExerciseRepository exerciseRepository;
    private final MediaStoragePort mediaStorage;
    private final ExerciseCatalogCachePort catalogCache;
    private final TransactionTemplate readOnlyTransaction;

    public SearchExercisesUseCase(
            ExerciseRepository exerciseRepository,
            MediaStoragePort mediaStorage,
            ExerciseCatalogCachePort catalogCache,
            TransactionTemplate transactionTemplate
    ) {
        this.exerciseRepository = exerciseRepository;
        this.mediaStorage = mediaStorage;
        this.catalogCache = catalogCache;
        this.readOnlyTransaction = buildReadOnlyTemplate(transactionTemplate);
    }

    public PageResult<ExerciseSummaryResult> execute(ExerciseRepository.SearchCriteria criteria) {
        Optional<PageResult<ExerciseSummaryResult>> cached = catalogCache.getPage(criteria);
        if (cached.isPresent()) {
            return cached.get();
        }

        PageResult<Exercise> page = readOnlyTransaction.execute(status -> exerciseRepository.search(criteria));
        List<ExerciseSummaryResult> summaries = page.content().stream()
                .map(this::toSummary)
                .toList();

        PageResult<ExerciseSummaryResult> result = new PageResult<>(
                summaries,
                page.page(),
                page.size(),
                page.totalElements(),
                page.totalPages(),
                page.hasNext(),
                page.hasPrevious()
        );

        catalogCache.putPage(criteria, result);
        return result;
    }

    private ExerciseSummaryResult toSummary(Exercise exercise) {
        return new ExerciseSummaryResult(
                exercise.getId(),
                exercise.getExternalId(),
                exercise.getNameEn(),
                exercise.getNamePt(),
                exercise.getNameEs(),
                exercise.getBodyPart(),
                exercise.getTargetMuscle(),
                exercise.getSecondaryMuscles(),
                exercise.getEquipment(),
                exercise.getExplanationPt(),
                exercise.getExplanationEn(),
                exercise.getExplanationEs(),
                exercise.getPurposePt(),
                exercise.getPurposeEn(),
                exercise.getPurposeEs(),
                mediaStorage.resolveUrl(exercise.getMediaObjectKey())
        );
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
