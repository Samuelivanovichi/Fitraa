package com.fitraa.domain.engine;

import com.fitraa.domain.engine.LoadSafetyEvaluator.LoadSafetyProfile;
import com.fitraa.domain.engine.ExerciseBiomechanicsClassifier.BiomechanicsProfile;
import com.fitraa.domain.engine.HumanKinesiologyAndExerciseBrain.KinesiologyProfile;
import com.fitraa.domain.engine.HumanKinesiologyAndExerciseBrain.PrepModality;
import com.fitraa.domain.engine.InjuryGuardrailEngine.InjuryArea;
import com.fitraa.domain.engine.SportsMedicineKnowledgeEngine.MedicalTrainingProfile;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.TrainingGoal;
import com.fitraa.domain.model.TrainingLog;
import com.fitraa.domain.model.TrainingLogStatus;
import com.fitraa.domain.model.User;
import com.fitraa.domain.model.WeightUnit;
import com.fitraa.domain.model.WorkoutSetLog;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure domain scientific auto-regulation and progressive overload coach.
 *
 * Implements evidence-based resistance training rules:
 *  - Double Progression (rep-ceiling mastery -> biomechanical load increment)
 *  - Load-Too-Heavy / Rep-Drop Detection (e.g. hypertrophy 8-12 target finishing at 3-5 reps -> -10%/-15% load)
 *  - Intra-Session Rep Collapse & Local Fatigue Deload detection (>40% drop-off or declining e1RM)
 *  - Detraining / Return Ramp-Up safety (>=14 days gap -> -10% to -15% re-entry load)
 *  - Plateau / Stagnation Breakthrough detection (>=4 flat sessions -> micro-load or stimulus variation)
 *  - Real-time post-set coaching alerts (PR detection, acute overload, drop-off, progression readiness)
 *  - Systemic mesocycle deload / readiness evaluation across multi-week training load
 *
 * Zero Spring dependencies.
 */
public final class ProgressionCoachEngine {

    private static final Pattern RANGE_PATTERN = Pattern.compile("(\\d+)\\s*[-–—aà/]\\s*(\\d+)");
    private static final Pattern SINGLE_NUMBER_PATTERN = Pattern.compile("(\\d+)");
    private static final BigDecimal THIRTY = new BigDecimal("30");

    public enum CoachAction {
        INCREASE_LOAD,
        REDUCE_LOAD_TOO_HEAVY,
        DELOAD_FATIGUE,
        RAMP_UP_RETURN,
        PLATEAU_BREAK,
        ACCUMULATE_REPS,
        CALIBRATE_INITIAL
    }

    public enum CoachSeverity {
        POSITIVE,
        INFO,
        WARNING,
        ALERT
    }

    public enum SystemicReadiness {
        OPTIMAL,
        PROGRESSING,
        WATCH_FATIGUE,
        DELOAD_RECOMMENDED,
        BUILDING_BASELINE
    }

    public enum InstantFeedbackType {
        NEW_PR,
        REDUCE_LOAD_NOW,
        EXTEND_REST_OR_BACKOFF,
        READY_TO_PROGRESS,
        WATCH_FORM_OR_REDUCE,
        ON_TARGET
    }

    public record RepRange(int minReps, int maxReps, boolean timeBased) {
    }

    public record ExerciseCoachRecommendation(
            UUID exerciseId,
            String exerciseName,
            CoachAction action,
            CoachSeverity severity,
            BigDecimal currentWorkingWeight,
            BigDecimal recommendedWeight,
            BigDecimal deltaWeight,
            String unit,
            String targetRepRange,
            BigDecimal recentAvgReps,
            BigDecimal recentAvgRpe,
            int sessionsAnalyzed,
            int consecutiveCeilingSessions,
            int daysSinceLastSession,
            String badgeText,
            String headline,
            String rationale,
            String nextStep
    ) {
    }

    public record InstantSetFeedback(
            InstantFeedbackType type,
            CoachSeverity severity,
            BigDecimal suggestedNextWeight,
            String unit,
            String title,
            String message
    ) {
    }

    public record SystemicCoachOverview(
            SystemicReadiness readiness,
            CoachSeverity severity,
            int consecutiveHardWeeks,
            int sessionsLast28Days,
            BigDecimal recentCompletionToEndPct,
            BigDecimal recentAvgRpe,
            int exercisesReadyToProgressCount,
            int exercisesToReduceLoadCount,
            int exercisesDeloadCount,
            int exercisesPlateauedCount,
            String headline,
            String advice,
            List<ExerciseCoachRecommendation> recommendations
    ) {
    }

    private record SessionSnapshot(
            LocalDate date,
            BigDecimal maxWeight,
            BigDecimal minWeight,
            BigDecimal avgWeight,
            BigDecimal avgReps,
            int firstSetReps,
            int lastSetReps,
            int minReps,
            int maxReps,
            BigDecimal bestE1Rm,
            BigDecimal avgRpe,
            BigDecimal totalTonnage,
            double completedToEndRatio,
            int setCount
    ) {
    }

    /**
     * Individual longitudinal progression fingerprint learned from THIS user's real history
     * on THIS specific exercise (load jumps, failed jumps, yo-yo oscillations, mid-session
     * drop-offs, RPE drift, consecutive weight drops, easy-RPE headroom, and tonnage trend).
     */
    public record UserProgressionPattern(
            int successfulJumpCount,
            int failedJumpCount,
            boolean hadRecentFailedJump,
            BigDecimal avgSuccessfulJumpWeight,
            boolean oscillatingLoadPattern,
            BigDecimal oscillatingBridgeWeight,
            int consecutiveWeightDrops,
            boolean rpeDriftFatigue,
            boolean repeatedMidSessionDropOff,
            BigDecimal sustainableWorkingWeight,
            boolean consistentEasyRpe,
            double tonnageGrowthPct
    ) {
    }

    private ProgressionCoachEngine() {
    }

    public static RepRange parseRepRange(String repsTarget, TrainingGoal fallbackGoal) {
        if (repsTarget != null && !repsTarget.isBlank()) {
            String normalized = repsTarget.trim().toLowerCase(Locale.ROOT);
            boolean looksTime = normalized.endsWith("s") || normalized.contains("seg") || normalized.contains("sec")
                    || normalized.contains("min");
            if (looksTime) {
                return new RepRange(8, 12, true);
            }
            Matcher rangeMatcher = RANGE_PATTERN.matcher(normalized);
            if (rangeMatcher.find()) {
                int a = safeParseInt(rangeMatcher.group(1), 8);
                int b = safeParseInt(rangeMatcher.group(2), 12);
                int min = Math.max(1, Math.min(a, b));
                int max = Math.max(min, Math.max(a, b));
                return new RepRange(min, max, false);
            }
            Matcher singleMatcher = SINGLE_NUMBER_PATTERN.matcher(normalized);
            if (singleMatcher.find()) {
                int v = Math.max(1, safeParseInt(singleMatcher.group(1), 10));
                return new RepRange(Math.max(1, v - 1), v + 1, false);
            }
        }
        return defaultRangeForGoal(fallbackGoal);
    }

    public static RepRange defaultRangeForGoal(TrainingGoal goal) {
        if (goal == null) {
            return new RepRange(8, 12, false);
        }
        return switch (goal) {
            case STRENGTH -> new RepRange(3, 6, false);
            case HYPERTROPHY, BODY_RECOMPOSITION -> new RepRange(8, 12, false);
            case FAT_LOSS, ATHLETIC_PERFORMANCE -> new RepRange(10, 15, false);
            case ENDURANCE -> new RepRange(12, 20, false);
            case GENERAL_HEALTH -> new RepRange(10, 15, false);
        };
    }

