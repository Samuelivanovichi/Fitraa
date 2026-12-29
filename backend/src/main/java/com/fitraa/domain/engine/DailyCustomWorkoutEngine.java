package com.fitraa.domain.engine;

import com.fitraa.domain.engine.ExerciseBiomechanicsClassifier.BiomechanicsProfile;
import com.fitraa.domain.engine.HumanKinesiologyAndExerciseBrain.KinesiologyProfile;
import com.fitraa.domain.engine.HumanKinesiologyAndExerciseBrain.PrepModality;
import com.fitraa.domain.engine.InjuryGuardrailEngine.InjuryArea;
import com.fitraa.domain.engine.SportsMedicineKnowledgeEngine.MedicalTrainingProfile;
import com.fitraa.domain.engine.SportsPerformanceCatalog.SportProfile;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.CustomWorkoutItemSpec;
import com.fitraa.domain.model.EquipmentAccess;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.FitnessLevel;
import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.Sex;
import com.fitraa.domain.model.SplitDay;
import com.fitraa.domain.model.TrainingGoal;
import com.fitraa.domain.model.TrainingLog;
import com.fitraa.domain.model.TrainingLogStatus;
import com.fitraa.domain.model.TrainingTechnique;
import com.fitraa.domain.model.User;
import com.fitraa.domain.model.WorkoutItem;
import com.fitraa.domain.model.WorkoutSetLog;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Pure-domain AI generator for an extra/personalized single-day workout
 * ("Treino do Dia Personalizado") when a user decides to train on a rest day or holiday.
 *
 * Strictly studies:
 *  1. The user's weekly schedule (what was trained in the last 48h & what is scheduled in the next 48h)
 *     so recovery is NEVER sabotaged.
 *  2. Any missed/skipped workouts earlier in the current week.
 *  3. Real weekly muscle volume vs MEV/MAV landmarks to find lagging / undertrained muscles.
 *  4. User's biometric profile, goal, equipment access (or home bodyweight override),
 *     priority muscle groups, injury restrictions, and calibrated historical working weights.
 */
public final class DailyCustomWorkoutEngine {

    private static final List<String> CORE_MUSCLE_BUCKETS = List.of(
            "pectorals", "lats", "upper back", "quads", "hamstrings",
            "glutes", "delts", "biceps", "triceps", "calves", "abs"
    );

    private static final Set<String> EXCLUDED_CUSTOM_KEYWORDS = Set.of(
            "stretch", "roller", "bosu", "handstand", "planche", "flag", "impossible",
            "skin the cat", "jump", "plyo", "clapping", "sledge", "crab", "frog",
            "bear crawl", "potty", "pirate", "kayak", "bowling", "guillotine",
            "sissy", "neck", "finger", "towel", "speed squat", "drop jump", "frankenstein"
    );

    private static final Set<String> GOLD_CUSTOM_STAPLES = Set.of(
            "barbell bench press", "dumbbell bench press", "dumbbell incline bench press",
            "cable standing fly", "lever chest press", "push-up", "decline push-up", "diamond push-up",
            "cable lat pulldown", "pull-up", "chin-up", "barbell bent over row",
            "dumbbell one arm bent-over row", "cable seated row", "inverted row",
            "cable straight arm pulldown", "cable face pull",
            "barbell full squat", "dumbbell goblet squat", "sled 45° leg press",
            "dumbbell bulgarian split squat", "dumbbell lunge", "lever leg extension", "bodyweight squat",
            "barbell romanian deadlift", "dumbbell romanian deadlift", "lever seated leg curl",
            "lever lying leg curl", "barbell hip thrust", "glute bridge",
            "dumbbell shoulder press", "dumbbell lateral raise", "cable lateral raise",
            "dumbbell rear delt fly", "pike push-up",
            "barbell curl", "ez barbell curl", "dumbbell bicep curl", "dumbbell hammer curl",
            "dumbbell incline curl", "cable pushdown (with rope attachment)", "cable triceps pushdown",
            "ez barbell lying triceps extension", "dumbbell overhead triceps extension", "bench dip",
            "lever standing calf raise", "lever seated calf raise",
            "plank", "side plank", "dead bug", "hanging leg raise", "cable kneeling crunch", "ab wheel rollout"
    );

    public record CustomDailyWorkoutPlan(
            String title,
            String focusSummary,
            String aiRationale,
            List<String> targetMuscleGroups,
            List<String> protectedMuscleGroups,
            boolean homeOnly,
            int estimatedMinutes,
            List<CustomWorkoutItemSpec> items
    ) {
    }

    private DailyCustomWorkoutEngine() {
    }

