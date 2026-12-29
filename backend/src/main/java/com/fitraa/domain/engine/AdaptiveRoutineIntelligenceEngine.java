package com.fitraa.domain.engine;

import com.fitraa.domain.engine.ExerciseBiomechanicsClassifier.BiomechanicsProfile;
import com.fitraa.domain.engine.HumanKinesiologyAndExerciseBrain;
import com.fitraa.domain.engine.InjuryGuardrailEngine.InjuryArea;
import com.fitraa.domain.engine.SportsMedicineKnowledgeEngine;
import com.fitraa.domain.engine.SportsMedicineKnowledgeEngine.MedicalTrainingProfile;
import com.fitraa.domain.engine.SportsPerformanceCatalog.SportPhysiologyBrief;
import com.fitraa.domain.engine.SportsPerformanceCatalog.SportProfile;
import com.fitraa.domain.model.WorkoutItemRole;
import com.fitraa.domain.engine.ProgressionCoachEngine.CoachAction;
import com.fitraa.domain.engine.ProgressionCoachEngine.ExerciseCoachRecommendation;
import com.fitraa.domain.engine.ProgressionCoachEngine.SystemicCoachOverview;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.EquipmentAccess;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.FitnessLevel;
import com.fitraa.domain.model.RecoveryCapacity;
import com.fitraa.domain.model.SplitDay;
import com.fitraa.domain.model.TrainingLog;
import com.fitraa.domain.model.TrainingLogStatus;
import com.fitraa.domain.model.User;
import com.fitraa.domain.model.WorkoutItem;
import com.fitraa.domain.model.WorkoutSetLog;
import com.fitraa.domain.model.WorkoutSplit;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Deep evidence-based Adaptive Routine Intelligence & Athlete Profiling Engine.
 *
 * Continuously studies the user's training history, adherence, fatigue, volume landmarks
 * (MEV / MAV / MRV), mesocycle duration, and exercise stagnation to:
 *  - Diagnose weekly volume per muscle group
 *  - Recommend specific exercise substitutions with biomechanical equivalents
 *  - Detect when a routine has aged (>= 6–8 weeks) or mismatched real adherence and needs evolution
 *  - Provide contextual, athlete-specific sports-science coaching answers
 */
public final class AdaptiveRoutineIntelligenceEngine {

    private static final List<String> TRACKED_MUSCLES = List.of(
            "pectorals", "lats", "upper back", "quads", "hamstrings",
            "glutes", "delts", "biceps", "triceps", "calves", "abs"
    );

    public enum MesocyclePhase {
        CALIBRATION,
        ACCUMULATION,
        OVERREACHING,
        DELOAD_NEEDED,
        EVOLUTION_READY
    }

    public enum VolumeZone {
        UNDER_MEV,
        OPTIMAL_MAV,
        NEAR_MRV,
        OVER_MRV
    }

    public record MuscleVolumeStatus(
            String muscleKey,
            String muscleLabel,
            int avgWeeklySets,
            int mev,
            int mav,
            int mrv,
            VolumeZone zone,
            int weeklyWorkoutsCount
    ) {
    }

    public record ExerciseSwapSuggestion(
            UUID splitDayId,
            String splitDayName,
            UUID workoutItemId,
            UUID currentExerciseId,
            String currentExerciseName,
            UUID suggestedExerciseId,
            String suggestedExerciseName,
            String reasonCode,
            String reasonText
    ) {
    }

    public record RoutineAssistanceAlert(
            String code,
            String severity,
            String title,
            String detail,
            String actionHint
    ) {
    }

    public record AthleteIntelligenceReport(
            MesocyclePhase mesocyclePhase,
            String phaseLabel,
            int weeksOnCurrentRoutine,
            int adherencePctLast28Days,
            BigDecimal avgSessionsPerWeek,
            int plannedDaysPerWeek,
            boolean routineEvolutionRecommended,
            String evolutionHeadline,
            String evolutionSummary,
            List<MuscleVolumeStatus> muscleVolumes,
            List<ExerciseSwapSuggestion> swapSuggestions,
            List<RoutineAssistanceAlert> assistanceAlerts
    ) {
    }

    public record CoachAnswer(
            String topic,
            String headline,
            String answer,
            List<String> actionableSteps
    ) {
    }

    private AdaptiveRoutineIntelligenceEngine() {
    }