    public static ExerciseCoachRecommendation analyzeExercise(
            User user,
            Exercise exercise,
            List<WorkoutSetLog> exerciseHistoryAsc,
            Map<UUID, LocalDate> dateByTrainingLogId,
            String prescribedRepsTarget,
            BigDecimal prescribedTargetWeight,
            LocalDate today,
            AppLanguage language
    ) {
        AppLanguage lang = language != null ? language : (user != null ? user.getAppLanguage() : AppLanguage.PT_BR);
        WeightUnit weightUnit = (user != null && user.getWeightUnit() != null) ? user.getWeightUnit() : WeightUnit.KG;
        String unitLabel = weightUnit == WeightUnit.LB ? "lb" : "kg";
        TrainingGoal goal = user != null ? user.getPrimaryGoal() : TrainingGoal.HYPERTROPHY;
        RepRange repRange = parseRepRange(prescribedRepsTarget, goal);
        String rangeLabel = repRange.minReps() == repRange.maxReps()
                ? String.valueOf(repRange.minReps())
                : repRange.minReps() + "-" + repRange.maxReps();
        String exName = pickExerciseName(exercise, lang);

        List<SessionSnapshot> sessions = buildSessions(exerciseHistoryAsc, dateByTrainingLogId);
        int sessionsCount = sessions.size();

        BigDecimal lastWeight = null;
        BigDecimal bestWeight = null;
        for (SessionSnapshot s : sessions) {
            if (s.maxWeight() != null && s.maxWeight().compareTo(BigDecimal.ZERO) > 0) {
                lastWeight = s.maxWeight();
                if (bestWeight == null || s.maxWeight().compareTo(bestWeight) > 0) {
                    bestWeight = s.maxWeight();
                }
            }
        }
        LoadSafetyProfile safety = LoadSafetyEvaluator.evaluateProfile(user, exercise, lastWeight, bestWeight, sessionsCount);
        KinesiologyProfile kin = HumanKinesiologyAndExerciseBrain.analyze(exercise);
        MedicalTrainingProfile med = SportsMedicineKnowledgeEngine.evaluateForUser(user);

        // Mobility / Flexibility / Dynamic Activation drills are NEVER prescribed heavy load progression
        if (kin.prepModality() == PrepModality.ACTIVE_MOBILITY
                || kin.prepModality() == PrepModality.STATIC_FLEXIBILITY
                || kin.prepModality() == PrepModality.DYNAMIC_ACTIVATION) {
            return new ExerciseCoachRecommendation(
                    exercise.getId(),
                    exName,
                    CoachAction.ACCUMULATE_REPS,
                    CoachSeverity.INFO,
                    lastWeight,
                    null,
                    BigDecimal.ZERO,
                    unitLabel,
                    rangeLabel,
                    null,
                    null,
                    sessionsCount,
                    0,
                    -1,
                    localize(lang, "Controle e amplitude", "Control & ROM", "Control y amplitud"),
                    localize(lang,
                            "Foque em amplitude limpa, respiração e controle articular",
                            "Focus on smooth range of motion, breathing, and joint control",
                            "Enfócate en amplitud limpia, respiración y control articular"),
                    localize(lang,
                            kin.deepPurposeSummaryPt(),
                            "Mobility and activation exercises work through neuromuscular control and joint amplitude rather than maximal weight overload.",
                            "Los ejercicios de movilidad y activación priorizan control articular y amplitud antes que carga máxima."),
                    localize(lang,
                            "Execute sem pressa, sem dor aguda e mantenha a respiração fluida.",
                            "Move unhurriedly without sharp pain and keep breathing steady.",
                            "Ejecuta sin prisa, sin dolor agudo y manteniendo respiración continua.")
            );
        }

        // 0. No history yet -> calibrate initial weight safely (skip bodyweight/bands/isometric holds)
        if (sessions.isEmpty() || lastWeight == null) {
            BigDecimal initialSuggested = resolveInitialSuggestedWeight(exercise, repRange, prescribedTargetWeight, safety, weightUnit);
            return new ExerciseCoachRecommendation(
                    exercise.getId(),
                    exName,
                    CoachAction.CALIBRATE_INITIAL,
                    CoachSeverity.INFO,
                    null,
                    initialSuggested,
                    null,
                    unitLabel,
                    rangeLabel,
                    null,
                    null,
                    0,
                    0,
                    -1,
                    localize(lang, "Calibrar carga", "Calibrate load", "Calibrar carga"),
                    localize(lang,
                            "Estabeleça sua carga base (" + rangeLabel + " repetições)",
                            "Establish your baseline load (" + rangeLabel + " reps)",
                            "Establece tu carga base (" + rangeLabel + " repeticiones)"),
                    localize(lang,
                            "Ainda não há séries registradas neste exercício. Comece com cerca de " + formatWeight(initialSuggested, unitLabel)
                                    + " deixando 2 repetições na reserva para calibrar seu histórico.",
                            "No sets logged for this exercise yet. Start around " + formatWeight(initialSuggested, unitLabel)
                                    + " leaving 2 reps in reserve to calibrate your progression baseline.",
                            "Aún no hay series registradas en este ejercicio. Empieza cerca de " + formatWeight(initialSuggested, unitLabel)
                                    + " dejando 2 repeticiones en reserva para calibrar tu historial."),
                    localize(lang,
                            "Registre peso e repetições reais após cada série.",
                            "Log actual weight and reps after each set.",
                            "Registra peso y repeticiones reales tras cada serie.")
            );
        }

        SessionSnapshot latest = sessions.get(sessions.size() - 1);
        int daysSinceLast = (int) Math.max(0, ChronoUnit.DAYS.between(latest.date(), today));

        int recentWindow = Math.min(3, sessions.size());
        List<SessionSnapshot> recent = sessions.subList(sessions.size() - recentWindow, sessions.size());
        BigDecimal recentAvgReps = averageDecimals(recent.stream().map(SessionSnapshot::avgReps).toList());
        BigDecimal recentAvgRpe = averageDecimals(recent.stream().map(SessionSnapshot::avgRpe).toList());
        UserProgressionPattern pattern = analyzeUserPattern(sessions, repRange, weightUnit);

        // Count consecutive sessions hitting ceiling of rep range cleanly
        int ceilingStreak = 0;
        for (int i = sessions.size() - 1; i >= 0; i--) {
            SessionSnapshot s = sessions.get(i);
            boolean hitCeiling = s.avgReps() != null
                    && s.avgReps().doubleValue() >= repRange.maxReps()
                    && s.completedToEndRatio() >= 0.75
                    && (s.avgRpe() == null || s.avgRpe().doubleValue() <= 9.2);
            if (hitCeiling && s.maxWeight() != null && s.maxWeight().compareTo(lastWeight) >= 0) {
                ceilingStreak++;
            } else {
                break;
            }
        }

        // 1. Priority Rule: Return-from-break detraining ramp-up (>= 14 days gap)
        if (daysSinceLast >= 14) {
            double dropPct = daysSinceLast >= 21 ? 0.15 : 0.10;
            BigDecimal rampWeight = adjustWeight(lastWeight, -dropPct, safety.exerciseRole(), weightUnit, false);
            BigDecimal delta = rampWeight.subtract(lastWeight);
            return new ExerciseCoachRecommendation(
                    exercise.getId(),
                    exName,
                    CoachAction.RAMP_UP_RETURN,
                    CoachSeverity.WARNING,
                    lastWeight,
                    rampWeight,
                    delta,
                    unitLabel,
                    rangeLabel,
                    recentAvgReps,
                    recentAvgRpe,
                    sessionsCount,
                    ceilingStreak,
                    daysSinceLast,
                    localize(lang, "Retorno: " + formatWeight(rampWeight, unitLabel), "Ramp-up: " + formatWeight(rampWeight, unitLabel), "Retorno: " + formatWeight(rampWeight, unitLabel)),
                    localize(lang,
                            daysSinceLast + " dias sem fazer este exercício: reduza " + Math.round(dropPct * 100) + "% hoje",
                            daysSinceLast + " days away from this lift: ease back by " + Math.round(dropPct * 100) + "%",
                            daysSinceLast + " días sin este ejercicio: reduce " + Math.round(dropPct * 100) + "% hoy"),
                    localize(lang,
                            "Pausas acima de 2 semanas reduzem temporariamente a tolerância tendínea. Comece em " + formatWeight(rampWeight, unitLabel)
                                    + " (antes: " + formatWeight(lastWeight, unitLabel) + ") para evitar dor tardia extrema e retomar sua marca em 1–2 sessões.",
                            "Gaps over 2 weeks temporarily lower tendon tolerance. Start at " + formatWeight(rampWeight, unitLabel)
                                    + " (previous: " + formatWeight(lastWeight, unitLabel) + ") to avoid severe DOMS and rebuild safely within 1–2 sessions.",
                            "Pausas de más de 2 semanas reducen temporalmente la tolerancia tendinosa. Comienza en " + formatWeight(rampWeight, unitLabel)
                                    + " (antes: " + formatWeight(lastWeight, unitLabel) + ") para evitar sobrecarga y recuperar tu marca en 1–2 sesiones."),
                    localize(lang,
                            "Se as séries ficarem fáceis (RPE ≤ 7), volte para " + formatWeight(lastWeight, unitLabel) + " na próxima sessão.",
                            "If sets feel smooth (RPE ≤ 7), return to " + formatWeight(lastWeight, unitLabel) + " next session.",
                            "Si las series se sienten cómodas (RPE ≤ 7), vuelve a " + formatWeight(lastWeight, unitLabel) + " en la próxima sesión.")
            );
        }

        // 2. Priority Rule: LOAD TOO HEAVY / SEVERE REP DROP (e.g. target 8-12, finishing at 3-5 reps!)
        if (!repRange.timeBased() && latest.avgReps() != null) {
            double latestAvg = latest.avgReps().doubleValue();
            double recentAvg = recentAvgReps != null ? recentAvgReps.doubleValue() : latestAvg;
            double severeFloor = Math.max(1.0, repRange.minReps() * 0.72);
            boolean latestSevereDrop = latestAvg <= severeFloor && (repRange.minReps() - latestAvg) >= 2.0;
            boolean repeatedUnderMin = recent.size() >= 2
                    && recentAvg < repRange.minReps() - 1.5
                    && latestAvg < repRange.minReps() - 1.0;
            boolean failingBelowMin = latest.completedToEndRatio() <= 0.5 && latestAvg < repRange.minReps();

            if (latestSevereDrop || repeatedUnderMin || failingBelowMin) {
                double dropPct = (latestAvg <= repRange.minReps() * 0.55 || latest.completedToEndRatio() <= 0.35) ? 0.15 : 0.10;
                BigDecimal reducedWeight = adjustWeight(lastWeight, -dropPct, safety.exerciseRole(), weightUnit, false);
                BigDecimal delta = reducedWeight.subtract(lastWeight);
                String avgStr = formatNumber(latest.avgReps());
                return new ExerciseCoachRecommendation(
                        exercise.getId(),
                        exName,
                        CoachAction.REDUCE_LOAD_TOO_HEAVY,
                        CoachSeverity.ALERT,
                        lastWeight,
                        reducedWeight,
                        delta,
                        unitLabel,
                        rangeLabel,
                        recentAvgReps,
                        recentAvgRpe,
                        sessionsCount,
                        0,
                        daysSinceLast,
                        localize(lang, "↓ Baixar p/ " + formatWeight(reducedWeight, unitLabel), "↓ Drop to " + formatWeight(reducedWeight, unitLabel), "↓ Bajar a " + formatWeight(reducedWeight, unitLabel)),
                        localize(lang,
                                "Carga acima da faixa alvo. Tente " + formatWeight(reducedWeight, unitLabel),
                                "Load above target zone. Try " + formatWeight(reducedWeight, unitLabel),
                                "Carga alta para la meta. Baja a " + formatWeight(reducedWeight, unitLabel)),
                        localize(lang,
                                "Sua meta é " + rangeLabel + " repetições, mas sua última sessão fechou em média com " + avgStr
                                        + " repetições usando " + formatWeight(lastWeight, unitLabel)
                                        + ". Isso desloca o estímulo fora da faixa planejada e aumenta o risco articular.",
                                "Your target is " + rangeLabel + " reps, but your latest session averaged " + avgStr
                                        + " reps at " + formatWeight(lastWeight, unitLabel)
                                        + ". That shifts the stimulus out of your planned zone and spikes joint fatigue.",
                                "Tu meta es " + rangeLabel + " repeticiones, pero tu última sesión promedió " + avgStr
                                        + " repeticiones con " + formatWeight(lastWeight, unitLabel)
                                        + ". Esto saca el estímulo de la zona efectiva y eleva la fatiga articular."),
                        localize(lang,
                                "Reduza ~" + Math.round(dropPct * 100) + "% (para " + formatWeight(reducedWeight, unitLabel)
                                        + ") e execute todas as séries dentro de " + rangeLabel + " repetições com técnica limpa.",
                                "Drop ~" + Math.round(dropPct * 100) + "% (to " + formatWeight(reducedWeight, unitLabel)
                                        + ") and complete all working sets cleanly inside " + rangeLabel + " reps.",
                                "Reduce ~" + Math.round(dropPct * 100) + "% (a " + formatWeight(reducedWeight, unitLabel)
                                        + ") y completa todas las series dentro de " + rangeLabel + " repeticiones con técnica limpia.")
                );
            }
        }

        // 3. Priority Rule: LOCAL FATIGUE / DELOAD
        //    (e1RM regression, severe intra-session collapse, RPE burnout,
        //     consecutive weight drops >= 2 sessions, or silent RPE drift upward at constant load)
        boolean e1rmRegressing = isE1RmRegressing(sessions);
        boolean severeIntraCollapse = latest.setCount() >= 3
                && latest.firstSetReps() >= 6
                && latest.lastSetReps() <= Math.floor(latest.firstSetReps() * 0.58);
        boolean rpeBurnout = recent.size() >= 2
                && recentAvgRpe != null && recentAvgRpe.doubleValue() >= 9.5
                && latest.completedToEndRatio() < 0.75;
        boolean consecutiveDrops = pattern.consecutiveWeightDrops() >= 2;
        boolean silentRpeDrift = pattern.rpeDriftFatigue();

        if (e1rmRegressing || severeIntraCollapse || rpeBurnout || consecutiveDrops || silentRpeDrift) {
            BigDecimal deloadWeight = adjustWeight(lastWeight, -0.10, safety.exerciseRole(), weightUnit, false);
            BigDecimal delta = deloadWeight.subtract(lastWeight);
            String reasonPt = e1rmRegressing
                    ? "Seu 1RM estimado caiu nas últimas sessões consecutivas neste exercício, sinal clássico de fadiga acumulada."
                    : consecutiveDrops
                        ? "Você precisou reduzir a carga por " + pattern.consecutiveWeightDrops() + " sessões seguidas neste exercício — sinal claro de recuperação incompleta."
                        : silentRpeDrift
                            ? "Mesmo mantendo a carga (" + formatWeight(lastWeight, unitLabel) + "), o esforço percebido subiu progressivamente nas últimas 3 sessões (fadiga oculta)."
                            : severeIntraCollapse
                                ? "Houve queda brusca de rendimento dentro da mesma sessão (" + latest.firstSetReps() + " → " + latest.lastSetReps() + " repetições)."
                                : "Seu esforço percebido ficou próximo da falha absoluta (RPE ≥ 9,5) com perda de conclusão nas séries.";
            String reasonEn = e1rmRegressing
                    ? "Your estimated 1RM declined across consecutive sessions on this lift, a classic local fatigue signal."
                    : consecutiveDrops
                        ? "You lowered load across " + pattern.consecutiveWeightDrops() + " consecutive sessions on this lift — a clear sign of incomplete recovery."
                        : silentRpeDrift
                            ? "At the same load (" + formatWeight(lastWeight, unitLabel) + "), your perceived effort climbed steadily over 3 sessions (early hidden fatigue)."
                            : severeIntraCollapse
                                ? "Sharp intra-session rep drop-off detected (" + latest.firstSetReps() + " → " + latest.lastSetReps() + " reps)."
                                : "Perceived exertion stayed near maximal failure (RPE ≥ 9.5) with incomplete working sets.";
            String reasonEs = e1rmRegressing
                    ? "Tu 1RM estimado bajó en sesiones consecutivas, señal clásica de fatiga acumulada."
                    : consecutiveDrops
                        ? "Bajaste la carga durante " + pattern.consecutiveWeightDrops() + " sesiones seguidas, señal de fatiga acumulada."
                        : silentRpeDrift
                            ? "Con la misma carga tu esfuerzo (RPE) subió progresivamente en 3 sesiones (fatiga oculta)."
                            : severeIntraCollapse
                                ? "Se detectó una caída fuerte de repeticiones dentro de la misma sesión (" + latest.firstSetReps() + " → " + latest.lastSetReps() + " reps)."
                                : "Tu esfuerzo percibido estuvo cerca del fallo total (RPE ≥ 9,5) con series incompletas.";

            return new ExerciseCoachRecommendation(
                    exercise.getId(),
                    exName,
                    CoachAction.DELOAD_FATIGUE,
                    CoachSeverity.ALERT,
                    lastWeight,
                    deloadWeight,
                    delta,
                    unitLabel,
                    rangeLabel,
                    recentAvgReps,
                    recentAvgRpe,
                    sessionsCount,
                    0,
                    daysSinceLast,
                    localize(lang, "Deload: " + formatWeight(deloadWeight, unitLabel), "Deload: " + formatWeight(deloadWeight, unitLabel), "Descarga: " + formatWeight(deloadWeight, unitLabel)),
                    localize(lang,
                            "Sinal de fadiga: faça uma sessão mais leve com " + formatWeight(deloadWeight, unitLabel),
                            "Fatigue detected: run 1 lighter session at " + formatWeight(deloadWeight, unitLabel),
                            "Fatiga detectada: haz una sesión más ligera con " + formatWeight(deloadWeight, unitLabel)),
                    localize(lang, reasonPt, reasonEn, reasonEs),
                    localize(lang,
                            "Reduza 10% da carga ou corte 1 série e aumente o descanso em +30s nesta sessão para recuperar a força.",
                            "Lower load by 10% or trim 1 set and add +30s rest this session to dissipate fatigue.",
                            "Reduce 10% la carga o recorta 1 serie y suma +30s de descanso para recuperar fuerza.")
            );
        }

        // 3b. Priority Rule: INDIVIDUAL PATTERN — REPEATED MID-SESSION WEIGHT DROP-OFF (Starting Set 1 too heavy)
        if (!repRange.timeBased() && pattern.repeatedMidSessionDropOff() && pattern.sustainableWorkingWeight() != null
                && pattern.sustainableWorkingWeight().compareTo(lastWeight) < 0) {
            BigDecimal targetW = pattern.sustainableWorkingWeight();
            BigDecimal delta = targetW.subtract(lastWeight);
            return new ExerciseCoachRecommendation(
                    exercise.getId(),
                    exName,
                    CoachAction.REDUCE_LOAD_TOO_HEAVY,
                    CoachSeverity.WARNING,
                    lastWeight,
                    targetW,
                    delta,
                    unitLabel,
                    rangeLabel,
                    recentAvgReps,
                    recentAvgRpe,
                    sessionsCount,
                    0,
                    daysSinceLast,
                    localize(lang, "Ajustar p/ " + formatWeight(targetW, unitLabel), "Set to " + formatWeight(targetW, unitLabel), "Ajustar a " + formatWeight(targetW, unitLabel)),
                    localize(lang,
                            "Padrão detectado: comece direto com " + formatWeight(targetW, unitLabel),
                            "Pattern detected: start working sets at " + formatWeight(targetW, unitLabel),
                            "Patrón detectado: empieza directo con " + formatWeight(targetW, unitLabel)),
                    localize(lang,
                            "Nas últimas sessões você começou pesado em " + formatWeight(lastWeight, unitLabel) + " e precisou reduzir o peso no meio do exercício para fechar as séries.",
                            "Over recent sessions you opened heavy at " + formatWeight(lastWeight, unitLabel) + " and had to strip weight mid-exercise to finish.",
                            "En tus últimas sesiones empezaste muy pesado en " + formatWeight(lastWeight, unitLabel) + " y tuviste que bajar peso a mitad del ejercicio."),
                    localize(lang,
                            "Inicie todas as séries de trabalho em " + formatWeight(targetW, unitLabel) + " para manter qualidade técnica e volume total mais alto.",
                            "Run all working sets cleanly at " + formatWeight(targetW, unitLabel) + " to maximize quality and total weekly tonnage.",
                            "Haz todas las series de trabajo en " + formatWeight(targetW, unitLabel) + " con técnica limpia.")
            );
        }

        // 3c. Priority Rule: INDIVIDUAL PATTERN — YO-YO / OSCILLATING LOAD (Bouncing up and down without consolidating)
        if (!repRange.timeBased() && pattern.oscillatingLoadPattern() && pattern.oscillatingBridgeWeight() != null) {
            BigDecimal bridge = pattern.oscillatingBridgeWeight();
            BigDecimal delta = bridge.subtract(lastWeight);
            return new ExerciseCoachRecommendation(
                    exercise.getId(),
                    exName,
                    CoachAction.PLATEAU_BREAK,
                    CoachSeverity.WARNING,
                    lastWeight,
                    bridge,
                    delta,
                    unitLabel,
                    rangeLabel,
                    recentAvgReps,
                    recentAvgRpe,
                    sessionsCount,
                    ceilingStreak,
                    daysSinceLast,
                    localize(lang, "Consolidar " + formatWeight(bridge, unitLabel), "Bridge " + formatWeight(bridge, unitLabel), "Consolidar " + formatWeight(bridge, unitLabel)),
                    localize(lang,
                            "Carga oscilando: estabilize em " + formatWeight(bridge, unitLabel),
                            "Load yo-yoing: stabilize at " + formatWeight(bridge, unitLabel),
                            "Carga oscilando: estabiliza en " + formatWeight(bridge, unitLabel)),
                    localize(lang,
                            "Detectamos um padrão de sobe-e-desce de carga nas últimas sessões. Usar um peso intermediário quebra esse ciclo e permite progressão real.",
                            "We spotted a yo-yo pattern bouncing between loads across recent sessions. A bridge weight breaks the cycle and lets you consolidate reps.",
                            "Detectamos subidas y bajadas alternadas de peso. Usar un peso intermedio rompe ese ciclo."),
                    localize(lang,
                            "Fixe " + formatWeight(bridge, unitLabel) + " por 2 sessões até dominar " + repRange.maxReps() + " reps limpas em todas as séries.",
                            "Hold " + formatWeight(bridge, unitLabel) + " for 2 sessions until you own " + repRange.maxReps() + " clean reps across all sets.",
                            "Mantén " + formatWeight(bridge, unitLabel) + " por 2 sesiones hasta dominar " + repRange.maxReps() + " reps limpias.")
            );
        }

        // 4. Priority Rule: DOUBLE PROGRESSION — READY TO INCREASE LOAD!
        //    Now adapts to EACH USER's personal jump history, failed-jump memory, easy-RPE headroom, and clinical guardrails!
        boolean clinicalRpeExceeded = latest.avgRpe() != null
                && (med.hypertensionGuard() || med.cardiorespiratoryCaution() || med.seniorFallPreventionMode())
                && latest.avgRpe().doubleValue() > med.maxRecommendedRpe() + 0.6;

        boolean fastTrackEasy = !clinicalRpeExceeded
                && latest.avgReps() != null
                && latest.completedToEndRatio() >= 0.85
                && (latest.avgReps().doubleValue() >= repRange.maxReps() + 2
                    || (latest.avgReps().doubleValue() >= repRange.maxReps() && latest.avgRpe() != null && latest.avgRpe().doubleValue() <= 7.5));

        boolean easyEffortHeadroom = !clinicalRpeExceeded && pattern.consistentEasyRpe();

        if (!repRange.timeBased() && !clinicalRpeExceeded && (ceilingStreak >= 2 || fastTrackEasy || easyEffortHeadroom)) {
            Set<InjuryArea> userInjuries = InjuryGuardrailEngine.parseFlags(
                    user != null ? user.getInjuriesLimitations() : List.of()
            );
            BiomechanicsProfile bio = ExerciseBiomechanicsClassifier.classify(exercise);
            boolean jointSensitive = !userInjuries.isEmpty()
                    && InjuryGuardrailEngine.affectsJoint(exercise, bio, userInjuries);
            boolean inSeasonLowerGuard = user != null
                    && SportsPerformanceCatalog.FOCUS_IN_SEASON_MAINTENANCE.equals(SportsPerformanceCatalog.normalizeSportFocus(user.getSportFocus()))
                    && !SportsPerformanceCatalog.parseSports(user.getPracticedSports()).isEmpty()
                    && ("upper legs".equalsIgnoreCase(exercise.getBodyPart()) || "lower legs".equalsIgnoreCase(exercise.getBodyPart()));
            boolean clinicalConservativeJump = med.hypertensionGuard()
                    || med.cardiorespiratoryCaution()
                    || med.seniorFallPreventionMode()
                    || med.cnsEndocrineRecoveryGuard()
                    || inSeasonLowerGuard;

            // Individualized load step: if THIS user previously failed a jump on this exercise, use precision micro-load!
            BigDecimal nextWeight;
            if (jointSensitive || clinicalConservativeJump || pattern.hadRecentFailedJump()) {
                nextWeight = computeMicroLoadWeight(lastWeight, safety, weightUnit);
            } else {
                nextWeight = computePersonalizedProgressionWeight(lastWeight, safety, weightUnit, pattern);
            }
            BigDecimal delta = nextWeight.subtract(lastWeight);
            if (delta.compareTo(BigDecimal.ZERO) > 0) {
                String personalNotePt = jointSensitive
                        ? " Aumento suave selecionado para proteger sua região sensível da ficha."
                        : (pattern.hadRecentFailedJump()
                            ? " No último aumento você perdeu repetições; desta vez aplicamos uma subida mais precisa para consolidar."
                            : (inSeasonLowerGuard
                                ? " Progressão moderada para manter suas pernas leves nos jogos da semana."
                                : (clinicalConservativeJump
                                    ? " Aumento gradual calibrado ao seu perfil de saúde e recuperação."
                                    : (pattern.successfulJumpCount() >= 2
                                        ? " Ritmo calibrado ao seu histórico de " + pattern.successfulJumpCount() + " aumentos bem-sucedidos neste exercício."
                                        : ""))));
                String personalNoteEn = jointSensitive
                        ? " Conservative jump applied to protect your sensitive joint."
                        : (pattern.hadRecentFailedJump()
                            ? " Your last jump dropped reps, so we tailored a smaller precision step to consolidate cleanly."
                            : (inSeasonLowerGuard
                                ? " Moderate jump applied to keep legs fresh for games."
                                : (clinicalConservativeJump ? " Gradual step calibrated to your clinical recovery profile." : "")));
                String personalNoteEs = jointSensitive
                        ? " Subida gradual aplicada para proteger tu articulación sensible."
                        : (pattern.hadRecentFailedJump()
                            ? " Como el último aumento redujo repeticiones, aplicamos una microcarga más precisa."
                            : (clinicalConservativeJump ? " Subida gradual calibrada a tu perfil de salud y recuperación." : ""));

                String triggerPt = (easyEffortHeadroom && ceilingStreak < 2 && !fastTrackEasy
                        ? "Seu esforço (RPE ≤ 6,5) nas últimas sessões com " + formatWeight(lastWeight, unitLabel) + " mostra folga real para evoluir carga."
                        : (ceilingStreak >= 2
                            ? "Você dominou o teto de " + repRange.maxReps() + " repetições com controle por " + ceilingStreak + " sessões seguidas com " + formatWeight(lastWeight, unitLabel) + "."
                            : "Você superou com folga a faixa de " + rangeLabel + " repetições na última sessão (" + formatNumber(latest.avgReps()) + " reps de média) com " + formatWeight(lastWeight, unitLabel) + "."))
                        + personalNotePt;
                String triggerEn = (easyEffortHeadroom && ceilingStreak < 2 && !fastTrackEasy
                        ? "Your low perceived effort (RPE ≤ 6.5) over recent sessions at " + formatWeight(lastWeight, unitLabel) + " shows clear headroom to progress."
                        : (ceilingStreak >= 2
                            ? "You mastered the " + repRange.maxReps() + "-rep ceiling cleanly for " + ceilingStreak + " consecutive sessions at " + formatWeight(lastWeight, unitLabel) + "."
                            : "You comfortably exceeded the " + rangeLabel + " rep target last session (" + formatNumber(latest.avgReps()) + " avg reps) at " + formatWeight(lastWeight, unitLabel) + "."))
                        + personalNoteEn;
                String triggerEs = (easyEffortHeadroom && ceilingStreak < 2 && !fastTrackEasy
                        ? "Tu esfuerzo bajo (RPE ≤ 6,5) en las últimas sesiones con " + formatWeight(lastWeight, unitLabel) + " indica margen real para subir carga."
                        : (ceilingStreak >= 2
                            ? "Dominaste el techo de " + repRange.maxReps() + " repeticiones con control durante " + ceilingStreak + " sesiones seguidas con " + formatWeight(lastWeight, unitLabel) + "."
                            : "Superaste con margen el rango de " + rangeLabel + " repeticiones en tu última sesión (" + formatNumber(latest.avgReps()) + " reps promedio) con " + formatWeight(lastWeight, unitLabel) + "."))
                        + personalNoteEs;

                return new ExerciseCoachRecommendation(
                        exercise.getId(),
                        exName,
                        CoachAction.INCREASE_LOAD,
                        CoachSeverity.POSITIVE,
                        lastWeight,
                        nextWeight,
                        delta,
                        unitLabel,
                        rangeLabel,
                        recentAvgReps,
                        recentAvgRpe,
                        sessionsCount,
                        Math.max(1, ceilingStreak),
                        daysSinceLast,
                        localize(lang, "↑ Subir p/ " + formatWeight(nextWeight, unitLabel), "↑ Increase to " + formatWeight(nextWeight, unitLabel), "↑ Subir a " + formatWeight(nextWeight, unitLabel)),
                        localize(lang,
                                "Hora de progredir carga: +" + formatNumber(delta) + " " + unitLabel,
                                "Ready to progress load: +" + formatNumber(delta) + " " + unitLabel,
                                "Momento de subir carga: +" + formatNumber(delta) + " " + unitLabel),
                        localize(lang, triggerPt, triggerEn, triggerEs),
                        localize(lang,
                                "Suba para " + formatWeight(nextWeight, unitLabel) + " e mire inicialmente na base da faixa (" + repRange.minReps() + " repetições).",
                                "Move up to " + formatWeight(nextWeight, unitLabel) + " and reset reps to the floor of your range (" + repRange.minReps() + " reps).",
                                "Sube a " + formatWeight(nextWeight, unitLabel) + " y apunta al piso del rango (" + repRange.minReps() + " repeticiones).")
                );
            }
        }

        // 5. Priority Rule: PLATEAU / STAGNATION (>= 4 consecutive sessions without load, e1RM, OR tonnage progress)
        if (isPlateaued(sessions) && pattern.tonnageGrowthPct() < 5.0) {
            BigDecimal microWeight = computeMicroLoadWeight(lastWeight, safety, weightUnit);
            return new ExerciseCoachRecommendation(
                    exercise.getId(),
                    exName,
                    CoachAction.PLATEAU_BREAK,
                    CoachSeverity.WARNING,
                    lastWeight,
                    microWeight,
                    microWeight.subtract(lastWeight),
                    unitLabel,
                    rangeLabel,
                    recentAvgReps,
                    recentAvgRpe,
                    sessionsCount,
                    ceilingStreak,
                    daysSinceLast,
                    localize(lang, "Platô detectado", "Plateau detected", "Estancamiento"),
                    localize(lang,
                            "Mesma carga há 4 sessões (" + formatWeight(lastWeight, unitLabel) + "). Hora de variar",
                            "4+ flat sessions at " + formatWeight(lastWeight, unitLabel) + ". Time to mix it up",
                            "4+ sesiones en " + formatWeight(lastWeight, unitLabel) + ". Cambia el estímulo"),
                    localize(lang,
                            "Sua carga e seu 1RM estimado permaneceram estáveis nas últimas 4 sessões. Sem variação de estímulo, o músculo acomoda.",
                            "Your load and estimated 1RM have stayed flat over the last 4 sessions.",
                            "Tu carga y 1RM estimado permanecieron iguales en las últimas 4 sesiones."),
                    localize(lang,
                            "Tente microcarga para " + formatWeight(microWeight, unitLabel) + ", adicione pausa isométrica de 1s no fundo ou 1 série de Rest-Pause na última série.",
                            "Try a micro-load to " + formatWeight(microWeight, unitLabel) + ", add a 1s pause at the bottom, or finish with 1 Rest-Pause set.",
                            "Prueba microcarga a " + formatWeight(microWeight, unitLabel) + ", añade pausa de 1s abajo o 1 serie de Rest-Pause al final.")
            );
        }

        // 6. Default Healthy State: ACCUMULATE REPS inside target zone (celebrating rep/tonnage momentum!)
        int nextRepTarget = latest.avgReps() != null
                ? Math.min(repRange.maxReps(), (int) Math.floor(latest.avgReps().doubleValue()) + 1)
                : repRange.maxReps();
        boolean improvedRepsRecently = sessions.size() >= 2
                && latest.avgReps() != null
                && sessions.get(sessions.size() - 2).avgReps() != null
                && latest.maxWeight() != null
                && sessions.get(sessions.size() - 2).maxWeight() != null
                && latest.maxWeight().compareTo(sessions.get(sessions.size() - 2).maxWeight()) >= 0
                && latest.avgReps().doubleValue() >= sessions.get(sessions.size() - 2).avgReps().doubleValue() + 0.5;
        boolean improvedTonnage = pattern.tonnageGrowthPct() >= 6.0;
        String momentumPt = improvedRepsRecently
                ? "Boa evolução! Você subiu de " + formatNumber(sessions.get(sessions.size() - 2).avgReps()) + " para " + formatNumber(latest.avgReps()) + " reps com " + formatWeight(lastWeight, unitLabel) + ". Feche todas as séries em " + repRange.maxReps() + " reps para subir carga."
                : (improvedTonnage
                    ? "Seu volume total de trabalho subiu +" + Math.round(pattern.tonnageGrowthPct()) + "% recentemente mantendo " + formatWeight(lastWeight, unitLabel) + ". Continue consolidando até fechar " + repRange.maxReps() + " reps limpas."
                    : "Sua média recente (" + formatNumber(recentAvgReps) + " repetições) está dentro da meta (" + rangeLabel + "). Complete todas as séries em " + repRange.maxReps() + " repetições para destravar o próximo aumento de carga.");
        String momentumEn = improvedRepsRecently
                ? "Nice momentum! You jumped from " + formatNumber(sessions.get(sessions.size() - 2).avgReps()) + " to " + formatNumber(latest.avgReps()) + " reps at " + formatWeight(lastWeight, unitLabel) + ". Hit " + repRange.maxReps() + " reps across all sets to unlock the next load jump."
                : (improvedTonnage
                    ? "Your total tonnage grew +" + Math.round(pattern.tonnageGrowthPct()) + "% recently at " + formatWeight(lastWeight, unitLabel) + ". Keep consolidating toward " + repRange.maxReps() + " clean reps."
                    : "Your recent average (" + formatNumber(recentAvgReps) + " reps) sits squarely inside " + rangeLabel + ". Lock in " + repRange.maxReps() + " reps across all working sets to unlock your next load jump.");
        String momentumEs = improvedRepsRecently
                ? "¡Buena evolución! Subiste de " + formatNumber(sessions.get(sessions.size() - 2).avgReps()) + " a " + formatNumber(latest.avgReps()) + " reps con " + formatWeight(lastWeight, unitLabel) + ". Completa " + repRange.maxReps() + " reps para subir carga."
                : "Tu promedio reciente (" + formatNumber(recentAvgReps) + " repeticiones) está dentro de la meta (" + rangeLabel + "). Completa todas las series en " + repRange.maxReps() + " repeticiones para subir la carga.";

        return new ExerciseCoachRecommendation(
                exercise.getId(),
                exName,
                CoachAction.ACCUMULATE_REPS,
                (improvedRepsRecently || improvedTonnage) ? CoachSeverity.POSITIVE : CoachSeverity.INFO,
                lastWeight,
                lastWeight,
                BigDecimal.ZERO,
                unitLabel,
                rangeLabel,
                recentAvgReps,
                recentAvgRpe,
                sessionsCount,
                ceilingStreak,
                daysSinceLast,
                localize(lang, "Manter " + formatWeight(lastWeight, unitLabel), "Hold " + formatWeight(lastWeight, unitLabel), "Mantener " + formatWeight(lastWeight, unitLabel)),
                localize(lang,
                        nextRepTarget > (latest.avgReps() != null ? latest.avgReps().intValue() : 0)
                                ? "Mantenha " + formatWeight(lastWeight, unitLabel) + " e tente mais 1 repetição"
                                : "Boa carga em " + formatWeight(lastWeight, unitLabel) + ", foque na execução",
                        "Hold " + formatWeight(lastWeight, unitLabel) + " and aim for " + nextRepTarget + " clean reps",
                        "Mantén " + formatWeight(lastWeight, unitLabel) + " y busca " + nextRepTarget + " repeticiones"),
                localize(lang, momentumPt, momentumEn, momentumEs),
                localize(lang,
                        "Mire em " + nextRepTarget + " repetições limpas na próxima sessão.",
                        "Aim for " + nextRepTarget + " clean reps next session.",
                        "Apunta a " + nextRepTarget + " repeticiones limpias en la próxima sesión.")
        );
    }