    public static CustomDailyWorkoutPlan generate(
            LocalDate targetDate,
            User user,
            List<SplitDay> activeSplitDays,
            Map<UUID, List<WorkoutItem>> itemsBySplitDayId,
            List<TrainingLog> recentAndUpcomingLogs,
            List<WorkoutSetLog> recentWeekSets,
            Map<UUID, Exercise> exercisesById,
            List<Exercise> fullCatalog,
            Map<UUID, BigDecimal> calibratedWeightsByExercise,
            boolean homeOnly,
            AppLanguage language
    ) {
        AppLanguage lang = language != null ? language : (user != null ? user.getAppLanguage() : AppLanguage.PT_BR);
        LocalDate weekStart = targetDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekEnd = weekStart.plusDays(6);

        // 1. Analyze muscles trained in the last 48h (fatigue window) & scheduled in the next 48h (protection window)
        Set<String> fatiguedRecentMuscles = new LinkedHashSet<>();
        Set<String> upcomingScheduledMuscles = new LinkedHashSet<>();
        Map<String, Integer> weeklyCompletedSetsByMuscle = new HashMap<>();
        List<String> missedMusclesThisWeek = new ArrayList<>();

        Map<LocalDate, TrainingLog> logByDate = new HashMap<>();
        for (TrainingLog tl : recentAndUpcomingLogs) {
            logByDate.put(tl.getScheduledDate(), tl);
        }

        // Count completed sets this week per muscle
        Map<UUID, LocalDate> logDateById = new HashMap<>();
        for (TrainingLog tl : recentAndUpcomingLogs) {
            logDateById.put(tl.getId(), tl.getScheduledDate());
        }
        for (WorkoutSetLog set : recentWeekSets) {
            LocalDate d = logDateById.get(set.getTrainingLogId());
            if (d == null) continue;
            Exercise ex = exercisesById.get(set.getExerciseId());
            if (ex == null) continue;
            String primary = canonicalBucket(ex.getTargetMuscle());
            if (!d.isBefore(weekStart) && !d.isAfter(weekEnd)) {
                weeklyCompletedSetsByMuscle.merge(primary, 1, Integer::sum);
            }
            long daysAgo = targetDate.toEpochDay() - d.toEpochDay();
            if (daysAgo >= 1 && daysAgo <= 2) {
                fatiguedRecentMuscles.add(primary);
            }
        }

        // Also inspect completed logs in last 48h & upcoming planned logs in next 48h & skipped/missed earlier this week
        Map<Integer, SplitDay> splitDayByDow = new HashMap<>();
        Map<UUID, SplitDay> splitDayById = new HashMap<>();
        for (SplitDay sd : activeSplitDays) {
            splitDayByDow.put(sd.getDayOfWeek(), sd);
            splitDayById.put(sd.getId(), sd);
        }

        for (long delta = -2; delta <= 2; delta++) {
            if (delta == 0) continue;
            LocalDate probe = targetDate.plusDays(delta);
            TrainingLog tl = logByDate.get(probe);
            Set<String> dayMuscles = extractMusclesForDate(probe, tl, splitDayById, splitDayByDow, itemsBySplitDayId, exercisesById);
            if (delta < 0) {
                if (tl != null && tl.getStatus() == TrainingLogStatus.COMPLETED) {
                    fatiguedRecentMuscles.addAll(dayMuscles);
                } else if (tl != null && (tl.getStatus() == TrainingLogStatus.SKIPPED || tl.getStatus() == TrainingLogStatus.PLANNED)
                        && !probe.isBefore(weekStart)) {
                    missedMusclesThisWeek.addAll(dayMuscles);
                }
            } else {
                // Next 1-2 days scheduled training -> protect these muscles so we don't hurt tomorrow's workout!
                boolean isPlanned = tl != null
                        ? tl.getStatus() == TrainingLogStatus.PLANNED
                        : (splitDayByDow.get(probe.getDayOfWeek().getValue()) != null
                            && !splitDayByDow.get(probe.getDayOfWeek().getValue()).isRestDay());
                if (isPlanned) {
                    upcomingScheduledMuscles.addAll(dayMuscles);
                }
            }
        }

        // Check missed earlier days in this week (from Monday up to targetDate - 1)
        for (LocalDate d = weekStart; d.isBefore(targetDate); d = d.plusDays(1)) {
            TrainingLog tl = logByDate.get(d);
            if (tl != null && (tl.getStatus() == TrainingLogStatus.SKIPPED || tl.getStatus() == TrainingLogStatus.PLANNED)) {
                missedMusclesThisWeek.addAll(extractMusclesForDate(d, tl, splitDayById, splitDayByDow, itemsBySplitDayId, exercisesById));
            }
        }

        Set<String> protectedMuscles = new LinkedHashSet<>();
        protectedMuscles.addAll(fatiguedRecentMuscles);
        protectedMuscles.addAll(upcomingScheduledMuscles);

        // 2. Score every muscle bucket to choose the best 3–4 targets for today
        //    Integrating user priorities, 12 Brazilian sports + sport focus, and clinical medicine profile!
        MedicalTrainingProfile med = SportsMedicineKnowledgeEngine.evaluateForUser(user);
        List<SportProfile> practicedSports = SportsPerformanceCatalog.parseSports(
                user != null ? user.getPracticedSports() : List.of()
        );
        String sportFocus = SportsPerformanceCatalog.normalizeSportFocus(
                user != null ? user.getSportFocus() : null
        );
        boolean inSeasonSport = !practicedSports.isEmpty()
                && SportsPerformanceCatalog.FOCUS_IN_SEASON_MAINTENANCE.equals(sportFocus);

        Set<String> sportProtectiveBuckets = new HashSet<>();
        for (SportProfile sp : practicedSports) {
            for (String pb : sp.protectiveMuscleBuckets()) {
                sportProtectiveBuckets.add(canonicalBucket(pb));
            }
        }

        Set<String> userPriorities = new HashSet<>();
        if (user != null && user.getPriorityMuscleGroups() != null) {
            for (String p : user.getPriorityMuscleGroups()) {
                userPriorities.add(canonicalBucket(p));
            }
        }

        List<MusclePriorityScore> ranked = new ArrayList<>();
        for (String bucket : CORE_MUSCLE_BUCKETS) {
            int score = 50;
            int doneSets = weeklyCompletedSetsByMuscle.getOrDefault(bucket, 0);
            int targetMev = targetWeeklyMev(bucket, user != null ? user.getFitnessLevel() : FitnessLevel.INTERMEDIATE);

            // Huge bonus if under MEV this week
            if (doneSets < targetMev) {
                score += (targetMev - doneSets) * 8;
            } else {
                score -= (doneSets - targetMev) * 4;
            }
            // Bonus if missed earlier this week
            if (missedMusclesThisWeek.contains(bucket)) {
                score += 45;
            }
            // Bonus if user priority muscle
            if (userPriorities.contains(bucket)) {
                score += 30;
            }
            // Bonus for muscles that directly protect or power the athlete's practiced sports
            if (sportProtectiveBuckets.contains(bucket)) {
                score += SportsPerformanceCatalog.FOCUS_INJURY_PREVENTION.equals(sportFocus) ? 26 : 16;
            }
            // In-season match protection: avoid blasting quads/hamstrings on extra rest-day workouts
            if (inSeasonSport && (bucket.equals("quads") || bucket.equals("hamstrings"))) {
                score -= 28;
            }
            // Strong recovery protection for muscles trained in last 48h or scheduled in next 48h
            if (fatiguedRecentMuscles.contains(bucket)) {
                score -= 95;
            }
            if (upcomingScheduledMuscles.contains(bucket)) {
                score -= 75;
            }
            // Small/fast-recovering muscles (calves, abs, delts/rear delts, arms) are always great bonus choices!
            if (bucket.equals("abs") || bucket.equals("calves") || bucket.equals("delts")) {
                score += 18;
            }
            ranked.add(new MusclePriorityScore(bucket, score, doneSets));
        }

        ranked.sort(Comparator.comparingInt(MusclePriorityScore::score).reversed());

        // Pick top 3-4 muscles (avoiding fatigued/upcoming unless all muscles are protected, in which case prefer fast-recovering accessories)
        List<String> chosenMuscles = new ArrayList<>();
        for (MusclePriorityScore ms : ranked) {
            if (chosenMuscles.size() >= 3) break;
            if (!protectedMuscles.contains(ms.bucket()) || ms.bucket().equals("abs") || ms.bucket().equals("calves")) {
                chosenMuscles.add(ms.bucket());
            }
        }
        if (chosenMuscles.size() < 3) {
            for (MusclePriorityScore ms : ranked) {
                if (chosenMuscles.size() >= 3) break;
                if (!chosenMuscles.contains(ms.bucket())) {
                    chosenMuscles.add(ms.bucket());
                }
            }
        }
        if (!chosenMuscles.contains("abs") && chosenMuscles.size() < 4) {
            chosenMuscles.add("abs");
        }

        // 3. Filter exercise catalog by user's gym/home equipment configuration & injuries
        EquipmentAccess access = homeOnly
                ? EquipmentAccess.CALISTHENICS
                : (user != null && user.getEquipmentAccess() != null ? user.getEquipmentAccess() : EquipmentAccess.FULL_GYM);
        List<String> injuries = user != null && user.getInjuriesLimitations() != null ? user.getInjuriesLimitations() : List.of();
        List<String> missingGym = user != null && user.getMissingGymEquipment() != null ? user.getMissingGymEquipment() : List.of();
        List<String> homeGear = user != null && user.getHomeEquipment() != null ? user.getHomeEquipment() : List.of();
        Set<InjuryArea> injuryAreas = InjuryGuardrailEngine.parseFlags(injuries);
        List<Exercise> eligibleCatalog;
        if (homeOnly) {
            boolean hasCustomHomeGear = !homeGear.isEmpty();
            eligibleCatalog = fullCatalog.stream()
                    .filter(e -> hasCustomHomeGear
                            ? EquipmentCatalog.isAllowedAtHome(e, homeGear)
                            : HomeCalisthenicsEngine.isZeroEquipmentHomeExercise(e))
                    .filter(DailyCustomWorkoutEngine::isCleanExercise)
                    .filter(e -> !violatesInjury(e, injuries))
                    .toList();
            if (eligibleCatalog.isEmpty()) {
                eligibleCatalog = fullCatalog.stream()
                        .filter(HomeCalisthenicsEngine::isZeroEquipmentHomeExercise)
                        .toList();
            }
        } else {
            eligibleCatalog = fullCatalog.stream()
                    .filter(e -> isAllowedForEquipment(e, access))
                    .filter(e -> EquipmentCatalog.isAllowedInGym(e, missingGym))
                    .filter(e -> !violatesInjury(e, injuries))
                    .filter(DailyCustomWorkoutEngine::isCleanExercise)
                    .toList();
            if (eligibleCatalog.size() < 10) {
                eligibleCatalog = fullCatalog.stream()
                        .filter(e -> EquipmentCatalog.isAllowedInGym(e, missingGym))
                        .filter(DailyCustomWorkoutEngine::isCleanExercise)
                        .toList();
            }
        }

        // 4. Determine session size from user's sessionDurationMinutes (default 45-55 min -> 5-6 exercises)
        int durationTarget = (user != null && user.getSessionDurationMinutes() != null)
                ? Math.max(25, Math.min(75, user.getSessionDurationMinutes()))
                : 50;
        int exerciseTargetCount = durationTarget <= 35 ? 4 : (durationTarget <= 55 ? 5 : 6);

        TrainingGoal goal = user != null && user.getPrimaryGoal() != null ? user.getPrimaryGoal() : TrainingGoal.HYPERTROPHY;
        String baseReps = homeOnly ? "12-18" : switch (goal) {
            case STRENGTH -> med.minSafeRepsFloor() >= 8 ? "8-10" : "5-8";
            case FAT_LOSS, ENDURANCE -> "12-15";
            default -> med.minSafeRepsFloor() >= 10 ? "10-14" : "8-12";
        };
        int rawBaseRest = homeOnly ? 60 : (goal == TrainingGoal.STRENGTH ? 120 : (user != null && user.getSex() == Sex.FEMALE ? 65 : 75));
        int baseRest = Math.max(45, Math.min(180, rawBaseRest + med.extraInterSetRestSeconds()));

        Set<UUID> pickedIds = new HashSet<>();
        List<CustomWorkoutItemSpec> items = new ArrayList<>();
        int orderIndex = 0;

        // Prepend 1 active mobility / prehab opener whenever the athlete has injuries OR practices sports
        boolean prepAdded = false;
        if (!injuryAreas.isEmpty() || !practicedSports.isEmpty()) {
            boolean dayLower = chosenMuscles.stream().anyMatch(m -> m.equals("quads") || m.equals("hamstrings") || m.equals("glutes") || m.equals("calves"));
            boolean dayUpper = chosenMuscles.stream().anyMatch(m -> m.equals("pectorals") || m.equals("lats") || m.equals("upper back") || m.equals("delts") || m.equals("biceps") || m.equals("triceps"));
            Exercise prepOpener = null;
            int bestPrepScore = 0;
            for (Exercise ex : fullCatalog) {
                boolean eqOk = homeOnly
                        ? EquipmentCatalog.isAllowedAtHome(ex, homeGear)
                        : EquipmentCatalog.isAllowedInGym(ex, missingGym);
                if (!eqOk || violatesInjury(ex, injuries)) continue;
                KinesiologyProfile kin = HumanKinesiologyAndExerciseBrain.analyze(ex);
                int s = 0;
                if (!injuryAreas.isEmpty()) {
                    s += InjuryRehabCatalog.scoreRehabWarmupMatch(ex, injuryAreas, dayLower, dayUpper);
                }
                if (!practicedSports.isEmpty()) {
                    s += SportsPerformanceCatalog.scoreMobilityForSports(ex, practicedSports, dayLower, dayUpper);
                }
                // Strongly prefer active mobility & dynamic activation pre-workout over passive static stretching
                if (kin.prepModality() == PrepModality.ACTIVE_MOBILITY) {
                    s += 18;
                } else if (kin.prepModality() == PrepModality.DYNAMIC_ACTIVATION) {
                    s += 14;
                } else if (kin.prepModality() == PrepModality.STATIC_FLEXIBILITY && (goal == TrainingGoal.STRENGTH || goal == TrainingGoal.ATHLETIC_PERFORMANCE)) {
                    s -= 16;
                }
                if (s > bestPrepScore) {
                    bestPrepScore = s;
                    prepOpener = ex;
                }
            }
            if (prepOpener != null && bestPrepScore >= 18) {
                pickedIds.add(prepOpener.getId());
                prepAdded = true;
                boolean isHold = normalize(prepOpener.getNameEn()).contains("stretch") || normalize(prepOpener.getNameEn()).contains("plank");
                String sportNames = SportsPerformanceCatalog.joinSportNames(practicedSports, lang);
                String prepNote = !injuryAreas.isEmpty()
                        ? (lang == AppLanguage.EN
                            ? "Warm-up & active mobility adapted to your joint profile (keep discomfort ≤ 3/10)."
                            : (lang == AppLanguage.ES
                                ? "Calentamiento y movilidad articular según tu perfil (molestia ≤ 3/10)."
                                : "Mobilidade e aquecimento adaptados ao seu perfil articular (mantenha desconforto ≤ 3/10)."))
                        : (lang == AppLanguage.EN
                            ? "Active mobility opener tailored for " + sportNames + "."
                            : (lang == AppLanguage.ES
                                ? "Movilidad activa inicial adaptada para " + sportNames + "."
                                : "Mobilidade ativa inicial direcionada para seu esporte (" + sportNames + ")."));
                items.add(new CustomWorkoutItemSpec(
                        UUID.randomUUID(),
                        prepOpener.getId(),
                        orderIndex++,
                        SetMode.STANDARD,
                        isHold ? TrainingTechnique.STRAIGHT_SETS : TrainingTechnique.TEMPO_TRAINING,
                        isHold ? null : "3-1-2-0",
                        null,
                        2,
                        isHold ? "30s" : "12-15",
                        35,
                        30,
                        null,
                        null,
                        null,
                        prepNote,
                        null
                ));
            }
        }

        // Allocate 2 exercises for top primary muscle, 1-2 for second, 1 for third, 1 for core/abs
        int[] slotsPerMuscle = exerciseTargetCount >= 6 ? new int[]{2, 2, 1, 1}
                : exerciseTargetCount == 5 ? new int[]{2, 1, 1, 1}
                : new int[]{2, 1, 1, 0};

        int maxTotalItems = exerciseTargetCount + (prepAdded ? 1 : 0);
        for (int i = 0; i < chosenMuscles.size() && items.size() < maxTotalItems; i++) {
            String bucket = chosenMuscles.get(i);
            int want = i < slotsPerMuscle.length ? slotsPerMuscle[i] : 1;
            for (int k = 0; k < want && items.size() < maxTotalItems; k++) {
                boolean preferCompound = (k == 0);
                Exercise picked = pickBestExerciseForMuscle(
                        bucket, eligibleCatalog, pickedIds, preferCompound, homeOnly,
                        homeGear, injuryAreas, practicedSports, sportFocus, goal, med
                );
                if (picked == null) continue;
                pickedIds.add(picked.getId());

                boolean isCore = "abs".equals(bucket);
                boolean isIso = isCore && normalize(picked.getNameEn()).contains("plank");
                String reps = isIso ? "40-50s" : (isCore || "calves".equals(bucket) ? "12-16" : baseReps);
                int sets = (k == 0 && !isCore && !med.cnsEndocrineRecoveryGuard() && !inSeasonSport) ? 4 : 3;
                int rest = isCore || "calves".equals(bucket) ? 60 : baseRest;
                BigDecimal calibratedWeight = homeOnly ? null : calibratedWeightsByExercise.get(picked.getId());

                String baseNote = switch (lang) {
                    case EN -> "Focused on " + bucketLabel(bucket, lang) + " while respecting your weekly recovery.";
                    case ES -> "Foco en " + bucketLabel(bucket, lang) + " respetando tu recuperación semanal.";
                    case PT_BR -> "Foco em " + bucketLabel(bucket, lang) + ", respeitando a recuperação da sua semana.";
                };
                String jointCue = InjuryGuardrailEngine.jointCareCue(injuryAreas, resolveSimpleSubPattern(picked), lang);
                String clinicalCue = med.hypertensionGuard()
                        ? (lang == AppLanguage.PT_BR ? " Respire continuamente (sem prender o ar na força)." : " Breathe continuously (avoid Valsalva).")
                        : (med.mcGillSpineHygieneNeeded() && "abs".equals(bucket)
                            ? (lang == AppLanguage.PT_BR ? " Mantenha a coluna neutra e o abdômen firme." : " Keep spine neutral and braced.")
                            : "");
                String note = baseNote + jointCue + clinicalCue;

                String cadence = homeOnly ? "3-1-1-0" : "2-0-1-0";
                BiomechanicsProfile pickedBio = ExerciseBiomechanicsClassifier.classify(picked);
                int adaptedWorkSec = LocalWorkoutEngine.computeCadenceWorkSeconds(
                        reps,
                        cadence,
                        SetMode.STANDARD,
                        pickedBio.compound(),
                        picked.getNameEn()
                );

                items.add(new CustomWorkoutItemSpec(
                        UUID.randomUUID(),
                        picked.getId(),
                        orderIndex++,
                        SetMode.STANDARD,
                        homeOnly ? TrainingTechnique.TEMPO_TRAINING : TrainingTechnique.STRAIGHT_SETS,
                        cadence,
                        null,
                        sets,
                        reps,
                        adaptedWorkSec,
                        rest,
                        null,
                        null,
                        calibratedWeight,
                        note,
                        null
                ));
            }
        }

        List<String> targetLabels = chosenMuscles.stream().map(b -> bucketLabel(b, lang)).toList();
        List<String> protectedLabels = protectedMuscles.stream().limit(4).map(b -> bucketLabel(b, lang)).toList();

        String focusText = String.join(", ", targetLabels);
        String title = switch (lang) {
            case EN -> (homeOnly ? "Home Workout — " : "Today's Session — ") + String.join(" & ", targetLabels.stream().limit(2).toList());
            case ES -> (homeOnly ? "Entreno en Casa — " : "Sesión de Hoy — ") + String.join(" y ", targetLabels.stream().limit(2).toList());
            case PT_BR -> (homeOnly ? "Treino em Casa — " : "Treino do Dia — ")
                    + String.join(" & ", targetLabels.stream().limit(2).toList());
        };

        String rationale = buildRationale(lang, targetLabels, protectedLabels, !missedMusclesThisWeek.isEmpty(), homeOnly);
        int estimatedMinutes = Math.max(25, items.size() * 8 + 6);

        return new CustomDailyWorkoutPlan(
                title,
                focusText,
                rationale,
                targetLabels,
                protectedLabels,
                homeOnly,
                estimatedMinutes,
                items
        );
    }