    public static AthleteIntelligenceReport studyAthlete(
            User user,
            WorkoutSplit activeSplit,
            List<SplitDay> activeSplitDays,
            Map<UUID, List<WorkoutItem>> itemsBySplitDayId,
            List<TrainingLog> allUserLogs,
            List<WorkoutSetLog> allUserSets,
            SystemicCoachOverview coachOverview,
            Map<UUID, Exercise> exercisesById,
            List<Exercise> fullCatalog,
            LocalDate today,
            AppLanguage language
    ) {
        AppLanguage lang = language != null ? language : (user != null ? user.getAppLanguage() : AppLanguage.PT_BR);
        FitnessLevel level = user != null && user.getFitnessLevel() != null ? user.getFitnessLevel() : FitnessLevel.INTERMEDIATE;
        RecoveryCapacity recovery = user != null && user.getRecoveryCapacity() != null ? user.getRecoveryCapacity() : RecoveryCapacity.MODERATE;

        // 1. Weeks on current routine
        int weeksOnRoutine = 0;
        if (activeSplit != null && activeSplit.getCreatedAt() != null) {
            LocalDate createdDate = activeSplit.getCreatedAt().atZone(ZoneOffset.UTC).toLocalDate();
            weeksOnRoutine = (int) Math.max(1, ChronoUnit.WEEKS.between(createdDate, today) + 1);
        }

        // 2. Adherence & real weekly frequency (last 28 days)
        LocalDate cutoff28 = today.minusDays(28);
        int completed28 = 0;
        int scheduledOrDecided28 = 0;
        Map<Integer, Integer> skippedByDow = new HashMap<>();
        Map<UUID, LocalDate> logDateById = new HashMap<>(allUserLogs.size());

        for (TrainingLog tl : allUserLogs) {
            logDateById.put(tl.getId(), tl.getScheduledDate());
            LocalDate d = tl.getScheduledDate();
            if (!d.isBefore(cutoff28) && !d.isAfter(today)) {
                if (tl.getStatus() == TrainingLogStatus.COMPLETED) {
                    completed28++;
                    scheduledOrDecided28++;
                } else if (tl.getStatus() == TrainingLogStatus.SKIPPED) {
                    scheduledOrDecided28++;
                    skippedByDow.merge(d.getDayOfWeek().getValue(), 1, Integer::sum);
                } else if (tl.getStatus() == TrainingLogStatus.PLANNED && d.isBefore(today)) {
                    scheduledOrDecided28++;
                    skippedByDow.merge(d.getDayOfWeek().getValue(), 1, Integer::sum);
                }
            }
        }

        int adherencePct = scheduledOrDecided28 > 0
                ? (int) Math.round((completed28 * 100.0) / scheduledOrDecided28)
                : 100;
        BigDecimal avgSessionsPerWeek = BigDecimal.valueOf(completed28 / 4.0).setScale(1, RoundingMode.HALF_UP);
        int plannedDaysPerWeek = activeSplit != null ? activeSplit.getDaysPerWeek() : 0;

        // 3. Weekly muscle volume analysis (last 28 days -> avg weekly direct sets + 0.5x secondary)
        Map<String, Double> setsLast28ByMuscle = new HashMap<>();
        int activeWeeks = Math.max(1, Math.min(4, completed28 > 0 ? Math.max(1, (int) Math.ceil(completed28 / Math.max(1.0, Math.min(4, plannedDaysPerWeek > 0 ? plannedDaysPerWeek : 3)))) : 1));
        for (WorkoutSetLog s : allUserSets) {
            LocalDate d = logDateById.get(s.getTrainingLogId());
            if (d == null || d.isBefore(cutoff28) || d.isAfter(today)) {
                continue;
            }
            Exercise ex = exercisesById.get(s.getExerciseId());
            if (ex == null) continue;
            String primary = DailyCustomWorkoutEngine.canonicalBucket(ex.getTargetMuscle());
            setsLast28ByMuscle.merge(primary, 1.0, Double::sum);
            if (ex.getSecondaryMuscles() != null) {
                for (String sec : ex.getSecondaryMuscles()) {
                    String secBucket = DailyCustomWorkoutEngine.canonicalBucket(sec);
                    if (!secBucket.equals(primary) && TRACKED_MUSCLES.contains(secBucket)) {
                        setsLast28ByMuscle.merge(secBucket, 0.5, Double::sum);
                    }
                }
            }
        }

        // Also compute planned weekly sets & weekly training sessions per muscle group from active split
        Map<String, Double> plannedWeeklyByMuscle = new HashMap<>();
        Map<String, Integer> weeklyWorkoutsByMuscle = new HashMap<>();
        if (activeSplitDays != null) {
            for (SplitDay sd : activeSplitDays) {
                if (sd.isRestDay()) continue;
                Set<String> musclesHitInDay = new HashSet<>();
                for (WorkoutItem item : itemsBySplitDayId.getOrDefault(sd.getId(), List.of())) {
                    Exercise ex = exercisesById.get(item.getExerciseId());
                    if (ex == null) continue;
                    String primary = DailyCustomWorkoutEngine.canonicalBucket(ex.getTargetMuscle());
                    plannedWeeklyByMuscle.merge(primary, (double) item.getSetsCount(), Double::sum);
                    musclesHitInDay.add(primary);
                }
                for (String m : musclesHitInDay) {
                    weeklyWorkoutsByMuscle.merge(m, 1, Integer::sum);
                }
            }
        }

        List<MuscleVolumeStatus> muscleVolumes = new ArrayList<>();
        List<String> underMevMuscles = new ArrayList<>();
        List<String> overMrvMuscles = new ArrayList<>();

        for (String bucket : TRACKED_MUSCLES) {
            int mev = DailyCustomWorkoutEngine.targetWeeklyMev(bucket, level);
            int mav = mev + (level == FitnessLevel.BEGINNER ? 4 : 6);
            int mrv = mav + (recovery == RecoveryCapacity.LOW ? 2 : (recovery == RecoveryCapacity.HIGH ? 6 : 4));

            int weeklyAvg = completed28 >= 3
                    ? (int) Math.round(setsLast28ByMuscle.getOrDefault(bucket, 0.0) / activeWeeks)
                    : (int) Math.round(plannedWeeklyByMuscle.getOrDefault(bucket, 0.0));

            VolumeZone zone;
            if (weeklyAvg < mev) {
                zone = VolumeZone.UNDER_MEV;
                underMevMuscles.add(DailyCustomWorkoutEngine.bucketLabel(bucket, lang));
            } else if (weeklyAvg <= mav) {
                zone = VolumeZone.OPTIMAL_MAV;
            } else if (weeklyAvg <= mrv) {
                zone = VolumeZone.NEAR_MRV;
            } else {
                zone = VolumeZone.OVER_MRV;
                overMrvMuscles.add(DailyCustomWorkoutEngine.bucketLabel(bucket, lang));
            }
            muscleVolumes.add(new MuscleVolumeStatus(
                    bucket,
                    DailyCustomWorkoutEngine.bucketLabel(bucket, lang),
                    weeklyAvg,
                    mev,
                    mav,
                    mrv,
                    zone,
                    weeklyWorkoutsByMuscle.getOrDefault(bucket, 0)
            ));
        }

        // 4. Identify exercises that should be rotated/substituted
        Map<UUID, ExerciseCoachRecommendation> recByExId = new HashMap<>();
        if (coachOverview != null && coachOverview.recommendations() != null) {
            for (ExerciseCoachRecommendation r : coachOverview.recommendations()) {
                recByExId.put(r.exerciseId(), r);
            }
        }

        Set<UUID> allCurrentSplitExIds = new HashSet<>();
        if (itemsBySplitDayId != null) {
            for (List<WorkoutItem> list : itemsBySplitDayId.values()) {
                for (WorkoutItem wi : list) {
                    allCurrentSplitExIds.add(wi.getExerciseId());
                }
            }
        }

        EquipmentAccess access = user != null && user.getEquipmentAccess() != null
                ? user.getEquipmentAccess()
                : EquipmentAccess.FULL_GYM;
        Set<InjuryArea> userInjuries = InjuryGuardrailEngine.parseFlags(
                user != null ? user.getInjuriesLimitations() : List.of()
        );
        List<String> missingGym = user != null && user.getMissingGymEquipment() != null
                ? user.getMissingGymEquipment()
                : List.of();
        List<String> homeGear = user != null && user.getHomeEquipment() != null
                ? user.getHomeEquipment()
                : List.of();
        MedicalTrainingProfile medicalProfile = SportsMedicineKnowledgeEngine.evaluateForUser(user);
        List<SportProfile> userSports = SportsPerformanceCatalog.parseSports(
                user != null ? user.getPracticedSports() : List.of()
        );
        String userSportFocus = SportsPerformanceCatalog.normalizeSportFocus(
                user != null ? user.getSportFocus() : null
        );
        List<ExerciseSwapSuggestion> swapSuggestions = new ArrayList<>();
        Set<UUID> alreadySuggested = new HashSet<>();
        int injuryConflictCount = 0;
        int missingEquipmentConflictCount = 0;
        int homeEquipmentConflictCount = 0;
        int medicalConflictCount = 0;

        if (activeSplitDays != null) {
            for (SplitDay sd : activeSplitDays) {
                if (sd.isRestDay()) continue;
                for (WorkoutItem item : itemsBySplitDayId.getOrDefault(sd.getId(), List.of())) {
                    // Never falsely flag explicit Mobility or Warm-Up drills for load plateau or rotation
                    if (item.getItemRole() == WorkoutItemRole.MOBILITY || item.getItemRole() == WorkoutItemRole.WARMUP) {
                        continue;
                    }
                    Exercise current = exercisesById.get(item.getExerciseId());
                    if (current == null) continue;
                    ExerciseCoachRecommendation rec = recByExId.get(item.getExerciseId());
                    BiomechanicsProfile currentBio = ExerciseBiomechanicsClassifier.classify(current);

                    boolean isInjuryConflict = !userInjuries.isEmpty()
                            && InjuryGuardrailEngine.isContraindicated(current, currentBio, userInjuries, false);
                    boolean isMissingEquipConflict = access == EquipmentAccess.FULL_GYM
                            && !missingGym.isEmpty()
                            && !EquipmentCatalog.isAllowedInGym(current, missingGym);
                    boolean isHomeEquipConflict = access != EquipmentAccess.FULL_GYM
                            && !homeGear.isEmpty()
                            && !EquipmentCatalog.isAllowedAtHome(current, homeGear);
                    boolean isMedicalConflict = SportsMedicineKnowledgeEngine.scoreMedicalSuitability(
                            current, currentBio, medicalProfile) <= -50;
                    boolean isPlateau = rec != null && rec.action() == CoachAction.PLATEAU_BREAK;
                    boolean isChronicFatigue = rec != null && rec.action() == CoachAction.DELOAD_FATIGUE && rec.sessionsAnalyzed() >= 3;
                    boolean isRepeatedOverload = rec != null && rec.action() == CoachAction.REDUCE_LOAD_TOO_HEAVY && rec.sessionsAnalyzed() >= 3;
                    boolean isStaleMesocycle = weeksOnRoutine >= 8 && rec != null && rec.sessionsAnalyzed() >= 6
                            && rec.action() != CoachAction.INCREASE_LOAD;

                    if (isInjuryConflict) injuryConflictCount++;
                    if (isMissingEquipConflict) missingEquipmentConflictCount++;
                    if (isHomeEquipConflict) homeEquipmentConflictCount++;
                    if (isMedicalConflict) medicalConflictCount++;

                    if (isInjuryConflict || isMissingEquipConflict || isHomeEquipConflict || isMedicalConflict
                            || isPlateau || isChronicFatigue || isRepeatedOverload || isStaleMesocycle) {
                        Exercise substitute = findBestSubstitute(
                                current, fullCatalog, allCurrentSplitExIds, alreadySuggested, access,
                                missingGym, homeGear, userInjuries, medicalProfile, userSports, userSportFocus,
                                isInjuryConflict || isMissingEquipConflict || isHomeEquipConflict || isMedicalConflict
                        );
                        if (substitute != null) {
                            alreadySuggested.add(substitute.getId());
                            String reasonCode = isInjuryConflict
                                    ? "INJURY_PROTECTION"
                                    : (isMissingEquipConflict
                                            ? "MISSING_EQUIPMENT"
                                            : (isHomeEquipConflict
                                                    ? "HOME_EQUIPMENT_MISMATCH"
                                                    : (isMedicalConflict
                                                            ? "MEDICAL_SAFETY_UPGRADE"
                                                            : (isPlateau ? "PLATEAU"
                                                                    : (isChronicFatigue ? "HIGH_FATIGUE"
                                                                            : (isRepeatedOverload ? "STABILITY_UPGRADE" : "MESOCYCLE_ROTATION"))))));
                            String reasonText = buildSwapReason(lang, reasonCode, pickName(current, lang), pickName(substitute, lang), weeksOnRoutine);
                            swapSuggestions.add(new ExerciseSwapSuggestion(
                                    sd.getId(),
                                    sd.getName(),
                                    item.getId(),
                                    current.getId(),
                                    pickName(current, lang),
                                    substitute.getId(),
                                    pickName(substitute, lang),
                                    reasonCode,
                                    reasonText
                            ));
                        }
                    }
                }
            }
        }

        // 5. Routine-level assistance alerts
        List<RoutineAssistanceAlert> alerts = new ArrayList<>();

        if (homeEquipmentConflictCount > 0) {
            alerts.add(new RoutineAssistanceAlert(
                    "HOME_EQUIPMENT_CONFLICT",
                    "WARNING",
                    tr(lang,
                            homeEquipmentConflictCount + " exercício(s) pedem equipamento ausente na sua casa",
                            homeEquipmentConflictCount + " exercise(s) require equipment missing from your home setup",
                            homeEquipmentConflictCount + " ejercicio(s) requieren equipo ausente en tu casa"),
                    tr(lang,
                            "Sua ficha atual inclui movimentos que dependem de equipamentos não marcados em Configurar Casa.",
                            "Your active routine includes movements requiring gear not enabled in Home Setup.",
                            "Tu rutina incluye movimientos con equipo no configurado en tu casa."),
                    tr(lang,
                            "Use as sugestões de troca acima para ajustar para o que você tem disponível em casa.",
                            "Apply the smart swaps above to match your configured home gear.",
                            "Usa las sugerencias de cambio arriba para adaptarlo a tu equipo.")
            ));
        }

        if (medicalConflictCount > 0) {
            alerts.add(new RoutineAssistanceAlert(
                    "MEDICAL_CLINICAL_GUARD",
                    "WARNING",
                    tr(lang,
                            medicalConflictCount + " exercício(s) podem ser mais confortáveis e seguros para o seu perfil",
                            medicalConflictCount + " exercise(s) can be swapped for safer clinical alternatives",
                            medicalConflictCount + " ejercicio(s) pueden cambiarse por opciones más seguras"),
                    tr(lang,
                            "Considerando seu perfil clínico, idade, IMC e articulações, encontramos variações mais estáveis com o mesmo ganho muscular e menor risco.",
                            "Based on your clinical profile, age, BMI, and joint health, we found more stable variations delivering the same muscular stimulus with lower strain.",
                            "Según tu perfil clínico, edad e IMC, encontramos variaciones más estables con menor riesgo."),
                    tr(lang,
                            "Confira as substituições sugeridas acima para proteger articulações e sistema cardiovascular.",
                            "Review the suggested swaps above to protect joints and cardiovascular load.",
                            "Revisa las sustituciones sugeridas arriba.")
            ));
        }

        if (missingEquipmentConflictCount > 0) {
            alerts.add(new RoutineAssistanceAlert(
                    "MISSING_EQUIPMENT_CONFLICT",
                    "WARNING",
                    tr(lang,
                            missingEquipmentConflictCount + " exercício(s) usam aparelho marcado como ausente na sua academia",
                            missingEquipmentConflictCount + " exercise(s) use equipment marked missing at your gym",
                            missingEquipmentConflictCount + " ejercicio(s) usan aparatos ausentes en tu gimnasio"),
                    tr(lang,
                            "Detectamos na sua rotina ativa exercícios que dependem de aparelhos que você marcou como indisponíveis em Configurar Academia.",
                            "Your active routine includes exercises requiring machines marked unavailable in Gym Setup.",
                            "Tu rutina activa incluye máquinas marcadas como ausentes en Configurar Gimnasio."),
                    tr(lang,
                            "Use as sugestões de troca acima para substituir por equivalentes disponíveis na sua academia.",
                            "Use the swap suggestions above to replace them with available gym equivalents.",
                            "Usa las sugerencias de cambio arriba para sustituirlos.")
            ));
        }

        if (injuryConflictCount > 0) {
            alerts.add(new RoutineAssistanceAlert(
                    "INJURY_CONFLICT",
                    "ALERT",
                    tr(lang,
                            injuryConflictCount + " exercício(s) pedem atenção pela sua ficha de lesões",
                            injuryConflictCount + " exercise(s) conflict with your recorded injuries",
                            injuryConflictCount + " ejercicio(s) requieren atención por tus lesiones"),
                    tr(lang,
                            "Sua ficha registra sensibilidade articular e alguns movimentos da rotina atual sobrecarregam essa região.",
                            "Your profile lists joint sensitivities and some lifts in your active routine place high stress on those areas.",
                            "Tu ficha registra sensibilidad articular y algunos movimientos actuales sobrecargan esa zona."),
                    tr(lang,
                            "Use os botões de troca inteligente acima para substituir por variações seguras para as articulações.",
                            "Use the smart swap buttons above to switch to joint-friendly equivalents.",
                            "Usa las sugerencias de cambio arriba para elegir variaciones seguras.")
            ));
        }

        if (coachOverview != null && coachOverview.readiness() == ProgressionCoachEngine.SystemicReadiness.DELOAD_RECOMMENDED) {
            alerts.add(new RoutineAssistanceAlert(
                    "DELOAD_WINDOW",
                    "ALERT",
                    tr(lang, "Semana leve de recuperação recomendada", "Recovery week recommended", "Semana de descarga recomendada"),
                    coachOverview.advice(),
                    tr(lang, "Reduza cerca de 1/3 das séries (ex.: de 4 para 2–3) ou diminua 10–15% das cargas por 5 a 7 dias treinando com folga.",
                            "Cut working sets by ~35% or lower loads by 10–15% for 5–7 days keeping a comfortable rep reserve.",
                            "Reduce ~35% de series o 10–15% de cargas durante 5–7 días entrenando con margen.")
            ));
        }

        if (plannedDaysPerWeek >= 4 && completed28 >= 4 && avgSessionsPerWeek.doubleValue() <= plannedDaysPerWeek - 1.5) {
            int suggestedDays = Math.max(2, (int) Math.round(avgSessionsPerWeek.doubleValue()));
            alerts.add(new RoutineAssistanceAlert(
                    "SPLIT_FREQUENCY_MISMATCH",
                    "WARNING",
                    tr(lang,
                            "Frequência real abaixo da ficha (" + avgSessionsPerWeek + " vs " + plannedDaysPerWeek + "x/sem)",
                            "Actual frequency below split (" + avgSessionsPerWeek + " vs " + plannedDaysPerWeek + "x/wk)",
                            "Frecuencia real por debajo de la rutina (" + avgSessionsPerWeek + " vs " + plannedDaysPerWeek + "x/sem)"),
                    tr(lang,
                            "Nos últimos 28 dias você treinou em média " + avgSessionsPerWeek + " dias/semana em uma ficha de " + plannedDaysPerWeek + " dias. Isso faz alguns músculos ficarem mais de 10 dias sem estímulo.",
                            "Over the last 28 days you averaged " + avgSessionsPerWeek + " sessions/week on a " + plannedDaysPerWeek + "-day split, leaving muscles under-stimulated.",
                            "En los últimos 28 días promediaste " + avgSessionsPerWeek + " sesiones/semana en una rutina de " + plannedDaysPerWeek + " días."),
                    tr(lang,
                            "Considere ajustar sua rotina para " + suggestedDays + " dias/semana (ex.: Full Body ou Upper/Lower) para manter estímulo constante.",
                            "Consider shifting to a " + suggestedDays + "-day split (Full Body or Upper/Lower) for consistent weekly frequency.",
                            "Considera cambiar a una división de " + suggestedDays + " días/semana.")
            ));
        }

        if (!underMevMuscles.isEmpty() && completed28 >= 3) {
            String list = String.join(", ", underMevMuscles.stream().limit(4).toList());
            alerts.add(new RoutineAssistanceAlert(
                    "UNDER_MEV_VOLUME",
                    "INFO",
                    tr(lang, "Grupos abaixo do Volume Mínimo Efetivo (MEV)", "Muscles below Minimum Effective Volume (MEV)", "Grupos bajo el Volumen Mínimo Efectivo"),
                    tr(lang,
                            "Nas últimas semanas, " + list + " ficaram abaixo da faixa mínima de séries semanais para hipertrofia ótima.",
                            "In recent weeks, " + list + " stayed below minimum weekly working sets for optimal growth.",
                            "En las últimas semanas, " + list + " estuvieron por debajo de las series semanales mínimas."),
                    tr(lang,
                            "Use o 'Treino do Dia Personalizado' em um dia livre ou evolua sua rotina adicionando 2–3 séries semanais nesses grupos.",
                            "Use 'Custom Daily Workout' on a free day or evolve your routine with +2–3 weekly sets for these muscles.",
                            "Usa el 'Entreno Personalizado' en un día libre o añade 2–3 series semanales.")
            ));
        }

        if (!overMrvMuscles.isEmpty() && completed28 >= 3) {
            String list = String.join(", ", overMrvMuscles.stream().limit(3).toList());
            alerts.add(new RoutineAssistanceAlert(
                    "OVER_MRV_VOLUME",
                    "WARNING",
                    tr(lang, "Volume próximo ou acima do limite recuperável (MRV)", "Volume near or above Maximum Recoverable Volume (MRV)", "Volumen sobre el límite recuperable (MRV)"),
                    tr(lang,
                            "O volume semanal acumulado em " + list + " está muito alto para sua capacidade de recuperação atual.",
                            "Weekly set volume in " + list + " is exceeding your current recovery ceiling.",
                            "El volumen semanal en " + list + " supera tu capacidad actual de recuperación."),
                    tr(lang,
                            "Remova 1–2 séries redundantes nesses grupos para recuperar a progressão de cargas.",
                            "Trim 1–2 junk-volume sets in those muscles to unlock load progression.",
                            "Recorta 1–2 series redundantes para recuperar progresión.")
            ));
        }

        if (!skippedByDow.isEmpty()) {
            Map.Entry<Integer, Integer> worstDay = skippedByDow.entrySet().stream()
                    .max(Map.Entry.comparingByValue())
                    .orElse(null);
            if (worstDay != null && worstDay.getValue() >= 2) {
                alerts.add(new RoutineAssistanceAlert(
                        "RECURRING_MISSED_DAY",
                        "INFO",
                        tr(lang, "Padrão de faltas detectado na semana", "Recurring missed weekday detected", "Patrón de faltas detectado"),
                        tr(lang,
                                "Você pulou ou não concluiu " + worstDay.getValue() + " treinos neste dia da semana no último mês.",
                                "You missed " + worstDay.getValue() + " scheduled workouts on this weekday over the past month.",
                                "Faltaste a " + worstDay.getValue() + " entrenamientos en este día durante el último mes."),
                        tr(lang,
                                "Quando não puder ir à academia nesse dia, use o botão 'Treino em Casa' ou realoque o treino na aba Rotinas.",
                                "Use 'Home Workout' on busy days or shift this workout to a more reliable weekday.",
                                "Usa 'Entreno en Casa' o mueve esta sesión a otro día de la semana.")
                ));
            }
        }

        // Structural Push vs Pull Balance Check (protects shoulder health & posture)
        double pushSets = plannedWeeklyByMuscle.getOrDefault("pectorals", 0.0)
                + plannedWeeklyByMuscle.getOrDefault("delts", 0.0) * 0.5;
        double pullSets = plannedWeeklyByMuscle.getOrDefault("lats", 0.0)
                + plannedWeeklyByMuscle.getOrDefault("upper back", 0.0);
        if (pushSets >= 10.0 && pullSets > 0 && pushSets > pullSets * 1.65) {
            alerts.add(new RoutineAssistanceAlert(
                    "PUSH_PULL_IMBALANCE",
                    "WARNING",
                    tr(lang, "Mais volume de empurrar do que de puxar", "More pushing volume than pulling", "Más volumen de empuje que de tirón"),
                    tr(lang,
                            "Sua rotina tem cerca de " + Math.round(pushSets) + " séries semanais de empurrar para " + Math.round(pullSets)
                                    + " de costas/puxar. Equilibrar essa proporção protege os ombros e melhora a postura.",
                            "Your routine schedules ~" + Math.round(pushSets) + " weekly pushing sets vs " + Math.round(pullSets)
                                    + " pulling sets. Balancing this ratio protects shoulder health.",
                            "Tu rutina tiene ~" + Math.round(pushSets) + " series de empuje frente a " + Math.round(pullSets) + " de tirón."),
                    tr(lang,
                            "Adicione 2–3 séries semanais de remada ou face pull para equilibrar a linha dos ombros.",
                            "Add 2–3 weekly sets of rows or face pulls to keep shoulders balanced.",
                            "Añade 2–3 series semanales de remo o face pull para cuidar tus hombros.")
            ));
        }

        // Structural Lower-Body Anterior vs Posterior Balance Check (protects knees, ACL & hamstrings)
        double quadSets = plannedWeeklyByMuscle.getOrDefault("quads", 0.0);
        double posteriorLegSets = plannedWeeklyByMuscle.getOrDefault("hamstrings", 0.0)
                + plannedWeeklyByMuscle.getOrDefault("glutes", 0.0) * 0.5;
        if (quadSets >= 8.0 && posteriorLegSets < quadSets * 0.5) {
            alerts.add(new RoutineAssistanceAlert(
                    "QUAD_HAMSTRING_IMBALANCE",
                    "WARNING",
                    tr(lang, "Desequilíbrio entre frente e trás da coxa", "Quad vs hamstring volume imbalance", "Desequilibrio cuádriceps vs isquiotibiales"),
                    tr(lang,
                            "Sua ficha tem cerca de " + Math.round(quadSets) + " séries de quadríceps para apenas " + Math.round(posteriorLegSets)
                                    + " de cadeia posterior. Posteriores fortes protegem joelhos, LCA e lombar.",
                            "Your split schedules ~" + Math.round(quadSets) + " quad sets vs only " + Math.round(posteriorLegSets)
                                    + " posterior-chain sets. Balanced hamstrings protect knees and ACL.",
                            "Tu rutina tiene mucho más cuádriceps que cadena posterior; equilibrarlos protege rodillas y LCA."),
                    tr(lang,
                            "Inclua 3–4 séries semanais de mesa/cadeira flexora ou stiff/RDL controlado.",
                            "Add 3–4 weekly sets of leg curls or Romanian deadlifts.",
                            "Añade 3–4 series semanales de curl femoral o peso muerto rumano.")
            ));
        }

        // Clinical / Medical Sports Physiology Guardrail Audit (High BMI, Masters 50+, Sleep/CNS recovery)
        if (user != null) {
            if (medicalProfile.cnsEndocrineRecoveryGuard() && overMrvMuscles.isEmpty() && completed28 >= 4) {
                alerts.add(new RoutineAssistanceAlert(
                        "MEDICAL_CNS_SLEEP_GUARD",
                        "INFO",
                        tr(lang, "Atenção ao sono e recuperação do sistema nervoso", "Watch sleep & nervous-system recovery", "Cuida el sueño y recuperación"),
                        tr(lang,
                                "Com sono curto ou estresse elevado, o corpo acumula fadiga mais rápido e ganha menos força/massa se você for até a falha em todas as séries.",
                                "With short sleep or high stress, systemic fatigue accumulates faster when pushing every set to failure.",
                                "Con poco sueño o estrés alto, la fatiga sistémica sube más rápido si entrenas siempre al fallo."),
                        tr(lang,
                                "Mantenha 1–2 repetições na reserva e priorize exercícios estáveis até normalizar o descanso.",
                                "Leave 1–2 reps in reserve and favor stable lifts until sleep recovers.",
                                "Deja 1–2 repeticiones en reserva hasta recuperar el descanso.")
                ));
            }
        }

        // Sport-specific routine coverage & mobility audit for Brazil's 12 sports
        if (!userSports.isEmpty() && activeSplitDays != null && !activeSplitDays.isEmpty()) {
            boolean hasMobilityOrWarmup = false;
            for (List<WorkoutItem> dayItems : itemsBySplitDayId.values()) {
                for (WorkoutItem wi : dayItems) {
                    if (wi.getItemRole() == WorkoutItemRole.MOBILITY || wi.getItemRole() == WorkoutItemRole.WARMUP) {
                        hasMobilityOrWarmup = true;
                        break;
                    }
                }
            }
            String sportNames = SportsPerformanceCatalog.joinSportNames(userSports, lang);
            if (!hasMobilityOrWarmup) {
                alerts.add(new RoutineAssistanceAlert(
                        "SPORT_MOBILITY_MISSING",
                        "INFO",
                        tr(lang, "Adicione mobilidade para seu esporte (" + sportNames + ")",
                                "Add sport mobility (" + sportNames + ")",
                                "Añade movilidad para tu deporte (" + sportNames + ")"),
                        tr(lang,
                                "Sua rotina atual não tem exercícios classificados como Mobilidade ou Aquecimento. Para quem pratica " + sportNames + ", 5 minutos de mobilidade articular antes do treino aumentam rendimento e reduzem lesões.",
                                "Your current routine has no Mobility or Warm-up items. Athletes practicing " + sportNames + " benefit strongly from 5 minutes of targeted joint prep.",
                                "Tu rutina no incluye movilidad ni calentamiento para " + sportNames + "."),
                        tr(lang,
                                userSports.get(0).manualBuilderTipPt(),
                                "Add 1–2 mobility drills at the top of your training days.",
                                "Añade 1–2 ejercicios de movilidad al inicio de tus sesiones.")
                ));
            }
            List<String> missingProtective = new ArrayList<>();
            for (SportProfile sp : userSports) {
                for (String prot : sp.protectiveMuscleBuckets()) {
                    if (plannedWeeklyByMuscle.getOrDefault(prot, 0.0) < 2.0 && TRACKED_MUSCLES.contains(prot)) {
                        String lbl = DailyCustomWorkoutEngine.bucketLabel(prot, lang);
                        if (!missingProtective.contains(lbl)) {
                            missingProtective.add(lbl);
                        }
                    }
                }
            }
            if (!missingProtective.isEmpty()) {
                String missingStr = String.join(", ", missingProtective.stream().limit(3).toList());
                alerts.add(new RoutineAssistanceAlert(
                        "SPORT_PROTECTION_GAP",
                        "WARNING",
                        tr(lang, "Reforço recomendado para " + sportNames,
                                "Protective work recommended for " + sportNames,
                                "Refuerzo recomendado para " + sportNames),
                        tr(lang,
                                "Para proteger articulações e evoluir em " + sportNames + ", sua ficha atual está com pouco trabalho em: " + missingStr + ".",
                                "To protect joints and boost performance in " + sportNames + ", your current split is light on: " + missingStr + ".",
                                "Para proteger articulaciones en " + sportNames + ", falta volumen en: " + missingStr + "."),
                        tr(lang,
                                userSports.get(0).manualBuilderTipPt(),
                                "Include 2–4 weekly sets targeting those protective muscle groups.",
                                "Incluye 2–4 series semanales en esos grupos protectores.")
                ));
            }
        }

        if (alerts.isEmpty() && adherencePct >= 85 && completed28 >= 6) {
            alerts.add(new RoutineAssistanceAlert(
                    "HIGH_CONSISTENCY",
                    "INFO",
                    tr(lang, "Ritmo excelente nas últimas semanas", "Great consistency over recent weeks", "Excelente constancia reciente"),
                    tr(lang,
                            "Você concluiu " + completed28 + " treinos nos últimos 28 dias (" + adherencePct + "% de aderência). Esse é o principal fator para ganhar força e massa muscular.",
                            "You completed " + completed28 + " workouts over the last 28 days (" + adherencePct + "% adherence). Consistency is your strongest driver of progress.",
                            "Completaste " + completed28 + " entrenos en 28 días (" + adherencePct + "% de adherencia)."),
                    tr(lang,
                            "Mantenha o foco em adicionar repetições limpas ou pequenas cargas a cada semana.",
                            "Keep focusing on adding clean reps or small load jumps week by week.",
                            "Sigue sumando repeticiones limpias o pequeños aumentos de carga.")
            ));
        }

        // 6. Determine Mesocycle Phase & Routine Evolution trigger
        int plateauCount = coachOverview != null ? coachOverview.exercisesPlateauedCount() : 0;
        boolean deloadNeeded = coachOverview != null && coachOverview.readiness() == ProgressionCoachEngine.SystemicReadiness.DELOAD_RECOMMENDED;
        boolean evolutionReady = (weeksOnRoutine >= 6 && completed28 >= 6)
                || plateauCount >= 2
                || swapSuggestions.size() >= 2;

        MesocyclePhase phase;
        if (deloadNeeded) {
            phase = MesocyclePhase.DELOAD_NEEDED;
        } else if (evolutionReady) {
            phase = MesocyclePhase.EVOLUTION_READY;
        } else if (completed28 < 4 || weeksOnRoutine <= 2) {
            phase = MesocyclePhase.CALIBRATION;
        } else if (weeksOnRoutine >= 5) {
            phase = MesocyclePhase.OVERREACHING;
        } else {
            phase = MesocyclePhase.ACCUMULATION;
        }

        String phaseLabel = switch (phase) {
            case CALIBRATION -> tr(lang, "Fase 1 · Adaptação e Base", "Phase 1 · Adaptation & Base", "Fase 1 · Adaptación y Base");
            case ACCUMULATION -> tr(lang, "Fase 2 · Progressão Constante", "Phase 2 · Steady Progression", "Fase 2 · Progresión Constante");
            case OVERREACHING -> tr(lang, "Fase 3 · Alta Intensidade", "Phase 3 · High Intensity", "Fase 3 · Alta Intensidad");
            case DELOAD_NEEDED -> tr(lang, "Semana Leve · Recuperação", "Light Week · Recovery", "Semana Suave · Recuperación");
            case EVOLUTION_READY -> tr(lang, "Hora de Renovar Estímulos", "Time to Refresh Stimuli", "Momento de Renovar Estímulos");
        };

        String evolutionHeadline = evolutionReady
                ? tr(lang,
                        "Alguns exercícios já podem ser renovados",
                        "Some exercises are ready for a fresh variation",
                        "Algunos ejercicios están listos para renovarse")
                : tr(lang,
                        "Rotina ativa — semana " + Math.max(1, weeksOnRoutine) + " de progressão",
                        "Active routine — week " + Math.max(1, weeksOnRoutine) + " of progression",
                        "Rutina activa — semana " + Math.max(1, weeksOnRoutine));

        String evolutionSummary = evolutionReady
                ? tr(lang,
                        "Identificamos " + swapSuggestions.size() + " exercício(s) para renovar após " + weeksOnRoutine
                                + " semana(s) na rotina atual. Aplique as trocas sugeridas preservando suas cargas.",
                        "Found " + swapSuggestions.size() + " exercise(s) to refresh after " + weeksOnRoutine
                                + " week(s) on your current routine while keeping your calibrated loads.",
                        "Identificamos " + swapSuggestions.size() + " ejercicio(s) para renovar tras " + weeksOnRoutine + " semana(s).")
                : tr(lang,
                        "Continue somando repetições limpas e cargas aos poucos. Acompanhamos cada série registrada para avisar quando subir peso ou trocar algum exercício.",
                        "Keep building clean reps and steady load jumps. Every logged set is tracked to signal when to increase weight or rotate a movement.",
                        "Sigue sumando repeticiones limpias y cargas poco a poco. Seguimos cada serie para avisarte cuándo subir peso o cambiar un ejercicio.");

        return new AthleteIntelligenceReport(
                phase,
                phaseLabel,
                weeksOnRoutine,
                adherencePct,
                avgSessionsPerWeek,
                plannedDaysPerWeek,
                evolutionReady,
                evolutionHeadline,
                evolutionSummary,
                muscleVolumes,
                swapSuggestions,
                alerts
        );
    }