    public static InstantSetFeedback evaluateSetInRealTime(
            User user,
            Exercise exercise,
            WorkoutSetLog recordedSet,
            List<WorkoutSetLog> sameSessionSetsBefore,
            BigDecimal priorBestWeight,
            BigDecimal priorBestE1Rm,
            String prescribedRepsTarget,
            AppLanguage language
    ) {
        AppLanguage lang = language != null ? language : (user != null ? user.getAppLanguage() : AppLanguage.PT_BR);
        WeightUnit weightUnit = (user != null && user.getWeightUnit() != null) ? user.getWeightUnit() : WeightUnit.KG;
        String unitLabel = weightUnit == WeightUnit.LB ? "lb" : "kg";
        TrainingGoal goal = user != null ? user.getPrimaryGoal() : TrainingGoal.HYPERTROPHY;
        RepRange repRange = parseRepRange(prescribedRepsTarget, goal);
        String rangeLabel = repRange.minReps() + "-" + repRange.maxReps();

        BigDecimal weight = recordedSet.getWeightUsed();
        Integer reps = recordedSet.getRepsCompleted();
        BigDecimal currentE1Rm = calculateE1Rm(weight, reps);
        MedicalTrainingProfile med = SportsMedicineKnowledgeEngine.evaluateForUser(user);

        // 0. Clinical / Medical Hemodynamic & Joint Safety Guardrail during live set
        if (recordedSet.getRpe() != null && recordedSet.getRpe() >= 9
                && (med.hypertensionGuard() || med.cardiorespiratoryCaution() || med.seniorFallPreventionMode())) {
            BigDecimal lighter = (weight != null && weight.compareTo(BigDecimal.ZERO) > 0)
                    ? adjustWeight(weight, -0.08, "UPPER_COMPOUND", weightUnit, false)
                    : null;
            return new InstantSetFeedback(
                    InstantFeedbackType.WATCH_FORM_OR_REDUCE,
                    CoachSeverity.WARNING,
                    lighter,
                    unitLabel,
                    localize(lang, "Controle o esforço e a respiração", "Control effort and breathing", "Controla esfuerzo y respiración"),
                    localize(lang,
                            "Esforço muito próximo do máximo (RPE " + recordedSet.getRpe() + "). Mantenha 2–3 repetições na reserva, expire na subida sem prender o ar e descanse bem antes da próxima série.",
                            "Effort was near maximal (RPE " + recordedSet.getRpe() + "). Keep 2–3 reps in reserve, exhale during effort without breath-holding, and rest fully.",
                            "Esfuerzo cerca del máximo (RPE " + recordedSet.getRpe() + "). Deja 2–3 repeticiones en reserva y respira de forma continua.")
            );
        }

        // 1. Acute Rep Drop (Way too heavy right now!)
        if (!repRange.timeBased() && reps != null && reps > 0) {
            double severeFloor = Math.max(1.0, repRange.minReps() * 0.68);
            if (reps <= severeFloor && (repRange.minReps() - reps) >= 2) {
                BigDecimal suggested = (weight != null && weight.compareTo(BigDecimal.ZERO) > 0)
                        ? adjustWeight(weight, -0.15, "UPPER_COMPOUND", weightUnit, false)
                        : null;
                return new InstantSetFeedback(
                        InstantFeedbackType.REDUCE_LOAD_NOW,
                        CoachSeverity.ALERT,
                        suggested,
                        unitLabel,
                        localize(lang, "Carga muito alta para esta faixa", "Load too heavy for target reps", "Carga muy alta para este rango"),
                        localize(lang,
                                "Você concluiu " + reps + " repetições para uma meta de " + rangeLabel
                                        + (suggested != null ? ". Reduza para " + formatWeight(suggested, unitLabel) + " na próxima série para voltar à zona efetiva." : ". Reduza ~10–15% na próxima série."),
                                "You completed " + reps + " reps for a " + rangeLabel + " target"
                                        + (suggested != null ? ". Drop to " + formatWeight(suggested, unitLabel) + " next set to stay in the effective zone." : ". Reduce load by 10–15% next set."),
                                "Completaste " + reps + " repeticiones para una meta de " + rangeLabel
                                        + (suggested != null ? ". Baja a " + formatWeight(suggested, unitLabel) + " en la próxima serie." : ". Reduce ~10–15% en la próxima serie."))
                );
            }
        }

        // 2. Intra-session rep collapse (>38% drop vs Set 1 at same/higher weight)
        if (!repRange.timeBased() && reps != null && !sameSessionSetsBefore.isEmpty()) {
            WorkoutSetLog first = sameSessionSetsBefore.get(0);
            if (first.getRepsCompleted() != null && first.getRepsCompleted() >= 6
                    && reps <= Math.floor(first.getRepsCompleted() * 0.60)) {
                BigDecimal backOff = (weight != null && weight.compareTo(BigDecimal.ZERO) > 0)
                        ? adjustWeight(weight, -0.10, "UPPER_COMPOUND", weightUnit, false)
                        : null;
                return new InstantSetFeedback(
                        InstantFeedbackType.EXTEND_REST_OR_BACKOFF,
                        CoachSeverity.WARNING,
                        backOff,
                        unitLabel,
                        localize(lang, "Queda rápida de repetições", "Sharp rep drop-off", "Caída rápida de repeticiones"),
                        localize(lang,
                                "Suas repetições caíram de " + first.getRepsCompleted() + " para " + reps
                                        + ". Descanse +30–45s extras ou reduza ~10%" + (backOff != null ? " (" + formatWeight(backOff, unitLabel) + ")" : "") + " na próxima série.",
                                "Reps dropped from " + first.getRepsCompleted() + " to " + reps
                                        + ". Add +30–45s rest or drop ~10%" + (backOff != null ? " (" + formatWeight(backOff, unitLabel) + ")" : "") + " for the next set.",
                                "Tus repeticiones bajaron de " + first.getRepsCompleted() + " a " + reps
                                        + ". Descansa +30–45s extra o reduce ~10%" + (backOff != null ? " (" + formatWeight(backOff, unitLabel) + ")" : "") + ".")
                );
            }
        }

        // 3. New PR (Weight or e1RM beat prior history!)
        boolean beatWeight = weight != null && priorBestWeight != null
                && weight.compareTo(priorBestWeight) > 0
                && (reps == null || reps >= Math.max(1, repRange.minReps() - 1));
        boolean beatE1Rm = currentE1Rm != null && priorBestE1Rm != null
                && currentE1Rm.compareTo(priorBestE1Rm.add(new BigDecimal("0.5"))) > 0;
        if (beatWeight || beatE1Rm) {
            return new InstantSetFeedback(
                    InstantFeedbackType.NEW_PR,
                    CoachSeverity.POSITIVE,
                    weight,
                    unitLabel,
                    localize(lang, "Novo Recorde Pessoal (PR)!", "New Personal Record (PR)!", "¡Nuevo Récord Personal (PR)!"),
                    localize(lang,
                            beatWeight
                                    ? "Você superou seu recorde de carga anterior (" + formatWeight(priorBestWeight, unitLabel) + " → " + formatWeight(weight, unitLabel) + "). Excelente evolução!"
                                    : "Seu 1RM estimado subiu para " + formatWeight(currentE1Rm, unitLabel) + " (anterior: " + formatWeight(priorBestE1Rm, unitLabel) + ").",
                            beatWeight
                                    ? "You broke your previous weight record (" + formatWeight(priorBestWeight, unitLabel) + " → " + formatWeight(weight, unitLabel) + "). Great progress!"
                                    : "Estimated 1RM reached a new high of " + formatWeight(currentE1Rm, unitLabel) + " (prev: " + formatWeight(priorBestE1Rm, unitLabel) + ").",
                            beatWeight
                                    ? "Superaste tu récord de carga anterior (" + formatWeight(priorBestWeight, unitLabel) + " → " + formatWeight(weight, unitLabel) + "). ¡Gran evolución!"
                                    : "Tu 1RM estimado alcanzó un nuevo récord: " + formatWeight(currentE1Rm, unitLabel) + ".")
            );
        }

        // 4. Stopped early below minimum target
        if (!recordedSet.isCompletedToEnd() && reps != null && reps < repRange.minReps()) {
            BigDecimal reduced = (weight != null && weight.compareTo(BigDecimal.ZERO) > 0)
                    ? adjustWeight(weight, -0.10, "UPPER_COMPOUND", weightUnit, false)
                    : null;
            return new InstantSetFeedback(
                    InstantFeedbackType.WATCH_FORM_OR_REDUCE,
                    CoachSeverity.WARNING,
                    reduced,
                    unitLabel,
                    localize(lang, "Série interrompida antes da meta", "Set stopped before target", "Serie detenida antes de la meta"),
                    localize(lang,
                            "Se houve perda técnica ou fadiga precoce, descanse um pouco mais ou ajuste para "
                                    + (reduced != null ? formatWeight(reduced, unitLabel) : "-10% de carga") + ".",
                            "If form broke down early, extend rest slightly or adjust to "
                                    + (reduced != null ? formatWeight(reduced, unitLabel) : "-10% load") + ".",
                            "Si perdiste técnica o te fatigaste antes, descansa un poco más o ajusta a "
                                    + (reduced != null ? formatWeight(reduced, unitLabel) : "-10% de carga") + ".")
            );
        }

        // 4b. Smart Mid-Session Auto-Regulation: User voluntarily lowered load and recovered clean target reps!
        if (!repRange.timeBased() && weight != null && reps != null && !sameSessionSetsBefore.isEmpty()) {
            WorkoutSetLog first = sameSessionSetsBefore.get(0);
            if (first.getWeightUsed() != null && first.getWeightUsed().compareTo(BigDecimal.ZERO) > 0
                    && weight.doubleValue() <= first.getWeightUsed().doubleValue() * 0.90
                    && reps >= repRange.minReps() && recordedSet.isCompletedToEnd()) {
                return new InstantSetFeedback(
                        InstantFeedbackType.ON_TARGET,
                        CoachSeverity.POSITIVE,
                        weight,
                        unitLabel,
                        localize(lang, "Bom ajuste de carga!", "Smart load adjustment!", "¡Buen ajuste de carga!"),
                        localize(lang,
                                "Ao reduzir para " + formatWeight(weight, unitLabel) + ", você voltou para a zona alvo (" + reps + " reps limpas). Mantenha essa carga nas próximas séries.",
                                "Dropping to " + formatWeight(weight, unitLabel) + " brought you right back into the target zone (" + reps + " clean reps). Keep this load for remaining sets.",
                                "Al bajar a " + formatWeight(weight, unitLabel) + " volviste a la zona objetivo (" + reps + " reps limpias).")
                );
            }
        }

        // 5. Hit or beat top of rep range cleanly
        if (!repRange.timeBased() && reps != null && reps >= repRange.maxReps() && recordedSet.isCompletedToEnd()) {
            return new InstantSetFeedback(
                    InstantFeedbackType.READY_TO_PROGRESS,
                    CoachSeverity.POSITIVE,
                    weight,
                    unitLabel,
                    localize(lang, "Teto de repetições atingido!", "Rep ceiling reached!", "¡Techo de repeticiones alcanzado!"),
                    localize(lang,
                            "Você fechou " + reps + " repetições com controle. Repita o teto nas demais séries para desbloquear aumento de carga.",
                            "You hit " + reps + " controlled reps. Match the ceiling across remaining sets to unlock a load increase.",
                            "Lograste " + reps + " repeticiones con control. Repite el techo en las demás series para subir la carga.")
            );
        }

        return null;
    }

