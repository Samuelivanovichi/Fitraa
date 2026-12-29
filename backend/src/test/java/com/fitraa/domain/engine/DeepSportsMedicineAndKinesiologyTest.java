package com.fitraa.domain.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitraa.domain.engine.AdaptiveRoutineIntelligenceEngine.AthleteIntelligenceReport;
import com.fitraa.domain.engine.DailyCustomWorkoutEngine.CustomDailyWorkoutPlan;
import com.fitraa.domain.engine.HomeCalisthenicsEngine.HomeSwapPreview;
import com.fitraa.domain.engine.HumanKinesiologyAndExerciseBrain.KinesiologyProfile;
import com.fitraa.domain.engine.HumanKinesiologyAndExerciseBrain.PrepModality;
import com.fitraa.domain.engine.HumanKinesiologyAndExerciseBrain.ResistanceCurve;
import com.fitraa.domain.engine.InjuryGuardrailEngine.InjuryArea;
import com.fitraa.domain.engine.LoadSafetyEvaluator.LoadSafetyProfile;
import com.fitraa.domain.engine.ProgressionCoachEngine.CoachAction;
import com.fitraa.domain.engine.ProgressionCoachEngine.ExerciseCoachRecommendation;
import com.fitraa.domain.engine.ProgressionCoachEngine.InstantFeedbackType;
import com.fitraa.domain.engine.ProgressionCoachEngine.InstantSetFeedback;
import com.fitraa.domain.engine.SportsMedicineKnowledgeEngine.MedicalTrainingProfile;
import com.fitraa.domain.engine.SportsPerformanceCatalog.SportPhysiologyBrief;
import com.fitraa.domain.engine.SportsPerformanceCatalog.SportProfile;
import com.fitraa.domain.engine.SupplementAdvisorEngine.SupplementPlanView;
import com.fitraa.domain.exercise.ExerciseSpecificationEngine;
import com.fitraa.domain.exercise.ExerciseSpecificationEngine.ExerciseSpec;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.EquipmentAccess;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.FitnessLevel;
import com.fitraa.domain.model.RecoveryCapacity;
import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.Sex;
import com.fitraa.domain.model.SplitDay;
import com.fitraa.domain.model.SplitType;
import com.fitraa.domain.model.StressLevel;
import com.fitraa.domain.model.TrainingGoal;
import com.fitraa.domain.model.TrainingTechnique;
import com.fitraa.domain.model.User;
import com.fitraa.domain.model.WeightUnit;
import com.fitraa.domain.model.WorkoutItem;
import com.fitraa.domain.model.WorkoutItemRole;
import com.fitraa.domain.model.WorkoutSetLog;
import com.fitraa.domain.model.WorkoutSplit;
import com.fitraa.infrastructure.ingestion.ExerciseDbSourceParser;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DeepSportsMedicineAndKinesiologyTest {

    private static Exercise ex(String extId, String nameEn, String namePt, String bodyPart, String target, String equipment) {
        Instant now = Instant.now();
        return Exercise.createNew(
                extId, nameEn, namePt, namePt,
                bodyPart, target, List.of(), equipment,
                List.of("Passo 1"), List.of("Step 1"), List.of("Paso 1"),
                "Explicação", "Explanation", "Explicación",
                "Propósito", "Purpose", "Propósito",
                null, null, null, now
        );
    }

    @Test
    void analyzesEverySingleOneOfThe1324RealCatalogExercisesWithoutGaps() throws Exception {
        Path path = Path.of("data/exercisedb-v1-catalog.json");
        if (!Files.exists(path)) {
            path = Path.of("backend/data/exercisedb-v1-catalog.json");
        }
        ExerciseDbSourceParser parser = new ExerciseDbSourceParser(new ObjectMapper());
        var records = parser.readFromFile(path);
        assertThat(records).hasSizeGreaterThanOrEqualTo(1300);

        Instant now = Instant.now();
        for (var rec : records) {
            Exercise domainEx = Exercise.createNew(
                    rec.externalId(), rec.nameEn(), rec.nameEn(), rec.nameEn(),
                    rec.bodyPart(), rec.targetMuscle(), rec.secondaryMuscles(), rec.equipment(),
                    List.of("Passo 1"), List.of("Step 1"), List.of("Paso 1"),
                    "Exp", "Exp", "Exp", "Purp", "Purp", "Purp",
                    null, null, rec.sourceMediaUrl(), now
            );
            KinesiologyProfile kin = HumanKinesiologyAndExerciseBrain.analyze(domainEx);
            assertThat(kin.anatomicalPrimeMoverPt()).isNotBlank();
            assertThat(kin.jointActionsPt()).isNotBlank();
            assertThat(kin.deepPurposeSummaryPt()).isNotBlank();
            assertThat(kin.strengthScore()).isBetween(0, 100);
            assertThat(kin.hypertrophyScore()).isBetween(0, 100);
            assertThat(kin.powerExplosivenessScore()).isBetween(0, 100);
            assertThat(kin.jointSafetyScore()).isBetween(0, 100);

            ExerciseSpec spec = ExerciseSpecificationEngine.classify(domainEx);
            assertThat(spec.granularGroupKey()).isNotBlank();
            assertThat(spec.roleBadgeLabelPt()).isNotBlank();
            assertThat(spec.benefitHintsPt()).isNotEmpty();
        }
    }

    @Test
    void distinguishesActiveMobilityFromStaticFlexibilityAndStrengthFromHypertrophyCurves() {
        Exercise activeAnkle = ex("mob-ankle-wall", "wall knee-to-wall ankle dorsiflexion mobility", "Mobilidade Tornozelo Parede", "lower legs", "calves", "body weight");
        Exercise staticPigeon = ex("mob-pigeon-glute", "pigeon pose glute piriformis hip mobility", "Posição do Pombo", "upper legs", "glutes", "body weight");
        Exercise overheadTri = ex("tri-1", "dumbbell overhead triceps extension", "Tríceps Francês", "upper arms", "triceps", "dumbbell");
        Exercise jumpSquat = ex("js-1", "barbell jump squat", "Agachamento com Salto", "upper legs", "quads", "barbell");

        KinesiologyProfile ankleKin = HumanKinesiologyAndExerciseBrain.analyze(activeAnkle);
        KinesiologyProfile pigeonKin = HumanKinesiologyAndExerciseBrain.analyze(staticPigeon);
        KinesiologyProfile triKin = HumanKinesiologyAndExerciseBrain.analyze(overheadTri);
        KinesiologyProfile jumpKin = HumanKinesiologyAndExerciseBrain.analyze(jumpSquat);

        assertThat(ankleKin.prepModality()).isEqualTo(PrepModality.ACTIVE_MOBILITY);
        assertThat(ankleKin.isPreWorkoutSafe()).isTrue();
        assertThat(pigeonKin.prepModality()).isEqualTo(PrepModality.STATIC_FLEXIBILITY);
        assertThat(pigeonKin.isPostWorkoutFlexibility()).isTrue();

        // Pre-workout scoring prefers active mobility over static flexibility before Strength/Athletic Power
        int preActive = HumanKinesiologyAndExerciseBrain.scoreForGoalAndStimulus(ankleKin, TrainingGoal.STRENGTH, false, true);
        int preStatic = HumanKinesiologyAndExerciseBrain.scoreForGoalAndStimulus(pigeonKin, TrainingGoal.STRENGTH, false, true);
        assertThat(preActive).isGreaterThan(preStatic);

        // Stretch-mediated hypertrophy & ballistic RFD identification
        assertThat(triKin.resistanceCurve()).isEqualTo(ResistanceCurve.STRETCH_OVERLOADED);
        assertThat(triKin.anatomicalPrimeMoverPt()).containsIgnoringCase("cabeça longa");
        assertThat(jumpKin.resistanceCurve()).isEqualTo(ResistanceCurve.BALLISTIC_RFD);
        assertThat(jumpKin.powerExplosivenessScore()).isGreaterThanOrEqualTo(90);
    }

    @Test
    void enforcesExerciseMedicineGuardrailsForHypertensionHighBmiSpineAndMasters() {
        MedicalTrainingProfile clinical = SportsMedicineKnowledgeEngine.evaluate(
                new BigDecimal("35.2"),
                58,
                Sex.MALE,
                new BigDecimal("5.5"),
                StressLevel.HIGH,
                RecoveryCapacity.LOW,
                Set.of(InjuryArea.LOWER_BACK, InjuryArea.KNEES),
                true,
                false,
                true,
                true
        );

        assertThat(clinical.hypertensionGuard()).isTrue();
        assertThat(clinical.blockSupramaximalValsalva()).isTrue();
        assertThat(clinical.blockHighImpactPlyo()).isTrue();
        assertThat(clinical.highBmiJointOffload()).isTrue();
        assertThat(clinical.mastersOsteogenesisMode()).isTrue();
        assertThat(clinical.mcGillSpineHygieneNeeded()).isTrue();
        assertThat(clinical.tendonHsrRemodelingNeeded()).isTrue();
        assertThat(clinical.minSafeRepsFloor()).isGreaterThanOrEqualTo(10);
        assertThat(clinical.clinicalNotesPt()).hasSizeGreaterThanOrEqualTo(5);

        Exercise deadlift = ex("dl", "barbell deadlift", "Levantamento Terra", "back", "spine", "barbell");
        Exercise jump = ex("jp", "barbell jump squat", "Agachamento com Salto", "upper legs", "quads", "barbell");
        Exercise deadBug = ex("db", "dead bug anti-extension core stability", "Dead Bug", "waist", "abs", "body weight");

        int dlScore = SportsMedicineKnowledgeEngine.scoreMedicalSuitability(
                deadlift, ExerciseBiomechanicsClassifier.classify(deadlift), clinical);
        int jumpScore = SportsMedicineKnowledgeEngine.scoreMedicalSuitability(
                jump, ExerciseBiomechanicsClassifier.classify(jump), clinical);
        int dbScore = SportsMedicineKnowledgeEngine.scoreMedicalSuitability(
                deadBug, ExerciseBiomechanicsClassifier.classify(deadBug), clinical);

        assertThat(dlScore).isNegative();
        assertThat(jumpScore).isLessThan(-100);
        assertThat(dbScore).isPositive();
    }

    @Test
    void everyOneOfThe12BrazilianSportsHasCompletePhysiologyMedicineAndMobilityBrief() {
        for (SportProfile sp : SportsPerformanceCatalog.getAll()) {
            SportPhysiologyBrief brief = SportsPerformanceCatalog.getPhysiologyBrief(sp.code());
            assertThat(brief).as("Missing physiology brief for %s", sp.code()).isNotNull();
            assertThat(brief.energySystemsPt()).isNotBlank();
            assertThat(brief.topMedicalInjuryRisksPt()).isNotBlank();
            assertThat(brief.preWorkoutActiveMobilityPt()).isNotBlank();
            assertThat(brief.postWorkoutFlexibilityPt()).isNotBlank();
            assertThat(brief.strengthPowerPrescriptionPt()).isNotBlank();
        }
    }

    @Test
    void allSecondaryAiEnginesMasterClinicalMedicineSportsAndMobilityRoles() {
        Instant now = Instant.now();
        User athlete = new User(
                UUID.randomUUID(), "atleta@fitraa.app", "hash", "Atleta Clínico",
                new BigDecimal("118.0"), new BigDecimal("175.0"), 54, Sex.MALE,
                FitnessLevel.INTERMEDIATE, 55, WeightUnit.KG, true, true,
                TrainingGoal.HYPERTROPHY, 18, 4, EquipmentAccess.FULL_GYM,
                new BigDecimal("6.0"), StressLevel.HIGH, RecoveryCapacity.LOW,
                null, null, List.of("HYPERTENSION"), List.of("quads"), null, now, now
        );
        athlete.updateSportsProfile(List.of("VOLEI"), SportsPerformanceCatalog.FOCUS_IN_SEASON_MAINTENANCE, now);

        // 1. LoadSafetyEvaluator: lean-adjusted BMI + hypertension ceiling + MOBILITY_PREP low ceiling
        Exercise squat = ex("sq-1", "barbell full squat", "Agachamento Livre", "upper legs", "quads", "barbell");
        Exercise mobilityAnkle = ex("mob-ankle-wall", "wall knee-to-wall ankle dorsiflexion mobility", "Mobilidade Tornozelo Parede", "lower legs", "calves", "body weight");

        LoadSafetyProfile squatSafety = LoadSafetyEvaluator.evaluateProfile(athlete, squat, null, null, 0);
        LoadSafetyProfile mobSafety = LoadSafetyEvaluator.evaluateProfile(athlete, mobilityAnkle, null, null, 0);
        assertThat(mobSafety.exerciseRole()).isEqualTo("MOBILITY_PREP");
        assertThat(mobSafety.recommendedMaxWeight()).isLessThan(squatSafety.recommendedMaxWeight());
        assertThat(squatSafety.recommendedMaxWeight()).isLessThan(150.0);

        // 2. ProgressionCoachEngine: never prescribes heavy overload on mobility & warns on RPE >= 9 for hypertension
        ExerciseCoachRecommendation mobRec = ProgressionCoachEngine.analyzeExercise(
                athlete, mobilityAnkle, List.of(), Map.of(), "12-15", null, LocalDate.now(), AppLanguage.PT_BR
        );
        assertThat(mobRec.action()).isEqualTo(CoachAction.ACCUMULATE_REPS);
        assertThat(mobRec.recommendedWeight()).isNull();

        WorkoutSetLog hardSet = new WorkoutSetLog(
                UUID.randomUUID(), UUID.randomUUID(), null, squat.getId(), 1,
                SetMode.STANDARD, TrainingTechnique.STRAIGHT_SETS, 10, new BigDecimal("80.0"),
                40, 90, null, null, true, 9, now, null, now
        );
        InstantSetFeedback liveFeedback = ProgressionCoachEngine.evaluateSetInRealTime(
                athlete, squat, hardSet, List.of(), new BigDecimal("80.0"), new BigDecimal("100.0"), "8-12", AppLanguage.PT_BR
        );
        assertThat(liveFeedback).isNotNull();
        assertThat(liveFeedback.type()).isEqualTo(InstantFeedbackType.WATCH_FORM_OR_REDUCE);

        // 3. HomeCalisthenicsEngine: preserves MOBILITY role as home mobility & applies medical breathing cue
        Exercise bench = ex("bp-1", "barbell bench press", "Supino Reto", "chest", "pectorals", "barbell");
        Exercise pushup = ex("pu-1", "push-up", "Flexão de Braço", "chest", "pectorals", "body weight");
        Exercise cableRow = ex("cr-1", "cable seated row", "Remada Baixa", "back", "upper back", "cable");
        Exercise bodyweightRow = ex("br-1", "bodyweight standing row", "Remada Peso Corporal", "back", "upper back", "body weight");
        Exercise bwSquat = ex("bws-1", "bodyweight squat", "Agachamento Peso Corporal", "upper legs", "quads", "body weight");
        Exercise gluteBridge = ex("gb-1", "glute bridge", "Elevação Pélvica", "upper legs", "glutes", "body weight");
        Exercise plank = ex("pl-1", "plank", "Prancha", "waist", "abs", "body weight");

        List<Exercise> catalog = List.of(squat, mobilityAnkle, bench, pushup, cableRow, bodyweightRow, bwSquat, gluteBridge, plank);
        Map<UUID, Exercise> byId = Map.of(
                squat.getId(), squat,
                mobilityAnkle.getId(), mobilityAnkle,
                bench.getId(), bench,
                pushup.getId(), pushup,
                cableRow.getId(), cableRow,
                bodyweightRow.getId(), bodyweightRow,
                bwSquat.getId(), bwSquat,
                gluteBridge.getId(), gluteBridge,
                plank.getId(), plank
        );

        UUID splitDayId = UUID.randomUUID();
        WorkoutItem mobItem = new WorkoutItem(
                UUID.randomUUID(), splitDayId, mobilityAnkle.getId(), 0,
                SetMode.STANDARD, TrainingTechnique.STRAIGHT_SETS,
                null, null, 2, "12-15", 35, 30, null, null, null, null, now, now
        );
        mobItem.updateItemRole(WorkoutItemRole.MOBILITY, now);
        WorkoutItem benchItem = new WorkoutItem(
                UUID.randomUUID(), splitDayId, bench.getId(), 1,
                SetMode.STANDARD, TrainingTechnique.STRAIGHT_SETS,
                null, null, 3, "8-12", 40, 90, null, null, null, null, now, now
        );

        HomeSwapPreview homeSwap = HomeCalisthenicsEngine.buildHomeSwap(
                "Upper A", List.of(mobItem, benchItem), byId, catalog, AppLanguage.PT_BR, athlete
        );
        assertThat(homeSwap.swaps()).hasSizeGreaterThanOrEqualTo(2);
        assertThat(homeSwap.swaps().get(0).homeExerciseId()).isEqualTo(mobilityAnkle.getId());
        assertThat(homeSwap.swaps().get(1).swapReason()).containsIgnoringCase("Expire na fase de força");

        // 4. DailyCustomWorkoutEngine: prepends sport active mobility & respects hypertension breathing cue
        CustomDailyWorkoutPlan customPlan = DailyCustomWorkoutEngine.generate(
                LocalDate.now(), athlete, List.of(), Map.of(), List.of(), List.of(),
                byId, catalog, Map.of(), false, AppLanguage.PT_BR
        );
        assertThat(customPlan.items()).isNotEmpty();
        assertThat(customPlan.items().get(0).exerciseId()).isEqualTo(mobilityAnkle.getId());

        // 5. AdaptiveRoutineIntelligenceEngine: skips MOBILITY items & detects medical safety swaps
        Exercise jumpSquat = ex("js-9", "barbell jump squat", "Agachamento com Salto", "upper legs", "quads", "barbell");
        List<Exercise> auditCatalog = List.of(squat, mobilityAnkle, bench, pushup, bwSquat, gluteBridge, plank, jumpSquat);
        Map<UUID, Exercise> auditById = Map.of(
                mobilityAnkle.getId(), mobilityAnkle,
                jumpSquat.getId(), jumpSquat
        );
        WorkoutSplit split = new WorkoutSplit(
                UUID.randomUUID(), athlete.getId(), "Rotina", null, SplitType.UPPER_LOWER, 4, true, true, null, now, now
        );
        SplitDay day = SplitDay.createNew(split.getId(), 1, "Lower A", false, null, now);
        WorkoutItem jumpItem = new WorkoutItem(
                UUID.randomUUID(), day.getId(), jumpSquat.getId(), 1,
                SetMode.STANDARD, TrainingTechnique.STRAIGHT_SETS,
                null, null, 3, "8-12", 40, 90, null, null, null, null, now, now
        );
        AthleteIntelligenceReport report = AdaptiveRoutineIntelligenceEngine.studyAthlete(
                athlete, split, List.of(day), Map.of(day.getId(), List.of(mobItem, jumpItem)),
                List.of(), List.of(), null, auditById, auditCatalog, LocalDate.now(), AppLanguage.PT_BR
        );
        assertThat(report.swapSuggestions())
                .anyMatch(s -> s.currentExerciseId().equals(jumpSquat.getId())
                        && "MEDICAL_SAFETY_UPGRADE".equals(s.reasonCode()));
        assertThat(report.swapSuggestions())
                .noneMatch(s -> s.currentExerciseId().equals(mobilityAnkle.getId()));

        // 6. SupplementAdvisorEngine (backend-only): blocks high-stimulant pre-workouts for hypertension
        SupplementPlanView suppPlan = SupplementAdvisorEngine.advise(athlete, AppLanguage.PT_BR);
        assertThat(suppPlan.storeProfile().avoidedOrGuardedCategories())
                .anyMatch(g -> g.contains("HYPERTENSION_CARDIO_STIMULANT_BLOCK"));
        assertThat(suppPlan.items()).noneMatch(i -> "CAFFEINE".equals(i.code()));
    }
}