    private static Exercise pickBestExerciseForMuscle(
            String bucket,
            List<Exercise> catalog,
            Set<UUID> alreadyPicked,
            boolean preferCompound,
            boolean homeOnly,
            List<String> homeGear,
            Set<InjuryArea> injuryAreas,
            List<SportProfile> practicedSports,
            String sportFocus,
            TrainingGoal goal,
            MedicalTrainingProfile med
    ) {
        Exercise best = null;
        int bestScore = Integer.MIN_VALUE;

        for (Exercise ex : catalog) {
            if (alreadyPicked.contains(ex.getId())) {
                continue;
            }
            String exBucket = canonicalBucket(ex.getTargetMuscle());
            boolean exactMatch = exBucket.equals(bucket);
            boolean homeCompatible = homeOnly && isHomeBucketFallback(bucket, exBucket, normalize(ex.getTargetMuscle()));
            if (!exactMatch && !homeCompatible) {
                continue;
            }
            int score = exactMatch ? 40 : 0;
            String nameLower = normalize(ex.getNameEn());
            if (homeOnly) {
                if (HomeCalisthenicsEngine.isGoldHomeStaple(ex)) {
                    score += 130;
                }
                if (homeGear != null && !homeGear.isEmpty()) {
                    score += EquipmentCatalog.homeEquipmentUtilizationBonus(ex, homeGear);
                }
            } else if (GOLD_CUSTOM_STAPLES.contains(nameLower)) {
                score += 120;
            }
            BiomechanicsProfile bio = ExerciseBiomechanicsClassifier.classify(ex);
            KinesiologyProfile kin = HumanKinesiologyAndExerciseBrain.analyze(ex);
            if (preferCompound && bio.compound()) {
                score += 45;
            } else if (!preferCompound && !bio.compound()) {
                score += 25;
            }
            score += HumanKinesiologyAndExerciseBrain.scoreForGoalAndStimulus(
                    kin, goal, goal == TrainingGoal.HYPERTROPHY, false
            );
            score += SportsMedicineKnowledgeEngine.scoreMedicalSuitability(ex, bio, med);
            if (practicedSports != null && !practicedSports.isEmpty()) {
                score += SportsPerformanceCatalog.scoreExerciseForSports(ex, practicedSports, sportFocus);
            }
            if (injuryAreas != null && !injuryAreas.isEmpty()) {
                if (InjuryGuardrailEngine.isContraindicated(ex, bio, injuryAreas, false)) {
                    score -= 500;
                } else {
                    score += InjuryGuardrailEngine.jointFriendlyBonus(ex, bio, injuryAreas);
                }
            }
            if (homeOnly && "body weight".equalsIgnoreCase(ex.getEquipment())) {
                score += 60;
            } else if (!homeOnly && (nameLower.contains("barbell") || nameLower.contains("dumbbell") || nameLower.contains("cable") || nameLower.contains("lever"))) {
                score += 15;
            }
            if (nameLower.length() > 38) {
                score -= 20;
            }
            if (score > bestScore) {
                bestScore = score;
                best = ex;
            }
        }
        return best;
    }

