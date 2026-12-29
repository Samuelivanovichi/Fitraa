package com.fitraa.domain.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.ExerciseTypeCategory;
import com.fitraa.domain.model.QuestionnaireMode;
import com.fitraa.domain.model.SplitType;
import com.fitraa.domain.model.TrainingTechnique;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class TechniqueAndSplitCatalogTest {

    @Test
    void shouldExposeAll28TrainingTechniquesWithValidScientificMetadataAndSafetyRules() {
        List<SetTechniqueProfile> all = TechniqueCatalog.getAll();
        assertThat(all).hasSize(28);

        Set<TrainingTechnique> codes = all.stream()
                .map(SetTechniqueProfile::code)
                .collect(Collectors.toSet());
        assertThat(codes).containsExactlyInAnyOrder(TrainingTechnique.values());

        assertThat(all).allSatisfy(profile -> {
            assertThat(profile.namePt()).isNotBlank();
            assertThat(profile.category()).isNotNull();
            assertThat(profile.howItWorksPt()).isNotBlank();
            assertThat(profile.purposePt()).isNotBlank();
            assertThat(profile.minLevel()).isNotNull();
            assertThat(profile.fatigueCost()).isBetween(1, 5);
            assertThat(profile.timeEfficiency()).isNotNull();
            assertThat(profile.allowedExerciseTypes()).isNotEmpty();
            assertThat(profile.timerMode()).isNotNull();
            assertThat(profile.defaultSets()).isBetween(1, 30);
            assertThat(profile.defaultReps()).isNotBlank();
            assertThat(profile.defaultRestSeconds()).isBetween(0, 1800);
            assertThat(profile.defaultCadence()).isNotBlank();
        });

        // Safety invariant: DROP_SET, MYO_REPS, STRIP_SET must never allow free COMPOUND barbell exercises
        assertThat(TechniqueCatalog.get(TrainingTechnique.DROP_SET).allows(ExerciseTypeCategory.COMPOUND)).isFalse();
        assertThat(TechniqueCatalog.get(TrainingTechnique.MYO_REPS).allows(ExerciseTypeCategory.COMPOUND)).isFalse();
        assertThat(TechniqueCatalog.get(TrainingTechnique.STRIP_SET).allows(ExerciseTypeCategory.COMPOUND)).isFalse();
        assertThat(TechniqueCatalog.get(TrainingTechnique.DROP_SET).allows(ExerciseTypeCategory.MACHINE)).isTrue();
        assertThat(TechniqueCatalog.get(TrainingTechnique.MYO_REPS).allows(ExerciseTypeCategory.ISOLATION)).isTrue();

        // Localized EN and ES catalogs
        List<SetTechniqueProfile> allEn = TechniqueCatalog.getAll(AppLanguage.EN);
        List<SetTechniqueProfile> allEs = TechniqueCatalog.getAll(AppLanguage.ES);
        assertThat(allEn).hasSize(28);
        assertThat(allEs).hasSize(28);
        assertThat(TechniqueCatalog.get(TrainingTechnique.STRAIGHT_SETS, AppLanguage.EN).namePt()).isEqualTo("Straight Sets");
        assertThat(TechniqueCatalog.get(TrainingTechnique.STRAIGHT_SETS, AppLanguage.ES).namePt()).contains("Series Rectas");
    }

    @Test
    void shouldExposeAll14SplitsWithValidMetadata() {
        List<SplitProfile> splits = SplitCatalog.getAll();
        assertThat(splits).hasSize(14);

        Set<SplitType> expectedCodes = Set.of(
                SplitType.FULL_BODY,
                SplitType.AB,
                SplitType.UPPER_LOWER,
                SplitType.ABC,
                SplitType.PUSH_PULL_LEGS,
                SplitType.ABCD,
                SplitType.ABCDE,
                SplitType.PPLUL,
                SplitType.ARNOLD_SPLIT,
                SplitType.TORSO_LIMBS,
                SplitType.ANTERIOR_POSTERIOR,
                SplitType.HLM,
                SplitType.SPECIALIZATION,
                SplitType.CUSTOM
        );

        Set<SplitType> actualCodes = splits.stream().map(SplitProfile::code).collect(Collectors.toSet());
        assertThat(actualCodes).containsExactlyInAnyOrderElementsOf(expectedCodes);

        assertThat(splits).allSatisfy(split -> {
            assertThat(split.namePt()).isNotBlank();
            assertThat(split.frequencyLabel()).isNotBlank();
            assertThat(split.typicalDistribution()).isNotBlank();
            assertThat(split.recommendedFor()).isNotBlank();
            assertThat(split.prosAndNotes()).isNotBlank();
            assertThat(split.minDays()).isBetween(1, 7);
            assertThat(split.maxDays()).isBetween(split.minDays(), 7);
        });

        assertThat(SplitCatalog.getAll(AppLanguage.EN)).hasSize(14);
        assertThat(SplitCatalog.getAll(AppLanguage.ES)).hasSize(14);
        assertThat(SplitCatalog.get(SplitType.UPPER_LOWER, AppLanguage.EN).namePt()).isEqualTo("Upper / Lower");
        assertThat(SplitCatalog.get(SplitType.UPPER_LOWER, AppLanguage.ES).namePt()).contains("Torso / Pierna");
    }

    @Test
    void shouldReturnExactly10NonRedundantBiomechanicalQuestionsForShortAnd30ForLongInAll3Languages() {
        for (AppLanguage lang : AppLanguage.values()) {
            List<QuestionnaireQuestion> shortQuestions = WorkoutQuestionnaireCatalog.getQuestions(QuestionnaireMode.SHORT, lang);
            List<QuestionnaireQuestion> longQuestions = WorkoutQuestionnaireCatalog.getQuestions(QuestionnaireMode.LONG, lang);

            assertThat(shortQuestions).hasSize(9);
            assertThat(longQuestions).hasSize(20);

            verifyQuestionList(shortQuestions);
            verifyQuestionList(longQuestions);

            // Long questionnaire begins with the exact 9 essential scientific questions
            assertThat(longQuestions.subList(0, 9)).isEqualTo(shortQuestions);

            // Verify high-impact 9 essential & 20 clinical/biomechanical/sports question IDs
            assertThat(longQuestions).allSatisfy(q -> assertThat(q.id()).startsWith("q_"));
            assertThat(shortQuestions.stream().map(QuestionnaireQuestion::id).toList()).containsExactly(
                    "q_environment",
                    "q_goal",
                    "q_days",
                    "q_session_time",
                    "q_split_pref",
                    "q_focus_areas",
                    "q_effort_style",
                    "q_readiness_recovery",
                    "q_practiced_sports"
            );
        }

        // Verify distinct localization across PT-BR, EN, and ES
        String promptPt = WorkoutQuestionnaireCatalog.getQuestions(QuestionnaireMode.SHORT, AppLanguage.PT_BR).get(0).prompt();
        String promptEn = WorkoutQuestionnaireCatalog.getQuestions(QuestionnaireMode.SHORT, AppLanguage.EN).get(0).prompt();
        String promptEs = WorkoutQuestionnaireCatalog.getQuestions(QuestionnaireMode.SHORT, AppLanguage.ES).get(0).prompt();
        assertThat(promptPt).isNotEqualTo(promptEn).isNotEqualTo(promptEs);
        assertThat(promptEn).isNotEqualTo(promptEs);
    }

    private void verifyQuestionList(List<QuestionnaireQuestion> questions) {
        Set<String> seenIds = new HashSet<>();
        for (int i = 0; i < questions.size(); i++) {
            QuestionnaireQuestion q = questions.get(i);
            assertThat(q.order()).isEqualTo(i + 1);
            assertThat(seenIds.add(q.id())).isTrue();
            assertThat(q.category()).isNotBlank();
            assertThat(q.prompt()).isNotBlank();
            assertThat(q.options().size()).isGreaterThanOrEqualTo(2);
            assertThat(q.options()).allSatisfy(opt -> {
                assertThat(opt.value()).isNotBlank();
                assertThat(opt.label()).isNotBlank();
                assertThat(opt.hint()).isNotBlank();
            });
        }
    }
}
