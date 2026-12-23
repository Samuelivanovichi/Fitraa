package com.fitraa.domain.engine;

import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.TrainingTechnique;
import java.math.BigDecimal;
import java.util.UUID;

public record GeneratedItem(
        UUID exerciseId,
        int orderIndex,
        SetMode setMode,
        TrainingTechnique trainingTechnique,
        String cadence,
        String supersetGroup,
        int setsCount,
        String repsTarget,
        Integer workSeconds,
        int restSeconds,
        Integer intraRestSeconds,
        Integer clustersPerSet,
        BigDecimal targetWeight,
        String notes
) {
    public GeneratedItem {
        trainingTechnique = trainingTechnique != null ? trainingTechnique : TrainingTechnique.STRAIGHT_SETS;
    }
}
