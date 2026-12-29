package com.fitraa.domain.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.fitraa.domain.engine.SportsPerformanceCatalog.SportProfile;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.QuestionnaireMode;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class SportsPerformanceCatalogTest {

    private static Exercise exercise(String extId, String nameEn, String namePt, String bodyPart, String target, String equipment) {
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
    void catalogContainsAll12MajorBrazilianSportsWithDemandsAndMobility() {
        List<SportProfile> all = SportsPerformanceCatalog.getAll();
        assertThat(all).hasSize(12);
        assertThat(all).extracting(SportProfile::code).containsExactlyInAnyOrder(
                "FUTEBOL", "FUTSAL", "VOLEI", "BASQUETE", "CORRIDA",
                "LUTAS_JIU_JITSU", "NATACAO", "CICLISMO", "TENIS_BEACH_TENNIS",
                "HANDEBOL", "FUTEVOLEI_AREIA", "SKATE_SURFE"
        );
        for (SportProfile sp : all) {
            assertThat(sp.physicalDemandsPt()).isNotEmpty();
            assertThat(sp.protectiveMuscleBuckets()).isNotEmpty();
            assertThat(sp.preferredMobilityExternalIds()).isNotEmpty();
            assertThat(sp.manualBuilderTipPt()).isNotBlank();
        }
    }

    @Test
    void scoresSportTransferExercisesAndMobilityAccurately() {
        List<SportProfile> volei = SportsPerformanceCatalog.parseSports(List.of("VOLEI"));
        List<SportProfile> futebol = SportsPerformanceCatalog.parseSports(List.of("FUTEBOL"));

        Exercise bulgarian = exercise("ex-1", "dumbbell bulgarian split squat", "Agachamento Búlgaro", "upper legs", "quads", "dumbbell");
        Exercise jumpSquat = exercise("ex-2", "barbell jump squat", "Agachamento com Salto", "upper legs", "quads", "barbell");
        Exercise copenhagen = exercise("mob-copenhagen-adductor", "copenhagen adductor plank", "Prancha Copenhagen", "upper legs", "adductors", "body weight");
        Exercise ankleWall = exercise("mob-ankle-wall", "wall knee-to-wall ankle dorsiflexion mobility", "Mobilidade de Tornozelo na Parede", "lower legs", "calves", "body weight");

        int voleiJumpScore = SportsPerformanceCatalog.scoreExerciseForSports(
                jumpSquat, volei, SportsPerformanceCatalog.FOCUS_PERFORMANCE_EXPLOSION);
        assertThat(voleiJumpScore).isGreaterThanOrEqualTo(20);

        int futebolScore = SportsPerformanceCatalog.scoreExerciseForSports(
                bulgarian, futebol, SportsPerformanceCatalog.FOCUS_INJURY_PREVENTION);
        assertThat(futebolScore).isGreaterThan(0);

        int futebolMob = SportsPerformanceCatalog.scoreMobilityForSports(copenhagen, futebol, true, false);
        assertThat(futebolMob).isGreaterThanOrEqualTo(32);

        int voleiAnkle = SportsPerformanceCatalog.scoreMobilityForSports(ankleWall, volei, true, false);
        assertThat(voleiAnkle).isGreaterThanOrEqualTo(32);
    }

    @Test
    void questionnaireIncludesSportsInForm1AndSportFocusInForm2() {
        List<QuestionnaireQuestion> shortForm = WorkoutQuestionnaireCatalog.getQuestions(QuestionnaireMode.SHORT, AppLanguage.PT_BR);
        List<QuestionnaireQuestion> longForm = WorkoutQuestionnaireCatalog.getQuestions(QuestionnaireMode.LONG, AppLanguage.PT_BR);

        assertThat(shortForm).extracting(QuestionnaireQuestion::id).contains("q_practiced_sports");
        assertThat(longForm).extracting(QuestionnaireQuestion::id).contains("q_practiced_sports", "q_sport_focus");
    }
}
