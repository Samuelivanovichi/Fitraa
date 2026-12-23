package com.fitraa.domain.engine;

import com.fitraa.domain.model.SplitType;

public record SplitProfile(
        SplitType code,
        String namePt,
        String frequencyLabel,
        String typicalDistribution,
        String recommendedFor,
        String prosAndNotes,
        int minDays,
        int maxDays
) {
}
