package com.fitraa.domain.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.fitraa.domain.engine.ProgressionCoachEngine.CoachAction;
import com.fitraa.domain.engine.ProgressionCoachEngine.ExerciseCoachRecommendation;
import com.fitraa.domain.engine.ProgressionCoachEngine.InstantFeedbackType;
import com.fitraa.domain.engine.ProgressionCoachEngine.InstantSetFeedback;
import com.fitraa.domain.engine.ProgressionCoachEngine.SystemicCoachOverview;
import com.fitraa.domain.engine.ProgressionCoachEngine.SystemicReadiness;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.FitnessLevel;
import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.Sex;
import com.fitraa.domain.model.TrainingGoal;
import com.fitraa.domain.model.TrainingLog;
import com.fitraa.domain.model.TrainingLogStatus;
import com.fitraa.domain.model.TrainingTechnique;
import com.fitraa.domain.model.User;
import com.fitraa.domain.model.WeightUnit;
import com.fitraa.domain.model.WorkoutSetLog;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProgressionCoachEngineTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 17);

    @Test
    void shouldRecommendIncreasingLoadAfterMasteringRepCeilingInConsecutiveSessions() {
        User user = sampleUser();
        Exercise bench = sampleBenchPress();
        Map<UUID, LocalDate> dates = new HashMap<>();
        List<WorkoutSetLog> history = new ArrayList<>();

        addSession(history, dates, bench.getId(), TODAY.minusDays(7), "60.0", new int[]{12, 12, 12}, true, 8);
        addSession(history, dates, bench.getId(), TODAY.minusDays(2), "60.0", new int[]{12, 12, 12}, true, 8);

        ExerciseCoachRecommendation rec = ProgressionCoachEngine.analyzeExercise(
                user, bench, history, dates, "8-12", new BigDecimal("60"), TODAY, AppLanguage.PT_BR
        );

        assertThat(rec.action()).isEqualTo(CoachAction.INCREASE_LOAD);
        assertThat(rec.recommendedWeight()).isEqualByComparingTo("62.5");
        assertThat(rec.deltaWeight()).isEqualByComparingTo("2.5");
        assertThat(rec.consecutiveCeilingSessions()).isEqualTo(2);
    }

    @Test
    void shouldRecommendReducingLoadWhenHypertrophySetsEndAt3Reps() {
        User user = sampleUser();
        Exercise bench = sampleBenchPress();
        Map<UUID, LocalDate> dates = new HashMap<>();
        List<WorkoutSetLog> history = new ArrayList<>();

        addSession(history, dates, bench.getId(), TODAY.minusDays(2), "80.0", new int[]{3, 3, 3}, false, 10);

        ExerciseCoachRecommendation rec = ProgressionCoachEngine.analyzeExercise(
                user, bench, history, dates, "8-12", new BigDecimal("80"), TODAY, AppLanguage.PT_BR
        );

        assertThat(rec.action()).isEqualTo(CoachAction.REDUCE_LOAD_TOO_HEAVY);
        assertThat(rec.recommendedWeight()).isLessThan(new BigDecimal("80.0"));
        assertThat(rec.recommendedWeight()).isEqualByComparingTo("67.5");
        assertThat(rec.rationale()).contains("8-12");
    }

    @Test
    void shouldRecommendRampUpAfterThreeWeeksWithoutPerformingExercise() {
        User user = sampleUser();
        Exercise bench = sampleBenchPress();
        Map<UUID, LocalDate> dates = new HashMap<>();
        List<WorkoutSetLog> history = new ArrayList<>();

        addSession(history, dates, bench.getId(), TODAY.minusDays(24), "70.0", new int[]{10, 10, 10}, true, 8);

        ExerciseCoachRecommendation rec = ProgressionCoachEngine.analyzeExercise(
                user, bench, history, dates, "8-12", new BigDecimal("70"), TODAY, AppLanguage.PT_BR
        );

        assertThat(rec.action()).isEqualTo(CoachAction.RAMP_UP_RETURN);
        assertThat(rec.daysSinceLastSession()).isEqualTo(24);
        assertThat(rec.recommendedWeight()).isLessThan(new BigDecimal("70.0"));
    }

    @Test
    void shouldDetectDeloadFatigueOnConsecutiveE1RmRegression() {
        User user = sampleUser();
        Exercise bench = sampleBenchPress();
        Map<UUID, LocalDate> dates = new HashMap<>();
        List<WorkoutSetLog> history = new ArrayList<>();

        addSession(history, dates, bench.getId(), TODAY.minusDays(10), "70.0", new int[]{12, 11, 11}, true, 8);
        addSession(history, dates, bench.getId(), TODAY.minusDays(6), "70.0", new int[]{10, 9, 9}, true, 9);
        addSession(history, dates, bench.getId(), TODAY.minusDays(2), "70.0", new int[]{8, 8, 7}, true, 10);

        ExerciseCoachRecommendation rec = ProgressionCoachEngine.analyzeExercise(
                user, bench, history, dates, "8-12", new BigDecimal("70"), TODAY, AppLanguage.PT_BR
        );

        assertThat(rec.action()).isEqualTo(CoachAction.DELOAD_FATIGUE);
        assertThat(rec.recommendedWeight()).isLessThan(new BigDecimal("70.0"));
    }

    @Test
    void shouldDetectPlateauAfterFourFlatSessions() {
        User user = sampleUser();
        Exercise bench = sampleBenchPress();
        Map<UUID, LocalDate> dates = new HashMap<>();
        List<WorkoutSetLog> history = new ArrayList<>();

        addSession(history, dates, bench.getId(), TODAY.minusDays(16), "60.0", new int[]{9, 9, 9}, true, 8);
        addSession(history, dates, bench.getId(), TODAY.minusDays(12), "60.0", new int[]{9, 9, 9}, true, 8);
        addSession(history, dates, bench.getId(), TODAY.minusDays(7), "60.0", new int[]{9, 9, 9}, true, 8);
        addSession(history, dates, bench.getId(), TODAY.minusDays(2), "60.0", new int[]{9, 9, 9}, true, 8);

        ExerciseCoachRecommendation rec = ProgressionCoachEngine.analyzeExercise(
                user, bench, history, dates, "8-12", new BigDecimal("60"), TODAY, AppLanguage.PT_BR
        );

        assertThat(rec.action()).isEqualTo(CoachAction.PLATEAU_BREAK);
        assertThat(rec.recommendedWeight()).isGreaterThan(new BigDecimal("60.0"));
    }

    @Test
    void shouldProvideInstantPostSetFeedbackForTooHeavyAndNewPr() {
        User user = sampleUser();
        Exercise bench = sampleBenchPress();
        UUID logId = UUID.randomUUID();

        WorkoutSetLog tooHeavySet = WorkoutSetLog.record(
                logId, null, bench.getId(), 1, SetMode.STANDARD, TrainingTechnique.STRAIGHT_SETS,
                3, new BigDecimal("80.0"), 20, 90, null, null, false, 10, null, Instant.now()
        );
        InstantSetFeedback heavyFeedback = ProgressionCoachEngine.evaluateSetInRealTime(
                user, bench, tooHeavySet, List.of(), new BigDecimal("75.0"), new BigDecimal("95.0"),
                "8-12", AppLanguage.PT_BR
        );
        assertThat(heavyFeedback).isNotNull();
        assertThat(heavyFeedback.type()).isEqualTo(InstantFeedbackType.REDUCE_LOAD_NOW);
        assertThat(heavyFeedback.suggestedNextWeight()).isLessThan(new BigDecimal("80.0"));

        WorkoutSetLog prSet = WorkoutSetLog.record(
                logId, null, bench.getId(), 1, SetMode.STANDARD, TrainingTechnique.STRAIGHT_SETS,
                10, new BigDecimal("72.5"), 35, 90, null, null, true, 8, null, Instant.now()
        );
        InstantSetFeedback prFeedback = ProgressionCoachEngine.evaluateSetInRealTime(
                user, bench, prSet, List.of(), new BigDecimal("70.0"), new BigDecimal("92.0"),
                "8-12", AppLanguage.PT_BR
        );
        assertThat(prFeedback).isNotNull();
        assertThat(prFeedback.type()).isEqualTo(InstantFeedbackType.NEW_PR);
    }

    @Test
    void shouldRecommendSystemicDeloadWhenMultipleLiftsShowFatigue() {
        User user = sampleUser();
        Exercise bench = sampleBenchPress();
        List<TrainingLog> logs = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            logs.add(TrainingLog.createScheduled(
                    user.getId(), null, null, TODAY.minusDays(i * 2L + 1), TrainingLogStatus.COMPLETED, Instant.now()
            ));
        }

        ExerciseCoachRecommendation d1 = new ExerciseCoachRecommendation(
                UUID.randomUUID(), "Supino Reto", CoachAction.DELOAD_FATIGUE, ProgressionCoachEngine.CoachSeverity.ALERT,
                new BigDecimal("70"), new BigDecimal("62.5"), new BigDecimal("-7.5"), "kg", "8-12",
                new BigDecimal("7.5"), new BigDecimal("9.5"), 4, 0, 2, "Deload", "h", "r", "n"
        );
        ExerciseCoachRecommendation d2 = new ExerciseCoachRecommendation(
                UUID.randomUUID(), "Agachamento", CoachAction.DELOAD_FATIGUE, ProgressionCoachEngine.CoachSeverity.ALERT,
                new BigDecimal("100"), new BigDecimal("90"), new BigDecimal("-10"), "kg", "8-12",
                new BigDecimal("7.0"), new BigDecimal("9.5"), 4, 0, 2, "Deload", "h", "r", "n"
        );

        List<WorkoutSetLog> sets = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            sets.add(WorkoutSetLog.record(
                    logs.get(0).getId(), null, bench.getId(), i + 1, SetMode.STANDARD, TrainingTechnique.STRAIGHT_SETS,
                    7, new BigDecimal("70"), 30, 90, null, null, false, 10, null, Instant.now()
            ));
        }

        SystemicCoachOverview overview = ProgressionCoachEngine.analyzeSystemicReadiness(
                logs, sets, List.of(d1, d2), TODAY, AppLanguage.PT_BR
        );

        assertThat(overview.readiness()).isEqualTo(SystemicReadiness.DELOAD_RECOMMENDED);
        assertThat(overview.exercisesDeloadCount()).isEqualTo(2);
    }

    private static void addSession(
            List<WorkoutSetLog> target,
            Map<UUID, LocalDate> dateMap,
            UUID exerciseId,
            LocalDate date,
            String weight,
            int[] reps,
            boolean completedToEnd,
            int rpe
    ) {
        UUID logId = UUID.randomUUID();
        dateMap.put(logId, date);
        for (int i = 0; i < reps.length; i++) {
            target.add(WorkoutSetLog.record(
                    logId, null, exerciseId, i + 1, SetMode.STANDARD, TrainingTechnique.STRAIGHT_SETS,
                    reps[i], new BigDecimal(weight), 35, 90, null, null, completedToEnd, rpe, null, Instant.now()
            ));
        }
    }

    private static User sampleUser() {
        User u = User.registerNew("coach@fitraa.test", "hash", "Atleta Teste", Instant.now());
        u.updateProfile(
                null,
                new BigDecimal("78"),
                new BigDecimal("178"),
                26,
                Sex.MALE,
                FitnessLevel.INTERMEDIATE,
                60,
                WeightUnit.KG,
                true,
                "pt-BR",
                true,
                TrainingGoal.HYPERTROPHY,
                18,
                4,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(),
                List.of(),
                null,
                Instant.now()
        );
        return u;
    }

    private static Exercise sampleBenchPress() {
        Instant now = Instant.now();
        return new Exercise(
                UUID.randomUUID(),
                "0025",
                "barbell bench press",
                "Supino Reto com Barra",
                "Press de Banca con Barra",
                "chest",
                "pectorals",
                List.of("triceps", "delts"),
                "barbell",
                List.of(),
                List.of(),
                List.of(),
                "Explicação",
                "Explanation",
                "Explicación",
                "Propósito",
                "Purpose",
                "Propósito",
                "exercises/0025.gif",
                "image/gif",
                null,
                now,
                now
        );
    }
}