    public static SystemicCoachOverview analyzeSystemicReadiness(
            List<TrainingLog> allUserLogs,
            List<WorkoutSetLog> allSets,
            List<ExerciseCoachRecommendation> exerciseRecommendations,
            LocalDate today,
            AppLanguage language
    ) {
        AppLanguage lang = language != null ? language : AppLanguage.PT_BR;

        LocalDate cutoff28 = today.minusDays(28);
        int sessionsLast28 = 0;
        Map<String, Integer> completedByIsoWeek = new HashMap<>();
        WeekFields wf = WeekFields.ISO;

        for (TrainingLog log : allUserLogs) {
            if (log.getStatus() == TrainingLogStatus.COMPLETED && !log.getScheduledDate().isAfter(today)) {
                if (!log.getScheduledDate().isBefore(cutoff28)) {
                    sessionsLast28++;
                }
                String weekKey = log.getScheduledDate().get(wf.weekBasedYear()) + "-W" + log.getScheduledDate().get(wf.weekOfWeekBasedYear());
                completedByIsoWeek.merge(weekKey, 1, Integer::sum);
            }
        }

        // Count consecutive weeks with >= 2 completed sessions walking backward from current/previous week
        int consecutiveHardWeeks = 0;
        LocalDate cursor = today;
        String currentWk = cursor.get(wf.weekBasedYear()) + "-W" + cursor.get(wf.weekOfWeekBasedYear());
        if (completedByIsoWeek.getOrDefault(currentWk, 0) < 2) {
            cursor = cursor.minusWeeks(1);
        }
        for (int i = 0; i < 16; i++) {
            String wk = cursor.get(wf.weekBasedYear()) + "-W" + cursor.get(wf.weekOfWeekBasedYear());
            if (completedByIsoWeek.getOrDefault(wk, 0) >= 2) {
                consecutiveHardWeeks++;
                cursor = cursor.minusWeeks(1);
            } else {
                break;
            }
        }

        // Recent sets stats (last 21 days)
        LocalDate cutoff21 = today.minusDays(21);
        Map<UUID, LocalDate> dateByLogId = new HashMap<>();
        for (TrainingLog log : allUserLogs) {
            dateByLogId.put(log.getId(), log.getScheduledDate());
        }

        int recentTotalSets = 0;
        int recentCompletedToEnd = 0;
        int rpeSum = 0;
        int rpeCount = 0;
        for (WorkoutSetLog s : allSets) {
            LocalDate d = dateByLogId.getOrDefault(
                    s.getTrainingLogId(),
                    s.getCompletedAt().atZone(java.time.ZoneOffset.UTC).toLocalDate()
            );
            if (!d.isBefore(cutoff21) && !d.isAfter(today)) {
                recentTotalSets++;
                if (s.isCompletedToEnd()) {
                    recentCompletedToEnd++;
                }
                if (s.getRpe() != null) {
                    rpeSum += s.getRpe();
                    rpeCount++;
                }
            }
        }

        BigDecimal completionPct = recentTotalSets > 0
                ? BigDecimal.valueOf(recentCompletedToEnd * 100.0 / recentTotalSets).setScale(1, RoundingMode.HALF_UP)
                : BigDecimal.valueOf(100.0).setScale(1, RoundingMode.HALF_UP);
        BigDecimal avgRpe = rpeCount > 0
                ? BigDecimal.valueOf((double) rpeSum / rpeCount).setScale(1, RoundingMode.HALF_UP)
                : null;

        int readyCount = 0;
        int reduceCount = 0;
        int deloadCount = 0;
        int plateauCount = 0;
        for (ExerciseCoachRecommendation rec : exerciseRecommendations) {
            switch (rec.action()) {
                case INCREASE_LOAD -> readyCount++;
                case REDUCE_LOAD_TOO_HEAVY -> reduceCount++;
                case DELOAD_FATIGUE -> deloadCount++;
                case PLATEAU_BREAK -> plateauCount++;
                default -> {
                }
            }
        }

        // Sort recommendations by urgency: ALERT -> POSITIVE (progress!) -> WARNING -> INFO
        List<ExerciseCoachRecommendation> prioritized = exerciseRecommendations.stream()
                .sorted(Comparator
                        .comparingInt((ExerciseCoachRecommendation r) -> actionPriority(r.action()))
                        .thenComparing(ExerciseCoachRecommendation::exerciseName))
                .toList();

        SystemicReadiness readiness;
        CoachSeverity severity;
        String headline;
        String advice;

        if (recentTotalSets < 6 && sessionsLast28 < 2) {
            readiness = SystemicReadiness.BUILDING_BASELINE;
            severity = CoachSeverity.INFO;
            headline = localize(lang,
                    "Calibrando seu histórico de cargas",
                    "Calibrating your strength baseline",
                    "Calibrando tu historial de cargas");
            advice = localize(lang,
                    "Registre peso e repetições reais por 2–3 treinos para liberar sugestões automáticas de carga e recuperação.",
                    "Log actual weights and reps for 2–3 workouts to unlock automated load and recovery coaching.",
                    "Registra peso y repeticiones reales durante 2–3 sesiones para activar las sugerencias automáticas.");
        } else if (deloadCount >= 2
                || (sessionsLast28 >= 6 && consecutiveHardWeeks >= 6 && (completionPct.doubleValue() < 80.0 || (avgRpe != null && avgRpe.doubleValue() >= 9.0)))
                || (sessionsLast28 >= 4 && avgRpe != null && avgRpe.doubleValue() >= 9.3 && deloadCount >= 1)) {
            readiness = SystemicReadiness.DELOAD_RECOMMENDED;
            severity = CoachSeverity.ALERT;
            headline = localize(lang,
                    consecutiveHardWeeks >= 2
                            ? "Semana leve de recuperação recomendada (" + consecutiveHardWeeks + " sem. seguidas)"
                            : "Semana leve de recuperação recomendada",
                    consecutiveHardWeeks >= 2
                            ? "Recovery week recommended (" + consecutiveHardWeeks + " hard weeks)"
                            : "Recovery week recommended",
                    consecutiveHardWeeks >= 2
                            ? "Semana de descarga recomendada (" + consecutiveHardWeeks + " semanas seguidas)"
                            : "Semana de descarga recomendada");
            advice = localize(lang,
                    "Detectamos sinais de cansaço acumulado em mais de um exercício. Faça 5 a 7 dias mais leves — reduzindo cerca de 1/3 das séries ou 10–15% das cargas — para recuperar a força.",
                    "Accumulated fatigue detected across multiple lifts. Take 5–7 lighter days — trimming ~1/3 of sets or 10–15% of load — to come back stronger.",
                    "Detectamos fatiga acumulada en varios ejercicios. Haz 5–7 días más suaves — reduciendo ~1/3 de las series o 10–15% de la carga — para recuperar fuerza.");
        } else if (reduceCount >= 2 || deloadCount == 1 || (recentTotalSets >= 12 && completionPct.doubleValue() < 75.0)) {
            readiness = SystemicReadiness.WATCH_FATIGUE;
            severity = CoachSeverity.WARNING;
            headline = localize(lang,
                    "Atenção às cargas e à recuperação",
                    "Watch load selection and recovery",
                    "Atención a tus cargas y recuperación");
            advice = localize(lang,
                    reduceCount > 0
                            ? reduceCount + " exercício(s) estão pesados demais para a faixa de repetições. Ajuste as cargas destacadas para evoluir com técnica limpa."
                            : "A taxa de séries concluídas até o fim caiu para " + completionPct + "%. Priorize sono, descanso entre séries e controle de movimento.",
                    reduceCount > 0
                            ? reduceCount + " exercise(s) are loaded too heavy for the target rep range. Trim the flagged loads to stay in the productive zone."
                            : "Working-set completion dropped to " + completionPct + "%. Prioritize sleep, rest intervals, and clean form.",
                    reduceCount > 0
                            ? reduceCount + " ejercicio(s) tienen demasiada carga para la meta. Ajusta los pesos señalados para volver a la zona efectiva."
                            : "Tu tasa de series completadas bajó a " + completionPct + "%. Prioriza descanso y técnica.");
        } else if (readyCount > 0) {
            readiness = SystemicReadiness.PROGRESSING;
            severity = CoachSeverity.POSITIVE;
            headline = localize(lang,
                    readyCount + " exercício(s) prontos para subir carga",
                    readyCount + " exercise(s) ready to progress",
                    readyCount + " ejercicio(s) listos para subir carga");
            advice = localize(lang,
                    "Boa consistência (" + sessionsLast28 + " treinos nos últimos 28 dias, " + completionPct + "% das séries completas). Você já pode aplicar os aumentos indicados abaixo.",
                    "Strong consistency (" + sessionsLast28 + " workouts in 28 days, " + completionPct + "% set completion). Apply the load increases highlighted below.",
                    "Buena constancia (" + sessionsLast28 + " entrenos en 28 días, " + completionPct + "% series completas). Aplica las subidas indicadas abajo.");
        } else {
            readiness = SystemicReadiness.OPTIMAL;
            severity = CoachSeverity.INFO;
            headline = localize(lang,
                    "Evolução estável na zona alvo",
                    "Steady progress inside target zone",
                    "Evolución estable en zona objetivo");
            advice = localize(lang,
                    "Suas cargas estão bem calibradas (" + sessionsLast28 + " treinos em 28 dias). Continue somando repetições limpas até atingir o teto de cada exercício.",
                    "Your training loads are well calibrated (" + sessionsLast28 + " sessions in 28 days). Keep adding clean reps toward the top of each range.",
                    "Tus cargas están bien calibradas (" + sessionsLast28 + " sesiones en 28 días). Sigue sumando repeticiones limpias hasta el techo de cada ejercicio.");
        }

        return new SystemicCoachOverview(
                readiness,
                severity,
                consecutiveHardWeeks,
                sessionsLast28,
                completionPct,
                avgRpe,
                readyCount,
                reduceCount,
                deloadCount,
                plateauCount,
                headline,
                advice,
                prioritized
        );
    }

