package com.fitraa.domain.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fitraa.domain.exception.BusinessRuleException;
import com.fitraa.domain.model.ActivityLevel;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.EquipmentAccess;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.FitnessLevel;
import com.fitraa.domain.model.QuestionnaireMode;
import com.fitraa.domain.model.RecoveryCapacity;
import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.Sex;
import com.fitraa.domain.model.SplitType;
import com.fitraa.domain.model.StressLevel;
import com.fitraa.domain.model.TrainingGoal;
import com.fitraa.domain.model.TrainingTechnique;
import com.fitraa.domain.model.WorkoutItem;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LocalWorkoutEngineTest {

    private LocalWorkoutEngine engine;
    private List<Exercise> catalog;
    private Map<UUID, Exercise> catalogById;

    @BeforeEach
    void setUp() {
        engine = new LocalWorkoutEngine();
        catalog = buildRealisticCatalog();
        catalogById = catalog.stream().collect(Collectors.toMap(Exercise::getId, Function.identity()));
    }

    @Test
    void beginner45MinShouldGenerateFullBody3xStrictlyStandardAndFavorGuidedEquipment() {
        BiometricProfileInput profile = new BiometricProfileInput(
                new BigDecimal("72.00"),
                new BigDecimal("175.00"),
                26,
                Sex.MALE,
                FitnessLevel.BEGINNER,
                45,
                null,
                true
        );

        GeneratedWorkoutPlan plan = engine.generate(profile, catalog);

        assertPlanInvariants(plan, profile);
        assertThat(plan.splitType()).isEqualTo(SplitType.FULL_BODY);
        assertThat(plan.daysPerWeek()).isEqualTo(3);
        assertThat(plan.estimatedSessionMinutes()).isLessThanOrEqualTo(45);

        List<GeneratedItem> allItems = allItems(plan);
        assertThat(allItems).isNotEmpty();
        assertThat(allItems).allSatisfy(item -> {
            assertThat(item.setMode()).isEqualTo(SetMode.STANDARD);
            assertThat(item.intraRestSeconds()).isNull();
            assertThat(item.clustersPerSet()).isNull();
        });

        // Verify balanced muscle coverage across each training day (upper + lower)
        for (GeneratedDay day : trainingDays(plan)) {
            Set<String> bodyParts = day.items().stream()
                    .map(i -> catalogById.get(i.exerciseId()).getBodyPart())
                    .collect(Collectors.toSet());
            assertThat(bodyParts).contains("upper legs", "chest", "back");
        }

        // First chest/quad picks should favor machine/cable/dumbbell over heavy axial barbell
        long guidedOrDumbbellCount = allItems.stream()
                .map(i -> catalogById.get(i.exerciseId()).getEquipment())
                .filter(eq -> eq.contains("machine") || eq.equals("cable") || eq.equals("dumbbell") || eq.equals("body weight"))
                .count();
        assertThat(guidedOrDumbbellCount).isGreaterThan(allItems.size() / 2);
        assertThat(plan.rationale()).contains("Full Body").contains("tradicionais");
    }

    @Test
    void intermediate60MinShouldGenerateUpperLower4xWithRestPauseAndABVariety() {
        BiometricProfileInput profile = new BiometricProfileInput(
                new BigDecimal("78.00"),
                new BigDecimal("178.00"),
                32,
                Sex.MALE,
                FitnessLevel.INTERMEDIATE,
                60,
                null,
                true
        );

        GeneratedWorkoutPlan plan = engine.generate(profile, catalog);

        assertPlanInvariants(plan, profile);
        assertThat(plan.splitType()).isEqualTo(SplitType.UPPER_LOWER);
        assertThat(plan.daysPerWeek()).isEqualTo(4);
        assertThat(plan.estimatedSessionMinutes()).isLessThanOrEqualTo(60);

        List<GeneratedItem> allItems = allItems(plan);
        assertThat(allItems).noneMatch(i -> i.setMode() == SetMode.CLUSTER);
        assertThat(allItems).anySatisfy(item -> {
            assertThat(item.setMode()).isEqualTo(SetMode.REST_PAUSE);
            assertThat(item.intraRestSeconds()).isEqualTo(20);
        });

        // Verify A vs B day variety (Upper A vs Upper B don't share identical exercise list)
        GeneratedDay upperA = plan.days().get(0); // Mon
        GeneratedDay upperB = plan.days().get(3); // Thu
        Set<UUID> upperAIds = upperA.items().stream().map(GeneratedItem::exerciseId).collect(Collectors.toSet());
        Set<UUID> upperBIds = upperB.items().stream().map(GeneratedItem::exerciseId).collect(Collectors.toSet());
        assertThat(upperAIds).isNotEqualTo(upperBIds);
        assertThat(plan.rationale()).contains("Upper/Lower").contains("Rest-Pause");
    }

    @Test
    void advanced75MinShouldGenerateFiveDaysPplUpperLowerWithClusterAndRestPause() {
        BiometricProfileInput profile = new BiometricProfileInput(
                new BigDecimal("86.00"),
                new BigDecimal("181.00"),
                29,
                Sex.MALE,
                FitnessLevel.ADVANCED,
                75,
                null,
                true
        );

        GeneratedWorkoutPlan plan = engine.generate(profile, catalog);

        assertPlanInvariants(plan, profile);
        assertThat(plan.splitType()).isEqualTo(SplitType.FIVE_DAYS);
        assertThat(plan.daysPerWeek()).isEqualTo(5);
        assertThat(plan.estimatedSessionMinutes()).isLessThanOrEqualTo(75);

        List<GeneratedItem> allItems = allItems(plan);
        assertThat(allItems).anySatisfy(item -> {
            assertThat(item.setMode()).isEqualTo(SetMode.CLUSTER);
            assertThat(item.clustersPerSet()).isEqualTo(3);
            assertThat(item.intraRestSeconds()).isEqualTo(20);
        });
        assertThat(allItems).anySatisfy(item -> {
            assertThat(item.setMode()).isEqualTo(SetMode.REST_PAUSE);
            assertThat(item.intraRestSeconds()).isEqualTo(15);
        });
        assertThat(plan.rationale()).contains("Cluster").contains("Rest-Pause");
    }

    @Test
    void advancedShort30MinSessionWithClusterOnlyShouldExplainClusterInRationaleAndIncludeSex() {
        BiometricProfileInput profile = new BiometricProfileInput(
                new BigDecimal("82.00"),
                new BigDecimal("179.00"),
                28,
                Sex.FEMALE,
                FitnessLevel.ADVANCED,
                30,
                null,
                true
        );

        GeneratedWorkoutPlan plan = engine.generate(profile, catalog);

        assertPlanInvariants(plan, profile);
        assertThat(plan.estimatedSessionMinutes()).isLessThanOrEqualTo(30);

        List<GeneratedItem> allItems = allItems(plan);
        assertThat(allItems).anyMatch(item -> item.setMode() == SetMode.CLUSTER);
        assertThat(allItems).noneMatch(item -> item.setMode() == SetMode.REST_PAUSE);
        assertThat(plan.rationale())
                .contains("Cluster")
                .contains("sexo feminino")
                .doesNotContain("Séries tradicionais");
    }

    @Test
    void advanced45MinShouldFallbackToUpperLower4xWhenDurationUnder50Min() {
        BiometricProfileInput profile = new BiometricProfileInput(
                new BigDecimal("82.00"),
                new BigDecimal("180.00"),
                28,
                Sex.MALE,
                FitnessLevel.ADVANCED,
                45,
                null,
                false
        );

        GeneratedWorkoutPlan plan = engine.generate(profile, catalog);

        assertPlanInvariants(plan, profile);
        assertThat(plan.splitType()).isEqualTo(SplitType.UPPER_LOWER);
        assertThat(plan.daysPerWeek()).isEqualTo(4);
        assertThat(allItems(plan)).allMatch(item -> item.setMode() == SetMode.STANDARD);
    }

    @Test
    void senior64YearsShouldReceiveFullBody3xStrictlyStandardWithExtendedRest() {
        BiometricProfileInput profile = new BiometricProfileInput(
                new BigDecimal("68.00"),
                new BigDecimal("166.00"),
                64,
                Sex.FEMALE,
                FitnessLevel.INTERMEDIATE,
                50,
                null,
                true
        );

        GeneratedWorkoutPlan plan = engine.generate(profile, catalog);

        assertPlanInvariants(plan, profile);
        assertThat(plan.splitType()).isEqualTo(SplitType.FULL_BODY);
        assertThat(plan.daysPerWeek()).isEqualTo(3);
        assertThat(plan.estimatedSessionMinutes()).isLessThanOrEqualTo(50);

        List<GeneratedItem> allItems = allItems(plan);
        // Age >= 60 enforces STANDARD even if INTERMEDIATE and allowAdvancedSetModes = true
        assertThat(allItems).allMatch(item -> item.setMode() == SetMode.STANDARD);
        // INTERMEDIATE base accessory = 75s + 20s (age >= 55) = 95s; compound = 105 + 20 = 125s
        assertThat(allItems).allMatch(item -> item.restSeconds() >= 95);
        assertThat(plan.rationale()).contains("+20s").contains("recuperação");
    }

    @Test
    void tight25MinMicroSessionShouldFitWithinBudgetWithScaledSetsAndFlooredRest() {
        BiometricProfileInput profile = new BiometricProfileInput(
                new BigDecimal("65.00"),
                new BigDecimal("170.00"),
                35,
                Sex.FEMALE,
                FitnessLevel.BEGINNER,
                25,
                null,
                true
        );

        GeneratedWorkoutPlan plan = engine.generate(profile, catalog);

        assertPlanInvariants(plan, profile);
        assertThat(plan.splitType()).isEqualTo(SplitType.FULL_BODY);
        assertThat(plan.daysPerWeek()).isEqualTo(3);
        assertThat(plan.estimatedSessionMinutes()).isLessThanOrEqualTo(25);

        for (GeneratedDay day : trainingDays(plan)) {
            assertThat(day.items().size()).isGreaterThanOrEqualTo(3);
            assertThat(day.estimatedMinutes()).isLessThanOrEqualTo(25);
            assertThat(day.items()).allSatisfy(item -> {
                assertThat(item.restSeconds()).isGreaterThanOrEqualTo(45);
                assertThat(item.setsCount()).isBetween(2, 3);
            });
        }
        assertThat(plan.rationale()).contains("-15s");
    }

    @Test
    void highBmiProfileShouldAddCompoundRestAdjustmentAndAvoidHeavyAxialLoading() {
        BiometricProfileInput profile = new BiometricProfileInput(
                new BigDecimal("112.00"),
                new BigDecimal("174.00"),
                47,
                Sex.MALE,
                FitnessLevel.BEGINNER,
                50,
                null,
                false
        );

        GeneratedWorkoutPlan plan = engine.generate(profile, catalog);

        assertPlanInvariants(plan, profile);
        assertThat(plan.bmi()).isGreaterThanOrEqualTo(new BigDecimal("30.0"));
        assertThat(plan.splitType()).isEqualTo(SplitType.FULL_BODY);
        assertThat(plan.daysPerWeek()).isEqualTo(3);

        // BEGINNER compound base 75 + 10 (age >= 45) + 15 (BMI >= 30) = 100s
        assertThat(allItems(plan)).anyMatch(item -> item.restSeconds() == 100);
        assertThat(plan.rationale()).contains("IMC >= 30").contains("+10s");
    }

    @Test
    void explicit2xAnd6xDaysPerWeekShouldBeRespected() {
        BiometricProfileInput twoDaysProfile = new BiometricProfileInput(
                new BigDecimal("74.00"),
                new BigDecimal("176.00"),
                30,
                Sex.OTHER,
                FitnessLevel.INTERMEDIATE,
                55,
                2,
                true
        );
        GeneratedWorkoutPlan twoDaysPlan = engine.generate(twoDaysProfile, catalog);
        assertPlanInvariants(twoDaysPlan, twoDaysProfile);
        assertThat(twoDaysPlan.daysPerWeek()).isEqualTo(2);
        assertThat(twoDaysPlan.splitType()).isEqualTo(SplitType.FULL_BODY);
        assertThat(trainingDays(twoDaysPlan)).hasSize(2);

        BiometricProfileInput sixDaysProfile = new BiometricProfileInput(
                new BigDecimal("84.00"),
                new BigDecimal("180.00"),
                27,
                Sex.MALE,
                FitnessLevel.ADVANCED,
                65,
                6,
                true
        );
        GeneratedWorkoutPlan sixDaysPlan = engine.generate(sixDaysProfile, catalog);
        assertPlanInvariants(sixDaysPlan, sixDaysProfile);
        assertThat(sixDaysPlan.daysPerWeek()).isEqualTo(6);
        assertThat(sixDaysPlan.splitType()).isEqualTo(SplitType.PUSH_PULL_LEGS);
        assertThat(trainingDays(sixDaysPlan)).hasSize(6);
    }

    @Test
    void generationShouldBeStrictlyDeterministicRegardlessOfCatalogOrder() {
        BiometricProfileInput profile = new BiometricProfileInput(
                new BigDecimal("80.00"),
                new BigDecimal("179.00"),
                31,
                Sex.MALE,
                FitnessLevel.ADVANCED,
                70,
                null,
                true
        );

        List<Exercise> reversedCatalog = new ArrayList<>(catalog);
        Collections.reverse(reversedCatalog);

        GeneratedWorkoutPlan first = engine.generate(profile, catalog);
        GeneratedWorkoutPlan second = engine.generate(profile, reversedCatalog);

        assertThat(second).isEqualTo(first);
    }

    @Test
    void shouldThrowBusinessRuleExceptionForInvalidInputsOrEmptyCatalog() {
        BiometricProfileInput valid = new BiometricProfileInput(
                new BigDecimal("75.00"),
                new BigDecimal("175.00"),
                30,
                Sex.MALE,
                FitnessLevel.INTERMEDIATE,
                60,
                4,
                true
        );

        assertThatThrownBy(() -> engine.generate(valid, List.of()))
                .isInstanceOf(BusinessRuleException.class);

        assertThatThrownBy(() -> engine.generate(
                new BiometricProfileInput(new BigDecimal("15.00"), new BigDecimal("175.00"), 30, Sex.MALE, FitnessLevel.BEGINNER, 45, null, false),
                catalog
        )).isInstanceOf(BusinessRuleException.class);

        assertThatThrownBy(() -> engine.generate(
                new BiometricProfileInput(new BigDecimal("75.00"), new BigDecimal("175.00"), 10, Sex.MALE, FitnessLevel.BEGINNER, 45, null, false),
                catalog
        )).isInstanceOf(BusinessRuleException.class);

        assertThatThrownBy(() -> engine.generate(
                new BiometricProfileInput(new BigDecimal("75.00"), new BigDecimal("175.00"), 30, Sex.MALE, FitnessLevel.BEGINNER, 10, null, false),
                catalog
        )).isInstanceOf(BusinessRuleException.class);

        assertThatThrownBy(() -> engine.generate(
                new BiometricProfileInput(new BigDecimal("75.00"), new BigDecimal("175.00"), 30, Sex.MALE, FitnessLevel.BEGINNER, 45, 8, false),
                catalog
        )).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void beginnerCrossingRuleShouldAllowOnlyStraightSetsAndTempoTrainingOnFullBodyOrUpperLowerAb() {
        BiometricProfileInput beginner4x = new BiometricProfileInput(
                new BigDecimal("74.00"),
                new BigDecimal("176.00"),
                25,
                Sex.MALE,
                FitnessLevel.BEGINNER,
                50,
                4,
                true,
                TrainingGoal.HYPERTROPHY,
                3,
                EquipmentAccess.FULL_GYM,
                new BigDecimal("8.0"),
                StressLevel.LOW,
                RecoveryCapacity.HIGH,
                ActivityLevel.MODERATE,
                List.of(),
                List.of(),
                SplitType.AB,
                QuestionnaireMode.SHORT,
                Map.of()
        );

        GeneratedWorkoutPlan plan = engine.generate(beginner4x, catalog);

        assertPlanInvariants(plan, beginner4x);
        assertThat(plan.splitType()).isIn(SplitType.AB, SplitType.UPPER_LOWER);
        assertThat(plan.daysPerWeek()).isEqualTo(4);
        assertThat(allItems(plan)).allSatisfy(item -> {
            assertThat(item.setMode()).isEqualTo(SetMode.STANDARD);
            assertThat(item.trainingTechnique()).isIn(
                    TrainingTechnique.STRAIGHT_SETS,
                    TrainingTechnique.TEMPO_TRAINING
            );
        });
    }

    @Test
    void shortDuration40MinIntermediateShouldUseUpperLowerOrPplulWithDensityAndNeverForbiddenTechniquesOnSquatOrDeadlift() {
        BiometricProfileInput shortIntermediate = new BiometricProfileInput(
                new BigDecimal("80.00"),
                new BigDecimal("178.00"),
                29,
                Sex.MALE,
                FitnessLevel.INTERMEDIATE,
                40,
                null,
                true,
                TrainingGoal.HYPERTROPHY,
                24,
                EquipmentAccess.FULL_GYM,
                new BigDecimal("7.5"),
                StressLevel.MODERATE,
                RecoveryCapacity.MODERATE,
                ActivityLevel.MODERATE,
                List.of(),
                List.of(),
                null,
                QuestionnaireMode.SHORT,
                Map.of()
        );

        GeneratedWorkoutPlan plan = engine.generate(shortIntermediate, catalog);

        assertPlanInvariants(plan, shortIntermediate);
        assertThat(plan.splitType()).isIn(SplitType.UPPER_LOWER, SplitType.PPLUL);
        assertThat(plan.estimatedSessionMinutes()).isLessThanOrEqualTo(40);

        List<GeneratedItem> items = allItems(plan);
        assertThat(items).anyMatch(i ->
                i.trainingTechnique() == TrainingTechnique.SUPER_SET
                        || i.trainingTechnique() == TrainingTechnique.REST_PAUSE
                        || i.trainingTechnique() == TrainingTechnique.MYO_REPS
        );

        // Strictly verify NEVER DROP_SET / MYO_REPS / STRIP_SET on barbell squat or deadlift
        for (GeneratedItem item : items) {
            Exercise ex = catalogById.get(item.exerciseId());
            String nameEn = ex.getNameEn().toLowerCase();
            if (ex.getEquipment().contains("barbell") && (nameEn.contains("squat") || nameEn.contains("deadlift"))) {
                assertThat(item.trainingTechnique()).isNotIn(
                        TrainingTechnique.DROP_SET,
                        TrainingTechnique.MYO_REPS,
                        TrainingTechnique.STRIP_SET,
                        TrainingTechnique.REST_PAUSE
                );
            }
        }
    }

    @Test
    void ageOver50OrHighStressOrLowSleepShouldAvoidHighFatigueTechniquesAndExtendRest() {
        BiometricProfileInput highStressProfile = new BiometricProfileInput(
                new BigDecimal("82.00"),
                new BigDecimal("177.00"),
                52,
                Sex.MALE,
                FitnessLevel.ADVANCED,
                60,
                4,
                true,
                TrainingGoal.HYPERTROPHY,
                60,
                EquipmentAccess.FULL_GYM,
                new BigDecimal("5.5"),
                StressLevel.HIGH,
                RecoveryCapacity.LOW,
                ActivityLevel.MODERATE,
                List.of(),
                List.of(),
                null,
                QuestionnaireMode.LONG,
                Map.of("q08_stress", "HIGH", "q07_recovery", "LOW")
        );

        GeneratedWorkoutPlan plan = engine.generate(highStressProfile, catalog);

        assertPlanInvariants(plan, highStressProfile);
        List<GeneratedItem> items = allItems(plan);
        assertThat(items).noneMatch(item -> Set.of(
                TrainingTechnique.GVT,
                TrainingTechnique.STRIP_SET,
                TrainingTechnique.ECCENTRICS,
                TrainingTechnique.DROP_SET,
                TrainingTechnique.MYO_REPS,
                TrainingTechnique.REST_PAUSE
        ).contains(item.trainingTechnique()));
        assertThat(items).allSatisfy(item -> assertThat(item.trainingTechnique()).isIn(
                TrainingTechnique.STRAIGHT_SETS,
                TrainingTechnique.TEMPO_TRAINING,
                TrainingTechnique.CLUSTER_SET
        ));
        assertThat(items).anyMatch(item -> item.restSeconds() >= 105);
        assertThat(plan.rationale()).contains("recuperação pede cuidado");
    }

    @Test
    void shouldGenerateAllSpecializedSplitStructuresCleanly() {
        List<SplitType> splitTypesToVerify = List.of(
                SplitType.ARNOLD_SPLIT,
                SplitType.HLM,
                SplitType.TORSO_LIMBS,
                SplitType.ANTERIOR_POSTERIOR,
                SplitType.PPLUL,
                SplitType.SPECIALIZATION,
                SplitType.ABCD,
                SplitType.ABCDE
        );

        for (SplitType splitType : splitTypesToVerify) {
            BiometricProfileInput profile = new BiometricProfileInput(
                    new BigDecimal("82.00"),
                    new BigDecimal("180.00"),
                    30,
                    Sex.MALE,
                    FitnessLevel.ADVANCED,
                    65,
                    null,
                    true,
                    TrainingGoal.HYPERTROPHY,
                    36,
                    EquipmentAccess.FULL_GYM,
                    new BigDecimal("8.0"),
                    StressLevel.LOW,
                    RecoveryCapacity.HIGH,
                    ActivityLevel.ACTIVE,
                    List.of(),
                    List.of("chest", "back"),
                    splitType,
                    QuestionnaireMode.SHORT,
                    Map.of()
            );

            GeneratedWorkoutPlan plan = engine.generate(profile, catalog);
            assertPlanInvariants(plan, profile);
            assertThat(plan.splitType()).isEqualTo(splitType);
        }
    }

    @Test
    void shouldFilterByEquipmentAccessAndAvoidInjuryConflictingExercises() {
        BiometricProfileInput homeDumbbellLowBackInjury = new BiometricProfileInput(
                new BigDecimal("76.00"),
                new BigDecimal("175.00"),
                34,
                Sex.MALE,
                FitnessLevel.INTERMEDIATE,
                50,
                3,
                true,
                TrainingGoal.BODY_RECOMPOSITION,
                18,
                EquipmentAccess.HOME_DUMBBELLS,
                new BigDecimal("7.5"),
                StressLevel.MODERATE,
                RecoveryCapacity.MODERATE,
                ActivityLevel.MODERATE,
                List.of("lombar", "ombro"),
                List.of(),
                SplitType.FULL_BODY,
                QuestionnaireMode.SHORT,
                Map.of()
        );

        GeneratedWorkoutPlan plan = engine.generate(homeDumbbellLowBackInjury, catalog);
        assertPlanInvariants(plan, homeDumbbellLowBackInjury);

        for (GeneratedItem item : allItems(plan)) {
            Exercise ex = catalogById.get(item.exerciseId());
            String nameEn = ex.getNameEn().toLowerCase();
            assertThat(ex.getEquipment()).isIn("dumbbell", "body weight", "kettlebell", "band", "resistance band");
            assertThat(nameEn).doesNotContain("deadlift");
            assertThat(nameEn).doesNotContain("barbell full squat");
            assertThat(nameEn).doesNotContain("standing overhead press");
        }
    }

    @Test
    void longFemursAndLowAxialToleranceShouldAvoidHeavyBarbellBackSquatAndFavorHighSfrLegs() {
        BiometricProfileInput longFemursProfile = new BiometricProfileInput(
                new BigDecimal("82.00"),
                new BigDecimal("188.00"),
                29,
                Sex.MALE,
                FitnessLevel.ADVANCED,
                65,
                4,
                true,
                TrainingGoal.HYPERTROPHY,
                48,
                EquipmentAccess.FULL_GYM,
                new BigDecimal("8.0"),
                StressLevel.LOW,
                RecoveryCapacity.HIGH,
                ActivityLevel.ACTIVE,
                List.of(),
                List.of(),
                SplitType.UPPER_LOWER,
                QuestionnaireMode.SHORT,
                Map.of(
                        "bio_lever_arms", "LONG_FEMURS",
                        "bio_axial_tolerance", "LOW",
                        "bio_asymmetry_unilateral", "MANDATORY_UNILATERAL"
                )
        );

        GeneratedWorkoutPlan plan = engine.generate(longFemursProfile, catalog, AppLanguage.PT_BR);
        assertPlanInvariants(plan, longFemursProfile);

        // Lower A primary quad compound must avoid barbell full squat in favor of high-SFR Leg Press / unilateral
        GeneratedDay lowerA = plan.days().get(1); // Tuesday
        Exercise firstLowerExercise = catalogById.get(lowerA.items().get(0).exerciseId());
        assertThat(firstLowerExercise.getNameEn().toLowerCase()).doesNotContain("barbell full squat");
        assertThat(firstLowerExercise.getNameEn().toLowerCase()).containsAnyOf("leg press", "front squat", "bulgarian", "goblet");
        assertThat(plan.rationale()).contains("coluna").doesNotContain("SFR").doesNotContain("RIR");
    }

    @Test
    void stretchBiasedProfileShouldSelectStretchMediatedExercisesAndLengthenedPartials() {
        BiometricProfileInput stretchProfile = new BiometricProfileInput(
                new BigDecimal("79.00"),
                new BigDecimal("178.00"),
                27,
                Sex.MALE,
                FitnessLevel.INTERMEDIATE,
                60,
                4,
                true,
                TrainingGoal.HYPERTROPHY,
                30,
                EquipmentAccess.FULL_GYM,
                new BigDecimal("8.0"),
                StressLevel.LOW,
                RecoveryCapacity.HIGH,
                ActivityLevel.MODERATE,
                List.of(),
                List.of(),
                SplitType.UPPER_LOWER,
                QuestionnaireMode.SHORT,
                Map.of(
                        "bio_resistance_curve", "STRETCH_BIASED",
                        "bio_rir_intensity", "RIR_1"
                )
        );

        GeneratedWorkoutPlan plan = engine.generate(stretchProfile, catalog, AppLanguage.PT_BR);
        assertPlanInvariants(plan, stretchProfile);

        List<GeneratedItem> items = allItems(plan);
        assertThat(items).anyMatch(i -> i.trainingTechnique() == TrainingTechnique.LENGTHENED_PARTIALS);
        long stretchCount = items.stream()
                .map(i -> ExerciseBiomechanicsClassifier.classify(catalogById.get(i.exerciseId())))
                .filter(ExerciseBiomechanicsClassifier.BiomechanicsProfile::stretchBiased)
                .count();
        assertThat(stretchCount).isGreaterThanOrEqualTo(4);
        assertThat(plan.rationale()).containsIgnoringCase("alongamento");
    }

    @Test
    void shouldGeneratePureLocalizedPlansInEnglishAndSpanish() {
        BiometricProfileInput profile = new BiometricProfileInput(
                new BigDecimal("76.00"),
                new BigDecimal("176.00"),
                31,
                Sex.MALE,
                FitnessLevel.INTERMEDIATE,
                55,
                4,
                true,
                TrainingGoal.HYPERTROPHY,
                24,
                EquipmentAccess.FULL_GYM,
                new BigDecimal("7.5"),
                StressLevel.MODERATE,
                RecoveryCapacity.MODERATE,
                ActivityLevel.MODERATE,
                List.of(),
                List.of(),
                SplitType.UPPER_LOWER,
                QuestionnaireMode.SHORT,
                Map.of("bio_resistance_curve", "STRETCH_BIASED")
        );

        GeneratedWorkoutPlan planEn = engine.generate(profile, catalog, AppLanguage.EN);
        assertPlanInvariants(planEn, profile);
        assertThat(planEn.name()).startsWith("Custom Plan");
        assertThat(planEn.rationale()).contains("Profile analyzed:").contains("BMI")
                .doesNotContain("SFR").doesNotContain("RIR").doesNotContain("MRV");
        assertThat(planEn.days().stream().filter(GeneratedDay::restDay).findFirst().orElseThrow().name()).isEqualTo("Rest Day");

        GeneratedWorkoutPlan planEs = engine.generate(profile, catalog, AppLanguage.ES);
        assertPlanInvariants(planEs, profile);
        assertThat(planEs.name()).startsWith("Plan Personalizado");
        assertThat(planEs.rationale()).contains("Perfil analizado:").contains("IMC")
                .doesNotContain("SFR").doesNotContain("RIR").doesNotContain("MRV");
        assertThat(planEs.days().stream().filter(GeneratedDay::restDay).findFirst().orElseThrow().name()).isEqualTo("Descanso");
    }

    @Test
    void primaryCompoundsAndIsolationsShouldHaveRoleAppropriateRepRangesRestsAndStaplePriority() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        List<Exercise> catalogWithGimmicks = new ArrayList<>(catalog);
        catalogWithGimmicks.add(ex("gimmick1", "barbell fluid archer chest press", "Supino Gimmick", "chest", "pectorals", "barbell", now));
        catalogWithGimmicks.add(ex("gimmick2", "dumbbell gentle towel one arm row", "Remada Toalha", "back", "lats", "dumbbell", now));
        catalogWithGimmicks.add(ex("gimmick3", "bosu ball clapping finger push-up", "Flexão BOSU", "chest", "pectorals", "bosu ball", now));

        BiometricProfileInput strengthProfile = new BiometricProfileInput(
                new BigDecimal("82.00"),
                new BigDecimal("180.00"),
                29,
                Sex.MALE,
                FitnessLevel.INTERMEDIATE,
                65,
                4,
                false,
                TrainingGoal.STRENGTH,
                24,
                EquipmentAccess.FULL_GYM,
                new BigDecimal("8.0"),
                StressLevel.LOW,
                RecoveryCapacity.HIGH,
                ActivityLevel.ACTIVE,
                List.of(),
                List.of(),
                SplitType.UPPER_LOWER,
                QuestionnaireMode.SHORT,
                Map.of()
        );

        GeneratedWorkoutPlan plan = engine.generate(strengthProfile, catalogWithGimmicks, AppLanguage.PT_BR);
        assertPlanInvariants(plan, strengthProfile);
        assertThat(plan.name()).startsWith("Plano Personalizado");
        assertThat(plan.name()).doesNotContain("IA Local");

        Map<UUID, Exercise> extendedMap = catalogWithGimmicks.stream()
                .collect(Collectors.toMap(Exercise::getId, Function.identity()));

        for (GeneratedDay day : trainingDays(plan)) {
            GeneratedItem primary = day.items().get(0);
            assertThat(primary.repsTarget()).isEqualTo("4-6");

            for (GeneratedItem item : day.items()) {
                Exercise ex = extendedMap.get(item.exerciseId());
                assertThat(ex.getExternalId()).doesNotStartWith("gimmick");

                if (item.trainingTechnique() == TrainingTechnique.STRAIGHT_SETS) {
                    assertThat(item.cadence()).isNull();
                }

                boolean isIsolation = !ExerciseBiomechanicsClassifier.classify(ex).compound();
                if (isIsolation) {
                    assertThat(item.repsTarget())
                            .as("Isolation %s must never get 4-6 heavy compound reps", ex.getNameEn())
                            .isNotEqualTo("4-6");
                    assertThat(item.restSeconds()).isLessThan(primary.restSeconds());
                }
                if ("calves".equals(ex.getTargetMuscle()) || "abs".equals(ex.getTargetMuscle())) {
                    assertThat(item.repsTarget()).isEqualTo("15-20");
                }
            }
        }
    }

    @Test
    void questionnairesAcrossAll3LanguagesMustUsePlainHumanLanguageWithZeroJargonAbbreviations() {
        List<String> forbiddenJargon = List.of(
                "SFR", "RIR", "MEV", "MAV", "MRV", "DOMS", "TUT", "RPT", "CNS", "SNC", "PAP", "ATP-CP", "GVT"
        );
        for (AppLanguage lang : AppLanguage.values()) {
            List<QuestionnaireQuestion> shortQs = WorkoutQuestionnaireCatalog.getQuestions(QuestionnaireMode.SHORT, lang);
            List<QuestionnaireQuestion> longQs = WorkoutQuestionnaireCatalog.getQuestions(QuestionnaireMode.LONG, lang);
            assertThat(shortQs).hasSize(8);
            assertThat(longQs).hasSize(18);

            for (QuestionnaireQuestion q : longQs) {
                assertThat(q.category()).doesNotContain("_");
                StringBuilder allText = new StringBuilder();
                allText.append(q.category()).append(' ').append(q.prompt()).append(' ');
                for (QuestionnaireOption opt : q.options()) {
                    allText.append(opt.label()).append(' ').append(opt.hint()).append(' ');
                }
                String combined = allText.toString();
                for (String jargon : forbiddenJargon) {
                    assertThat(combined)
                            .as("Jargon '%s' found in question %s (%s): %s", jargon, q.id(), lang, combined)
                            .doesNotContainPattern("(?<![A-Za-z])" + jargon + "(?![A-Za-z])");
                }
                assertThat(combined).doesNotContainPattern("(?<![A-Za-z])IA(?![A-Za-z])");
            }
        }
    }

    @Test
    void fiveDistinctV5QuestionnaireProfilesShouldGenerateGenuinelyDifferentSplitsWarmupsEquipmentAndTechniques() {
        // Profile 1: Strength 3x AUTO with full RAMP mobility warmup (even though profile has preferredSplitType=UPPER_LOWER!)
        BiometricProfileInput p1Strength = new BiometricProfileInput(
                new BigDecimal("84.00"), new BigDecimal("180.00"), 28, Sex.MALE,
                FitnessLevel.INTERMEDIATE, 65, 4, true,
                TrainingGoal.HYPERTROPHY, 24, EquipmentAccess.FULL_GYM, new BigDecimal("8.0"),
                StressLevel.LOW, RecoveryCapacity.HIGH, ActivityLevel.ACTIVE,
                List.of(), List.of(), SplitType.UPPER_LOWER, QuestionnaireMode.SHORT,
                Map.of(
                        "q_goal", "STRENGTH",
                        "q_days", "3",
                        "q_split_pref", "AUTO",
                        "q_equipment", "FULL_GYM",
                        "q_focus", "BALANCED",
                        "q_warmup", "FULL_RAMP_MOBILITY",
                        "q_mobility", "SHOULDERS_SCAPULA",
                        "q_joint_care", "NONE",
                        "q_intensity_style", "PYRAMIDS_PROGRESSION",
                        "q_recovery", "HIGH"
                )
        );

        // Profile 2: Home Dumbbells 4x Legs & Glutes specialization with quick warmup and traditional sets
        BiometricProfileInput p2HomeLegs = new BiometricProfileInput(
                new BigDecimal("63.00"), new BigDecimal("165.00"), 26, Sex.FEMALE,
                FitnessLevel.INTERMEDIATE, 55, 4, true,
                TrainingGoal.HYPERTROPHY, 18, EquipmentAccess.FULL_GYM, new BigDecimal("7.5"),
                StressLevel.MODERATE, RecoveryCapacity.HIGH, ActivityLevel.MODERATE,
                List.of(), List.of(), SplitType.UPPER_LOWER, QuestionnaireMode.SHORT,
                Map.of(
                        "q_goal", "HYPERTROPHY",
                        "q_days", "4",
                        "q_split_pref", "AUTO",
                        "q_equipment", "HOME_DUMBBELLS",
                        "q_focus", "LEGS_GLUTES",
                        "q_warmup", "QUICK_SPECIFIC",
                        "q_mobility", "HIPS_LOWER_BACK",
                        "q_joint_care", "LOWER_BACK",
                        "q_intensity_style", "TRADITIONAL",
                        "q_recovery", "MODERATE"
                )
        );

        // Profile 3: Fat Loss 4x High-Density (Anterior/Posterior + supersets/myo-reps) with no warmup
        BiometricProfileInput p3FatLoss = new BiometricProfileInput(
                new BigDecimal("92.00"), new BigDecimal("178.00"), 33, Sex.MALE,
                FitnessLevel.INTERMEDIATE, 45, 4, true,
                TrainingGoal.FAT_LOSS, 20, EquipmentAccess.FULL_GYM, new BigDecimal("7.5"),
                StressLevel.LOW, RecoveryCapacity.HIGH, ActivityLevel.ACTIVE,
                List.of(), List.of(), SplitType.UPPER_LOWER, QuestionnaireMode.SHORT,
                Map.of(
                        "q_goal", "FAT_LOSS",
                        "q_days", "4",
                        "q_split_pref", "AUTO",
                        "q_equipment", "FULL_GYM",
                        "q_focus", "BALANCED",
                        "q_warmup", "NONE",
                        "q_mobility", "NONE",
                        "q_joint_care", "NONE",
                        "q_intensity_style", "HIGH_DENSITY",
                        "q_recovery", "HIGH"
                )
        );

        // Profile 4: Advanced 6x Arms/Chest focus (Arnold Split) with Advanced Intensity techniques
        BiometricProfileInput p4ArnoldAdvanced = new BiometricProfileInput(
                new BigDecimal("88.00"), new BigDecimal("182.00"), 27, Sex.MALE,
                FitnessLevel.ADVANCED, 75, 4, true,
                TrainingGoal.HYPERTROPHY, 60, EquipmentAccess.FULL_GYM, new BigDecimal("8.0"),
                StressLevel.LOW, RecoveryCapacity.HIGH, ActivityLevel.ACTIVE,
                List.of(), List.of(), SplitType.UPPER_LOWER, QuestionnaireMode.SHORT,
                Map.of(
                        "q_goal", "HYPERTROPHY",
                        "q_days", "6",
                        "q_split_pref", "AUTO",
                        "q_equipment", "FULL_GYM",
                        "q_focus", "CHEST_SHOULDERS",
                        "q_warmup", "NONE",
                        "q_mobility", "NONE",
                        "q_joint_care", "NONE",
                        "q_intensity_style", "ADVANCED_INTENSITY",
                        "q_recovery", "HIGH"
                )
        );

        // Profile 5: Calisthenics 2x Full Body Low Recovery (strict recovery protection)
        BiometricProfileInput p5Calisthenics = new BiometricProfileInput(
                new BigDecimal("70.00"), new BigDecimal("174.00"), 35, Sex.MALE,
                FitnessLevel.INTERMEDIATE, 45, 5, true,
                TrainingGoal.ENDURANCE, 12, EquipmentAccess.FULL_GYM, new BigDecimal("7.5"),
                StressLevel.MODERATE, RecoveryCapacity.HIGH, ActivityLevel.MODERATE,
                List.of(), List.of(), SplitType.ABCDE, QuestionnaireMode.SHORT,
                Map.of(
                        "q_goal", "ENDURANCE",
                        "q_days", "2",
                        "q_split_pref", "FULL_BODY",
                        "q_equipment", "CALISTHENICS",
                        "q_focus", "CORE_ABS",
                        "q_warmup", "QUICK_SPECIFIC",
                        "q_mobility", "FULL_BODY_MOBILITY",
                        "q_joint_care", "SHOULDERS",
                        "q_intensity_style", "ADVANCED_INTENSITY",
                        "q_recovery", "LOW"
                )
        );

        GeneratedWorkoutPlan plan1 = engine.generate(p1Strength, catalog);
        GeneratedWorkoutPlan plan2 = engine.generate(p2HomeLegs, catalog);
        GeneratedWorkoutPlan plan3 = engine.generate(p3FatLoss, catalog);
        GeneratedWorkoutPlan plan4 = engine.generate(p4ArnoldAdvanced, catalog);
        GeneratedWorkoutPlan plan5 = engine.generate(p5Calisthenics, catalog);

        assertPlanInvariants(plan1, p1Strength);
        assertPlanInvariants(plan2, p2HomeLegs);
        assertPlanInvariants(plan3, p3FatLoss);
        assertPlanInvariants(plan4, p4ArnoldAdvanced);
        assertPlanInvariants(plan5, p5Calisthenics);

        // 1. All 5 plans produce genuinely different split types! (profile preferredSplitType did NOT override AUTO!)
        assertThat(plan1.splitType()).isEqualTo(SplitType.HLM);
        assertThat(plan1.daysPerWeek()).isEqualTo(3);
        assertThat(plan2.splitType()).isEqualTo(SplitType.SPECIALIZATION);
        assertThat(plan2.daysPerWeek()).isEqualTo(4);
        assertThat(plan3.splitType()).isEqualTo(SplitType.ANTERIOR_POSTERIOR);
        assertThat(plan3.daysPerWeek()).isEqualTo(4);
        assertThat(plan4.splitType()).isEqualTo(SplitType.ARNOLD_SPLIT);
        assertThat(plan4.daysPerWeek()).isEqualTo(6);
        assertThat(plan5.splitType()).isEqualTo(SplitType.FULL_BODY);
        assertThat(plan5.daysPerWeek()).isEqualTo(2);

        // 2. Plan 1 prepends 2 scientific warmup/mobility drills at the start of training days
        GeneratedDay p1Day1 = trainingDays(plan1).get(0);
        assertThat(p1Day1.items().get(0).restSeconds()).isEqualTo(30);
        assertThat(p1Day1.items().get(0).notes()).contains("Aquecimento e mobilidade");
        assertThat(p1Day1.items().get(1).notes()).contains("Aquecimento e mobilidade");

        // 3. Plan 2 filters to home dumbbells / bodyweight and uses traditional techniques
        assertThat(allItems(plan2)).allSatisfy(item -> {
            Exercise ex = catalogById.get(item.exerciseId());
            assertThat(ex.getEquipment()).isIn("dumbbell", "body weight", "kettlebell", "band", "resistance band");
        });
        assertThat(allItems(plan2)).noneMatch(i -> i.setMode() == SetMode.CLUSTER || i.setMode() == SetMode.DROPSET);

        // 4. Explicit q_days = 5 MUST ALWAYS produce 5 training days (never downgraded to 3-day Full Body)
        BiometricProfileInput p6FiveDaysFullBodyPref = new BiometricProfileInput(
                new BigDecimal("70.00"), new BigDecimal("181.00"), 21, Sex.MALE,
                FitnessLevel.INTERMEDIATE, 90, 5, true,
                TrainingGoal.HYPERTROPHY, 12, EquipmentAccess.FULL_GYM, new BigDecimal("7.5"),
                StressLevel.MODERATE, RecoveryCapacity.MODERATE, ActivityLevel.MODERATE,
                List.of(), List.of(), SplitType.FULL_BODY, QuestionnaireMode.SHORT,
                Map.of(
                        "q_goal", "HYPERTROPHY",
                        "q_days", "5",
                        "q_split_pref", "FULL_BODY",
                        "q_equipment", "FULL_GYM",
                        "q_focus", "LEGS_GLUTES",
                        "q_warmup", "FULL_RAMP_MOBILITY",
                        "q_mobility", "NONE",
                        "q_joint_care", "NONE",
                        "q_intensity_style", "HIGH_DENSITY",
                        "q_recovery", "MODERATE"
                )
        );
        GeneratedWorkoutPlan plan6 = engine.generate(p6FiveDaysFullBodyPref, catalog);
        assertPlanInvariants(plan6, p6FiveDaysFullBodyPref);
        assertThat(plan6.daysPerWeek()).isEqualTo(5);
        assertThat(trainingDays(plan6)).hasSize(5);
        assertThat(plan6.rationale()).doesNotContain("legs glutes");
        assertThat(plan6.rationale()).doesNotContain("REST_PAUSE/MYO_REPS");
        assertThat(plan6.rationale()).contains("pernas e glúteos");

        // 4. Plan 3 uses high-density techniques (SUPER_SET / REST_PAUSE / MYO_REPS)
        assertThat(allItems(plan3)).anyMatch(i ->
                i.trainingTechnique() == TrainingTechnique.SUPER_SET
                        || i.trainingTechnique() == TrainingTechnique.MYO_REPS
                        || i.trainingTechnique() == TrainingTechnique.REST_PAUSE);

        // 5. Plan 4 uses advanced intensity techniques (CLUSTER / DROP_SET / LENGTHENED_PARTIALS / FST_7)
        assertThat(allItems(plan4)).anyMatch(i ->
                i.trainingTechnique() == TrainingTechnique.CLUSTER_SET
                        || i.trainingTechnique() == TrainingTechnique.DROP_SET
                        || i.trainingTechnique() == TrainingTechnique.FST_7
                        || i.trainingTechnique() == TrainingTechnique.LENGTHENED_PARTIALS);

        // 6. Plan 5 enforces LOW recovery guardrail even though user selected ADVANCED_INTENSITY
        assertThat(allItems(plan5)).noneMatch(i -> Set.of(
                TrainingTechnique.DROP_SET,
                TrainingTechnique.MYO_REPS,
                TrainingTechnique.REST_PAUSE,
                TrainingTechnique.FST_7
        ).contains(i.trainingTechnique()));
    }

    private void assertPlanInvariants(GeneratedWorkoutPlan plan, BiometricProfileInput profile) {
        assertThat(plan.name()).isNotBlank().hasSizeLessThanOrEqualTo(120);
        assertThat(plan.description()).isNotBlank();
        assertThat(plan.rationale()).isNotBlank();
        assertThat(plan.days()).hasSize(7);
        assertThat(plan.estimatedSessionMinutes())
                .isGreaterThan(0)
                .isLessThanOrEqualTo(profile.sessionDurationMinutes());

        int trainingCount = 0;
        Instant now = Instant.now();
        for (int i = 0; i < 7; i++) {
            GeneratedDay day = plan.days().get(i);
            assertThat(day.dayOfWeek()).isEqualTo(i + 1);
            assertThat(day.name()).isNotBlank().hasSizeLessThanOrEqualTo(120);
            if (day.restDay()) {
                assertThat(day.items()).isEmpty();
                assertThat(day.estimatedMinutes()).isZero();
            } else {
                trainingCount++;
                assertThat(day.items()).isNotEmpty();
                assertThat(day.estimatedMinutes())
                        .isGreaterThan(0)
                        .isLessThanOrEqualTo(profile.sessionDurationMinutes());

                Set<UUID> seenExerciseIds = new HashSet<>();
                UUID dummyDayId = UUID.randomUUID();
                for (int idx = 0; idx < day.items().size(); idx++) {
                    GeneratedItem item = day.items().get(idx);
                    assertThat(item.orderIndex()).isEqualTo(idx);
                    assertThat(seenExerciseIds.add(item.exerciseId()))
                            .as("No duplicate exercise in day %d", day.dayOfWeek())
                            .isTrue();

                    // Verify every item passes strict WorkoutItem domain invariants
                    assertThatCode(() -> WorkoutItem.createNew(
                            dummyDayId,
                            item.exerciseId(),
                            item.orderIndex(),
                            item.setMode(),
                            item.trainingTechnique(),
                            item.cadence(),
                            item.supersetGroup(),
                            item.setsCount(),
                            item.repsTarget(),
                            item.workSeconds(),
                            item.restSeconds(),
                            item.intraRestSeconds(),
                            item.clustersPerSet(),
                            item.targetWeight(),
                            item.notes(),
                            now
                    )).doesNotThrowAnyException();
                }
            }
        }
        assertThat(trainingCount).isEqualTo(plan.daysPerWeek());
    }

    private List<GeneratedDay> trainingDays(GeneratedWorkoutPlan plan) {
        return plan.days().stream().filter(d -> !d.restDay()).toList();
    }

    private List<GeneratedItem> allItems(GeneratedWorkoutPlan plan) {
        return plan.days().stream().flatMap(d -> d.items().stream()).toList();
    }

    private List<Exercise> buildRealisticCatalog() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        return List.of(
                // Chest
                ex("0542", "lever chest press", "Supino Máquina", "chest", "pectorals", "leverage machine", now),
                ex("EIeI8Vf", "barbell bench press", "Supino Reto Barra", "chest", "pectorals", "barbell", now),
                ex("SpYC0Kp", "dumbbell bench press", "Supino Reto Halteres", "chest", "pectorals", "dumbbell", now),
                ex("ns0SIbU", "dumbbell incline bench press", "Supino Inclinado Halteres", "chest", "pectorals", "dumbbell", now),
                ex("1gFNTjj", "cable standing fly", "Crucifixo no Cabo", "chest", "pectorals", "cable", now),
                ex("I4hDWkc", "push-up", "Flexão de Braço", "chest", "pectorals", "body weight", now),
                // Back
                ex("LEprlgG", "cable lat pulldown", "Puxada Frontal", "back", "lats", "cable", now),
                ex("lBDjFxJ", "pull-up", "Barra Fixa", "back", "lats", "body weight", now),
                ex("T2mxWqc", "chin-up", "Barra Fixa Supinada", "back", "lats", "body weight", now),
                ex("fUBheHs", "cable seated row", "Remada Sentada", "back", "upper back", "cable", now),
                ex("BJ0Hz5L", "dumbbell bent over row", "Remada Unilateral Halter", "back", "lats", "dumbbell", now),
                ex("eZyBC3j", "barbell bent over row", "Remada Curvada Barra", "back", "upper back", "barbell", now),
                ex("wqNpgCg", "cable face pull", "Face Pull no Cabo", "back", "upper back", "cable", now),
                ex("ila4NZS", "barbell deadlift", "Levantamento Terra", "back", "spine", "barbell", now),
                // Quads
                ex("10Z2DXU", "sled 45 degrees leg press", "Leg Press 45", "upper legs", "quads", "sled machine", now),
                ex("qXTaZnJ", "barbell full squat", "Agachamento Livre", "upper legs", "quads", "barbell", now),
                ex("yn8yg1r", "goblet squat", "Agachamento Goblet", "upper legs", "quads", "dumbbell", now),
                ex("qx4fgX7", "dumbbell bulgarian split squat", "Agachamento Búlgaro", "upper legs", "quads", "dumbbell", now),
                ex("my33uHU", "lever leg extension", "Cadeira Extensora", "upper legs", "quads", "leverage machine", now),
                // Hamstrings & Glutes
                ex("17lJ1kr", "lever lying leg curl", "Mesa Flexora", "upper legs", "hamstrings", "leverage machine", now),
                ex("Zg3XY7P", "lever seated leg curl", "Cadeira Flexora", "upper legs", "hamstrings", "leverage machine", now),
                ex("wQ2c4XD", "barbell romanian deadlift", "Stiff Barra", "upper legs", "hamstrings", "barbell", now),
                ex("PjBC05P", "barbell hip thrust", "Elevação Pélvica", "upper legs", "glutes", "barbell", now),
                ex("RRWFUcw", "dumbbell lunge", "Afundo Halteres", "upper legs", "glutes", "dumbbell", now),
                // Shoulders
                ex("znQUdHY", "dumbbell seated shoulder press", "Desenvolvimento Halteres", "shoulders", "delts", "dumbbell", now),
                ex("kTbSH9h", "barbell standing overhead press", "Desenvolvimento Militar", "shoulders", "delts", "barbell", now),
                ex("DsgkuIt", "dumbbell lateral raise", "Elevação Lateral Halteres", "shoulders", "delts", "dumbbell", now),
                ex("goJ6ezq", "cable lateral raise", "Elevação Lateral Cabo", "shoulders", "delts", "cable", now),
                ex("Eyg9sH3", "dumbbell rear delt fly", "Crucifixo Invertido", "shoulders", "delts", "dumbbell", now),
                // Biceps
                ex("NbVPDMW", "dumbbell alternate bicep curl", "Rosca Alternada", "upper arms", "biceps", "dumbbell", now),
                ex("6TG6x2w", "ez barbell curl", "Rosca Direta Barra W", "upper arms", "biceps", "ez barbell", now),
                ex("slDvUAU", "dumbbell hammer curl", "Rosca Martelo", "upper arms", "biceps", "dumbbell", now),
                // Triceps
                ex("3Zbak3z", "cable pushdown", "Tríceps Pulley", "upper arms", "triceps", "cable", now),
                ex("gAwDzB3", "cable rope triceps pushdown", "Tríceps Corda", "upper arms", "triceps", "cable", now),
                ex("5uFK1xr", "dumbbell overhead triceps extension", "Tríceps Francês", "upper arms", "triceps", "dumbbell", now),
                ex("h8LFzo9", "ez barbell lying triceps extension", "Tríceps Testa", "upper arms", "triceps", "ez barbell", now),
                // Calves
                ex("8ozhUIZ", "lever standing calf raise", "Panturrilha em Pé", "lower legs", "calves", "leverage machine", now),
                ex("bOOdeyc", "lever seated calf raise", "Panturrilha Sentado", "lower legs", "calves", "leverage machine", now),
                // Core
                ex("VBAWRPG", "plank", "Prancha Isométrica", "waist", "abs", "body weight", now),
                ex("WW95620", "cable kneeling crunch", "Abdominal no Cabo", "waist", "abs", "cable", now),
                ex("iny3mgn", "dead bug", "Dead Bug", "waist", "abs", "body weight", now),
                // Forearms & Cardio
                ex("82LxxkW", "barbell wrist curl", "Rosca Punho", "lower arms", "forearms", "barbell", now),
                ex("UHJlbu3", "kettlebell swing", "Kettlebell Swing", "cardio", "cardiovascular system", "kettlebell", now)
        );
    }

    private Exercise ex(
            String externalId,
            String nameEn,
            String namePt,
            String bodyPart,
            String targetMuscle,
            String equipment,
            Instant now
    ) {
        return new Exercise(
                UUID.nameUUIDFromBytes(externalId.getBytes()),
                externalId,
                nameEn,
                namePt,
                bodyPart,
                targetMuscle,
                List.of(),
                equipment,
                List.of("Execute com postura controlada."),
                "Explicação em PT-BR para " + namePt,
                "Objetivo muscular de " + namePt,
                "exercises/" + externalId + ".gif",
                "image/gif",
                null,
                now,
                now
        );
    }
}