    private static String resolveSimpleSubPattern(Exercise ex) {
        String n = normalize(ex.getNameEn());
        if (n.contains("leg press")) return "LEG_PRESS_PATTERN";
        if (n.contains("squat") || n.contains("hack")) return "SQUAT_PATTERN";
        if (n.contains("lunge") || n.contains("split")) return "LUNGE_UNILATERAL";
        if (n.contains("deadlift") || n.contains("romanian") || n.contains("stiff")) return "HIP_HINGE";
        if (n.contains("glute bridge") || n.contains("hip thrust")) return "GLUTE_BRIDGE";
        if (n.contains("press") || n.contains("push-up")) return "HORIZONTAL_PRESS";
        if (n.contains("fly")) return "CHEST_FLY";
        if (n.contains("lateral raise")) return "LATERAL_RAISE";
        if (n.contains("pulldown") || n.contains("pull-up")) return "VERTICAL_PULL";
        if (n.contains("row")) return "HORIZONTAL_ROW";
        if (n.contains("curl")) return "BICEP_CURL";
        if (n.contains("tricep") || n.contains("pushdown")) return "TRICEP_EXT";
        if (n.contains("calf")) return "CALF_RAISE";
        return "GENERAL";
    }

    private static boolean isHomeBucketFallback(String wantedBucket, String candidateBucket, String rawTarget) {
        if ("lats".equals(wantedBucket) || "upper back".equals(wantedBucket)) {
            return "upper back".equals(candidateBucket) || "spine".equals(rawTarget);
        }
        if ("hamstrings".equals(wantedBucket)) {
            return "glutes".equals(candidateBucket) || "spine".equals(rawTarget);
        }
        if ("delts".equals(wantedBucket)) {
            return "pectorals".equals(candidateBucket) || "triceps".equals(candidateBucket);
        }
        return false;
    }

