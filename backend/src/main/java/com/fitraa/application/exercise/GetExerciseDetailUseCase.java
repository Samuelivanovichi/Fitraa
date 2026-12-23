package com.fitraa.application.exercise;

import com.fitraa.application.exercise.port.ExerciseCatalogCachePort;
import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.domain.exception.ResourceNotFoundException;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.repository.ExerciseRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class GetExerciseDetailUseCase {

    private final ExerciseRepository exerciseRepository;
    private final MediaStoragePort mediaStorage;
    private final ExerciseCatalogCachePort catalogCache;
    private final TransactionTemplate readOnlyTransaction;

    public GetExerciseDetailUseCase(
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

    public ExerciseDetailResult execute(UUID exerciseId) {
        Optional<ExerciseDetailResult> cached = catalogCache.getDetail(exerciseId);
        if (cached.isPresent()) {
            return cached.get();
        }

        Optional<Exercise> exerciseOpt = readOnlyTransaction.execute(status -> exerciseRepository.findById(exerciseId));
        Exercise exercise = (exerciseOpt != null ? exerciseOpt : Optional.<Exercise>empty())
                .orElseThrow(() -> new ResourceNotFoundException("Exercício não encontrado."));

        ExerciseDetailResult detail = new ExerciseDetailResult(
                exercise.getId(),
                exercise.getExternalId(),
                exercise.getNameEn(),
                exercise.getNamePt(),
                exercise.getNameEs(),
                exercise.getBodyPart(),
                exercise.getTargetMuscle(),
                exercise.getSecondaryMuscles(),
                exercise.getEquipment(),
                exercise.getInstructionsPt(),
                exercise.getInstructionsEn(),
                exercise.getInstructionsEs(),
                exercise.getExplanationPt(),
                exercise.getExplanationEn(),
                exercise.getExplanationEs(),
                exercise.getPurposePt(),
                exercise.getPurposeEn(),
                exercise.getPurposeEs(),
                mediaStorage.resolveUrl(exercise.getMediaObjectKey()),
                exercise.getMediaContentType(),
                exercise.getCreatedAt(),
                exercise.getUpdatedAt()
        );

        catalogCache.putDetail(exerciseId, detail);
        return detail;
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
