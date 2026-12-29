package com.fitraa.application.exercise;

import com.fitraa.application.exercise.port.ExerciseCatalogCachePort;
import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.domain.exercise.ExerciseSearchAliasEngine;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.PageResult;
import com.fitraa.domain.repository.ExerciseRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class SearchExercisesUseCase {

    private final ExerciseRepository exerciseRepository;
    private final MediaStoragePort mediaStorage;
    private final ExerciseCatalogCachePort catalogCache;
    private final TransactionTemplate readOnlyTransaction;
    private volatile List<Exercise> cachedSourceRef;
    private volatile List<CompactExerciseItem> cachedCompactList;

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

    public record CompactExerciseItem(
            UUID id,
            String externalId,
            String namePt,
            String nameEn,
            String bodyPart,
            String targetMuscle,
            String equipment,
            String mediaUrl,
            String searchAliases
    ) {
    }

    public List<CompactExerciseItem> listCompactCatalog() {
        List<Exercise> all = readOnlyTransaction.execute(status -> exerciseRepository.findAll());
        if (all == null || all.isEmpty()) {
            return List.of();
        }
        if (all == this.cachedSourceRef && this.cachedCompactList != null) {
            return this.cachedCompactList;
        }
        List<CompactExerciseItem> computed = all.stream()
                .map(ex -> new CompactExerciseItem(
                        ex.getId(),
                        ex.getExternalId(),
                        ex.getNamePt(),
                        ex.getNameEn(),
                        ex.getBodyPart(),
                        ex.getTargetMuscle(),
                        ex.getEquipment(),
                        mediaStorage.resolveUrl(ex.getMediaObjectKey()),
                        ExerciseSearchAliasEngine.buildAliases(
                                ex.getNamePt(),
                                ex.getNameEn(),
                                ex.getBodyPart(),
                                ex.getTargetMuscle(),
                                ex.getEquipment()
                        )
                ))
                .toList();
        this.cachedCompactList = List.copyOf(computed);
        this.cachedSourceRef = all;
        return this.cachedCompactList;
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