    /**
     * Answers an athlete's natural-language coaching question using their REAL training data,
     * progression recommendations, volume landmarks, and sports-science principles.
     */
    public static CoachAnswer answerCoachQuestion(
            String rawQuestion,
            User user,
            SystemicCoachOverview coachOverview,
            AthleteIntelligenceReport report,
            AppLanguage language
    ) {
        AppLanguage lang = language != null ? language : (user != null ? user.getAppLanguage() : AppLanguage.PT_BR);
        String q = InjuryGuardrailEngine.normalize(rawQuestion == null ? "" : rawQuestion);

        // 0a. SPORTS PERFORMANCE & 12 MAJOR BRAZILIAN SPORTS KNOWLEDGE BASE
        SportProfile askedSport = matchSportInQuestion(q);
        if (askedSport != null) {
            SportPhysiologyBrief phys = SportsPerformanceCatalog.getPhysiologyBrief(askedSport.code());
            String answerBody = phys != null
                    ? askedSport.shortSummaryPt() + " Sistemas energéticos: " + phys.energySystemsPt()
                            + " Principais riscos médicos: " + phys.topMedicalInjuryRisksPt()
                            + " Estratégia de treino: " + phys.strengthPowerPrescriptionPt()
                    : askedSport.coachingFocusPt();
            List<String> steps = phys != null
                    ? List.of(
                            "Mobilidade ativa ANTES do treino: " + phys.preWorkoutActiveMobilityPt(),
                            "Flexibilidade DEPOIS do treino/jogo: " + phys.postWorkoutFlexibilityPt(),
                            askedSport.manualBuilderTipPt()
                    )
                    : List.of(askedSport.manualBuilderTipPt());
            return new CoachAnswer(
                    "SPORT_" + askedSport.code(),
                    tr(lang, "Preparação Física para " + askedSport.namePt(), "Strength & Conditioning for " + askedSport.nameEn(), "Preparación para " + askedSport.namePt()),
                    answerBody,
                    steps
            );
        }

        // 0b. EXERCISE MEDICINE & MEDICAL CONDITIONS (Hypertension, Diabetes, Asthma, Obesity/BMI, 50+/Osteopenia)
        if (containsAny(q, "hipertensao", "pressao alta", "diabete", "glicemia", "asma", "obesidade", "idoso", "osteoporose", "osteopenia", "sarcopenia", "gravidez", "gestante", "medicina", "cardiaco", "hypertension", "diabetes", "asthma")) {
            return new CoachAnswer(
                    "EXERCISE_MEDICINE",
                    tr(lang, "Medicina do Exercício e Adaptação Clínica do Treino", "Exercise Medicine & Clinical Training Adaptation", "Medicina del Ejercicio"),
                    tr(lang,
                            "O treinamento de força bem prescrito é ferramenta médica de primeira linha (ACSM / AHA): melhora sensibilidade à insulina (diabetes), reduz pressão arterial de repouso (hipertensão), aumenta densidade mineral óssea (osteopenia/50+) e preserva massa magra. Cada condição exige regras específicas: na hipertensão, evite manobra de Valsalva/cargas máximas 1–3RM e expire na fase de força; em asma/dispneia, faça aquecimento gradual de 6–8 min e evite tiros extremos; em IMC elevado, proteja cartilagens trocando saltos por máquinas e cadeia fechada estável; em gestação ou cardiopatia, siga liberação obstétrica/cardiológica.",
                            "Properly prescribed resistance training is first-line clinical medicine (ACSM/AHA): it improves insulin sensitivity, lowers resting blood pressure, builds bone mineral density, and reverses sarcopenia while respecting hemodynamic and joint-loading guardrails.",
                            "El entrenamiento de fuerza prescrito con criterio clínico mejora presión arterial, sensibilidad a la insulina y densidad ósea respetando seguridad cardiovascular y articular."),
                    List.of(
                            tr(lang, "Hipertensão: 8–15 reps, RPE ≤ 8, respiração contínua (nunca prender o ar sob carga) e pausas confortáveis.", "Hypertension: 8–15 reps, RPE ≤ 8, steady breathing (no Valsalva) and adequate rest.", "Hipertensión: 8–15 reps, respiración continua sin Valsalva."),
                            tr(lang, "Diabetes / Resistência à insulina: combine musculação regular + caminhada pós-refeição; monitore glicemia e hidratação.", "Diabetes: pair regular strength sessions with post-meal walking and glucose/hydration monitoring.", "Diabetes: combina fuerza regular con caminatas suaves."),
                            tr(lang, "50+ / Osteopenia / Artrose: cargas progressivas controladas sem impacto balístico, trabalho unilateral para equilíbrio e acompanhamento médico regular.", "50+ / Bone health: controlled progressive resistance without high-impact jumping plus unilateral balance work.", "50+ / Salud ósea: fuerza controlada sin impacto más equilibrio unilateral.")
                    )
            );
        }

        // 0c. MOBILITY VS FLEXIBILITY & STRENGTH VS HYPERTROPHY PHYSIOLOGY
        if (containsAny(q, "flexibilidade", "diferenca", "forca ou hipertrofia", "forca vs hipertrofia", "anatomia", "flexibility", "strength vs hypertrophy")) {
            return new CoachAnswer(
                    "KINESIOLOGY_SCIENCE",
                    tr(lang, "Cinesiologia: Mobilidade vs Flexibilidade e Força vs Hipertrofia", "Kinesiology: Mobility vs Flexibility & Strength vs Hypertrophy", "Cinesiología Aplicada"),
                    tr(lang,
                            "Mobilidade é a capacidade ativa do sistema nervoso de controlar uma articulação até o final da amplitude (ideal ANTES do treino — ex.: tornozelo na parede, 90/90, Open Book). Flexibilidade é o alongamento passivo do tecido muscular (ideal APÓS o treino ou em horários separados, pois alongamento estático longo >60s logo antes de cargas máximas ou saltos reduz temporariamente a explosão). Já Força máxima prioriza adaptações neurais (3–6 reps, pausas de 2–3 min, intenção explosiva), enquanto Hipertrofia maximiza tensão mecânica e volume controlado (6–15 reps, 1–2 reps na reserva, 10–18 séries/semana por músculo, explorando posições alongadas).",
                            "Mobility is active neuromuscular control through end-range ROM (best BEFORE training). Flexibility is passive tissue length (best AFTER training so prolonged holds don't blunt power). Maximal strength prioritizes neural drive (3–6 reps, 2–3 min rest), while hypertrophy maximizes mechanical tension across 6–15 reps and stretched ranges.",
                            "Movilidad es control articular activo (ideal antes de entrenar); flexibilidad es estiramiento pasivo (ideal después). Fuerza usa 3–6 reps con pausas largas; hipertrofia 6–15 reps con tensión mecánica controlada."),
                    List.of(
                            tr(lang, "Antes do treino: 3–5 min de mobilidade ativa + pré-ativação (ex.: manguito, Dead Bug, dorsiflexão).", "Pre-workout: 3–5 min active mobility + activation drills.", "Antes: 3–5 min de movilidad activa y pre-activación."),
                            tr(lang, "Depois do treino: alongamentos estáticos de 30–45s nos grupos mais encurtados (psoas, peitoral, posteriores).", "Post-workout: 30–45s static stretches on tight muscles.", "Después: estiramientos estáticos suaves de 30–45s."),
                            tr(lang, "Use as especificações em cada exercício do catálogo para ver rapidamente se o foco é Mobilidade, Força, Explosão ou Hipertrofia.", "Use each exercise's visual specs in the catalog to immediately see Mobility, Strength, Power, or Hypertrophy transfer.", "Revisa las etiquetas de cada ejercicio para elegir según tu objetivo.")
                    )
            );
        }

        // 0. CLINICAL PHYSIOTHERAPY & INJURY REHABILITATION KNOWLEDGE BASE
        if (containsAny(q, "tornozelo", "entorse", "aquiles", "fascite", "plantar", "canelite", "ankle", "achilles")) {
            return new CoachAnswer(
                    "REHAB_ANKLE",
                    tr(lang, "Fisioterapia e Treino para Tornozelo, Aquiles e Pé", "Ankle, Achilles & Foot Physiotherapy Protocol", "Fisioterapia de Tobillo y Pie"),
                    tr(lang,
                            "Para lesões de tornozelo, tendinite de Aquiles ou fascite plantar, o objetivo é restaurar dorsiflexão, remodelar o tendão com Carga Lenta (HSR 3-1-2-0 ou 3-2-2-0) e fortalecer sóleo + glúteo médio para absorver impacto — eliminando saltos e impactos repetitivos.",
                            "For ankle sprains, Achilles tendinopathy, or plantar fasciitis, restore dorsiflexion mobility, remodel tendon collagen with Heavy Slow Resistance (3-1-2-0 / 3-2-2-0), and strengthen soleus + glute medius while removing impact.",
                            "Para lesiones de tobillo o Aquiles: movilidad de dorsiflexión, sóleo lento (3-1-2-0) y glúteo medio sin impacto."),
                    List.of(
                            tr(lang, "Aquecimento obrigatório: círculos de tornozelo + alongamento de panturrilha na parede (2×30s).", "Warm-up: ankle circles + wall calf dorsiflexion stretch (2×30s).", "Calentamiento: círculos de tobillo y estiramiento en pared."),
                            tr(lang, "Fortalecimento terapêutico: panturrilha sentada (sóleo) lenta em 3-1-2-0 + abdutora/ponte de glúteo para estabilidade proximal.", "Rehab strength: slow seated calf (3-1-2-0) + hip abduction/glute bridge for proximal control.", "Sóleo sentado lento + glúteo medio."),
                            tr(lang, "Regra clínica da dor: desconforto ≤ 3/10 durante o treino que desaparece em 24h é seguro; marque a lesão na aba Lesões para a IA adaptar toda sua rotina.", "Pain rule: discomfort ≤ 3/10 settling within 24h is safe; enable Ankle in the Injuries tab for automatic routine adaptation.", "Molestia ≤ 3/10 sin empeorar en 24h.")
                    )
            );
        }

        if (containsAny(q, "joelho", "condromalacia", "patela", "patelar", "menisco", "lca", "acl", "knee", "rodilla")) {
            return new CoachAnswer(
                    "REHAB_KNEE",
                    tr(lang, "Fisioterapia e Fortalecimento Protetor para Joelhos", "Knee Physiotherapy & Protective Kinetic Chain", "Fisioterapia Protectora de Rodilla"),
                    tr(lang,
                            "A ciência fisioterapêutica comprova que dores no joelho (condromalácia/PFPS, tendinite patelar, menisco, pós-LCA) melhoram drasticamente quando fortalecemos os 3 grandes protetores do joelho: Glúteo médio e máximo (evitam o valgo dinâmico), Posteriores de coxa (protegem o LCA e estabilizam a tíbia) e Panturrilhas (dissipam impacto), além de cadeia fechada controlada sem quique.",
                            "Clinical evidence proves knee pain (PFPS, patellar tendinopathy, meniscus, ACL) improves markedly by strengthening the 3 knee protectors: Glute medius/maximus (prevent dynamic valgus), Hamstrings (protect ACL/tibia), and Calves (absorb shock), alongside smooth controlled closed-chain leg press.",
                            "Fortalecer glúteos, isquiotibiales y pantorrillas descarga drásticamente la rótula y estabiliza la rodilla."),
                    List.of(
                            tr(lang, "Priorize: Cadeira Abdutora / Ponte Lateral (glúteo médio), Elevação Pélvica/Ponte, Mesa/Cadeira Flexora (posteriores) e Panturrilha.", "Prioritize: Hip Abduction (glute medius), Glute Bridges/Thrusts, Leg Curls (hamstrings) and Calves.", "Prioriza abductores, puentes de glúteo, curl femoral y pantorrillas."),
                            tr(lang, "Quadríceps seguro: Leg Press com pés mais altos e cadência controlada 3-1-1-0 sem hiperflexão dolorosa; evite saltos, sissy squat e agachamentos explosivos.", "Safe quad loading: controlled 3-1-1-0 Leg Press within pain-free ROM; avoid jumps and bouncing.", "Prensa controlada 3-1-1-0 sin impacto ni rebotes."),
                            tr(lang, "Ative 'Condromalácia' ou 'LCA/Menisco' na aba Lesões do Perfil para a IA reestruturar automaticamente seus dias de perna.", "Enable Knee injury in Profile → Injuries so AI automatically rebuilds leg days with protective strength.", "Activa tu lesión de rodilla en Perfil → Lesiones para adaptación automática.")
                    )
            );
        }

        if (containsAny(q, "lombar", "hernia", "ciatico", "coluna", "lombalgia", "costas baixa", "lower back", "lumbar", "spine")) {
            return new CoachAnswer(
                    "REHAB_LUMBAR",
                    tr(lang, "Fisioterapia Lombar (Protocolo Stuart McGill)", "Lumbar Spine Rehab (McGill Biomechanics)", "Fisioterapia Lumbar (McGill)"),
                    tr(lang,
                            "Em hérnia de disco, protusão ou lombalgia, o segredo é eliminar compressão axial excessiva e flexão lombar sob carga enquanto aumenta a resistência dos estabilizadores profundos (core anti-extensão/anti-rotação) e a força dos glúteos.",
                            "For lumbar disc herniation or low back pain, remove heavy spinal compression and loaded flexion while building deep core endurance (McGill Big 3) and strong glutes.",
                            "Elimina compresión axial pesada mientras fortaleces core profundo (McGill) y glúteos."),
                    List.of(
                            tr(lang, "Core terapêutico: Dead Bug, Prancha Lateral, Pallof Press e Ponte de Glúteo (nunca sit-up flexionando a lombar).", "Therapeutic core: Dead Bug, Side Plank, Pallof Press and Glute Bridges (avoid weighted sit-ups).", "Core seguro: Dead Bug, Plancha Lateral, Pallof y Puente de Glúteo."),
                            tr(lang, "Trocas inteligentes: remada apoiada no peito em vez de curvada com barra; Leg Press (lombar colada) e flexora em vez de agachamento/terra pesados.", "Smart swaps: chest-supported rows instead of barbell bent rows; supported Leg Press & curls instead of heavy squats/deadlifts.", "Cambia cargas axiales por máquinas con respaldo."),
                            tr(lang, "Mobilidade descompressiva: alongamento de piriforme, glúteo e quadril antes das sessões de perna.", "Decompressive mobility: piriformis and hip stretches before lower-body sessions.", "Movilidad de piriforme y cadera antes de piernas.")
                    )
            );
        }

        if (containsAny(q, "ombro", "manguito", "supraespinhal", "bursite", "impacto", "luxacao", "labrum", "shoulder", "hombro")) {
            return new CoachAnswer(
                    "REHAB_SHOULDER",
                    tr(lang, "Fisioterapia de Ombro, Manguito Rotador e Escápula", "Shoulder, Rotator Cuff & Scapular Rehab", "Fisioterapia de Hombro y Manguito"),
                    tr(lang,
                            "O impacto subacromial e tendinites de manguito surgem quando o ombro fecha para frente e faltam rotação externa e controle escapular. Precisamos fortalecer manguito externo, serrátil anterior e deltoide posterior, além de manter mais volume de puxar do que de empurrar.",
                            "Subacromial impingement and cuff tendinopathy stem from scapular dyskinesis and weak external rotators/rear delts. Prioritize external rotation, serratus anterior, and pulling volume > pressing.",
                            "Fortalece rotadores externos, serrato anterior y deltoide posterior manteniendo más tirón que empuje."),
                    List.of(
                            tr(lang, "Aquecimento terapêutico: rotação externa na polia/halter + Scapula Push-Up (2×12–15 leves).", "Therapeutic warm-up: cable/DB external rotation + Scapula Push-Ups (2×12–15 light).", "Calentamiento: rotación externa + Scapula Push-Up."),
                            tr(lang, "Empurradas seguras: cotovelos a 30–45° (plano da escápula), pegada neutra e máquinas convergentes; evite atrás da nuca, remada alta fechada e mergulho profundo.", "Safe pressing: elbows at 30–45° (scapular plane), neutral grip and converging machines; avoid behind-neck, upright rows and deep dips.", "Codos a 30–45°, agarre neutro; evita tras nuca y fondos profundos."),
                            tr(lang, "Postura: inclua remada posterior com corda ou crucifixo inverso toda semana.", "Posture: include rope rear-delt rows or reverse flyes weekly.", "Incluye deltoide posterior cada semana.")
                    )
            );
        }

        if (containsAny(q, "cotovelo", "epicondilite", "tenista", "golfista", "punho", "carpo", "antebraco", "elbow", "wrist")) {
            return new CoachAnswer(
                    "REHAB_ELBOW_WRIST",
                    tr(lang, "Fisioterapia para Cotovelo (Epicondilite) e Punho", "Elbow (Epicondylitis) & Wrist Rehab Protocol", "Fisioterapia de Codo y Muñeca"),
                    tr(lang,
                            "Tendinopatias de cotovelo e punho respondem muito bem a carga lenta excêntrica (protocolo HSR 3-1-2-0) combinada com alinhamento neutro de punho (halteres martelo, barra W e corda) e eliminação de barra reta em roscas e tríceps testa.",
                            "Elbow and wrist tendinopathies respond strongly to slow eccentric HSR forearm loading (3-1-2-0) plus neutral grips (hammer curls, rope, EZ bar), avoiding straight-bar curls and skull crushers.",
                            "Responden bien a carga excéntrica lenta y agarres neutros (martillo y cuerda), evitando barra recta."),
                    List.of(
                            tr(lang, "Use pegada neutra (rosca martelo, tríceps corda, halteres) mantendo o punho sempre reto.", "Use neutral grips (hammer curls, rope pushdowns, dumbbells) keeping wrists straight.", "Usa agarre neutro manteniendo la muñeca alineada."),
                            tr(lang, "Reabilitação HSR: 3×12 lentas (3s descendo) de rosca de punho inversa/neutra com carga leve tolerável (dor ≤ 3/10).", "HSR rehab: 3×12 slow (3s eccentric) light reverse/neutral wrist curls keeping pain ≤ 3/10.", "3×12 lentas excéntricas de antebrazo con dolor ≤ 3/10."),
                            tr(lang, "Fortaleça também as escápulas — ombros estáveis reduzem a sobrecarga distal nos cotovelos.", "Strengthen scapulae too — proximal shoulder stability unloads distal elbow tendons.", "Fortalece escápulas para aliviar tensión distal.")
                    )
            );
        }

        if (containsAny(q, "quadril", "pubalgia", "virilha", "piriforme", "cervical", "pescoco", "hip", "neck")) {
            return new CoachAnswer(
                    "REHAB_HIP_NECK",
                    tr(lang, "Fisioterapia de Quadril, Pubalgia e Coluna Cervical", "Hip, Pubalgia & Cervical Spine Guidance", "Fisioterapia de Cadera y Cervical"),
                    tr(lang,
                            "Para quadril/pubalgia: priorize glúteo médio, controle lombopélvico (Dead Bug/Prancha) e amplitude sem pinçamento frontal. Para cervicalgia: alivie trapézio superior (sem encolhimentos/remada alta), mobilize a coluna torácica e fortaleça romboides/trapézio inferior.",
                            "For hip/pubalgia: build glute medius, lumbopelvic core control and pinch-free ROM. For cervicalgia: unload upper traps (skip shrugs/upright rows), mobilize thoracic spine and build lower traps/rhomboids.",
                            "Cadera: glúteo medio y core sin pinzamiento. Cervical: movilidad torácica y trapecio inferior sin sobrecargar el cuello."),
                    List.of(
                            tr(lang, "Marque sua lesão específica em Perfil → Lesões para ver o protocolo detalhado e aplicá-lo automaticamente na IA.", "Select your exact condition in Profile → Injuries to view its full protocol and apply it automatically in AI plans.", "Activa tu lesión en Perfil → Lesiones para adaptación automática."),
                            tr(lang, "Mantenha dor durante o exercício ≤ 3/10 e sem piora no dia seguinte.", "Keep exercise discomfort ≤ 3/10 with no next-day flare-up.", "Mantén la molestia ≤ 3/10 sin rebote al día siguiente.")
                    )
            );
        }

        // 0b. HOME EQUIPMENT & MISSING GYM MACHINES
        if (containsAny(q, "casa", "aparelho", "maquina", "equipamento", "elastico", "halter", "home", "gym", "equipment", "machine")) {
            String homeSummary = EquipmentCatalog.describeHomeGearSummary(
                    user != null ? user.getHomeEquipment() : List.of(), lang
            );
            int missingCount = user != null && user.getMissingGymEquipment() != null
                    ? user.getMissingGymEquipment().size() : 0;
            return new CoachAnswer(
                    "EQUIPMENT_STRATEGY",
                    tr(lang, "Adaptação de Academia e Treino em Casa", "Gym & Home Equipment Strategy", "Adaptación de Gimnasio y Casa"),
                    tr(lang,
                            "Sua ficha atual registra " + missingCount + " aparelho(s) ausente(s) na academia e em casa você tem: " + homeSummary
                                    + ". O músculo responde à tensão mecânica e proximidade da falha (RIR 1–2), não ao nome da máquina — por isso substituições biomecânicas equivalentes entregam o mesmo resultado.",
                            "Your profile has " + missingCount + " missing gym machine(s) and home gear: " + homeSummary
                                    + ". Muscles respond to mechanical tension and effort proximity (1–2 RIR), not machine logos — biomechanical swaps yield equal hypertrophy.",
                            "Tu ficha tiene " + missingCount + " aparato(s) ausente(s) y en casa cuentas con: " + homeSummary + "."),
                    List.of(
                            tr(lang, "Vá em Configurações → Configurar Academia para marcar aparelhos que não existem na sua academia.", "Go to Settings → Gym Setup to exclude machines your gym doesn't have.", "Ve a Configuración → Configurar Gimnasio para excluir aparatos ausentes."),
                            tr(lang, "Vá em Configurações → Configurar Casa para selecionar elásticos, halteres, barra fixa e acessórios que você tem.", "Go to Settings → Home Setup to enable dumbbells, bands, pull-up bar, and gear you own.", "Ve a Configuración → Configurar Casa para marcar tu equipo."),
                            tr(lang, "Ao criar rotina personalizada (modo Academia, Casa ou Híbrido) ou clicar em 'Treino em Casa', a IA usa exatamente sua ficha de equipamentos.", "Both the Routine Builder (Gym/Home/Hybrid) and 'Home Workout' swap automatically use your equipment setup.", "Tanto el generador como 'Entreno en Casa' usan tu equipamiento real.")
                    )
            );
        }

        // 0c. NUTRITION, PROTEIN, HYDRATION, CREATINE, HYPERTROPHY/FAT LOSS SCIENCE
        if (containsAny(q, "proteina", "creatina", "agua", "dieta", "emagrec", "hipertrof", "ganhar massa", "definicao", "protein", "creatine", "nutrition", "hypertrophy", "fat loss")) {
            double w = (user != null && user.getWeightKg() != null) ? user.getWeightKg().doubleValue() : 75.0;
            int protMin = (int) Math.round(w * 1.6);
            int protMax = (int) Math.round(w * 2.2);
            double waterL = Math.round(w * 0.04 * 10.0) / 10.0;
            int creatineG = Math.max(3, Math.min(6, (int) Math.round(w * 0.07)));
            return new CoachAnswer(
                    "SPORTS_NUTRITION_SCIENCE",
                    tr(lang, "Fisiologia Aplicada: Hipertrofia, Proteína e Recuperação", "Applied Physiology: Hypertrophy, Protein & Recovery", "Fisiología Aplicada y Nutrición"),
                    tr(lang,
                            "Para seu peso atual (~" + Math.round(w) + " kg), a ciência esportiva (ISSN / ACSM) indica: proteína entre " + protMin + "–" + protMax + " g/dia (1,6–2,2 g/kg divididos em 3–5 refeições), hidratação de ~" + waterL + " L/dia, creatina monohidratada " + creatineG + " g/dia todos os dias e 7–9h de sono. No treino, o motor da hipertrofia é tensão mecânica progressiva a 1–2 reps da falha com 10–18 séries semanais por grupo grande.",
                            "For your current weight (~" + Math.round(w) + " kg), sports nutrition consensus (ISSN/ACSM) recommends " + protMin + "–" + protMax + " g protein/day (1.6–2.2 g/kg), ~" + waterL + " L water/day, " + creatineG + " g daily creatine monohydrate, and 7–9h sleep alongside progressive mechanical tension at 1–2 RIR.",
                            "Para ~" + Math.round(w) + " kg: " + protMin + "–" + protMax + " g de proteína/día, ~" + waterL + " L de agua y " + creatineG + " g de creatina diaria."),
                    List.of(
                            tr(lang, "Hipertrofia: superávit calórico leve (+200–300 kcal) + progressão semanal de reps/carga.", "Hypertrophy: mild caloric surplus (+200–300 kcal) + weekly rep/load progression.", "Hipertrofia: superávit leve (+200–300 kcal) + progresión semanal."),
                            tr(lang, "Definição/Emagrecimento: déficit moderado (-300–500 kcal), proteína alta (~2 g/kg) e mantenha cargas pesadas para preservar massa magra.", "Fat loss: moderate deficit (-300–500 kcal), high protein (~2 g/kg) and keep heavy loads to retain muscle.", "Definición: déficit moderado, proteína alta y mantener cargas firmes."),
                            tr(lang, "Aquecimento RAMP antes do 1º composto: 50%×8 → 75%×4 → 90%×1–2 para máxima força sem gerar fadiga.", "RAMP warm-up before your 1st heavy lift: 50%×8 → 75%×4 → 90%×1–2 without fatigue.", "Aproximación RAMP: 50%×8 → 75%×4 → 90%×1–2.")
                    )
            );
        }

        // 0d. WARM-UP, MOBILITY & EXECUTION BIOMECHANICS
        if (containsAny(q, "aquecimento", "mobilidade", "alongamento", "cadencia", "execucao", "warmup", "mobility", "stretch", "tempo")) {
            return new CoachAnswer(
                    "WARMUP_BIOMECHANICS",
                    tr(lang, "Aquecimento Científico (RAMP), Mobilidade e Cadência", "RAMP Warm-Up, Mobility & Tempo Biomechanics", "Calentamiento RAMP y Cadencia"),
                    tr(lang,
                            "O aquecimento ideal segue o protocolo RAMP (Raise, Activate, Mobilize, Potentiate): 2–3 min de mobilidade específica para as articulações do dia seguidos de 2 séries leves de aproximação no 1º exercício. Evite alongamento estático intenso (>60s) no músculo alvo imediatamente antes de cargas máximas — prefira mobilidade dinâmica e controle excêntrico (2–3s na descida).",
                            "Optimal warm-ups follow the RAMP protocol (Raise, Activate, Mobilize, Potentiate): 2–3 min targeted joint mobility plus 2 light ramp sets on lift #1. Save long static stretches (>60s) for after training or separate mobility sessions.",
                            "Sigue el protocolo RAMP: 2–3 min de movilidad específica y 2 series de aproximación antes de las series efectivas."),
                    List.of(
                            tr(lang, "Cadência X-X-X-X: ex. 3-1-1-0 significa 3s descendo (excêntrica), 1s pausa alongado, 1s subindo firme, 0s topo.", "Tempo X-X-X-X: e.g., 3-1-1-0 means 3s lowering, 1s stretch pause, 1s crisp lift, 0s top.", "Cadencia 3-1-1-0: 3s bajada, 1s pausa estirado, 1s subida firme."),
                            tr(lang, "Controle excêntrico aumenta estímulo hipertrófico e reduz drasticamente risco de lesão em tendões.", "Controlled eccentrics boost hypertrophy while sharply lowering tendon injury risk.", "El control excéntrico protege tendones y potencia la hipertrofia.")
                    )
            );
        }

        // 1. Load increase / progression question
        if (containsAny(q, "subir", "aumentar", "progredir", "carga", "peso", "increase", "load", "weight", "subo")) {
            List<ExerciseCoachRecommendation> readyUp = coachOverview != null
                    ? coachOverview.recommendations().stream().filter(r -> r.action() == CoachAction.INCREASE_LOAD).toList()
                    : List.of();
            List<ExerciseCoachRecommendation> needDown = coachOverview != null
                    ? coachOverview.recommendations().stream().filter(r -> r.action() == CoachAction.REDUCE_LOAD_TOO_HEAVY).toList()
                    : List.of();

            if (containsAny(q, "abaixar", "diminuir", "reduzir", "pesado", "lower", "reduce", "heavy", "bajar")) {
                String listDown = needDown.isEmpty()
                        ? tr(lang, "Nenhum exercício está com alerta crítico de sobrepeso agora.", "No lifts are currently flagged as overloaded.", "Ningún ejercicio tiene alerta de sobrepeso ahora.")
                        : needDown.stream().limit(4).map(r -> r.exerciseName() + " (" + r.currentWorkingWeight() + " → " + r.recommendedWeight() + " " + r.unit() + ")").reduce((a, b) -> a + ", " + b).orElse("");
                return new CoachAnswer(
                        "REDUCE_LOAD",
                        tr(lang, "Quando e quanto reduzir a carga", "When and how much to lower load", "Cuándo y cuánto bajar la carga"),
                        tr(lang,
                                "Você deve reduzir a carga em 10% a 15% sempre que: (1) ficar 2+ repetições abaixo do piso da sua meta com falha precoce; (2) houver queda brusca >35% de reps entre a 1ª e a última série; ou (3) a técnica degradar/dor articular aparecer. " + listDown,
                                "Lower load by 10–15% whenever reps drop 2+ below your floor, intra-session drop-off exceeds 35%, or form degrades. " + listDown,
                                "Reduce la carga 10–15% si bajas 2+ repeticiones del piso o pierdes técnica. " + listDown),
                        List.of(
                                tr(lang, "Regra dos 10%: reduza 10% e reconstrua técnica perfeita até o teto da faixa.", "10% rule: trim 10% and rebuild strict form to the rep ceiling.", "Regla del 10%: baja 10% y recupera técnica limpia."),
                                tr(lang, "Retorno de pausa (>14 dias sem treinar): recomece com -10% a -15% na primeira semana.", "After 14+ days off: restart 10–15% lighter for week 1.", "Tras 14+ días sin entrenar: retoma con -10% a -15%."),
                                tr(lang, "Use RPE 7–8 (2–3 repetições na reserva) até estabilizar o padrão motor.", "Target RPE 7–8 (2–3 RIR) until reps stabilize.", "Usa RPE 7–8 (2–3 RIR) hasta estabilizar.")
                        )
                );
            }

            String readyText = readyUp.isEmpty()
                    ? tr(lang, "No momento, continue acumulando repetições até bater o teto da faixa em todas as séries limpas.",
                            "Right now, keep accumulating reps until you cleanly hit your rep ceiling across all working sets.",
                            "Por ahora sigue acumulando repeticiones hasta dominar el techo de tu rango.")
                    : tr(lang, "Prontos para subir HOJE no seu histórico: ", "Ready to progress TODAY from your logs: ", "Listos para subir HOY: ")
                            + readyUp.stream().limit(4)
                                    .map(r -> r.exerciseName() + " → " + r.recommendedWeight() + " " + r.unit())
                                    .reduce((a, b) -> a + " · " + b).orElse("");

            return new CoachAnswer(
                    "INCREASE_LOAD",
                    tr(lang, "Protocolo de Dupla Progressão Personalizado", "Personalized Double Progression Protocol", "Protocolo de Doble Progresión"),
                    tr(lang,
                            "Use a Dupla Progressão: mantenha o peso até fechar o teto de repetições da faixa com RPE ≤ 8,5–9 e técnica limpa. Ao subir a carga (+2,5 kg em compostos de superiores/polias, +2,5 a +5 kg em pernas, +1 a +2 kg por halter), suas repetições cairão naturalmente para o piso da faixa — e o ciclo recomeça. " + readyText,
                            "Use Double Progression: hold weight until you cleanly master the top of your rep range (RPE ≤ 8.5–9). Increase by +2.5 kg upper / +2.5–5 kg lower, resetting reps to the floor of your bracket. " + readyText,
                            "Usa Doble Progresión: mantén el peso hasta dominar el techo del rango con técnica limpia y luego sube +2.5–5 kg. " + readyText),
                    List.of(
                            tr(lang, "Compostos inferiores (agachamento, leg press, terra): suba +2,5 a +5 kg.", "Lower compounds: +2.5 to +5 kg increments.", "Compuestos inferiores: +2.5 a +5 kg."),
                            tr(lang, "Compostos superiores (supino, remada, puxada): suba +2,5 kg.", "Upper compounds: +2.5 kg increments.", "Compuestos superiores: +2.5 kg."),
                            tr(lang, "Isoladores e halteres: suba +1 a +2 kg ou +1 rep antes de saltar o halter.", "Isolations/dumbbells: +1–2 kg or add reps before jumping dumbbell size.", "Aislados/mancuernas: +1–2 kg.")
                    )
            );
        }

        // 2. Plateau / Exercise swap / Routine evolution
        if (containsAny(q, "platô", "plato", "estagn", "trocar", "mudar", "rotina", "evolu", "mesociclo", "plateau", "swap", "routine", "change")) {
            String swapsStr = report.swapSuggestions().isEmpty()
                    ? tr(lang, "Nenhum exercício atingiu estagnação crítica ainda — você está na semana " + Math.max(1, report.weeksOnCurrentRoutine()) + " do mesociclo.",
                            "No lifts have hit critical stagnation yet — you are on week " + Math.max(1, report.weeksOnCurrentRoutine()) + " of your mesocycle.",
                            "Ningún ejercicio presenta estancamiento crítico aún.")
                    : tr(lang, "Trocas sugeridas pela IA agora: ", "AI-recommended swaps right now: ", "Cambios sugeridos ahora: ")
                            + report.swapSuggestions().stream().limit(3)
                                    .map(s -> s.currentExerciseName() + " → " + s.suggestedExerciseName())
                                    .reduce((a, b) -> a + " | " + b).orElse("");
            return new CoachAnswer(
                    "ROUTINE_EVOLUTION",
                    report.evolutionHeadline(),
                    report.evolutionSummary() + " " + swapsStr,
                    List.of(
                            tr(lang, "Mantenha os exercícios-base por 4 a 8 semanas para medir progressão real.", "Keep core exercises 4–8 weeks to track true progressive overload.", "Mantén ejercicios base 4–8 semanas."),
                            tr(lang, "Estagnou 4+ sessões seguidas? Troque por uma variação biomecânica equivalente ou aplique pausa de 1s no alongamento.", "Stuck 4+ sessions? Rotate to an equivalent variation or add a 1s stretch pause.", "¿Estancado 4+ sesiones? Rota a una variación equivalente."),
                            tr(lang, "A cada 6–8 semanas ou após deload, use 'Evoluir Rotina' para iniciar um novo mesociclo calibrado.", "Every 6–8 weeks or post-deload, trigger 'Evolve Routine' for a fresh mesocycle.", "Cada 6–8 semanas evoluciona tu rutina.")
                    )
            );
        }

        // 3. Fatigue / Deload / Pain / Recovery
        if (containsAny(q, "fadig", "cansa", "deload", "dor", "recupera", "sono", "fatigue", "tired", "pain", "recovery", "sleep", "descanso")) {
            int hardWeeks = coachOverview != null ? coachOverview.consecutiveHardWeeks() : 0;
            return new CoachAnswer(
                    "FATIGUE_DELOAD",
                    tr(lang, "Gestão de Fadiga, Recuperação e Deload", "Fatigue, Recovery & Deload Management", "Gestión de Fatiga y Descarga"),
                    tr(lang,
                            "Você acumula " + hardWeeks + " semana(s) intensa(s) seguida(s). Sinais reais de que você precisa de deload: (1) queda de 1RM estimado em 2+ sessões; (2) RPE ≥ 9,5 com falha antes da meta; (3) dor articular persistente ou sono ruim. Um deload de 5–7 dias dissipa fadiga sistêmica sem perder massa muscular.",
                            "You have " + hardWeeks + " consecutive hard week(s). True deload markers: declining e1RM across 2+ sessions, RPE ≥ 9.5 with missed reps, or lingering joint ache. A 5–7 day deload clears fatigue while preserving 100% of muscle.",
                            "Acumulas " + hardWeeks + " semana(s) intensas. Una descarga de 5–7 días disipa fatiga sin perder músculo."),
                    List.of(
                            tr(lang, "Deload de volume: faça metade das séries normais mantendo o mesmo peso (3–4 RIR).", "Volume deload: cut sets by 50% keeping normal loads (3–4 RIR).", "Descarga de volumen: mitad de series a 3–4 RIR."),
                            tr(lang, "Deload de carga: mantenha as séries com -15% de carga focando técnica impecável.", "Load deload: keep sets at -15% weight with crisp technique.", "Descarga de carga: -15% peso con técnica perfecta."),
                            tr(lang, "Priorize 7–8h de sono e proteína adequada (~1,6–2,2 g/kg).", "Prioritize 7–8h sleep and ~1.6–2.2 g/kg protein.", "Prioriza 7–8h de sueño y proteína adecuada.")
                    )
            );
        }

        // 4. Weekly volume / Muscle balance / What to train
        if (containsAny(q, "volume", "séries", "series", "falta", "músculo", "musculo", "hoje", "casa", "feriado", "muscle", "home", "holiday")) {
            List<String> lowMuscles = report.muscleVolumes().stream()
                    .filter(v -> v.zone() == VolumeZone.UNDER_MEV)
                    .map(v -> v.muscleLabel() + " (" + v.avgWeeklySets() + "/" + v.mev() + " séries)")
                    .limit(4)
                    .toList();
            String lowSummary = lowMuscles.isEmpty()
                    ? tr(lang, "Todos os grupos principais estão dentro ou acima do MEV semanal!", "All major muscle groups are at or above weekly MEV!", "¡Todos los grupos están en rango óptimo!")
                    : tr(lang, "Grupos com espaço para crescer (abaixo do MEV): " + String.join(", ", lowMuscles) + ".",
                            "Muscles below weekly MEV: " + String.join(", ", lowMuscles) + ".",
                            "Grupos bajo el MEV semanal: " + String.join(", ", lowMuscles) + ".");
            return new CoachAnswer(
                    "VOLUME_ANALYSIS",
                    tr(lang, "Raio-X do Seu Volume Semanal (MEV/MAV/MRV)", "Your Weekly Volume X-Ray (MEV/MAV/MRV)", "Análisis de tu Volumen Semanal"),
                    tr(lang,
                            "Sua aderência nos últimos 28 dias é de " + report.adherencePctLast28Days() + "% (" + report.avgSessionsPerWeek() + " treinos/semana). " + lowSummary,
                            "Your 28-day adherence is " + report.adherencePctLast28Days() + "% (" + report.avgSessionsPerWeek() + " sessions/week). " + lowSummary,
                            "Tu adherencia en 28 días es " + report.adherencePctLast28Days() + "%. " + lowSummary),
                    List.of(
                            tr(lang, "Dia de folga mas quer treinar? Clique em 'Treino do Dia Personalizado' — a IA monta um treino focado exatamente nesses grupos.", "Want to train on a rest day? Tap 'Custom Daily Workout' so AI targets these exact muscles safely.", "Usa 'Entreno Personalizado' en días libres."),
                            tr(lang, "Academia fechada ou feriado? Clique em 'Treino em Casa' para trocar por calistenia sem perder sua sequência de dias.", "Gym closed or holiday? Tap 'Home Workout' for instant calisthenics swaps.", "¿Gimnasio cerrado? Usa 'Entreno en Casa'."),
                            tr(lang, "Mire em 10–18 séries efetivas por semana para músculos grandes e 6–12 para pequenos.", "Aim for 10–18 weekly hard sets for large muscles and 6–12 for smaller ones.", "Apunta a 10–18 series semanales en grupos grandes.")
                    )
            );
        }

        // Default holistic athlete diagnosis
        int readyUpCount = coachOverview != null ? coachOverview.exercisesReadyToProgressCount() : 0;
        int reduceCount = coachOverview != null ? coachOverview.exercisesToReduceLoadCount() : 0;
        return new CoachAnswer(
                "GENERAL_COACHING",
                tr(lang, "Diagnóstico Completo do Seu Treino Atual", "Full Snapshot of Your Current Training", "Diagnóstico Completo de tu Entreno"),
                tr(lang,
                        "Fase atual: " + report.phaseLabel() + " · Aderência (28d): " + report.adherencePctLast28Days() + "% · "
                                + readyUpCount + " exercício(s) prontos para subir carga, " + reduceCount + " para ajustar/reduzir e "
                                + report.swapSuggestions().size() + " sugestão(ões) de troca para renovar estímulo.",
                        "Current phase: " + report.phaseLabel() + " · 28d adherence: " + report.adherencePctLast28Days() + "% · "
                                + readyUpCount + " lift(s) ready to progress, " + reduceCount + " to dial back, and "
                                + report.swapSuggestions().size() + " suggested rotation(s).",
                        "Fase actual: " + report.phaseLabel() + " · Adherencia: " + report.adherencePctLast28Days() + "%."),
                List.of(
                        tr(lang, "Pergunte sobre: 'subir carga', 'abaixar peso', 'platô/trocar exercício', 'fadiga/deload' ou 'volume semanal'.",
                                "Ask me about: 'increase load', 'reduce weight', 'plateau/swap', 'fatigue/deload', or 'weekly volume'.",
                                "Pregunta sobre: 'subir carga', 'bajar peso', 'meseta', 'deload' o 'volumen semanal'."),
                        report.evolutionSummary()
                )
        );
    }

