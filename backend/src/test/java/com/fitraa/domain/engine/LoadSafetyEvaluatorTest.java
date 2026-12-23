package com.fitraa.domain.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.fitraa.domain.engine.LoadSafetyEvaluator.LoadRiskAssessment;
import com.fitraa.domain.engine.LoadSafetyEvaluator.LoadSafetyProfile;
import com.fitraa.domain.engine.LoadSafetyEvaluator.RiskLevel;
import com.fitraa.domain.model.AccentColor;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.FitnessLevel;
import com.fitraa.domain.model.Sex;
import com.fitraa.domain.model.SoundProfile;
import com.fitraa.domain.model.ThemeMode;
import com.fitraa.domain.model.User;
import com.fitraa.domain.model.WeightUnit;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LoadSafetyEvaluatorTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void shouldScaleRecommendedCeilingByFitnessLevelBodyweightAndInjuries() {
        Exercise bench = exercise("barbell bench press", "chest", "pectorals", "barbell");

        User beginner60 = user("60.00", Sex.MALE, FitnessLevel.BEGINNER, 28, WeightUnit.KG, List.of());
        User advanced100 = user("100.00", Sex.MALE, FitnessLevel.ADVANCED, 28, WeightUnit.KG, List.of());
        User injuredAdvanced100 = user("100.00", Sex.MALE, FitnessLevel.ADVANCED, 28, WeightUnit.KG, List.of("ombro direito"));

        LoadSafetyProfile begProfile = LoadSafetyEvaluator.evaluateProfile(beginner60, bench, null, null, 0);
        LoadSafetyProfile advProfile = LoadSafetyEvaluator.evaluateProfile(advanced100, bench, null, null, 0);
        LoadSafetyProfile injProfile = LoadSafetyEvaluator.evaluateProfile(injuredAdvanced100, bench, null, null, 0);

        assertThat(begProfile.exerciseRole()).isEqualTo("UPPER_COMPOUND");
        assertThat(begProfile.unit()).isEqualTo("KG");
        assertThat(advProfile.recommendedMaxWeight()).isGreaterThan(begProfile.recommendedMaxWeight() * 2.0);
        assertThat(injProfile.recommendedMaxWeight()).isLessThan(advProfile.recommendedMaxWeight());
    }

    @Test
    void shouldFlagHugeJumpFrom10KgTo50KgAsHighRiskAndAllow12Point5KgSafely() {
        Exercise bicepCurl = exercise("dumbbell bicep curl", "upper arms", "biceps", "dumbbell");
        User athlete = user("78.00", Sex.MALE, FitnessLevel.INTERMEDIATE, 30, WeightUnit.KG, List.of());

        LoadSafetyProfile profile = LoadSafetyEvaluator.evaluateProfile(
                athlete,
                bicepCurl,
                new BigDecimal("10.00"),
                new BigDecimal("10.00"),
                3
        );

        assertThat(profile.exerciseRole()).isEqualTo("ISOLATION");
        assertThat(profile.safeProgressionCeiling()).isEqualTo(12.5);
        assertThat(profile.cautionThresholdWeight()).isEqualTo(12.5);
        assertThat(profile.highRiskThresholdWeight()).isEqualTo(17.5);

        LoadRiskAssessment safeJump = LoadSafetyEvaluator.evaluateCandidateWeight(profile, 12.5);
        assertThat(safeJump.riskLevel()).isEqualTo(RiskLevel.SAFE);

        LoadRiskAssessment cautionJump = LoadSafetyEvaluator.evaluateCandidateWeight(profile, 15.0);
        assertThat(cautionJump.riskLevel()).isEqualTo(RiskLevel.CAUTION);

        LoadRiskAssessment highRiskJump = LoadSafetyEvaluator.evaluateCandidateWeight(profile, 50.0);
        assertThat(highRiskJump.riskLevel()).isEqualTo(RiskLevel.HIGH_RISK);
    }

    @Test
    void shouldConvertSafetyThresholdsAccuratelyForLbUnit() {
        Exercise squat = exercise("barbell full squat", "upper legs", "quads", "barbell");

        User kgUser = user("80.00", Sex.MALE, FitnessLevel.INTERMEDIATE, 30, WeightUnit.KG, List.of());
        User lbUser = user("80.00", Sex.MALE, FitnessLevel.INTERMEDIATE, 30, WeightUnit.LB, List.of());

        LoadSafetyProfile kgProfile = LoadSafetyEvaluator.evaluateProfile(kgUser, squat, null, null, 0);
        LoadSafetyProfile lbProfile = LoadSafetyEvaluator.evaluateProfile(lbUser, squat, null, null, 0);

        assertThat(kgProfile.exerciseRole()).isEqualTo("LOWER_COMPOUND");
        assertThat(lbProfile.unit()).isEqualTo("LB");
        // 80 kg * 1.5 = 120 kg -> ~264.5 lb
        assertThat(kgProfile.recommendedMaxWeight()).isEqualTo(120.0);
        assertThat(lbProfile.recommendedMaxWeight()).isBetween(260.0, 270.0);
        assertThat(lbProfile.highRiskThresholdWeight()).isGreaterThan(lbProfile.cautionThresholdWeight());
    }

    private User user(
            String weightKg,
            Sex sex,
            FitnessLevel level,
            int age,
            WeightUnit unit,
            List<String> injuries
    ) {
        return new User(
                UUID.randomUUID(),
                "safety@fitraa.test",
                "hash",
                "Atleta Teste",
                new BigDecimal(weightKg),
                new BigDecimal("178.00"),
                age,
                sex,
                level,
                60,
                unit,
                true,
                SoundProfile.TACTICAL_BEEP,
                AccentColor.CRIMSON,
                ThemeMode.DARK,
                "pt-BR",
                true,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                injuries,
                List.of(),
                null,
                NOW,
                NOW
        );
    }

    private Exercise exercise(String nameEn, String bodyPart, String target, String equipment) {
        return Exercise.createNew(
                "ext-" + nameEn.hashCode(),
                nameEn,
                nameEn,
                nameEn,
                bodyPart,
                target,
                List.of(),
                equipment,
                List.of("Execute com controle."),
                List.of("Execute with control."),
                List.of("Ejecuta con control."),
                "Explicação",
                "Explanation",
                "Explicación",
                "Objetivo",
                "Purpose",
                "Objetivo",
                "exercises/test.gif",
                "image/gif",
                null,
                NOW
        );
    }
}
