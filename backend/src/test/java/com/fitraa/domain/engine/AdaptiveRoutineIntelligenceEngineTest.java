package com.fitraa.domain.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.fitraa.domain.engine.AdaptiveRoutineIntelligenceEngine.AthleteIntelligenceReport;
import com.fitraa.domain.engine.AdaptiveRoutineIntelligenceEngine.MesocyclePhase;
import com.fitraa.domain.engine.ProgressionCoachEngine.CoachAction;
import com.fitraa.domain.engine.ProgressionCoachEngine.CoachSeverity;
import com.fitraa.domain.engine.ProgressionCoachEngine.ExerciseCoachRecommendation;
import com.fitraa.domain.engine.ProgressionCoachEngine.SystemicCoachOverview;
import com.fitraa.domain.engine.ProgressionCoachEngine.SystemicReadiness;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.EquipmentAccess;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.FitnessLevel;
import com.fitraa.domain.model.RecoveryCapacity;
import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.Sex;
import com.fitraa.domain.model.SplitDay;
import com.fitraa.domain.model.SplitType;
import com.fitraa.domain.model.StressLevel;
import com.fitraa.domain.model.TrainingGoal;
import com.fitraa.domain.model.TrainingLog;
import com.fitraa.domain.model.TrainingLogStatus;
import com.fitraa.domain.model.TrainingTechnique;
import com.fitraa.domain.model.User;
import com.fitraa.domain.model.WeightUnit;
import com.fitraa.domain.model.WorkoutItem;
import com.fitraa.domain.model.WorkoutSplit;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AdaptiveRoutineIntelligenceEngineTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 23);

    @Test
    void shouldSuggestJointSafeSwapWhenActiveRoutineConflictsWithUserInjury() {
        User user = createUser(List.of("hernia_disco"));

        Exercise barbellDeadlift = exercise("barbell deadlift", "Levantamento Terra com Barra", "back", "hamstrings", "barbell");
        Exercise lyingLegCurl = exercise("lever lying leg curl", "Mesa Flexora", "upper legs", "hamstrings", "leverage machine");
        Exercise cablePullThrough = exercise("cable pull through", "Pull Through na Polia", "upper legs", "hamstrings", "cable");

        WorkoutSplit split = createSplit(user.getId(), 4, 2);
        SplitDay lowerDay = SplitDay.createNew(split.getId(), 2, "Lower A", false, null, Instant.now());
        WorkoutItem deadliftItem = new WorkoutItem(
                UUID.randomUUID(), lowerDay.getId(), barbellDeadlift.getId(), 0, SetMode.STANDARD,
                TrainingTechnique.STRAIGHT_SETS, "2-0-1-0", null, 3, "8-10", 60, 120,
                null, null, new BigDecimal("80"), null, Instant.now(), Instant.now()
        );

        SystemicCoachOverview overview = new SystemicCoachOverview(
                SystemicReadiness.OPTIMAL, CoachSeverity.INFO, 1, 4, new BigDecimal("100.0"), null,
                0, 0, 0, 0, "Evolução estável", "Tudo certo", List.of()
        );

        AthleteIntelligenceReport report = AdaptiveRoutineIntelligenceEngine.studyAthlete(
                user,
                split,
                List.of(lowerDay),
                Map.of(lowerDay.getId(), List.of(deadliftItem)),
                List.of(),
                List.of(),
                overview,
                Map.of(barbellDeadlift.getId(), barbellDeadlift, lyingLegCurl.getId(), lyingLegCurl, cablePullThrough.getId(), cablePullThrough),
                List.of(barbellDeadlift, lyingLegCurl, cablePullThrough),
                TODAY,
                AppLanguage.PT_BR
        );

        assertThat(report.swapSuggestions()).hasSize(1);
        assertThat(report.swapSuggestions().get(0).reasonCode()).isEqualTo("INJURY_PROTECTION");
        assertThat(report.swapSuggestions().get(0).currentExerciseId()).isEqualTo(barbellDeadlift.getId());
        assertThat(report.swapSuggestions().get(0).suggestedExerciseId())
                .isIn(lyingLegCurl.getId(), cablePullThrough.getId());
        assertThat(report.assistanceAlerts())
                .extracting(AdaptiveRoutineIntelligenceEngine.RoutineAssistanceAlert::code)
                .contains("INJURY_CONFLICT");
    }

    @Test
    void shouldSuggestBiomechanicalSwapOnPlateauAndUseHumanizedCopy() {
        User user = createUser(List.of());

        Exercise dbLateral = exercise("dumbbell lateral raise", "Elevação Lateral com Halteres", "shoulders", "delts", "dumbbell");
        Exercise cableLateral = exercise("cable lateral raise", "Elevação Lateral na Polia", "shoulders", "delts", "cable");
        Exercise rearDelt = exercise("cable face pull", "Face Pull na Polia", "shoulders", "delts", "cable");

        WorkoutSplit split = createSplit(user.getId(), 4, 4);
        SplitDay upperDay = SplitDay.createNew(split.getId(), 1, "Upper A", false, null, Instant.now());
        WorkoutItem latItem = new WorkoutItem(
                UUID.randomUUID(), upperDay.getId(), dbLateral.getId(), 0, SetMode.STANDARD,
                TrainingTechnique.STRAIGHT_SETS, "2-0-1-0", null, 3, "10-12", 50, 75,
                null, null, new BigDecimal("10"), null, Instant.now(), Instant.now()
        );

        ExerciseCoachRecommendation plateauRec = new ExerciseCoachRecommendation(
                dbLateral.getId(), dbLateral.getNamePt(), CoachAction.PLATEAU_BREAK, CoachSeverity.WARNING,
                new BigDecimal("10"), new BigDecimal("12"), new BigDecimal("2"), "kg", "10-12",
                new BigDecimal("10"), new BigDecimal("8.5"), 4, 0, 2, "Platô", "Estagnado", "Motivo", "Próximo"
        );
        SystemicCoachOverview overview = new SystemicCoachOverview(
                SystemicReadiness.OPTIMAL, CoachSeverity.INFO, 4, 12, new BigDecimal("95.0"), new BigDecimal("8.0"),
                0, 0, 0, 1, "Estável", "Tudo certo", List.of(plateauRec)
        );

        AthleteIntelligenceReport report = AdaptiveRoutineIntelligenceEngine.studyAthlete(
                user,
                split,
                List.of(upperDay),
                Map.of(upperDay.getId(), List.of(latItem)),
                List.of(),
                List.of(),
                overview,
                Map.of(dbLateral.getId(), dbLateral, cableLateral.getId(), cableLateral, rearDelt.getId(), rearDelt),
                List.of(dbLateral, cableLateral, rearDelt),
                TODAY,
                AppLanguage.PT_BR
        );

        assertThat(report.swapSuggestions()).hasSize(1);
        assertThat(report.swapSuggestions().get(0).reasonCode()).isEqualTo("PLATEAU");
        assertThat(report.swapSuggestions().get(0).suggestedExerciseId()).isEqualTo(cableLateral.getId());
        assertThat(report.phaseLabel()).doesNotContain("MEV", "MAV", "MRV");
        assertThat(report.evolutionSummary()).doesNotContain("RPE");
    }

    @Test
    void shouldFlagAdherenceMismatchAndAvoidFalseDeloadOnFreshRoutine() {
        User user = createUser(List.of());
        WorkoutSplit split = createSplit(user.getId(), 5, 2);

        List<TrainingLog> logs = new ArrayList<>();
        // Only 4 completed workouts in 28 days (1.0x/wk) vs 5 planned days/wk
        for (int i = 0; i < 4; i++) {
            logs.add(TrainingLog.createScheduled(
                    user.getId(), split.getId(), null, TODAY.minusDays(i * 6L + 1), TrainingLogStatus.COMPLETED, Instant.now()
            ));
        }

        SystemicCoachOverview overview = ProgressionCoachEngine.analyzeSystemicReadiness(
                logs, List.of(), List.of(), TODAY, AppLanguage.PT_BR
        );

        AthleteIntelligenceReport report = AdaptiveRoutineIntelligenceEngine.studyAthlete(
                user, split, List.of(), Map.of(), logs, List.of(), overview, Map.of(), List.of(), TODAY, AppLanguage.PT_BR
        );

        assertThat(report.mesocyclePhase()).isIn(MesocyclePhase.CALIBRATION, MesocyclePhase.ACCUMULATION);
        assertThat(report.assistanceAlerts())
                .extracting(AdaptiveRoutineIntelligenceEngine.RoutineAssistanceAlert::code)
                .contains("SPLIT_FREQUENCY_MISMATCH")
                .doesNotContain("DELOAD_WINDOW");
    }

    @Test
    void shouldComputeComfortableCadenceAdaptedWorkSeconds() {
        // 12 reps * (3+1+1+0 + 0.5)s + 12s compound setup = 78 -> 80s
        int slowBench = LocalWorkoutEngine.computeCadenceWorkSeconds("8-12", "3-1-1-0", SetMode.STANDARD, true, "barbell bench press");
        assertThat(slowBench).isEqualTo(80);

        // Unilateral alternating dumbbell curl: 12 * 3.5 * 1.7 + 8 = 79.4 -> 80s
        int uniCurl = LocalWorkoutEngine.computeCadenceWorkSeconds("10-12", "2-0-1-0", SetMode.STANDARD, false, "dumbbell alternate bicep curl");
        assertThat(uniCurl).isEqualTo(80);

        // Isometric plank "40-50s" -> 50 + 5 = 55s
        int isoPlank = LocalWorkoutEngine.computeCadenceWorkSeconds("40-50s", null, SetMode.STANDARD, false, "plank");
        assertThat(isoPlank).isEqualTo(55);
    }

    private static User createUser(List<String> injuries) {
        return new User(
                UUID.randomUUID(),
                "athlete@fitraa.test",
                "hash",
                "Samuel",
                new BigDecimal("76.0"),
                new BigDecimal("178.0"),
                25,
                Sex.MALE,
                FitnessLevel.INTERMEDIATE,
                60,
                WeightUnit.KG,
                true,
                true,
                TrainingGoal.HYPERTROPHY,
                18,
                4,
                EquipmentAccess.FULL_GYM,
                new BigDecimal("7.5"),
                StressLevel.MODERATE,
                RecoveryCapacity.MODERATE,
                null,
                null,
                injuries,
                List.of(),
                null,
                Instant.now(),
                Instant.now()
        );
    }

    private static WorkoutSplit createSplit(UUID userId, int daysPerWeek, int weeksOld) {
        Instant createdAt = Instant.now().minus(weeksOld * 7L, ChronoUnit.DAYS);
        return new WorkoutSplit(
                UUID.randomUUID(),
                userId,
                "Rotina Teste",
                null,
                SplitType.UPPER_LOWER,
                daysPerWeek,
                true,
                true,
                null,
                createdAt,
                createdAt
        );
    }

    private static Exercise exercise(String nameEn, String namePt, String bodyPart, String target, String equipment) {
        Instant now = Instant.now();
        return new Exercise(
                UUID.randomUUID(),
                UUID.randomUUID().toString().substring(0, 8),
                nameEn,
                namePt,
                namePt,
                bodyPart,
                target,
                List.of(),
                equipment,
                List.of(),
                List.of(),
                List.of(),
                "Explicação",
                "Explanation",
                "Explicación",
                "Propósito",
                "Purpose",
                "Propósito",
                null,
                null,
                null,
                now,
                now
        );
    }
}
