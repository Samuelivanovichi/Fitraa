package com.fitraa.domain.exercise;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class ExerciseSearchAliasEngineTest {

    private boolean matches(
            String query,
            String namePt,
            String nameEn,
            String bodyPart,
            String targetMuscle,
            String equipment
    ) {
        String doc = ExerciseSearchAliasEngine.buildSearchDocument(
                namePt, nameEn, bodyPart, targetMuscle, equipment
        );
        List<String> tokens = ExerciseSearchAliasEngine.tokenizeQuery(query);
        int score = ExerciseSearchAliasEngine.scoreMatch(
                doc,
                ExerciseSearchAliasEngine.normalize(namePt),
                tokens,
                ExerciseSearchAliasEngine.normalize(query)
        );
        return score > 0;
    }

    @Test
    void shouldMatchTricepsFrancesIgnoringAccentsAndHyphens() {
        String namePt = "Extensão de Tríceps Acima da Cabeça com Halteres";
        String nameEn = "dumbbell overhead triceps extension";

        assertThat(matches("triceps frances", namePt, nameEn, "upper arms", "triceps", "dumbbell")).isTrue();
        assertThat(matches("Tríceps-Francês", namePt, nameEn, "upper arms", "triceps", "dumbbell")).isTrue();
        assertThat(matches("triceps francesa halter", namePt, nameEn, "upper arms", "triceps", "dumbbell")).isTrue();
        assertThat(matches("frances com halteres", namePt, nameEn, "upper arms", "triceps", "dumbbell")).isTrue();
    }

    @Test
    void shouldMatchPopularAndRegionalBrazilianNamesAcrossAllMuscleGroups() {
        assertThat(matches("serrote", "Remada Unilateral com Halter", "dumbbell one arm bent-over row", "back", "lats", "dumbbell")).isTrue();
        assertThat(matches("voador", "Crucifixo na Máquina", "lever seated chest fly", "chest", "pectorals", "leverage machine")).isTrue();
        assertThat(matches("peck-deck", "Crucifixo na Máquina", "lever seated chest fly", "chest", "pectorals", "leverage machine")).isTrue();
        assertThat(matches("borboleta", "Crucifixo na Máquina", "lever seated chest fly", "chest", "pectorals", "leverage machine")).isTrue();
        assertThat(matches("puxador", "Puxada Frontal na Polia", "cable lat pulldown", "back", "lats", "cable")).isTrue();
        assertThat(matches("pulley frente", "Puxada Frontal na Polia", "cable lat pulldown", "back", "lats", "cable")).isTrue();
        assertThat(matches("quebra cranio", "Extensão de Tríceps Deitada com Barra W", "ez barbell lying triceps extension", "upper arms", "triceps", "ez barbell")).isTrue();
        assertThat(matches("testa", "Extensão de Tríceps Deitada com Barra W", "ez barbell lying triceps extension", "upper arms", "triceps", "ez barbell")).isTrue();
        assertThat(matches("burrinho", "Elevação de Panturrilha Burrinho", "donkey calf raise", "lower legs", "calves", "body weight")).isTrue();
        assertThat(matches("rdl", "Levantamento Terra Romeno com Barra", "barbell romanian deadlift", "upper legs", "hamstrings", "barbell")).isTrue();
        assertThat(matches("stiff", "Levantamento Terra Romeno com Barra", "barbell romanian deadlift", "upper legs", "hamstrings", "barbell")).isTrue();
        assertThat(matches("apoio", "Flexão de Braços", "push-up", "chest", "pectorals", "body weight")).isTrue();
        assertThat(matches("canivete", "Abdominal V-Up", "v-up", "waist", "abs", "body weight")).isTrue();
        assertThat(matches("cadeirinha", "Isometria na Parede", "wall sit", "upper legs", "quads", "body weight")).isTrue();
        assertThat(matches("banco scott", "Rosca Scott com Barra W", "ez barbell preacher curl", "upper arms", "biceps", "ez barbell")).isTrue();
        assertThat(matches("cavalinho", "Remada Cavalinho", "lever t-bar row", "back", "upper back", "leverage machine")).isTrue();
    }

    @Test
    void shouldIgnoreHyphensAndSpacesForCompoundQueries() {
        assertThat(matches("pull-over", "Pullover com Halter", "dumbbell pullover", "chest", "pectorals", "dumbbell")).isTrue();
        assertThat(matches("pullover", "Pull-Over com Halter", "dumbbell pull-over", "chest", "pectorals", "dumbbell")).isTrue();
        assertThat(matches("legpress", "Leg Press 45", "sled 45 leg press", "upper legs", "quads", "sled machine")).isTrue();
    }
}