    private static Set<String> extractMusclesForDate(
            LocalDate date,
            TrainingLog log,
            Map<UUID, SplitDay> splitDayById,
            Map<Integer, SplitDay> splitDayByDow,
            Map<UUID, List<WorkoutItem>> itemsBySplitDayId,
            Map<UUID, Exercise> exercisesById
    ) {
        Set<String> muscles = new LinkedHashSet<>();
        if (log != null && log.getCustomItems() != null && !log.getCustomItems().isEmpty()) {
            for (CustomWorkoutItemSpec spec : log.getCustomItems()) {
                Exercise ex = exercisesById.get(spec.exerciseId());
                if (ex != null) {
                    muscles.add(canonicalBucket(ex.getTargetMuscle()));
                }
            }
            return muscles;
        }
        SplitDay sd = null;
        if (log != null && log.getSplitDayId() != null) {
            sd = splitDayById.get(log.getSplitDayId());
        } else if (log == null) {
            sd = splitDayByDow.get(date.getDayOfWeek().getValue());
        }
        if (sd == null || sd.isRestDay()) {
            return muscles;
        }
        for (WorkoutItem item : itemsBySplitDayId.getOrDefault(sd.getId(), List.of())) {
            Exercise ex = exercisesById.get(item.getExerciseId());
            if (ex != null) {
                muscles.add(canonicalBucket(ex.getTargetMuscle()));
            }
        }
        return muscles;
    }