    private static final Set<String> BANNED_SWAP_KEYWORDS = Set.of(
            "stretch", "jump", "plyo", "bosu", "ball", "sissy", "guillotine",
            "finger", "towel", "snatch", "clean", "jerk", "thruster", "swing",
            "behind the neck", "behind neck", "handstand", "planche", "flag",
            "kipping", "muscle up", "muscle-up", "archer", "curtsey", "curtsy",
            "potty", "crab", "frog", "bear", "pirate", "kayak", "bowling",
            "spell caster", "waiter", "judo", "rocky", "gironda", "stalder",
            "frankenstein", "jefferson", "boxing", "hook", "wipers", "skin the cat",
            "back lever", "front lever", "clap", "clapping", "burpee", "one arm snatch"
    );

    private static Exercise findBestSubstitute(
            Exercise current,
            List<Exercise> catalog,
            Set<UUID> existingSplitIds,
            Set<UUID> alreadySuggested,
            EquipmentAccess access,
            List<String> missingGymEquipment,
            List<String> homeEquipment,
            Set<InjuryArea> userInjuries,
            MedicalTrainingProfile med,
            List<SportProfile> userSports,
            String sportFocus,
            boolean allowSafeFallback
    ) {
        Exercise strict = searchSubstitute(
                current, catalog, existingSplitIds, alreadySuggested, access, missingGymEquipment,
                homeEquipment, userInjuries, med, userSports, sportFocus, true
        );
        if (strict != null || !allowSafeFallback) {
            return strict;
        }
        // For injury protection, clinical safety, or missing equipment, safely fall back to an equivalent targeting the exact same muscle group.
        return searchSubstitute(
                current, catalog, existingSplitIds, alreadySuggested, access, missingGymEquipment,
                homeEquipment, userInjuries, med, userSports, sportFocus, false
        );
    }