    private static List<SessionSnapshot> buildSessions(
            List<WorkoutSetLog> historyAsc,
            Map<UUID, LocalDate> dateByTrainingLogId
    ) {
        if (historyAsc == null || historyAsc.isEmpty()) {
            return List.of();
        }
        TreeMap<LocalDate, List<WorkoutSetLog>> byDate = new TreeMap<>();
        for (WorkoutSetLog s : historyAsc) {
            LocalDate date = dateByTrainingLogId != null
                    ? dateByTrainingLogId.getOrDefault(s.getTrainingLogId(),
                        s.getCompletedAt().atZone(java.time.ZoneOffset.UTC).toLocalDate())
                    : s.getCompletedAt().atZone(java.time.ZoneOffset.UTC).toLocalDate();
            byDate.computeIfAbsent(date, k -> new ArrayList<>()).add(s);
        }

        List<SessionSnapshot> sessions = new ArrayList<>(byDate.size());
        for (Map.Entry<LocalDate, List<WorkoutSetLog>> entry : byDate.entrySet()) {
            List<WorkoutSetLog> sets = entry.getValue();
            sets.sort(Comparator.comparingInt(WorkoutSetLog::getSetNumber));

            BigDecimal maxW = null;
            BigDecimal minW = null;
            BigDecimal sumW = BigDecimal.ZERO;
            int wCount = 0;
            int sumReps = 0;
            int repsCount = 0;
            int firstReps = 0;
            int lastReps = 0;
            int minReps = Integer.MAX_VALUE;
            int maxReps = 0;
            BigDecimal bestE1Rm = null;
            int sumRpe = 0;
            int rpeCount = 0;
            BigDecimal totalTonnage = BigDecimal.ZERO;
            int completedToEnd = 0;

            for (WorkoutSetLog s : sets) {
                if (s.getWeightUsed() != null && s.getWeightUsed().compareTo(BigDecimal.ZERO) > 0) {
                    if (maxW == null || s.getWeightUsed().compareTo(maxW) > 0) {
                        maxW = s.getWeightUsed();
                    }
                    if (minW == null || s.getWeightUsed().compareTo(minW) < 0) {
                        minW = s.getWeightUsed();
                    }
                    sumW = sumW.add(s.getWeightUsed());
                    wCount++;
                    if (s.getRepsCompleted() != null && s.getRepsCompleted() > 0) {
                        totalTonnage = totalTonnage.add(
                                s.getWeightUsed().multiply(BigDecimal.valueOf(s.getRepsCompleted()))
                        );
                    }
                }
                if (s.getRepsCompleted() != null && s.getRepsCompleted() > 0) {
                    int r = s.getRepsCompleted();
                    if (repsCount == 0) {
                        firstReps = r;
                    }
                    lastReps = r;
                    sumReps += r;
                    repsCount++;
                    if (r < minReps) minReps = r;
                    if (r > maxReps) maxReps = r;
                }
                BigDecimal e1rm = calculateE1Rm(s.getWeightUsed(), s.getRepsCompleted());
                if (e1rm != null && (bestE1Rm == null || e1rm.compareTo(bestE1Rm) > 0)) {
                    bestE1Rm = e1rm;
                }
                if (s.getRpe() != null) {
                    sumRpe += s.getRpe();
                    rpeCount++;
                }
                if (s.isCompletedToEnd()) {
                    completedToEnd++;
                }
            }

            BigDecimal avgW = wCount > 0 ? sumW.divide(BigDecimal.valueOf(wCount), 2, RoundingMode.HALF_UP) : null;
            BigDecimal avgReps = repsCount > 0 ? BigDecimal.valueOf((double) sumReps / repsCount).setScale(1, RoundingMode.HALF_UP) : null;
            BigDecimal avgRpe = rpeCount > 0 ? BigDecimal.valueOf((double) sumRpe / rpeCount).setScale(1, RoundingMode.HALF_UP) : null;
            double ratio = sets.isEmpty() ? 1.0 : (double) completedToEnd / sets.size();

            sessions.add(new SessionSnapshot(
                    entry.getKey(),
                    maxW,
                    minW,
                    avgW,
                    avgReps,
                    firstReps,
                    lastReps,
                    minReps == Integer.MAX_VALUE ? 0 : minReps,
                    maxReps,
                    bestE1Rm,
                    avgRpe,
                    totalTonnage.setScale(1, RoundingMode.HALF_UP),
                    ratio,
                    sets.size()
            ));
        }
        return sessions;
    }