    private static String buildRationale(
            AppLanguage lang,
            List<String> targets,
            List<String> protectedMuscles,
            boolean recoveringMissed,
            boolean homeOnly
    ) {
        String targetStr = String.join(", ", targets);
        String protStr = protectedMuscles.isEmpty() ? "" : String.join(", ", protectedMuscles);
        if (lang == AppLanguage.EN) {
            return "Focused on " + targetStr
                    + (!protStr.isEmpty() ? ", resting " + protStr + " for recovery." : ".")
                    + (homeOnly ? " Bodyweight only." : "");
        }
        if (lang == AppLanguage.ES) {
            return "Foco en " + targetStr
                    + (!protStr.isEmpty() ? ", descansando " + protStr + "." : ".")
                    + (homeOnly ? " Solo peso corporal." : "");
        }
        return "Foco em " + targetStr
                + (recoveringMissed ? " (recuperando volume da semana)" : "")
                + (!protStr.isEmpty() ? ", poupando " + protStr + "." : ".")
                + (homeOnly ? " 100% peso corporal." : "");
    }

    private static boolean isAllowedForEquipment(Exercise ex, EquipmentAccess access) {
        String eq = normalize(ex.getEquipment());
        return switch (access) {
            case CALISTHENICS -> HomeCalisthenicsEngine.isZeroEquipmentHomeExercise(ex);
            case MINIMAL_BANDS -> eq.equals("body weight") || eq.equals("band") || eq.equals("resistance band");
            case HOME_DUMBBELLS -> eq.equals("body weight") || eq.equals("dumbbell") || eq.equals("band") || eq.equals("kettlebell");
            case HOME_BARBELL -> eq.equals("body weight") || eq.equals("barbell") || eq.equals("olympic barbell")
                    || eq.equals("ez barbell") || eq.equals("dumbbell") || eq.equals("band");
            case FULL_GYM -> true;
        };
    }