    private static Exercise searchSubstitute(
            Exercise current,
            List<Exercise> catalog,
            Set<UUID> existingSplitIds,
            Set<UUID> alreadySuggested,
            EquipmentAccess access,
            List<String> missingGymEquipment,
            List<String> homeEquipment,
            Set<InjuryArea> userInjuries,
            MedicalTrainingProfile med,
            List<SportProfile> userSports,
            String sportFocus,
            boolean strictPatternMatch
    ) {
        BiomechanicsProfile curBio = ExerciseBiomechanicsClassifier.classify(current);
        String curTarget = DailyCustomWorkoutEngine.canonicalBucket(current.getTargetMuscle());
        String curEquip = normalize(current.getEquipment());
        String curName = normalize(current.getNameEn());
        String curDeltSub = resolveDeltSubPattern(curTarget, curName);

        Exercise best = null;
        int bestScore = Integer.MIN_VALUE;

        for (Exercise cand : catalog) {
            if (cand.getId().equals(current.getId())
                    || existingSplitIds.contains(cand.getId())
                    || alreadySuggested.contains(cand.getId())) {
                continue;
            }
            if (!DailyCustomWorkoutEngine.canonicalBucket(cand.getTargetMuscle()).equals(curTarget)) {
                continue;
            }
            String candName = normalize(cand.getNameEn());
            if (containsBannedSwapKeyword(candName)) {
                continue;
            }
            if (access == EquipmentAccess.FULL_GYM && missingGymEquipment != null && !missingGymEquipment.isEmpty()
                    && !EquipmentCatalog.isAllowedInGym(cand, missingGymEquipment)) {
                continue;
            }
            if (access != EquipmentAccess.FULL_GYM) {
                if (homeEquipment != null && !homeEquipment.isEmpty()) {
                    if (!EquipmentCatalog.isAllowedAtHome(cand, homeEquipment)) {
                        continue;
                    }
                } else if (access == EquipmentAccess.CALISTHENICS && !HomeCalisthenicsEngine.isZeroEquipmentHomeExercise(cand)) {
                    continue;
                } else if (access == EquipmentAccess.HOME_DUMBBELLS && !Set.of("dumbbell", "body weight", "band", "kettlebell").contains(normalize(cand.getEquipment()))) {
                    continue;
                }
            }

            BiomechanicsProfile candBio = ExerciseBiomechanicsClassifier.classify(cand);
            // Never suggest a substitute that conflicts with the athlete's recorded injuries or severe medical guardrails!
            if (userInjuries != null && !userInjuries.isEmpty()
                    && InjuryGuardrailEngine.isContraindicated(cand, candBio, userInjuries, false)) {
                continue;
            }
            int medScore = SportsMedicineKnowledgeEngine.scoreMedicalSuitability(cand, candBio, med);
            if (medScore <= -50) {
                continue;
            }
            if (strictPatternMatch) {
                // Strictly enforce matching movement pattern so we never swap e.g. lateral raise -> olympic snatch or rear delt!
                if (candBio.movementPattern() != curBio.movementPattern()) {
                    continue;
                }
                if (candBio.compound() != curBio.compound()) {
                    continue;
                }
            }
            if (curDeltSub != null) {
                String candDeltSub = resolveDeltSubPattern(curTarget, candName);
                if (!curDeltSub.equals(candDeltSub)) {
                    continue;
                }
            }

            int score = 100 + medScore;
            if (candBio.movementPattern() == curBio.movementPattern()) score += 30;
            // Prefer a different resistance profile / equipment to renew mechanical stimulus cleanly
            if (!normalize(cand.getEquipment()).equals(curEquip)) score += 35;
            if (Set.of("barbell", "dumbbell", "cable", "leverage machine", "ez barbell", "sled machine", "smith machine")
                    .contains(normalize(cand.getEquipment()))) {
                score += 25;
            }
            // Prefer machine/cable stability when user has recorded joint sensitivities
            if (userInjuries != null && !userInjuries.isEmpty()
                    && Set.of("cable", "leverage machine", "sled machine", "smith machine").contains(normalize(cand.getEquipment()))) {
                score += 25;
            }
            if (userSports != null && !userSports.isEmpty()) {
                score += SportsPerformanceCatalog.scoreExerciseForSports(cand, userSports, sportFocus) / 2;
            }
            if (candName.length() <= 34) score += 15;
            if (candName.contains("one arm") || candName.contains("single arm") || candName.contains("alternating")) {
                score -= 5;
            }
            if (score > bestScore) {
                bestScore = score;
                best = cand;
            }
        }
        return best;
    }

