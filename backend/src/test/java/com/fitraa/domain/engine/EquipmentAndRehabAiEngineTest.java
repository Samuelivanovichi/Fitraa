package com.fitraa.domain.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitraa.domain.engine.AdaptiveRoutineIntelligenceEngine.CoachAnswer;
import com.fitraa.domain.engine.HomeCalisthenicsEngine.HomeSwapPreview;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.EquipmentAccess;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.FitnessLevel;
import com.fitraa.domain.model.QuestionnaireMode;
import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.Sex;
import com.fitraa.domain.model.TrainingGoal;
import com.fitraa.domain.model.TrainingTechnique;
import com.fitraa.domain.model.User;
import com.fitraa.domain.model.WorkoutItem;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class EquipmentAndRehabAiEngineTest {

    private static List<Exercise> realCatalog;
    private static Map<UUID, Exercise> catalogById;
    private final LocalWorkoutEngine engine = new LocalWorkoutEngine();

    @BeforeAll
    static void loadRealCatalog() throws Exception {
        Path path = Path.of("data/exercisedb-v1-catalog.json");
        if (!Files.exists(path)) {
            path = Path.of("backend/data/exercisedb-v1-catalog.json");
        }
        ObjectMapper mapper = new ObjectMapper();
        JsonNode root = mapper.readTree(Files.readString(path));
        Instant now = Instant.now();
        List<Exercise> loaded = new ArrayList<>();
        for (JsonNode n : root) {
            String extId = n.path("exerciseId").asText();
            String name = n.path("name").asText();
            String bodyPart = n.path("bodyParts").isArray() && !n.path("bodyParts").isEmpty()
                    ? n.path("bodyParts").get(0).asText() : "general";
            String target = n.path("targetMuscles").isArray() && !n.path("targetMuscles").isEmpty()
                    ? n.path("targetMuscles").get(0).asText() : "general";
            String eq = n.path("equipments").isArray() && !n.path("equipments").isEmpty()
                    ? n.path("equipments").get(0).asText() : "body weight";
            List<String> sec = new ArrayList<>();
            if (n.path("secondaryMuscles").isArray()) {
                for (JsonNode s : n.path("secondaryMuscles")) {
                    sec.add(s.asText());
                }
            }
            loaded.add(new Exercise(
                    UUID.nameUUIDFromBytes(extId.getBytes()),
                    extId,
                    name,
                    name,
                    name,
                    bodyPart,
                    target,
                    sec,
                    eq,
                    List.of("Execute com técnica"),
                    List.of("Execute with form"),
                    List.of("Ejecuta con técnica"),
                    "Explicação", "Explanation", "Explicación",
                    "Objetivo", "Purpose", "Propósito",
                    "media/" + extId + ".gif",
                    "image/gif",
                    n.path("gifUrl").asText(),
                    now,
                    now
            ));
        }
        realCatalog = List.copyOf(loaded);
        catalogById = realCatalog.stream().collect(Collectors.toMap(Exercise::getId, Function.identity()));
        assertThat(realCatalog).hasSizeGreaterThan(1000);
    }

    @Test
    void shouldProvideTwoScientificZeroRedundancyQuestionnaires() {
        List<QuestionnaireQuestion> shortForm = WorkoutQuestionnaireCatalog.getQuestions(QuestionnaireMode.SHORT, AppLanguage.PT_BR);
        List<QuestionnaireQuestion> longForm = WorkoutQuestionnaireCatalog.getQuestions(QuestionnaireMode.LONG, AppLanguage.PT_BR);

        assertThat(shortForm).hasSize(9);
        assertThat(longForm).hasSize(20);
        assertThat(longForm.stream().map(QuestionnaireQuestion::id).distinct().count()).isEqualTo(20);
        assertThat(shortForm).allSatisfy(q -> {
            assertThat(q.scientificBasis()).isNotBlank();
            assertThat(q.options()).isNotEmpty();
        });
        assertThat(longForm.stream().filter(QuestionnaireQuestion::multiSelect).map(QuestionnaireQuestion::id))
                .containsExactlyInAnyOrder("q_focus_areas", "q_practiced_sports", "q_parq_health", "q_mobility_restrictions", "q_weak_links");
    }

    @Test
    void shouldStrictlyExcludeMissingGymEquipmentWhenGeneratingRoutine() {
        List<String> missingGym = List.of(
                "leg_press", "hack_squat", "peck_deck", "smith_machine", "lat_pulldown", "preacher_bench"
        );
        BiometricProfileInput profile = new BiometricProfileInput(
                new BigDecimal("78"), new BigDecimal("176"), 28, Sex.MALE,
                FitnessLevel.INTERMEDIATE, 60, 4, true,
                TrainingGoal.HYPERTROPHY, 18, EquipmentAccess.FULL_GYM,
                new BigDecimal("7.5"), null, null, null,
                List.of(), List.of(), null,
                QuestionnaireMode.SHORT,
                Map.of("q_environment", "GYM", "q_days", "4", "q_goal", "HYPERTROPHY"),
                missingGym,
                List.of()
        );

        GeneratedWorkoutPlan plan = engine.generate(profile, realCatalog, AppLanguage.PT_BR, Map.of());
        List<Exercise> chosen = plan.days().stream()
                .filter(d -> !d.restDay())
                .flatMap(d -> d.items().stream())
                .map(it -> catalogById.get(it.exerciseId()))
                .toList();

        assertThat(chosen).isNotEmpty();
        assertThat(chosen).allSatisfy(ex ->
                assertThat(EquipmentCatalog.isAllowedInGym(ex, missingGym))
                        .as("Exercise '%s' [%s] should not require missing gym equipment", ex.getNameEn(), ex.getEquipment())
                        .isTrue()
        );
        assertThat(plan.rationale()).contains("6 aparelho(s) indisponível(is)");
    }

    @Test
    void shouldBuildHomeRoutineAndHomeSwapUsingConfiguredHomeEquipment() {
        List<String> homeGear = List.of("home_dumbbells", "home_resistance_bands", "home_pullup_bar", "home_bench");
        BiometricProfileInput profile = new BiometricProfileInput(
                new BigDecimal("74"), new BigDecimal("175"), 30, Sex.MALE,
                FitnessLevel.INTERMEDIATE, 55, 4, true,
                TrainingGoal.HYPERTROPHY, 12, EquipmentAccess.FULL_GYM,
                new BigDecimal("7.5"), null, null, null,
                List.of(), List.of(), null,
                QuestionnaireMode.SHORT,
                Map.of("q_environment", "HOME", "q_days", "4", "q_goal", "HYPERTROPHY"),
                List.of(),
                homeGear
        );

        GeneratedWorkoutPlan plan = engine.generate(profile, realCatalog, AppLanguage.PT_BR, Map.of());
        List<Exercise> chosen = plan.days().stream()
                .filter(d -> !d.restDay())
                .flatMap(d -> d.items().stream())
                .map(it -> catalogById.get(it.exerciseId()))
                .toList();

        assertThat(chosen).isNotEmpty();
        assertThat(chosen).allSatisfy(ex ->
                assertThat(EquipmentCatalog.isAllowedAtHome(ex, homeGear))
                        .as("Home routine exercise '%s' [%s] must be valid for user's home gear", ex.getNameEn(), ex.getEquipment())
                        .isTrue()
        );
        assertThat(chosen.stream().anyMatch(e -> "dumbbell".equalsIgnoreCase(e.getEquipment())
                || "band".equalsIgnoreCase(e.getEquipment())
                || e.getNameEn().toLowerCase(Locale.ROOT).contains("pull-up")))
                .as("Home routine should actively utilize user's dumbbells/bands/pull-up bar")
                .isTrue();

        // Also test HomeCalisthenicsEngine swap with configured home equipment
        Exercise latPulldown = realCatalog.stream()
                .filter(e -> e.getNameEn().toLowerCase(Locale.ROOT).contains("lat pulldown"))
                .findFirst().orElseThrow();
        Exercise legPress = realCatalog.stream()
                .filter(e -> e.getNameEn().toLowerCase(Locale.ROOT).contains("leg press"))
                .findFirst().orElseThrow();
        Instant now = Instant.now();
        List<WorkoutItem> gymItems = List.of(
                new WorkoutItem(UUID.randomUUID(), UUID.randomUUID(), latPulldown.getId(), 0, SetMode.STANDARD,
                        TrainingTechnique.STRAIGHT_SETS, null, null, 3, "8-12", 45, 90, null, null, null, null, now, now),
                new WorkoutItem(UUID.randomUUID(), UUID.randomUUID(), legPress.getId(), 1, SetMode.STANDARD,
                        TrainingTechnique.STRAIGHT_SETS, null, null, 3, "10-12", 45, 90, null, null, null, null, now, now)
        );
        HomeSwapPreview swap = HomeCalisthenicsEngine.buildHomeSwap(
                "Costas e Pernas", gymItems, catalogById, realCatalog, AppLanguage.PT_BR, List.of(), homeGear
        );
        assertThat(swap.swaps()).hasSize(2);
        assertThat(swap.swaps()).allSatisfy(sw -> {
            Exercise swapped = catalogById.get(sw.homeExerciseId());
            assertThat(EquipmentCatalog.isAllowedAtHome(swapped, homeGear)).isTrue();
        });
        assertThat(swap.howItWorks()).contains("Configurar Casa");
    }

    @Test
    void shouldInjectPhysiotherapyMobilityAndProtectiveTrainingForAnkleAndKneeInjuries() {
        // 1) Ankle injury: should inject ankle/calf mobility warmup + avoid jumps/impact + include calf/glute protection
        BiometricProfileInput ankleProfile = new BiometricProfileInput(
                new BigDecimal("76"), new BigDecimal("177"), 29, Sex.MALE,
                FitnessLevel.INTERMEDIATE, 60, 4, true,
                TrainingGoal.HYPERTROPHY, 12, EquipmentAccess.FULL_GYM,
                new BigDecimal("7.5"), null, null, null,
                List.of("tornozelo_entorse"), List.of(), null,
                QuestionnaireMode.SHORT,
                Map.of("q_environment", "GYM", "q_days", "4", "q_split_pref", "UPPER_LOWER"),
                List.of(), List.of()
        );
        GeneratedWorkoutPlan anklePlan = engine.generate(ankleProfile, realCatalog, AppLanguage.PT_BR, Map.of());
        List<GeneratedDay> ankleLowerDays = anklePlan.days().stream()
                .filter(d -> !d.restDay() && (d.name().toLowerCase(Locale.ROOT).contains("lower")
                        || d.name().toLowerCase(Locale.ROOT).contains("inferior")
                        || d.name().toLowerCase(Locale.ROOT).contains("perna")))
                .toList();
        assertThat(ankleLowerDays).isNotEmpty();
        boolean hasAnkleWarmup = ankleLowerDays.stream()
                .flatMap(d -> d.items().stream().limit(2))
                .map(it -> catalogById.get(it.exerciseId()).getNameEn().toLowerCase(Locale.ROOT))
                .anyMatch(n -> n.contains("ankle") || n.contains("calf") || n.contains("peroneal") || n.contains("tibial"));
        assertThat(hasAnkleWarmup).as("Lower day with ankle injury must start with ankle/calf mobility warm-up").isTrue();
        assertThat(anklePlan.rationale()).contains("Tornozelo/Pé");

        // 2) Knee injury (condromalácia): should emphasize protective glutes, hamstrings & calves + avoid deep barbell squats/lunges
        BiometricProfileInput kneeProfile = new BiometricProfileInput(
                new BigDecimal("68"), new BigDecimal("167"), 31, Sex.FEMALE,
                FitnessLevel.INTERMEDIATE, 60, 4, true,
                TrainingGoal.HYPERTROPHY, 12, EquipmentAccess.FULL_GYM,
                new BigDecimal("7.5"), null, null, null,
                List.of("joelho_condromalacia"), List.of(), null,
                QuestionnaireMode.SHORT,
                Map.of("q_environment", "GYM", "q_days", "4", "q_split_pref", "UPPER_LOWER"),
                List.of(), List.of()
        );
        GeneratedWorkoutPlan kneePlan = engine.generate(kneeProfile, realCatalog, AppLanguage.PT_BR, Map.of());
        List<Exercise> kneeExercises = kneePlan.days().stream()
                .filter(d -> !d.restDay())
                .flatMap(d -> d.items().stream())
                .map(it -> catalogById.get(it.exerciseId()))
                .toList();
        assertThat(kneeExercises).noneMatch(e -> {
            String n = e.getNameEn().toLowerCase(Locale.ROOT);
            return n.contains("jump") || n.contains("sissy squat") || n.contains("bulgarian") || n.contains("pistol");
        });
        Set<String> kneeTargets = kneeExercises.stream()
                .map(e -> e.getTargetMuscle().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        assertThat(kneeTargets).contains("glutes", "hamstrings", "calves");
        assertThat(kneePlan.rationale()).contains("Joelho");
    }

    @Test
    void shouldAnswerClinicalPhysiotherapyAndEquipmentCoachQuestions() {
        User user = User.registerNew("atleta@fitraa.app", "hash", "Samuel", Instant.now());
        user.updateEquipmentConfiguration(List.of("hack_squat", "peck_deck"), List.of("home_dumbbells", "home_resistance_bands"), Instant.now());

        CoachAnswer kneeAnswer = AdaptiveRoutineIntelligenceEngine.answerCoachQuestion(
                "Tenho condromalácia no joelho, quais músculos fortalecer?", user, null, null, AppLanguage.PT_BR
        );
        assertThat(kneeAnswer.topic()).isEqualTo("REHAB_KNEE");
        assertThat(kneeAnswer.answer().toLowerCase(Locale.ROOT)).contains("glúteo", "posterior", "panturrilha");

        CoachAnswer ankleAnswer = AdaptiveRoutineIntelligenceEngine.answerCoachQuestion(
                "Sofri entorse no tornozelo, como treinar?", user, null, null, AppLanguage.PT_BR
        );
        assertThat(ankleAnswer.topic()).isEqualTo("REHAB_ANKLE");
        assertThat(ankleAnswer.answer().toLowerCase(Locale.ROOT)).contains("dorsiflexão", "sóleo");

        CoachAnswer equipAnswer = AdaptiveRoutineIntelligenceEngine.answerCoachQuestion(
                "Minha academia não tem alguns aparelhos e treino em casa com halteres", user, null, null, AppLanguage.PT_BR
        );
        assertThat(equipAnswer.topic()).isEqualTo("EQUIPMENT_STRATEGY");
        assertThat(equipAnswer.answer()).contains("2 aparelho(s) ausente(s)");
    }

    @Test
    void shouldProduceBiomechanicsAccurateCaptionsAndNeverAssignWeightToPlankOrWarmup() {
        BiometricProfileInput profile = new BiometricProfileInput(
                new BigDecimal("72"), new BigDecimal("178"), 24, Sex.MALE,
                FitnessLevel.INTERMEDIATE, 60, 4, true,
                TrainingGoal.HYPERTROPHY, 18, EquipmentAccess.FULL_GYM,
                new BigDecimal("7.5"), null, null, null,
                List.of("tornozelo_entorse"), List.of("glutes"), null,
                QuestionnaireMode.LONG,
                Map.of(
                        "q_environment", "GYM",
                        "q_days", "4",
                        "q_split_pref", "UPPER_LOWER",
                        "q_effort_style", "CONTROLLED_TEMPO",
                        "q_warmup_protocol", "FULL_RAMP_REHAB"
                ),
                List.of(), List.of()
        );
        GeneratedWorkoutPlan plan = engine.generate(profile, realCatalog, AppLanguage.PT_BR, Map.of());
        List<GeneratedItem> allGenerated = plan.days().stream()
                .filter(d -> !d.restDay())
                .flatMap(d -> d.items().stream())
                .toList();

        // 1) Abduction / adduction / fly / leg curl / row exercises MUST NEVER say "na descida"
        for (GeneratedItem it : allGenerated) {
            Exercise ex = catalogById.get(it.exerciseId());
            String nameLow = ex.getNameEn().toLowerCase(Locale.ROOT);
            String notesLow = it.notes() == null ? "" : it.notes().toLowerCase(Locale.ROOT);
            if (nameLow.contains("abduct") || nameLow.contains("adduct") || nameLow.contains("leg curl")
                    || nameLow.contains("row") || nameLow.contains("pulldown") || nameLow.contains("fly")) {
                assertThat(notesLow)
                        .as("Exercise '%s' must not use 'descida' in cadence/execution note: %s", ex.getNameEn(), it.notes())
                        .doesNotContain("na descida");
            }
            // 2) Warmup calf/ankle exercises must mention tornozelos e panturrilhas, not quadril e coluna
            if (notesLow.startsWith("aquecimento") && (nameLow.contains("calf") || nameLow.contains("ankle"))) {
                assertThat(notesLow).contains("tornozelos e panturrilhas");
                assertThat(notesLow).doesNotContain("quadril e coluna");
            }
            // 3) Plank / stretch / warmup exercises must have null targetWeight
            if (notesLow.startsWith("aquecimento") || nameLow.contains("plank") || nameLow.contains("stretch")) {
                assertThat(it.targetWeight())
                        .as("Warmup/bodyweight exercise '%s' must not get a kg targetWeight", ex.getNameEn())
                        .isNull();
            }
        }

        // 4) ProgressionCoachEngine must NEVER fabricate a kg load for plank/bodyweight timed drills
        Exercise plank = realCatalog.stream()
                .filter(e -> e.getNameEn().toLowerCase(Locale.ROOT).contains("plank")
                        && "body weight".equalsIgnoreCase(e.getEquipment()))
                .findFirst().orElseThrow();
        User u = User.registerNew("test@fitraa.app", "hash", "Test", Instant.now());
        var rec = ProgressionCoachEngine.analyzeExercise(
                u, plank, List.of(), Map.of(), "30s", null, java.time.LocalDate.now(), AppLanguage.PT_BR
        );
        assertThat(rec.recommendedWeight()).isNull();
    }
}
