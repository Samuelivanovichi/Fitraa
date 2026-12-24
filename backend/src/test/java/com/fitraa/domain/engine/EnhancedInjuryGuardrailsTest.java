package com.fitraa.domain.engine;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fitraa.domain.engine.ExerciseBiomechanicsClassifier.BiomechanicsProfile;
import com.fitraa.domain.engine.InjuryGuardrailEngine.InjuryArea;
import com.fitraa.domain.model.Exercise;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EnhancedInjuryGuardrailsTest {

    private static Exercise ex(String nameEn, String bodyPart, String target, String equipment) {
        Instant now = Instant.now();
        return new Exercise(
                UUID.randomUUID(),
                "ext-" + nameEn.hashCode(),
                nameEn,
                nameEn,
                bodyPart,
                target,
                List.of(),
                equipment,
                List.of("Execute com controle."),
                "Explicação",
                "Propósito",
                "exercises/test.gif",
                null,
                null,
                now,
                now
        );
    }

    @Test
    void lowerBackBlocksAxialShearAndRewardsSupportedMachines() {
        Set<InjuryArea> lumbar = InjuryGuardrailEngine.parseFlags(List.of("lombar", "hernia_disco"));
        Exercise rdl = ex("dumbbell romanian deadlift", "upper legs", "hamstrings", "dumbbell");
        Exercise tBar = ex("lever t-bar row", "back", "upper back", "leverage machine");
        Exercise chestSupportedRow = ex("chest supported seated row", "back", "upper back", "leverage machine");
        Exercise legCurl = ex("lever seated leg curl", "upper legs", "hamstrings", "leverage machine");

        assertTrue(InjuryGuardrailEngine.isContraindicated(rdl, ExerciseBiomechanicsClassifier.classify(rdl), lumbar, false));
        assertTrue(InjuryGuardrailEngine.isContraindicated(tBar, ExerciseBiomechanicsClassifier.classify(tBar), lumbar, false));

        BiomechanicsProfile rowBio = ExerciseBiomechanicsClassifier.classify(chestSupportedRow);
        assertFalse(InjuryGuardrailEngine.isContraindicated(chestSupportedRow, rowBio, lumbar, false));
        assertTrue(InjuryGuardrailEngine.jointFriendlyBonus(chestSupportedRow, rowBio, lumbar) > 40);

        BiomechanicsProfile curlBio = ExerciseBiomechanicsClassifier.classify(legCurl);
        assertFalse(InjuryGuardrailEngine.isContraindicated(legCurl, curlBio, lumbar, false));
        assertTrue(InjuryGuardrailEngine.jointFriendlyBonus(legCurl, curlBio, lumbar) > 40);
    }

    @Test
    void shouldersBlockImpingementMovesAndRewardFacePullsAndMachines() {
        Set<InjuryArea> shoulders = InjuryGuardrailEngine.parseFlags(List.of("ombro"));
        Exercise dbFly = ex("dumbbell fly", "chest", "pectorals", "dumbbell");
        Exercise military = ex("barbell military press", "shoulders", "delts", "barbell");
        Exercise facePull = ex("cable face pull", "shoulders", "delts", "cable");
        Exercise chestPress = ex("lever chest press", "chest", "pectorals", "leverage machine");

        assertTrue(InjuryGuardrailEngine.isContraindicated(dbFly, ExerciseBiomechanicsClassifier.classify(dbFly), shoulders, false));
        assertTrue(InjuryGuardrailEngine.isContraindicated(military, ExerciseBiomechanicsClassifier.classify(military), shoulders, false));
        assertFalse(InjuryGuardrailEngine.isContraindicated(facePull, ExerciseBiomechanicsClassifier.classify(facePull), shoulders, false));
        assertTrue(InjuryGuardrailEngine.jointFriendlyBonus(facePull, ExerciseBiomechanicsClassifier.classify(facePull), shoulders) >= 40);
        assertTrue(InjuryGuardrailEngine.jointFriendlyBonus(chestPress, ExerciseBiomechanicsClassifier.classify(chestPress), shoulders) >= 40);
    }

    @Test
    void kneesBlockHighShearSquatsAndRewardPosteriorChain() {
        Set<InjuryArea> knees = InjuryGuardrailEngine.parseFlags(List.of("joelho", "condromalacia"));
        Exercise hack = ex("sled hack squat", "upper legs", "quads", "sled machine");
        Exercise bulgarian = ex("dumbbell bulgarian split squat", "upper legs", "quads", "dumbbell");
        Exercise hipThrust = ex("barbell hip thrust", "upper legs", "glutes", "barbell");

        assertTrue(InjuryGuardrailEngine.isContraindicated(hack, ExerciseBiomechanicsClassifier.classify(hack), knees, false));
        assertTrue(InjuryGuardrailEngine.isContraindicated(bulgarian, ExerciseBiomechanicsClassifier.classify(bulgarian), knees, false));
        assertFalse(InjuryGuardrailEngine.isContraindicated(hipThrust, ExerciseBiomechanicsClassifier.classify(hipThrust), knees, false));
        assertTrue(InjuryGuardrailEngine.jointFriendlyBonus(hipThrust, ExerciseBiomechanicsClassifier.classify(hipThrust), knees) >= 40);
    }
}