    private static boolean violatesInjury(Exercise ex, List<String> injuries) {
        if (injuries == null || injuries.isEmpty()) return false;
        Set<InjuryArea> areas = InjuryGuardrailEngine.parseFlags(injuries);
        if (areas.isEmpty()) return false;
        BiomechanicsProfile bio = ExerciseBiomechanicsClassifier.classify(ex);
        return InjuryGuardrailEngine.isContraindicated(ex, bio, areas, false);
    }

    private static boolean isCleanExercise(Exercise ex) {
        String name = normalize(ex.getNameEn());
        for (String bad : EXCLUDED_CUSTOM_KEYWORDS) {
            if (name.contains(bad)) return false;
        }
        return !"cardio".equalsIgnoreCase(ex.getBodyPart()) && !"neck".equalsIgnoreCase(ex.getBodyPart());
    }

    public static String canonicalBucket(String raw) {
        String m = normalize(raw);
        if (m.contains("pec") || m.contains("chest") || m.contains("peit")) return "pectorals";
        if (m.contains("lat") || m.contains("dorsal")) return "lats";
        if (m.contains("upper back") || m.contains("back") || m.contains("costa") || m.contains("trap") || m.contains("rhomboid")) return "upper back";
        if (m.contains("quad")) return "quads";
        if (m.contains("hamstring") || m.contains("posterior")) return "hamstrings";
        if (m.contains("glut") || m.contains("abductor")) return "glutes";
        if (m.contains("delt") || m.contains("shoulder") || m.contains("ombro")) return "delts";
        if (m.contains("bicep") || m.contains("bícep")) return "biceps";
        if (m.contains("tricep") || m.contains("trícep")) return "triceps";
        if (m.contains("calv") || m.contains("calf") || m.contains("pantur")) return "calves";
        if (m.contains("abs") || m.contains("core") || m.contains("waist") || m.contains("abdom") || m.contains("obliq")) return "abs";
        return m;
    }

