package com.fitraa.domain.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitraa.domain.engine.HumanKinesiologyAndExerciseBrain.KinesiologyProfile;
import com.fitraa.domain.engine.HumanKinesiologyAndExerciseBrain.PrepModality;
import com.fitraa.domain.engine.HumanKinesiologyAndExerciseBrain.ResistanceCurve;
import com.fitraa.domain.engine.InjuryGuardrailEngine.InjuryArea;
import com.fitraa.domain.engine.SportsMedicineKnowledgeEngine.MedicalTrainingProfile;
import com.fitraa.domain.engine.SportsPerformanceCatalog.SportPhysiologyBrief;
import com.fitraa.domain.engine.SportsPerformanceCatalog.SportProfile;
import com.fitraa.domain.exercise.ExerciseSpecificationEngine;
import com.fitraa.domain.exercise.ExerciseSpecificationEngine.ExerciseSpec;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.RecoveryCapacity;
import com.fitraa.domain.model.Sex;
import com.fitraa.domain.model.StressLevel;
import com.fitraa.domain.model.TrainingGoal;
import com.fitraa.infrastructure.ingestion.ExerciseDbSourceParser;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;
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
}
