package com.fitraa.domain.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.fitraa.domain.engine.ExerciseBiomechanicsClassifier.BiomechanicsProfile;
import com.fitraa.domain.engine.InjuryGuardrailEngine.InjuryArea;
import com.fitraa.domain.model.Exercise;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InjuryGuardrailEngineTest {

    @Test
    void shouldParseStructuredAndFreeTextPortugueseClinicalInjuries() {
        Set<InjuryArea> areas = InjuryGuardrailEngine.parseFlags(List.of(
                "Hérnia L4-L5",
                "Condromalácia patelar joelho direito",
                "Tendinite supraespinhal no ombro",
                "Epicondilite lateral",
                "Pubalgia no quadril",
                "Fascite plantar"
        ));

        assertThat(areas).contains(
                InjuryArea.LOWER_BACK,
                InjuryArea.KNEES,
                InjuryArea.SHOULDERS,
                InjuryArea.WRISTS_ELBOWS,
                InjuryArea.HIPS,
                InjuryArea.ANKLES_FEET
        );
    }

    @Test
    void shouldBlockContraindicatedMovementsForLowerBackAndKnees() {
        Exercise deadlift = sampleExercise("Barbell Deadlift", "back", "spine", "barbell");
        Exercise legCurl = sampleExercise("Lever Seated Leg Curl", "upper legs", "hamstrings", "leverage machine");
        Exercise jumpSquat = sampleExercise("Jump Squat", "upper legs", "quads", "body weight");

        BiomechanicsProfile dlBio = ExerciseBiomechanicsClassifier.classify(deadlift);
        BiomechanicsProfile curlBio = ExerciseBiomechanicsClassifier.classify(legCurl);
        BiomechanicsProfile jumpBio = ExerciseBiomechanicsClassifier.classify(jumpSquat);

        Set<InjuryArea> backAndKnee = Set.of(InjuryArea.LOWER_BACK, InjuryArea.KNEES);

        assertThat(InjuryGuardrailEngine.isContraindicated(deadlift, dlBio, backAndKnee, false)).isTrue();
        assertThat(InjuryGuardrailEngine.isContraindicated(jumpSquat, jumpBio, backAndKnee, false)).isTrue();
        assertThat(InjuryGuardrailEngine.isContraindicated(legCurl, curlBio, backAndKnee, false)).isFalse();
    }

    private static Exercise sampleExercise(String nameEn, String bodyPart, String target, String equipment) {
        Instant now = Instant.now();
        return new Exercise(
                UUID.randomUUID(),
                "test-" + nameEn.hashCode(),
                nameEn,
                nameEn,
                bodyPart,
                target,
                List.of(),
                equipment,
                List.of("Passo 1"),
                "Explicação de teste",
                "Finalidade de teste",
                null,
                null,
                null,
                now,
                now
        );
    }
}