    private static boolean isE1RmRegressing(List<SessionSnapshot> sessions) {
        if (sessions.size() < 3) {
            return false;
        }
        SessionSnapshot s1 = sessions.get(sessions.size() - 3);
        SessionSnapshot s2 = sessions.get(sessions.size() - 2);
        SessionSnapshot s3 = sessions.get(sessions.size() - 1);
        if (s1.bestE1Rm() == null || s2.bestE1Rm() == null || s3.bestE1Rm() == null) {
            return false;
        }
        double v1 = s1.bestE1Rm().doubleValue();
        double v2 = s2.bestE1Rm().doubleValue();
        double v3 = s3.bestE1Rm().doubleValue();
        return v3 < v2 && v2 <= v1 && ((v1 - v3) / Math.max(1.0, v1)) >= 0.07;
    }

    private static boolean isPlateaued(List<SessionSnapshot> sessions) {
        if (sessions.size() < 4) {
            return false;
        }
        List<SessionSnapshot> tail = sessions.subList(sessions.size() - 4, sessions.size());
        BigDecimal firstW = tail.get(0).maxWeight();
        BigDecimal firstE1Rm = tail.get(0).bestE1Rm();
        if (firstW == null || firstE1Rm == null) {
            return false;
        }
        for (int i = 1; i < tail.size(); i++) {
            SessionSnapshot s = tail.get(i);
            if (s.maxWeight() == null || s.bestE1Rm() == null) {
                return false;
            }
            if (s.maxWeight().compareTo(firstW) > 0) {
                return false;
            }
            if (s.bestE1Rm().compareTo(firstE1Rm.multiply(new BigDecimal("1.02"))) > 0) {
                return false;
            }
        }
        return true;
    }