    private static boolean containsBannedSwapKeyword(String candName) {
        for (String bad : BANNED_SWAP_KEYWORDS) {
            if (candName.contains(bad)) {
                return true;
            }
        }
        return false;
    }

    private static String resolveDeltSubPattern(String canonicalTarget, String nameEn) {
        if (!"delts".equals(canonicalTarget)) {
            return null;
        }
        if (nameEn.contains("rear") || nameEn.contains("reverse") || nameEn.contains("posterior") || nameEn.contains("face pull")) {
            return "REAR";
        }
        if (nameEn.contains("lateral") || nameEn.contains("side raise")) {
            return "LATERAL";
        }
        if (nameEn.contains("front raise") || (nameEn.contains("front") && nameEn.contains("raise"))) {
            return "FRONT";
        }
        if (nameEn.contains("press") || nameEn.contains("arnold")) {
            return "PRESS";
        }
        return "OTHER";
    }

    private static String buildSwapReason(AppLanguage lang, String code, String cur, String next, int weeks) {
        return switch (code) {
            case "MISSING_EQUIPMENT" -> tr(lang,
                    cur + " depende de um aparelho marcado como indisponível em Configurar Academia. " + next + " entrega o mesmo estímulo com o equipamento que você tem.",
                    cur + " requires a machine marked unavailable in Gym Setup. " + next + " delivers equivalent tension with your available gear.",
                    cur + " requiere un aparato ausente en tu gimnasio. " + next + " ofrece el mismo estímulo con tu equipo disponible.");
            case "HOME_EQUIPMENT_MISMATCH" -> tr(lang,
                    cur + " pede equipamento não marcado em Configurar Casa. " + next + " mantém o mesmo trabalho muscular com o que você tem em casa.",
                    cur + " requires equipment not enabled in Home Setup. " + next + " matches the muscle stimulus using your home gear.",
                    cur + " requiere equipo no configurado en casa. " + next + " trabaja el mismo músculo con tu equipo disponible.");
            case "MEDICAL_SAFETY_UPGRADE" -> tr(lang,
                    "Para o seu perfil físico e clínico atual, " + next + " oferece o mesmo ganho de " + cur + " com mais estabilidade articular e menor risco.",
                    "For your current clinical profile, " + next + " delivers the stimulus of " + cur + " with greater joint and hemodynamic safety.",
                    "Para tu perfil clínico actual, " + next + " ofrece el estímulo de " + cur + " con mayor seguridad articular.");
            case "INJURY_PROTECTION" -> tr(lang,
                    cur + " gera alta sobrecarga em uma região sensível da sua ficha. " + next + " trabalha o mesmo grupo muscular com muito mais segurança articular.",
                    cur + " places high stress on a sensitive area in your profile. " + next + " trains the same muscle group with far lower joint strain.",
                    cur + " sobrecarga una zona sensible de tu ficha. " + next + " trabaja el mismo músculo con mayor seguridad articular.");
            case "PLATEAU" -> tr(lang,
                    cur + " ficou estagnado nas últimas sessões. Trocar por " + next + " traz um novo ângulo de estímulo para voltar a evoluir.",
                    cur + " plateaued across recent sessions. Swapping to " + next + " introduces a fresh angle to restart progress.",
                    cur + " se estancó en las últimas sesiones. Cambiar a " + next + " renueva el estímulo.");
            case "HIGH_FATIGUE" -> tr(lang,
                    cur + " gerou fadiga recorrente e queda de rendimento. " + next + " mantém o trabalho muscular com menos desgaste.",
                    cur + " showed recurring fatigue. " + next + " keeps muscular tension high with lower joint wear.",
                    cur + " mostró fatiga recurrente. " + next + " mantiene el estímulo con menor desgaste.");
            case "STABILITY_UPGRADE" -> tr(lang,
                    cur + " vem dificultando atingir a faixa de repetições planejada. " + next + " oferece mais estabilidade para progredir carga com segurança.",
                    cur + " has repeatedly come up short of target reps. " + next + " provides greater stability to progress cleanly.",
                    cur + " dificultó alcanzar el rango de repeticiones. " + next + " ofrece más estabilidad para progresar.");
            default -> tr(lang,
                    "Após " + weeks + " semanas na mesma variação, alternar " + cur + " para " + next + " renova o estímulo e poupa tendões.",
                    "After " + weeks + " weeks on the same variation, rotating " + cur + " to " + next + " keeps training fresh and spares joints.",
                    "Tras " + weeks + " semanas, rotar " + cur + " por " + next + " renueva el estímulo.");
        };
    }

