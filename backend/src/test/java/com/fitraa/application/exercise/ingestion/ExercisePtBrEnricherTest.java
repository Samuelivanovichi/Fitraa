package com.fitraa.application.exercise.ingestion;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitraa.infrastructure.ingestion.ExerciseDbSourceParser;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class ExercisePtBrEnricherTest {

    private final ExercisePtBrEnricher enricher = new ExercisePtBrEnricher();
    private final ExerciseDbSourceParser parser = new ExerciseDbSourceParser(new ObjectMapper());

    private static final Pattern ENGLISH_INSTRUCTION_LEAK = Pattern.compile(
            "\\b(stand with|lie flat|lie on|sit on|hold the|lower the|return to|starting position|shoulder width|slowly|inhale|exhale|dumbbell|dumbbells|barbell|your feet|your back|your knees|repeat for)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS
    );

    private static final Pattern ENGLISH_NAME_LEAK = Pattern.compile(
            "\\b(dumbbell|dumbbells|barbell|seated|standing|lying|kneeling|incline|decline|lever|sled|smith|cable|squat|lunge|deadlift|pulldown|pushdown|kickback|shrug|crunch|plank|bridge|thrust|calf|wrist|stretch|shoulder|chest|with|from|and|the|bent|over|single|one|arm|leg|raise|row|fly|curl|press|extension)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS
    );

    @Test
    void shouldEnrichKnownExerciseWithPure3LanguageFields() {
        ExerciseDbRecord record = new ExerciseDbRecord(
                "EIeI8Vf",
                "barbell bench press",
                null,
                "chest",
                "pectorals",
                List.of("triceps", "anterior deltoids"),
                "barbell",
                List.of("Step:1 Lie flat on a bench.", "Step:2 Lower the weight under control."),
                null,
                null,
                null,
                "https://static.exercisedb.dev/media/EIeI8Vf.gif"
        );

        EnrichedExerciseData enriched = enricher.enrich(record);

        // EN
        assertThat(enriched.nameEn()).isEqualTo("Barbell Bench Press");
        assertThat(enriched.explanationEn()).contains("Barbell Bench Press").contains("barbell").contains("pectoralis major");
        assertThat(enriched.purposeEn()).contains("pectoralis major").contains("triceps brachii");
        assertThat(enriched.instructionsEn()).containsExactly("Lie flat on a bench.", "Lower the weight under control.");

        // PT-BR (pure 4 steps, zero English)
        assertThat(enriched.namePt()).isEqualTo("Supino Reto com Barra");
        assertThat(enriched.explanationPt()).contains("Supino Reto com Barra").contains("barra").contains("peitoral");
        assertThat(enriched.purposePt()).contains("peitoral maior").contains("tríceps braquial");
        assertThat(enriched.instructionsPt()).hasSize(4);
        assertThat(enriched.instructionsPt()).allSatisfy(step ->
                assertThat(ENGLISH_INSTRUCTION_LEAK.matcher(step).find()).isFalse()
        );

        // ES (pure 4 steps, zero English)
        assertThat(enriched.nameEs()).isEqualTo("Press de Banca Plano con Barra");
        assertThat(enriched.explanationEs()).contains("Press de Banca Plano con Barra").contains("barra").contains("pectoral mayor");
        assertThat(enriched.purposeEs()).contains("pectoral mayor").contains("tríceps braquial");
        assertThat(enriched.instructionsEs()).hasSize(4);
        assertThat(enriched.instructionsEs()).allSatisfy(step ->
                assertThat(ENGLISH_INSTRUCTION_LEAK.matcher(step).find()).isFalse()
        );
    }

    @Test
    void shouldEnrichAll1324BundledExercisesIn3LanguagesWithZeroMixedLanguageLeaks() throws Exception {
        List<ExerciseDbRecord> allRecords = parser.readFromFile(Path.of("data/exercisedb-v1-catalog.json"));
        assertThat(allRecords).hasSize(1324);

        for (ExerciseDbRecord record : allRecords) {
            EnrichedExerciseData enriched = enricher.enrich(record);

            assertThat(enriched.nameEn()).as("nameEn for %s", record.externalId()).isNotBlank();
            assertThat(enriched.namePt()).as("namePt for %s", record.externalId()).isNotBlank();
            assertThat(enriched.nameEs()).as("nameEs for %s", record.externalId()).isNotBlank();

            assertThat(enriched.explanationPt()).isNotBlank();
            assertThat(enriched.explanationEn()).isNotBlank();
            assertThat(enriched.explanationEs()).isNotBlank();

            assertThat(enriched.purposePt()).isNotBlank();
            assertThat(enriched.purposeEn()).isNotBlank();
            assertThat(enriched.purposeEs()).isNotBlank();

            assertThat(enriched.instructionsEn()).isNotEmpty();
            assertThat(enriched.instructionsEn()).allSatisfy(step -> {
                assertThat(step).isNotBlank();
                assertThat(step.toLowerCase(Locale.ROOT)).doesNotStartWith("step:");
            });

            assertThat(enriched.instructionsPt()).hasSize(4);
            assertThat(enriched.instructionsPt()).allSatisfy(step -> {
                assertThat(step).isNotBlank();
                assertThat(ENGLISH_INSTRUCTION_LEAK.matcher(step).find())
                        .as("Mixed English leak in instructionsPt for %s: %s", record.nameEn(), step)
                        .isFalse();
            });

            assertThat(enriched.instructionsEs()).hasSize(4);
            assertThat(enriched.instructionsEs()).allSatisfy(step -> {
                assertThat(step).isNotBlank();
                assertThat(ENGLISH_INSTRUCTION_LEAK.matcher(step).find())
                        .as("Mixed English leak in instructionsEs for %s: %s", record.nameEn(), step)
                        .isFalse();
            });

            // Check no raw English equipment/posture words leak into PT-BR name (allowing universal PT-BR gym terms)
            String ptNormalized = enriched.namePt().toLowerCase(Locale.ROOT)
                    .replace("máquina smith", "")
                    .replace("no smith", "")
                    .replace("smith", "")
                    .replace("leg press", "")
                    .replace("pallof press", "")
                    .replace("pulldown", "")
                    .replace("face pull", "")
                    .replace("dead bug", "");
            assertThat(ENGLISH_NAME_LEAK.matcher(ptNormalized).find())
                    .as("English word leaked into namePt for '%s' -> '%s'", record.nameEn(), enriched.namePt())
                    .isFalse();

            // Strict V5 grammatical quality checks across all 1,324 PT-BR names
            String namePt = enriched.namePt();
            String namePtLower = namePt.toLowerCase(Locale.ROOT);
            assertThat(namePtLower)
                    .as("Never translate 'press' as 'pressão' for '%s' -> '%s'", record.nameEn(), namePt)
                    .doesNotContain("pressão")
                    .doesNotContain("invertida pegada")
                    .doesNotContain("invertido pegada")
                    .doesNotContain("ombro pegada")
                    .doesNotContain("unilateral mão")
                    .doesNotContain("(pegada)")
                    .doesNotContain("arm blaster")
                    .doesNotContain("medicine ball")
                    .doesNotContain("no sled")
                    .doesNotContain("throw down")
                    .doesNotContain("single response")
                    .doesNotContain("multiple response")
                    .doesNotContain("run release")
                    .doesNotContain("movimento de boliche");

            assertThat(namePtLower)
                    .as("Double preposition detected in namePt for '%s' -> '%s'", record.nameEn(), namePt)
                    .doesNotContainPattern("\\b(no na|na no|em no|em na|com para|com com|com no|com na|de no|de na|para no|para na|no no|na na|de de)\\b");
            assertThat(namePt)
                    .as("Must not start with inverted equipment prefix for '%s' -> '%s'", record.nameEn(), namePt)
                    .doesNotStartWith("Polia ")
                    .doesNotStartWith("Halteres ")
                    .doesNotStartWith("Halter ")
                    .doesNotStartWith("Cabo ")
                    .doesNotStartWith("Máquina ");
            if (namePt.startsWith("Barra ")) {
                assertThat(namePt)
                        .as("Only 'Barra Fixa' may start with 'Barra ' for '%s' -> '%s'", record.nameEn(), namePt)
                        .startsWith("Barra Fixa");
            }

            // Check no raw English equipment/posture words leak into ES name (allowing universal Spanish gym words 'press', 'curl', 'face pull', 'dead bug', 'arm blaster')
            String esNormalized = enriched.nameEs().toLowerCase(Locale.ROOT)
                    .replace("face pull", "")
                    .replace("dead bug", "")
                    .replace("arm blaster", "")
                    .replaceAll("\\b(press|curl)\\b", "");
            assertThat(ENGLISH_NAME_LEAK.matcher(esNormalized).find())
                    .as("English word leaked into nameEs for '%s' -> '%s'", record.nameEn(), enriched.nameEs())
                    .isFalse();
        }
    }

    @Test
    void shouldComposeNaturalGrammaticalNamesForUserReportedExamples() {
        assertThat(enricher.translateNameToPt("cable standing row (v-bar)", "back", "upper back"))
                .isEqualTo("Remada em Pé na Polia (Barra V)");
        assertThat(enricher.translateNameToPt("dumbbell decline hammer press", "chest", "pectorals"))
                .isEqualTo("Supino Declinado Pegada Martelo com Halteres");
        assertThat(enricher.translateNameToPt("alternate lateral pulldown", "back", "lats"))
                .isEqualTo("Puxada Frontal Alternada");

        // Also test dynamic (non-exact-match) composition grammar
        assertThat(enricher.translateNameToPt("cable incline fly (on stability ball)", "chest", "pectorals"))
                .isEqualTo("Crucifixo Inclinado na Polia (na Bola Suíça)");
        assertThat(enricher.translateNameToPt("dumbbell one arm bent over row", "back", "lats"))
                .isEqualTo("Remada Curvada Unilateral com Halter");
        assertThat(enricher.translateNameToPt("barbell decline close grip press", "chest", "pectorals"))
                .isEqualTo("Supino Declinado Pegada Fechada com Barra");
        assertThat(enricher.translateNameToPt("dumbbell seated overhead press", "shoulders", "delts"))
                .isEqualTo("Desenvolvimento Sentado com Halteres");

        // V5 hybrid and fixed naming cases
        assertThat(enricher.translateNameToPt("dumbbell biceps curl squat", "upper legs", "quads"))
                .isEqualTo("Agachamento com Rosca Bíceps com Halteres");
        assertThat(enricher.translateNameToPt("dumbbell lunge with bicep curl", "upper legs", "quads"))
                .isEqualTo("Avanço com Rosca Bíceps com Halteres");
        assertThat(enricher.translateNameToPt("dumbbell forward lunge triceps extension", "upper legs", "quads"))
                .isEqualTo("Avanço com Tríceps Francês com Halteres");
        assertThat(enricher.translateNameToPt("dumbbell step up single leg balance with bicep curl", "upper legs", "quads"))
                .isEqualTo("Subida no Banco com Rosca Bíceps com Halteres");
        assertThat(enricher.translateNameToPt("cable squatting curl", "upper arms", "biceps"))
                .isEqualTo("Rosca Bíceps Agachado na Polia");
        assertThat(enricher.translateNameToPt("l-pull-up", "back", "lats"))
                .isEqualTo("Barra Fixa em L");
        assertThat(enricher.translateNameToPt("pull up (neutral grip)", "back", "lats"))
                .isEqualTo("Barra Fixa (Pegada Neutra)");
        assertThat(enricher.translateNameToPt("smith front squat (clean grip)", "upper legs", "quads"))
                .isEqualTo("Agachamento Frontal no Smith (Pegada Clean)");
        assertThat(enricher.translateNameToPt("dumbbell step-up split squat", "upper legs", "quads"))
                .isEqualTo("Subida no Banco com Halteres (Step-Up)");
        assertThat(enricher.translateNameToPt("lever chest press", "chest", "pectorals"))
                .doesNotContain("Articulada");
    }

    @Test
    void shouldCorrectHybridExerciseAnatomyAndRegenerateExplanationsFromCorrectedMuscles() {
        ExerciseDbRecord curlSquat = new ExerciseDbRecord(
                "niXESDw",
                "dumbbell biceps curl squat",
                null,
                "upper arms",
                "biceps",
                List.of("forearms"),
                "dumbbell",
                List.of("Step:1 Squat and curl."),
                null,
                null,
                null,
                null
        );

        EnrichedExerciseData enriched = enricher.enrich(curlSquat);
        assertThat(enriched.bodyPart()).isEqualTo("upper legs");
        assertThat(enriched.targetMuscle()).isEqualTo("quads");
        assertThat(enriched.secondaryMuscles()).containsExactlyInAnyOrder("biceps", "glutes", "forearms");
        assertThat(enriched.namePt()).isEqualTo("Agachamento com Rosca Bíceps com Halteres");
        assertThat(enriched.explanationPt()).contains("quadríceps").contains("coxas e glúteos");
        assertThat(enriched.purposePt()).contains("quadríceps").contains("bíceps braquial");
        assertThat(enriched.explanationEn()).contains("quadriceps");

        ExerciseDbRecord squattingCurl = new ExerciseDbRecord(
                "3XFdb1Z",
                "cable squatting curl",
                null,
                "upper arms",
                "biceps",
                List.of("forearms"),
                "cable",
                List.of("Step:1 Hold squat and curl."),
                null,
                null,
                null,
                null
        );
        EnrichedExerciseData enrichedSquattingCurl = enricher.enrich(squattingCurl);
        assertThat(enrichedSquattingCurl.bodyPart()).isEqualTo("upper arms");
        assertThat(enrichedSquattingCurl.targetMuscle()).isEqualTo("biceps");
        assertThat(enrichedSquattingCurl.secondaryMuscles()).contains("quads", "glutes", "forearms");
    }

    @Test
    void shouldMapAll10BodyParts19TargetMusclesAnd28EquipmentsToPtBr() {
        List<String> expectedBodyParts = List.of(
                "back", "cardio", "chest", "lower arms", "lower legs",
                "neck", "shoulders", "upper arms", "upper legs", "waist"
        );
        List<String> expectedTargetMuscles = List.of(
                "abductors", "abs", "adductors", "biceps", "calves",
                "cardiovascular system", "delts", "forearms", "glutes", "hamstrings",
                "lats", "levator scapulae", "pectorals", "quads", "serratus anterior",
                "spine", "traps", "triceps", "upper back"
        );
        List<String> expectedEquipments = List.of(
                "assisted", "band", "barbell", "body weight", "bosu ball",
                "cable", "dumbbell", "elliptical machine", "ez barbell", "hammer",
                "kettlebell", "leverage machine", "medicine ball", "olympic barbell", "resistance band",
                "roller", "rope", "skierg machine", "sled machine", "smith machine",
                "stability ball", "stationary bike", "stepmill machine", "tire", "trap bar",
                "upper body ergometer", "weighted", "wheel roller"
        );

        assertThat(ExercisePtBrEnricher.bodyPartTranslations()).containsKeys(expectedBodyParts.toArray(String[]::new));
        assertThat(ExercisePtBrEnricher.muscleTranslations()).containsKeys(expectedTargetMuscles.toArray(String[]::new));
        assertThat(ExercisePtBrEnricher.equipmentTranslations()).containsKeys(expectedEquipments.toArray(String[]::new));
    }
}