    private static UserProgressionPattern analyzeUserPattern(
            List<SessionSnapshot> sessions,
            RepRange repRange,
            WeightUnit unit
    ) {
        int successfulJumps = 0;
        int failedJumps = 0;
        boolean hadRecentFailedJump = false;
        double sumSuccessJump = 0.0;

        for (int i = 1; i < sessions.size(); i++) {
            SessionSnapshot prev = sessions.get(i - 1);
            SessionSnapshot curr = sessions.get(i);
            if (prev.maxWeight() == null || curr.maxWeight() == null) continue;
            double diff = curr.maxWeight().doubleValue() - prev.maxWeight().doubleValue();
            if (diff > 0.25) {
                boolean heldReps = curr.avgReps() != null && curr.avgReps().doubleValue() >= repRange.minReps();
                boolean cleanCompletion = curr.completedToEndRatio() >= 0.75;
                if (heldReps && cleanCompletion) {
                    successfulJumps++;
                    sumSuccessJump += diff;
                    if (i >= sessions.size() - 2) {
                        hadRecentFailedJump = false;
                    }
                } else {
                    failedJumps++;
                    if (i >= sessions.size() - 4) {
                        hadRecentFailedJump = true;
                    }
                }
            }
        }
        BigDecimal avgSuccessJump = successfulJumps > 0
                ? BigDecimal.valueOf(sumSuccessJump / successfulJumps).setScale(1, RoundingMode.HALF_UP)
                : null;

        // Consecutive weight drops walking backwards from latest session
        int consecutiveDrops = 0;
        for (int i = sessions.size() - 1; i >= 1; i--) {
            BigDecimal curW = sessions.get(i).maxWeight();
            BigDecimal prevW = sessions.get(i - 1).maxWeight();
            if (curW != null && prevW != null && curW.doubleValue() < prevW.doubleValue() - 0.25) {
                consecutiveDrops++;
            } else {
                break;
            }
        }

        // Yo-yo / oscillating load pattern over last 4 sessions (up -> down -> up or down -> up -> down without steady climb)
        boolean oscillating = false;
        BigDecimal bridgeWeight = null;
        if (sessions.size() >= 4) {
            List<SessionSnapshot> tail4 = sessions.subList(sessions.size() - 4, sessions.size());
            BigDecimal w0 = tail4.get(0).maxWeight();
            BigDecimal w1 = tail4.get(1).maxWeight();
            BigDecimal w2 = tail4.get(2).maxWeight();
            BigDecimal w3 = tail4.get(3).maxWeight();
            if (w0 != null && w1 != null && w2 != null && w3 != null) {
                double d1 = w1.doubleValue() - w0.doubleValue();
                double d2 = w2.doubleValue() - w1.doubleValue();
                double d3 = w3.doubleValue() - w2.doubleValue();
                boolean signFlips = (d1 > 1.0 && d2 < -1.0 && d3 > 1.0)
                        || (d1 < -1.0 && d2 > 1.0 && d3 < -1.0);
                if (signFlips) {
                    double lo = Math.min(Math.min(w0.doubleValue(), w1.doubleValue()), Math.min(w2.doubleValue(), w3.doubleValue()));
                    double hi = Math.max(Math.max(w0.doubleValue(), w1.doubleValue()), Math.max(w2.doubleValue(), w3.doubleValue()));
                    if (hi - lo >= (unit == WeightUnit.LB ? 5.0 : 4.0)) {
                        double mid = roundPractical((lo + hi) / 2.0, unit);
                        if (mid > lo && mid < hi) {
                            oscillating = true;
                            bridgeWeight = BigDecimal.valueOf(mid).setScale(1, RoundingMode.HALF_UP);
                        }
                    }
                }
            }
        }

        // Silent RPE drift fatigue (same weight over 3 sessions while RPE climbs >= 1.5 up to >= 9.0)
        boolean rpeDrift = false;
        if (sessions.size() >= 3) {
            SessionSnapshot s1 = sessions.get(sessions.size() - 3);
            SessionSnapshot s2 = sessions.get(sessions.size() - 2);
            SessionSnapshot s3 = sessions.get(sessions.size() - 1);
            if (s1.maxWeight() != null && s3.maxWeight() != null
                    && Math.abs(s1.maxWeight().doubleValue() - s3.maxWeight().doubleValue()) <= 0.5
                    && s1.avgRpe() != null && s2.avgRpe() != null && s3.avgRpe() != null) {
                double r1 = s1.avgRpe().doubleValue();
                double r2 = s2.avgRpe().doubleValue();
                double r3 = s3.avgRpe().doubleValue();
                if (r3 >= 9.0 && r3 >= r2 && r2 >= r1 && (r3 - r1) >= 1.5) {
                    rpeDrift = true;
                }
            }
        }

        // Repeated mid-session drop-off (starts heavy and strips >= 15% weight mid-session in >= 2 of last 3 sessions)
        int midSessionDropCount = 0;
        double sumAvgWorkW = 0.0;
        int avgWorkCount = 0;
        int checkStart = Math.max(0, sessions.size() - 3);
        for (int i = checkStart; i < sessions.size(); i++) {
            SessionSnapshot s = sessions.get(i);
            if (s.setCount() >= 3 && s.maxWeight() != null && s.minWeight() != null
                    && s.maxWeight().doubleValue() > 0
                    && s.minWeight().doubleValue() <= s.maxWeight().doubleValue() * 0.85) {
                midSessionDropCount++;
                if (s.avgWeight() != null) {
                    sumAvgWorkW += s.avgWeight().doubleValue();
                    avgWorkCount++;
                }
            }
        }
        boolean repeatedMidDrop = midSessionDropCount >= 2;
        BigDecimal sustainableWorkingWeight = (repeatedMidDrop && avgWorkCount > 0)
                ? BigDecimal.valueOf(roundPractical(sumAvgWorkW / avgWorkCount, unit)).setScale(1, RoundingMode.HALF_UP)
                : null;

        // Consistent easy RPE headroom (sandbagging detection: >= 2 consecutive sessions RPE <= 6.5 with solid reps)
        boolean consistentEasy = false;
        if (sessions.size() >= 2) {
            SessionSnapshot prev = sessions.get(sessions.size() - 2);
            SessionSnapshot cur = sessions.get(sessions.size() - 1);
            if (prev.avgRpe() != null && cur.avgRpe() != null
                    && prev.avgRpe().doubleValue() <= 6.5 && cur.avgRpe().doubleValue() <= 6.5
                    && cur.avgReps() != null && cur.avgReps().doubleValue() >= repRange.minReps() + 1
                    && prev.completedToEndRatio() >= 0.90 && cur.completedToEndRatio() >= 0.90) {
                consistentEasy = true;
            }
        }

        // Tonnage growth trend (recent 2 sessions vs prior 2 sessions)
        double tonnageGrowthPct = 0.0;
        if (sessions.size() >= 2) {
            SessionSnapshot latestS = sessions.get(sessions.size() - 1);
            SessionSnapshot baseS = sessions.get(Math.max(0, sessions.size() - 3));
            if (baseS.totalTonnage() != null && latestS.totalTonnage() != null
                    && baseS.totalTonnage().doubleValue() > 0) {
                tonnageGrowthPct = ((latestS.totalTonnage().doubleValue() - baseS.totalTonnage().doubleValue())
                        / baseS.totalTonnage().doubleValue()) * 100.0;
            }
        }

        return new UserProgressionPattern(
                successfulJumps,
                failedJumps,
                hadRecentFailedJump,
                avgSuccessJump,
                oscillating,
                bridgeWeight,
                consecutiveDrops,
                rpeDrift,
                repeatedMidDrop,
                sustainableWorkingWeight,
                consistentEasy,
                tonnageGrowthPct
        );
    }