    public static int targetWeeklyMev(String bucket, FitnessLevel level) {
        int base = switch (bucket) {
            case "pectorals", "lats", "upper back", "quads" -> 10;
            case "hamstrings", "glutes", "delts" -> 8;
            case "biceps", "triceps", "calves", "abs" -> 6;
            default -> 6;
        };
        if (level == FitnessLevel.BEGINNER) return Math.max(4, base - 2);
        if (level == FitnessLevel.ADVANCED) return base + 2;
        return base;
    }

    public static String bucketLabel(String bucket, AppLanguage lang) {
        if (lang == AppLanguage.EN) {
            return switch (bucket) {
                case "pectorals" -> "Chest";
                case "lats" -> "Lats";
                case "upper back" -> "Upper Back";
                case "quads" -> "Quads";
                case "hamstrings" -> "Hamstrings";
                case "glutes" -> "Glutes";
                case "delts" -> "Shoulders";
                case "biceps" -> "Biceps";
                case "triceps" -> "Triceps";
                case "calves" -> "Calves";
                case "abs" -> "Core & Abs";
                default -> bucket;
            };
        }
        if (lang == AppLanguage.ES) {
            return switch (bucket) {
                case "pectorals" -> "Pecho";
                case "lats" -> "Dorsales";
                case "upper back" -> "Espalda Alta";
                case "quads" -> "Cuádriceps";
                case "hamstrings" -> "Isquiotibiales";
                case "glutes" -> "Glúteos";
                case "delts" -> "Hombros";
                case "biceps" -> "Bíceps";
                case "triceps" -> "Tríceps";
                case "calves" -> "Pantorrillas";
                case "abs" -> "Abdomen y Core";
                default -> bucket;
            };
        }
        return switch (bucket) {
            case "pectorals" -> "Peitoral";
            case "lats" -> "Dorsais";
            case "upper back" -> "Costas Superiores";
            case "quads" -> "Quadríceps";
            case "hamstrings" -> "Posteriores de Coxa";
            case "glutes" -> "Glúteos";
            case "delts" -> "Ombros";
            case "biceps" -> "Bíceps";
            case "triceps" -> "Tríceps";
            case "calves" -> "Panturrilhas";
            case "abs" -> "Abdômen e Core";
            default -> bucket;
        };
    }

    private static String normalize(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    private record MusclePriorityScore(String bucket, int score, int doneSets) {
    }
}