    private static SportProfile matchSportInQuestion(String q) {
        if (q == null || q.isBlank()) return null;
        if (containsAny(q, "futsal", "society")) return SportsPerformanceCatalog.findByCode("FUTSAL");
        if (containsAny(q, "futevolei", "altinha", "areia")) return SportsPerformanceCatalog.findByCode("FUTEVOLEI_AREIA");
        if (containsAny(q, "futebol", "soccer", "chute")) return SportsPerformanceCatalog.findByCode("FUTEBOL");
        if (containsAny(q, "volei", "volleyball", "cortada", "salto vertical")) return SportsPerformanceCatalog.findByCode("VOLEI");
        if (containsAny(q, "basquete", "basketball", "enterrada")) return SportsPerformanceCatalog.findByCode("BASQUETE");
        if (containsAny(q, "corrida", "correr", "maratona", "atletismo", "running")) return SportsPerformanceCatalog.findByCode("CORRIDA");
        if (containsAny(q, "jiu", "bjj", "mma", "luta", "judo", "boxe", "muay thai", "karate")) return SportsPerformanceCatalog.findByCode("LUTAS_JIU_JITSU");
        if (containsAny(q, "natacao", "nadar", "piscina", "swimming")) return SportsPerformanceCatalog.findByCode("NATACAO");
        if (containsAny(q, "ciclismo", "bike", "bicicleta", "pedalar", "mtb")) return SportsPerformanceCatalog.findByCode("CICLISMO");
        if (containsAny(q, "beach tennis", "tenis", "padel", "raquete", "tennis")) return SportsPerformanceCatalog.findByCode("TENIS_BEACH_TENNIS");
        if (containsAny(q, "handebol", "handball")) return SportsPerformanceCatalog.findByCode("HANDEBOL");
        if (containsAny(q, "skate", "surfe", "surf", "prancha")) return SportsPerformanceCatalog.findByCode("SKATE_SURFE");
        return null;
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) return true;
        }
        return false;
    }

    private static String pickName(Exercise ex, AppLanguage lang) {
        if (lang == AppLanguage.EN) return ex.getNameEn();
        if (lang == AppLanguage.ES && ex.getNameEs() != null && !ex.getNameEs().isBlank()) return ex.getNameEs();
        return ex.getNamePt();
    }

    private static String normalize(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    private static String tr(AppLanguage lang, String pt, String en, String es) {
        if (lang == AppLanguage.EN) return en;
        if (lang == AppLanguage.ES) return es;
        return pt;
    }
}