    private static BigDecimal computePersonalizedProgressionWeight(
            BigDecimal currentWeight,
            LoadSafetyProfile safety,
            WeightUnit unit,
            UserProgressionPattern pattern
    ) {
        BigDecimal standardNext = computeSafeProgressionWeight(currentWeight, safety, unit);
        if (pattern == null || pattern.successfulJumpCount() < 2 || pattern.avgSuccessfulJumpWeight() == null) {
            return standardNext;
        }
        double cur = currentWeight.doubleValue();
        double stdStep = standardNext.doubleValue() - cur;
        double personalStep = pattern.avgSuccessfulJumpWeight().doubleValue();
        // Blend 50% user's proven comfortable jump + 50% biomechanical standard, clamped to safe step bounds
        double minStep = unit == WeightUnit.LB ? 2.5 : 1.0;
        double maxStep = Math.max(stdStep * 1.5, unit == WeightUnit.LB ? 10.0 : 5.0);
        double blendedStep = Math.max(minStep, Math.min(maxStep, (stdStep + personalStep) / 2.0));
        double candidate = cur + blendedStep;
        if (safety.safeProgressionCeiling() > cur) {
            candidate = Math.min(candidate, safety.safeProgressionCeiling());
        }
        return BigDecimal.valueOf(roundPractical(candidate, unit)).setScale(1, RoundingMode.HALF_UP);
    }

    private static BigDecimal computeSafeProgressionWeight(
            BigDecimal currentWeight,
            LoadSafetyProfile safety,
            WeightUnit unit
    ) {
        double cur = currentWeight.doubleValue();
        double step;
        if (unit == WeightUnit.LB) {
            step = switch (safety.exerciseRole()) {
                case "LOWER_COMPOUND" -> cur >= 150 ? 10.0 : 5.0;
                case "UPPER_COMPOUND" -> 5.0;
                default -> 2.5;
            };
        } else {
            step = switch (safety.exerciseRole()) {
                case "LOWER_COMPOUND" -> cur >= 80 ? 5.0 : 2.5;
                case "UPPER_COMPOUND" -> 2.5;
                case "ISOLATION", "UNILATERAL" -> cur >= 30 ? 2.0 : 1.0;
                case "SMALL_ISOLATION" -> 1.0;
                default -> 2.0;
            };
        }
        double candidate = cur + step;
        if (safety.safeProgressionCeiling() > cur) {
            candidate = Math.min(candidate, safety.safeProgressionCeiling());
        }
        return BigDecimal.valueOf(roundPractical(candidate, unit)).setScale(1, RoundingMode.HALF_UP);
    }

    private static BigDecimal computeMicroLoadWeight(
            BigDecimal currentWeight,
            LoadSafetyProfile safety,
            WeightUnit unit
    ) {
        double step = unit == WeightUnit.LB ? 2.5 : ("LOWER_COMPOUND".equals(safety.exerciseRole()) ? 2.0 : 1.0);
        double candidate = currentWeight.doubleValue() + step;
        double rounded = unit == WeightUnit.LB
                ? Math.round(candidate / 2.5) * 2.5
                : Math.round(candidate * 2.0) / 2.0; // true micro-load precision (0.5 / 1.0 kg)
        return BigDecimal.valueOf(rounded).setScale(1, RoundingMode.HALF_UP);
    }

    private static BigDecimal adjustWeight(
            BigDecimal currentWeight,
            double pctDelta,
            String role,
            WeightUnit unit,
            boolean allowZero
    ) {
        double raw = currentWeight.doubleValue() * (1.0 + pctDelta);
        double minVal = allowZero ? 0.0 : (unit == WeightUnit.LB ? 5.0 : 2.0);
        double rounded = Math.max(minVal, roundPractical(raw, unit));
        if (pctDelta < 0 && rounded >= currentWeight.doubleValue() && currentWeight.doubleValue() > minVal) {
            double step = unit == WeightUnit.LB ? 2.5 : ("LOWER_COMPOUND".equals(role) ? 2.5 : 1.0);
            rounded = Math.max(minVal, roundPractical(currentWeight.doubleValue() - step, unit));
        }
        return BigDecimal.valueOf(rounded).setScale(1, RoundingMode.HALF_UP);
    }

    private static BigDecimal resolveInitialSuggestedWeight(
            Exercise exercise,
            RepRange repRange,
            BigDecimal prescribedTargetWeight,
            LoadSafetyProfile safety,
            WeightUnit unit
    ) {
        if (prescribedTargetWeight != null && prescribedTargetWeight.compareTo(BigDecimal.ZERO) > 0) {
            return prescribedTargetWeight.setScale(1, RoundingMode.HALF_UP);
        }
        if (repRange != null && repRange.timeBased()) {
            return null;
        }
        if (exercise != null) {
            String eq = exercise.getEquipment() == null ? "" : exercise.getEquipment().toLowerCase(Locale.ROOT);
            String name = exercise.getNameEn() == null ? "" : exercise.getNameEn().toLowerCase(Locale.ROOT);
            if (eq.equals("body weight") || eq.equals("assisted") || eq.equals("band")
                    || eq.equals("resistance band") || eq.equals("roller")
                    || eq.equals("stability ball") || eq.equals("bosu ball")
                    || name.contains("plank") || name.contains("stretch")
                    || name.contains("circles") || name.contains("pose")
                    || name.contains("dead bug") || name.contains("bird dog")) {
                return null;
            }
        }
        double estimate = Math.max(unit == WeightUnit.LB ? 10.0 : 4.0, safety.recommendedMaxWeight() * 0.55);
        return BigDecimal.valueOf(roundPractical(estimate, unit)).setScale(1, RoundingMode.HALF_UP);
    }

    private static double roundPractical(double value, WeightUnit unit) {
        if (unit == WeightUnit.LB) {
            return Math.round(value / 2.5) * 2.5;
        }
        if (value < 20.0) {
            return Math.round(value * 2.0) / 2.0; // 0.5 kg increments for small dumbbells/isolations
        }
        return Math.round(value / 2.5) * 2.5; // 2.5 kg practical barbell/machine plates
    }

    private static BigDecimal calculateE1Rm(BigDecimal weight, Integer reps) {
        if (weight == null || weight.compareTo(BigDecimal.ZERO) <= 0 || reps == null || reps <= 0) {
            return null;
        }
        if (reps == 1) {
            return weight.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal factor = BigDecimal.ONE.add(BigDecimal.valueOf(reps).divide(THIRTY, 6, RoundingMode.HALF_UP));
        return weight.multiply(factor).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal averageDecimals(List<BigDecimal> values) {
        BigDecimal sum = BigDecimal.ZERO;
        int count = 0;
        for (BigDecimal v : values) {
            if (v != null) {
                sum = sum.add(v);
                count++;
            }
        }
        return count > 0 ? sum.divide(BigDecimal.valueOf(count), 1, RoundingMode.HALF_UP) : null;
    }

    private static int actionPriority(CoachAction action) {
        return switch (action) {
            case REDUCE_LOAD_TOO_HEAVY -> 1;
            case DELOAD_FATIGUE -> 2;
            case INCREASE_LOAD -> 3;
            case RAMP_UP_RETURN -> 4;
            case PLATEAU_BREAK -> 5;
            case ACCUMULATE_REPS -> 6;
            case CALIBRATE_INITIAL -> 7;
        };
    }

    private static int safeParseInt(String s, int fallback) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private static String pickExerciseName(Exercise exercise, AppLanguage lang) {
        if (exercise == null) {
            return "";
        }
        return switch (lang) {
            case PT_BR -> nonBlank(exercise.getNamePt(), exercise.getNameEn());
            case EN -> nonBlank(exercise.getNameEn(), exercise.getNamePt());
            case ES -> nonBlank(exercise.getNameEs(), nonBlank(exercise.getNamePt(), exercise.getNameEn()));
        };
    }

    private static String nonBlank(String a, String fallback) {
        return (a != null && !a.isBlank()) ? a : (fallback != null ? fallback : "");
    }

    private static String formatWeight(BigDecimal w, String unit) {
        if (w == null) {
            return "—";
        }
        return formatNumber(w) + " " + unit;
    }

    private static String formatNumber(BigDecimal n) {
        if (n == null) {
            return "0";
        }
        BigDecimal stripped = n.stripTrailingZeros();
        return stripped.scale() <= 0 ? stripped.toPlainString() : n.setScale(1, RoundingMode.HALF_UP).toPlainString();
    }

    private static String localize(AppLanguage lang, String pt, String en, String es) {
        return switch (lang) {
            case PT_BR -> pt;
            case EN -> en;
            case ES -> es;
        };
    }
}
