package com.fitraa.domain.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.fitraa.domain.engine.SupplementAdvisorEngine.SupplementPlanView;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.EquipmentAccess;
import com.fitraa.domain.model.FitnessLevel;
import com.fitraa.domain.model.RecoveryCapacity;
import com.fitraa.domain.model.Sex;
import com.fitraa.domain.model.StressLevel;
import com.fitraa.domain.model.TrainingGoal;
import com.fitraa.domain.model.User;
import com.fitraa.domain.model.WeightUnit;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SupplementAdvisorEngineTest {

    @Test
    void shouldTailorDosagesForFemaleAthleteWithInjuryAndLowSleep() {
        User femaleAthlete = new User(
                UUID.randomUUID(),
                "atleta@fitraa.test",
                "hash",
                "Ana Silva",
                new BigDecimal("60.0"),
                new BigDecimal("165.0"),
                29,
                Sex.FEMALE,
                FitnessLevel.INTERMEDIATE,
                60,
                WeightUnit.KG,
                true,
                true,
                TrainingGoal.HYPERTROPHY,
                18,
                4,
                EquipmentAccess.FULL_GYM,
                new BigDecimal("5.5"),
                StressLevel.HIGH,
                RecoveryCapacity.LOW,
                null,
                null,
                List.of("condromalácia joelho"),
                List.of("hamstrings_glutes"),
                null,
                Instant.now(),
                Instant.now()
        );

        SupplementPlanView plan = SupplementAdvisorEngine.advise(femaleAthlete, AppLanguage.PT_BR);

        assertThat(plan.dailyProteinGrams()).isBetween(95, 120);
        assertThat(plan.dailyWaterLiters()).isBetween(2.0, 3.0);
        assertThat(plan.athleteProfileTag()).isEqualTo("HYPERTROPHY_JOINT_CARE");
        assertThat(plan.detectedSignals()).contains("goal:hypertrophy", "sex:female", "sleep:short", "injury:knees");
        assertThat(plan.items()).extracting(SupplementAdvisorEngine.SupplementItemView::code)
                .contains("CREATINE", "WHEY_PROTEIN", "CAFFEINE_LOW", "JOINT_COLLAGEN", "MAGNESIUM", "VITAMIN_D3");
        assertThat(plan.items()).allSatisfy(item -> {
            assertThat(item.productCategory()).isNotBlank();
            assertThat(item.searchKeywords()).isNotEmpty();
            assertThat(item.recommendedFormat()).isNotBlank();
            assertThat(item.relevanceScore()).isBetween(50, 100);
        });
        assertThat(plan.physiologyNotes()).isNotEmpty();
        assertThat(plan.disclaimer()).isNotBlank();
    }

    @Test
    void shouldRecommendStandardCaffeineAndBetaAlanineForWellRestedMaleAthlete() {
        User maleAthlete = new User(
                UUID.randomUUID(),
                "rafael@fitraa.test",
                "hash",
                "Rafael Costa",
                new BigDecimal("82.0"),
                new BigDecimal("180.0"),
                27,
                Sex.MALE,
                FitnessLevel.ADVANCED,
                80,
                WeightUnit.KG,
                true,
                true,
                TrainingGoal.HYPERTROPHY,
                36,
                5,
                EquipmentAccess.FULL_GYM,
                new BigDecimal("8.0"),
                StressLevel.LOW,
                RecoveryCapacity.HIGH,
                null,
                null,
                List.of(),
                List.of("chest"),
                null,
                Instant.now(),
                Instant.now()
        );

        SupplementPlanView plan = SupplementAdvisorEngine.advise(maleAthlete, AppLanguage.PT_BR);

        assertThat(plan.dailyProteinGrams()).isBetween(145, 175);
        assertThat(plan.athleteProfileTag()).isEqualTo("HYPERTROPHY_HIGH_VOLUME");
        assertThat(plan.items().get(0).relevanceScore())
                .isGreaterThanOrEqualTo(plan.items().get(plan.items().size() - 1).relevanceScore());
        assertThat(plan.items()).extracting(SupplementAdvisorEngine.SupplementItemView::code)
                .contains("CREATINE", "WHEY_PROTEIN", "CAFFEINE", "BETA_ALANINE", "INTRA_CARBS", "ELECTROLYTES")
                .doesNotContain("CAFFEINE_LOW", "JOINT_COLLAGEN");
    }
}
