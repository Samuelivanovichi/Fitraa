package com.fitraa.domain.exercise;

import static org.assertj.core.api.Assertions.assertThat;

import com.fitraa.domain.exercise.ExerciseSpecificationEngine.ExerciseSpec;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.WorkoutItemRole;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExerciseSpecificationEngineTest {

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
    void classifiesBicepsTricepsForearmsGranularlyInsteadOfGenericArms() {
        ExerciseSpec biceps = ExerciseSpecificationEngine.classify(
                ex("1", "barbell curl", "Rosca Direta", "upper arms", "biceps", "barbell"));
        ExerciseSpec triceps = ExerciseSpecificationEngine.classify(
                ex("2", "cable rope triceps pushdown", "Tríceps Corda", "upper arms", "triceps", "cable"));
        ExerciseSpec forearms = ExerciseSpecificationEngine.classify(
                ex("3", "barbell wrist curl", "Rosca Punho", "lower arms", "forearms", "barbell"));

        assertThat(biceps.granularGroupKey()).isEqualTo("BICEPS");
        assertThat(triceps.granularGroupKey()).isEqualTo("TRICEPS");
        assertThat(forearms.granularGroupKey()).isEqualTo("FOREARMS");
        assertThat(forearms.benefitHintsPt()).contains("Bom para pegada e lutas");
    }

    @Test
    void classifiesRealMobilityAndAthleticExplosiveSpecsWithHelpfulHints() {
        ExerciseSpec ankleMob = ExerciseSpecificationEngine.classify(
                ex("mob-ankle-wall", "wall knee-to-wall ankle dorsiflexion mobility", "Mobilidade de Tornozelo na Parede", "lower legs", "calves", "body weight"));
        assertThat(ankleMob.realMobility()).isTrue();
        assertThat(ankleMob.granularGroupKey()).isEqualTo("MOBILITY");
        assertThat(ankleMob.roleBadgeLabelPt()).isEqualTo("Mobilidade");
        assertThat(ankleMob.benefitHintsPt()).contains("Mobilidade real");

        ExerciseSpec jumpSquat = ExerciseSpecificationEngine.classify(
                ex("js-1", "barbell jump squat", "Agachamento com Salto", "upper legs", "quads", "barbell"));
        assertThat(jumpSquat.athleteSpecific()).isTrue();
        assertThat(jumpSquat.roleBadgeLabelPt()).isEqualTo("Atleta · Explosão");
        assertThat(jumpSquat.benefitHintsPt()).contains("Bom para saltar mais", "Bom para explosão");
        assertThat(jumpSquat.sportCodes()).contains("VOLEI");
    }

    @Test
    void workoutItemRoleHonorsExplicitManualRoleAndInfersLegacyNotes() {
        assertThat(WorkoutItemRole.resolve(WorkoutItemRole.MOBILITY, null)).isEqualTo(WorkoutItemRole.MOBILITY);
        assertThat(WorkoutItemRole.resolve(WorkoutItemRole.WARMUP, null)).isEqualTo(WorkoutItemRole.WARMUP);
        assertThat(WorkoutItemRole.resolve(WorkoutItemRole.MAIN, "Aquecimento manual")).isEqualTo(WorkoutItemRole.MAIN);
        assertThat(WorkoutItemRole.resolve(null, "Aquecimento fisioterapêutico: 2 séries")).isEqualTo(WorkoutItemRole.MOBILITY);
        assertThat(WorkoutItemRole.resolve(null, "Aquecimento: 2 séries leves")).isEqualTo(WorkoutItemRole.WARMUP);
        assertThat(WorkoutItemRole.resolve(null, "Foco em cadência")).isEqualTo(WorkoutItemRole.MAIN);
    }
}
