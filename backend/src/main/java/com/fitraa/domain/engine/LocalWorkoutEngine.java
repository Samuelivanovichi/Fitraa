package com.fitraa.domain.engine;

import com.fitraa.domain.engine.ExerciseBiomechanicsClassifier.BiomechanicsProfile;
import com.fitraa.domain.engine.ExerciseBiomechanicsClassifier.MovementPattern;
import com.fitraa.domain.engine.HumanKinesiologyAndExerciseBrain.KinesiologyProfile;
import com.fitraa.domain.engine.InjuryGuardrailEngine.InjuryArea;
import com.fitraa.domain.engine.SportsMedicineKnowledgeEngine.MedicalTrainingProfile;
import com.fitraa.domain.engine.SportsPerformanceCatalog.SportProfile;
import com.fitraa.domain.exception.BusinessRuleException;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.EquipmentAccess;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.ExerciseTypeCategory;
import com.fitraa.domain.model.FitnessLevel;
import com.fitraa.domain.model.RecoveryCapacity;
import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.Sex;
import com.fitraa.domain.model.SplitType;
import com.fitraa.domain.model.StressLevel;
import com.fitraa.domain.model.TrainingGoal;
import com.fitraa.domain.model.TrainingTechnique;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class LocalWorkoutEngine {

    private static final BigDecimal MIN_WEIGHT_KG = new BigDecimal("20.00");
    private static final BigDecimal MAX_WEIGHT_KG = new BigDecimal("400.00");
    private static final BigDecimal MIN_HEIGHT_CM = new BigDecimal("80.00");
    private static final BigDecimal MAX_HEIGHT_CM = new BigDecimal("260.00");
    private static final BigDecimal HIGH_BMI_THRESHOLD = new BigDecimal("30.0");
    private static final BigDecimal VERY_HIGH_BMI_THRESHOLD = new BigDecimal("32.0");
    private static final BigDecimal LOW_SLEEP_THRESHOLD = new BigDecimal("6.5");

    private static final int MIN_AGE = 13;
    private static final int MAX_AGE = 120;
    private static final int MIN_DURATION_MINUTES = 15;
    private static final int MAX_DURATION_MINUTES = 240;
    private static final int MIN_REST_SECONDS = 45;
    private static final int MAX_REST_SECONDS = 240;

    private static final int COMPOUND_WORK_SECONDS = 45;
    private static final int ACCESSORY_WORK_SECONDS = 35;
    private static final int REST_PAUSE_WORK_SECONDS = 55;
    private static final int CLUSTER_MINI_SET_WORK_SECONDS = 15;

    /**
     * Dynamically adapts set work duration to the exercise's X-X-X-X tempo cadence,
     * rep target (including isometrics like "40-50s"), set mode, compound setup time,
     * and unilateral/alternating execution so the timer never feels rushed.
     */
    public static int computeCadenceWorkSeconds(
            String repsTarget,
            String cadence,
            SetMode setMode,
            boolean compound,
            String exerciseName
    ) {
        if (setMode == SetMode.EMOM) {
            return 60;
        }
        if (setMode == SetMode.AMRAP) {
            return 300;
        }

        String reps = repsTarget == null ? "" : repsTarget.trim().toLowerCase(Locale.ROOT);
        // Time-based isometric target (e.g. "40-50s", "45s")
        if (reps.matches(".*\\d+\\s*s\\b.*")) {
            int maxSec = extractMaxInt(reps, 45);
            int total = roundUpTo5(maxSec + 5);
            return Math.max(30, Math.min(180, total));
        }

        double cadenceSeconds = parseCadenceSecondsPerRep(cadence);
        double secPerRep = (cadenceSeconds > 0 ? cadenceSeconds : (compound ? 3.5 : 3.0)) + 0.5;

        String nameLower = exerciseName == null ? "" : exerciseName.toLowerCase(Locale.ROOT);
        boolean unilateral = nameLower.contains("single")
                || nameLower.contains("one arm")
                || nameLower.contains("one-arm")
                || nameLower.contains("one leg")
                || nameLower.contains("one-leg")
                || nameLower.contains("unilateral")
                || nameLower.contains("alternat")
                || nameLower.contains("bulgarian")
                || nameLower.contains("split squat")
                || nameLower.contains("lunge")
                || nameLower.contains("step-up")
                || nameLower.contains("step up");

        if (setMode == SetMode.CLUSTER) {
            // e.g. "3x3" -> 3 reps per mini-cluster
            int clusterReps = 3;
            int xIdx = reps.indexOf('x');
            if (xIdx >= 0 && xIdx + 1 < reps.length()) {
                clusterReps = Math.max(1, Math.min(8, extractMaxInt(reps.substring(xIdx + 1), 3)));
            }
            int raw = (int) Math.ceil(clusterReps * secPerRep + 8.0);
            return Math.max(20, Math.min(55, roundUpTo5(raw)));
        }

        if (setMode == SetMode.REST_PAUSE || setMode == SetMode.DROPSET) {
            // e.g. "10+4+4" or "10+10" -> main bout reps before intra-rest
            int plusIdx = reps.indexOf('+');
            String firstSegment = plusIdx > 0 ? reps.substring(0, plusIdx) : reps;
            int mainReps = Math.max(4, Math.min(20, extractMaxInt(firstSegment, 10)));
            double factor = unilateral ? 1.5 : 1.0;
            int raw = (int) Math.ceil(mainReps * secPerRep * factor + 8.0);
            return Math.max(25, Math.min(70, roundUpTo5(raw)));
        }

        int maxReps = Math.max(1, Math.min(30, extractMaxInt(reps, 10)));
        double activeSeconds = maxReps * secPerRep * (unilateral ? 1.7 : 1.0);
        int setupBuffer = compound ? 12 : 8;
        int total = roundUpTo5((int) Math.ceil(activeSeconds + setupBuffer));
        return Math.max(40, Math.min(180, total));
    }

    private static double parseCadenceSecondsPerRep(String cadence) {
        if (cadence == null || cadence.isBlank()) {
            return 0.0;
        }
        String[] parts = cadence.trim().split("-");
        if (parts.length < 3) {
            return 0.0;
        }
        double sum = 0.0;
        int parsed = 0;
        for (String p : parts) {
            String token = p.trim().toUpperCase(Locale.ROOT);
            if (token.isEmpty()) {
                continue;
            }
            if ("X".equals(token)) {
                sum += 1.0;
                parsed++;
            } else {
                try {
                    int val = Integer.parseInt(token);
                    sum += Math.max(0, Math.min(10, val));
                    parsed++;
                } catch (NumberFormatException ignored) {
                    // ignore malformed token
                }
            }
        }
        return parsed >= 3 ? sum : 0.0;
    }

    private static int extractMaxInt(String text, int fallback) {
        if (text == null || text.isBlank()) {
            return fallback;
        }
        int best = -1;
        int cur = 0;
        boolean inNum = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '0' && c <= '9') {
                cur = cur * 10 + (c - '0');
                inNum = true;
            } else if (inNum) {
                if (cur > best) {
                    best = cur;
                }
                cur = 0;
                inNum = false;
            }
        }
        if (inNum && cur > best) {
            best = cur;
        }
        return best > 0 ? best : fallback;
    }

    private static int roundUpTo5(int seconds) {
        return ((seconds + 4) / 5) * 5;
    }

    private static final Set<TrainingTechnique> HIGH_FATIGUE_FORBIDDEN_FOR_RECOVERY = EnumSet.of(
            TrainingTechnique.GVT,
            TrainingTechnique.STRIP_SET,
            TrainingTechnique.ECCENTRICS,
            TrainingTechnique.DROP_SET,
            TrainingTechnique.MYO_REPS,
            TrainingTechnique.REST_PAUSE,
            TrainingTechnique.GIANT_SET,
            TrainingTechnique.TRI_SET,
            TrainingTechnique.FST_7
    );

    private static final Set<TrainingTechnique> FORBIDDEN_ON_BARBELL_SQUAT_OR_DEADLIFT = EnumSet.of(
            TrainingTechnique.DROP_SET,
            TrainingTechnique.MYO_REPS,
            TrainingTechnique.STRIP_SET,
            TrainingTechnique.REST_PAUSE,
            TrainingTechnique.METHOD_21,
            TrainingTechnique.BFR,
            TrainingTechnique.FST_7
    );

    private static final Set<String> HOME_DUMBBELLS_EQUIPMENTS = Set.of(
            "dumbbell", "body weight", "band", "resistance band", "kettlebell",
            "stability ball", "medicine ball", "wheel roller", "weighted", "bosu ball", "rope", "roller"
    );
    private static final Set<String> HOME_BARBELL_EQUIPMENTS = Set.of(
            "barbell", "olympic barbell", "ez barbell", "trap bar", "dumbbell",
            "body weight", "band", "resistance band", "kettlebell", "weighted", "wheel roller"
    );
    private static final Set<String> CALISTHENICS_EQUIPMENTS = Set.of(
            "body weight"
    );
    private static final Set<String> MINIMAL_BANDS_EQUIPMENTS = Set.of(
            "band", "resistance band", "body weight", "stability ball", "wheel roller", "rope", "roller"
    );

    // Tier 1 Gold-Standard Gym Staples (classic, biomechanically proven movements coaches prescribe first)
    private static final Set<String> TIER_1_STAPLES = Set.of(
            "barbell bench press", "barbell incline bench press", "barbell decline bench press",
            "dumbbell bench press", "dumbbell incline bench press", "dumbbell fly", "dumbbell incline fly",
            "cable standing fly", "lever chest press", "lever incline chest press", "lever seated fly",
            "push-up", "chest dip",
            "cable lat pulldown", "cable pulldown", "cable wide-grip lat pulldown",
            "pull-up", "chin-up", "assisted pull-up",
            "barbell bent over row", "cable seated row", "cable straight back seated row",
            "dumbbell bent over row", "dumbbell one arm bent-over row", "lever seated row", "lever t bar row",
            "cable straight arm pulldown", "barbell deadlift", "barbell shrug", "dumbbell shrug",
            "barbell full squat", "barbell squat", "barbell front squat", "sled 45 degrees leg press",
            "sled 45° leg press", "sled hack squat", "dumbbell goblet squat", "goblet squat",
            "barbell romanian deadlift", "dumbbell romanian deadlift", "barbell stiff leg deadlift",
            "lever lying leg curl", "lever seated leg curl", "lever leg extension",
            "barbell hip thrust", "glute bridge", "dumbbell bulgarian split squat",
            "dumbbell lunge", "dumbbell walking lunge", "lever seated hip abduction", "lever seated hip adduction",
            "barbell standing overhead press", "barbell seated overhead press", "dumbbell seated shoulder press",
            "dumbbell shoulder press", "lever shoulder press", "dumbbell lateral raise", "cable lateral raise",
            "lever lateral raise", "cable face pull", "dumbbell rear delt fly", "lever seated reverse fly",
            "barbell curl", "ez barbell curl", "dumbbell bicep curl", "dumbbell biceps curl",
            "dumbbell alternate bicep curl", "dumbbell hammer curl", "dumbbell incline curl",
            "dumbbell incline biceps curl", "ez barbell preacher curl", "dumbbell concentration curl", "cable curl",
            "cable rope triceps pushdown", "cable pushdown (with rope attachment)", "cable pushdown",
            "cable triceps pushdown", "ez barbell lying triceps extension", "dumbbell overhead triceps extension",
            "cable overhead triceps extension", "triceps dip", "barbell wrist curl", "barbell reverse curl",
            "lever standing calf raise", "lever seated calf raise", "sled 45 degrees calf press",
            "plank", "side plank", "hanging leg raise", "hanging knee raise", "cable kneeling crunch",
            "ab wheel rollout", "wheel rollerout", "dead bug", "russian twist"
    );

    private static final List<String> NICHE_PENALTY_KEYWORDS = List.of(
            "fluid", "gentle", "finger", "towel", "smith one arm", "archer", "clapping",
            "medicine ball throw", "bosu", "stability ball", "exercise ball", "tennis ball",
            "staircase", "sledge", "crab", "gorilla", "frog", "bear crawl", "skin the cat",
            "around the world", "handstand", "flag", "planche", "impossible", "potty",
            "pirate", "kayak", "bowling", "spell caster", "sissy", "guillotine",
            "one arm against wall", "plyo", "clap", "jump", "burpee", "jumping jack",
            "rear foot", "waiter", "judo", "rocky", "janda", "gironda", "thibaudeau", "stalder",
            "gripper", "hand grip", "wrist roller", "curl to shoulder press", "curl to press",
            "biceps curl squat", "bicep curl lunge", "lunge triceps", "crossover seated row",
            "palm rotational", "fingers", "neck", "kipping", "slam",
            "speed squat", "drop jump", "frankenstein", "jefferson", "curtsey", "curtsy"
    );

    public GeneratedWorkoutPlan generate(BiometricProfileInput profile, List<Exercise> catalog) {
        return generate(profile, catalog, AppLanguage.PT_BR, Map.of());
    }

    public GeneratedWorkoutPlan generate(BiometricProfileInput profile, List<Exercise> catalog, AppLanguage language) {
        return generate(profile, catalog, language, Map.of());
    }

    public GeneratedWorkoutPlan generate(
            BiometricProfileInput profile,
            List<Exercise> catalog,
            AppLanguage language,
            Map<UUID, BigDecimal> calibratedWeightsByExercise
    ) {
        Map<UUID, BigDecimal> safeCalibratedWeights = calibratedWeightsByExercise != null
                ? calibratedWeightsByExercise
                : Map.of();
        AppLanguage lang = language != null ? language : AppLanguage.PT_BR;
        validateInputs(profile, catalog, lang);

        ResolvedContext ctx = resolveContext(profile);

        // Apply q_session_time override when explicitly chosen in the scientific questionnaire
        BiometricProfileInput effectiveProfile = ctx.effectiveDurationMinutes() != profile.sessionDurationMinutes()
                ? new BiometricProfileInput(
                        profile.weightKg(),
                        profile.heightCm(),
                        profile.age(),
                        profile.sex(),
                        profile.fitnessLevel(),
                        ctx.effectiveDurationMinutes(),
                        profile.daysPerWeek(),
                        profile.allowAdvancedSetModes(),
                        profile.primaryGoal(),
                        profile.trainingExperienceMonths(),
                        profile.equipmentAccess(),
                        profile.sleepHoursAvg(),
                        profile.stressLevel(),
                        profile.recoveryCapacity(),
                        profile.activityLevel(),
                        profile.injuriesLimitations(),
                        profile.priorityMuscleGroups(),
                        profile.preferredSplitType(),
                        profile.questionnaireMode(),
                        profile.questionnaireAnswers(),
                        profile.missingGymEquipment(),
                        profile.homeEquipment(),
                        profile.practicedSports(),
                        profile.sportFocus()
                )
                : profile;

        List<ClassifiedExercise> fullSortedCatalog = catalog.stream()
                .sorted(Comparator.comparing(Exercise::getExternalId).thenComparing(Exercise::getId))
                .map(this::classifyExercise)
                .toList();

        List<ClassifiedExercise> gymWorkingCatalog = filterCatalogByEquipmentAndInjuries(fullSortedCatalog, ctx, effectiveProfile, false);
        List<ClassifiedExercise> homeWorkingCatalog = filterCatalogByEquipmentAndInjuries(fullSortedCatalog, ctx, effectiveProfile, true);
        List<ClassifiedExercise> primaryCatalog = "HOME".equals(ctx.environmentMode()) ? homeWorkingCatalog : gymWorkingCatalog;

        BigDecimal bmi = calculateBmi(effectiveProfile.weightKg(), effectiveProfile.heightCm());
        SplitSelection splitSelection = selectSplit(effectiveProfile, ctx);
        RestCalibration restCalibration = calibrateRest(effectiveProfile, ctx, bmi);

        boolean advancedModesAllowed = effectiveProfile.allowAdvancedSetModes()
                && effectiveProfile.fitnessLevel() != FitnessLevel.BEGINNER
                && effectiveProfile.age() < 60
                && !ctx.conservativeTechniquesRequested()
                && !ctx.hypertensionCaution()
                && !ctx.cardioCaution()
                && !ctx.recentSedentary();

        int warmupSeconds = calculateWarmupSeconds(effectiveProfile, ctx);
        int transitionSeconds = effectiveProfile.sessionDurationMinutes() <= 30 ? 30 : 45;

        List<DayBlueprint> blueprints = buildWeekBlueprints(
                splitSelection.splitType(),
                splitSelection.daysPerWeek(),
                ctx.priorityMuscles(),
                lang
        );
        Map<Integer, DayBlueprint> blueprintByDow = new LinkedHashMap<>();
        for (DayBlueprint bp : blueprints) {
            blueprintByDow.put(bp.dayOfWeek(), bp);
        }

        // For HYBRID mode (>= 3 days), assign the final training day of the week to Home equipment
        int hybridHomeDow = -1;
        if ("HYBRID".equals(ctx.environmentMode()) && blueprints.size() >= 3) {
            hybridHomeDow = blueprints.get(blueprints.size() - 1).dayOfWeek();
        }

        Map<UUID, Integer> weeklyUsageCount = new HashMap<>();
        List<GeneratedDay> generatedDays = new ArrayList<>(7);
        int maxEstimatedMinutes = 0;
        Set<TrainingTechnique> usedTechniques = new LinkedHashSet<>();
        boolean usedClusterMode = false;
        boolean usedRestPauseMode = false;
        int trainingDayOrder = 0;

        for (int dow = 1; dow <= 7; dow++) {
            DayBlueprint blueprint = blueprintByDow.get(dow);
            if (blueprint == null) {
                generatedDays.add(new GeneratedDay(
                        dow,
                        tr(lang, "Descanso", "Rest Day", "Descanso"),
                        true,
                        tr(lang,
                                "Recuperação muscular ativa, hidratação e mobilidade leve.",
                                "Active muscular recovery, hydration, and light mobility work.",
                                "Recuperación muscular activa, hidratación y movilidad suave."),
                        0,
                        List.of()
                ));
                continue;
            }

            boolean isHomeDay = "HOME".equals(ctx.environmentMode()) || dow == hybridHomeDow;
            DayBlueprint dayBp = blueprint;
            // Apply Daily Undulating Periodization (DUP) when requested in Form 2
            if ("UNDULATING_DUP".equals(ctx.progressionModel()) && blueprints.size() >= 3 && dayBp.intensityTag() == IntensityTag.STANDARD) {
                IntensityTag dupTag = switch (trainingDayOrder % 3) {
                    case 0 -> IntensityTag.HEAVY;
                    case 1 -> IntensityTag.MEDIUM;
                    default -> IntensityTag.LIGHT;
                };
                dayBp = new DayBlueprint(dayBp.dayOfWeek(), dayBp.name(), dayBp.notes(), dayBp.slots(), dupTag, dayBp.supersetFriendly());
            }
            if (dow == hybridHomeDow) {
                dayBp = new DayBlueprint(
                        dayBp.dayOfWeek(),
                        dayBp.name() + tr(lang, " (Em Casa)", " (At Home)", " (En Casa)"),
                        dayBp.notes() + tr(lang, " Adaptado aos seus equipamentos de casa.", " Adapted to your home equipment.", " Adaptado a tu equipo en casa."),
                        dayBp.slots(),
                        dayBp.intensityTag(),
                        dayBp.supersetFriendly()
                );
            }
            trainingDayOrder++;

            List<ClassifiedExercise> dayCatalog = isHomeDay ? homeWorkingCatalog : primaryCatalog;
            List<ClassifiedExercise> dayFallbackPool = isHomeDay ? homeWorkingCatalog : gymWorkingCatalog;
            if (dayFallbackPool.size() < 6) {
                dayFallbackPool = fullSortedCatalog;
            }

            BuiltDayResult builtDay = buildTrainingDay(
                    dayBp,
                    effectiveProfile,
                    ctx,
                    bmi,
                    restCalibration,
                    advancedModesAllowed,
                    warmupSeconds,
                    transitionSeconds,
                    dayCatalog,
                    dayFallbackPool,
                    isHomeDay,
                    weeklyUsageCount,
                    safeCalibratedWeights,
                    lang
            );
            generatedDays.add(builtDay.day());
            if (builtDay.day().estimatedMinutes() > maxEstimatedMinutes) {
                maxEstimatedMinutes = builtDay.day().estimatedMinutes();
            }
            if (builtDay.usedCluster()) {
                usedClusterMode = true;
            }
            if (builtDay.usedRestPause()) {
                usedRestPauseMode = true;
            }
            usedTechniques.addAll(builtDay.techniquesUsed());
        }

        String planName = buildPlanName(splitSelection.splitType(), splitSelection.daysPerWeek(), effectiveProfile.fitnessLevel(), lang);
        String description = buildPlanDescription(splitSelection.splitType(), splitSelection.daysPerWeek(), maxEstimatedMinutes, effectiveProfile, lang);
        String rationale = buildRationale(
                effectiveProfile,
                ctx,
                bmi,
                splitSelection,
                restCalibration,
                advancedModesAllowed,
                usedClusterMode,
                usedRestPauseMode,
                usedTechniques,
                maxEstimatedMinutes,
                lang
        );

        return new GeneratedWorkoutPlan(
                planName,
                description,
                splitSelection.splitType(),
                splitSelection.daysPerWeek(),
                maxEstimatedMinutes,
                bmi,
                rationale,
                generatedDays
        );
    }

    private ResolvedContext resolveContext(BiometricProfileInput profile) {
        Map<String, String> answers = profile.questionnaireAnswers();

        // 1. Goal: Questionnaire q_goal ALWAYS takes precedence over profile default
        TrainingGoal goal = parseEnumSafe(TrainingGoal.class, answers.get("q_goal"));
        if (goal == null) {
            goal = profile.primaryGoal();
        }
        if (goal == null && answers.containsKey("q01_goal")) {
            goal = parseEnumSafe(TrainingGoal.class, answers.get("q01_goal"));
        }

        // 2. Environment & Equipment (V6 Scientific Form q_environment + legacy q_equipment + Ficha Técnica)
        String envAnswer = upper(answers.get("q_environment"));
        EquipmentAccess equipmentAccess = parseEnumSafe(EquipmentAccess.class, answers.get("q_equipment"));
        if (equipmentAccess == null) {
            equipmentAccess = profile.equipmentAccess();
        }
        if (equipmentAccess == null && answers.containsKey("q05_equipment")) {
            equipmentAccess = parseEnumSafe(EquipmentAccess.class, answers.get("q05_equipment"));
        }
        if (equipmentAccess == null) {
            equipmentAccess = EquipmentAccess.FULL_GYM;
        }
        String environmentMode;
        if ("HOME".equals(envAnswer)) {
            environmentMode = "HOME";
            equipmentAccess = profile.homeEquipment().isEmpty() ? EquipmentAccess.CALISTHENICS : EquipmentAccess.HOME_DUMBBELLS;
        } else if ("HYBRID".equals(envAnswer)) {
            environmentMode = "HYBRID";
            equipmentAccess = EquipmentAccess.FULL_GYM;
        } else if ("GYM".equals(envAnswer)) {
            environmentMode = "GYM";
            equipmentAccess = EquipmentAccess.FULL_GYM;
        } else if (equipmentAccess != EquipmentAccess.FULL_GYM) {
            environmentMode = "HOME";
        } else {
            environmentMode = "GYM";
        }

        // Session time override from V6 Form (q_session_time)
        int effectiveDurationMinutes = profile.sessionDurationMinutes();
        Integer quizMinutes = parseIntRangeSafe(answers.get("q_session_time"), MIN_DURATION_MINUTES, MAX_DURATION_MINUTES);
        if (quizMinutes != null) {
            effectiveDurationMinutes = quizMinutes;
        }

        // 3. Recovery, Stress & Clinical PAR-Q+ Screening (V6 + Legacy)
        StressLevel stressLevel = profile.stressLevel();
        if (stressLevel == null && answers.containsKey("q08_stress")) {
            stressLevel = parseEnumSafe(StressLevel.class, answers.get("q08_stress"));
        }

        String v6Readiness = upper(answers.get("q_readiness_recovery"));
        RecoveryCapacity recoveryCapacity = parseEnumSafe(RecoveryCapacity.class, answers.get("q_recovery"));
        if (recoveryCapacity == null) {
            if ("OPTIMAL".equals(v6Readiness)) recoveryCapacity = RecoveryCapacity.HIGH;
            else if ("MODERATE_BALANCED".equals(v6Readiness)) recoveryCapacity = RecoveryCapacity.MODERATE;
            else if ("FATIGUED_OR_STRESSED".equals(v6Readiness)) recoveryCapacity = RecoveryCapacity.LOW;
        }
        if (recoveryCapacity == null) {
            recoveryCapacity = profile.recoveryCapacity();
        }
        if (recoveryCapacity == null && answers.containsKey("q07_recovery")) {
            recoveryCapacity = parseEnumSafe(RecoveryCapacity.class, answers.get("q07_recovery"));
        }

        Set<String> parqFlags = parseCsvTokens(answers.get("q_parq_health"));
        boolean recentSedentary = parqFlags.contains("RECENT_SEDENTARY");
        boolean hypertensionCaution = parqFlags.contains("HYPERTENSION_CONTROLLED");
        boolean cardioCaution = parqFlags.contains("CARDIO_SYMPTOMS_CAUTION");
        boolean postInjuryRehab = parqFlags.contains("POST_INJURY_REHAB");

        Set<String> v6FocusTokens = parseCsvTokens(answers.get("q_focus_areas"));
        Set<String> v6MobilityTokens = parseCsvTokens(answers.get("q_mobility_restrictions"));
        Set<String> v6WeakLinkTokens = parseCsvTokens(answers.get("q_weak_links"));
        String v6EffortStyle = upper(answers.get("q_effort_style"));
        String v6Anthro = upper(answers.get("q_anthropometry_mechanics"));
        String v6Lumbar = upper(answers.get("q_lumbar_axial_tolerance"));
        String v6VolumeMrv = upper(answers.get("q_volume_mrv"));
        String v6Asym = upper(answers.get("q_asymmetries_unilateral"));
        String v6Warmup = upper(answers.get("q_warmup_protocol"));
        String v6Concurrent = upper(answers.get("q_concurrent_activity"));
        String progressionModel = upper(answers.get("q_progression_model"));

        BigDecimal sleepHours = profile.sleepHoursAvg();
        boolean lowSleep = sleepHours != null && sleepHours.compareTo(LOW_SLEEP_THRESHOLD) < 0;
        boolean irregularSleep = "IRREGULAR".equalsIgnoreCase(answers.get("q11_sleep_consistency"));
        String volumeTolerance = !v6VolumeMrv.isEmpty() ? v6VolumeMrv : upper(answers.get("q_volume_tolerance"));
        boolean lowSorenessTolerance = "LOW".equalsIgnoreCase(answers.get("q27_soreness_tolerance"))
                || "LOW_MRV".equalsIgnoreCase(answers.get("bio_doms_mrv"))
                || "LOW_VOLUME".equals(volumeTolerance)
                || "LOW_MRV".equals(volumeTolerance);
        boolean drainedCns = "DRAINED".equalsIgnoreCase(answers.get("q12_cns_fatigue"));

        boolean recoveryRestricted = profile.age() >= 50
                || stressLevel == StressLevel.HIGH
                || recoveryCapacity == RecoveryCapacity.LOW
                || lowSleep
                || irregularSleep
                || drainedCns
                || cardioCaution
                || recentSedentary;

        // Map V6 answers seamlessly onto canonical context signals (backward compatible with V5 & V3)
        String focusArea = upper(answers.get("q_focus"));
        if (focusArea.isEmpty() && !v6FocusTokens.isEmpty() && !v6FocusTokens.contains("BALANCED")) {
            if (v6FocusTokens.contains("GLUTES_POSTERIOR") || v6FocusTokens.contains("QUADS")) focusArea = "LEGS_GLUTES";
            else if (v6FocusTokens.contains("CHEST_UPPER") || v6FocusTokens.contains("SHOULDERS_3D")) focusArea = "CHEST_SHOULDERS";
            else if (v6FocusTokens.contains("BACK_POSTURE")) focusArea = "BACK_POSTURE";
            else if (v6FocusTokens.contains("ARMS")) focusArea = "ARMS";
            else if (v6FocusTokens.contains("CORE_ABS")) focusArea = "CORE_ABS";
        }
        String warmupPref = upper(answers.get("q_warmup"));
        if (warmupPref.isEmpty() && !v6Warmup.isEmpty()) {
            warmupPref = switch (v6Warmup) {
                case "FULL_RAMP_REHAB" -> "FULL_RAMP_MOBILITY";
                case "QUICK_ACTIVATION" -> "QUICK_SPECIFIC";
                case "SELF_GUIDED" -> "NONE";
                default -> "";
            };
        }
        String mobilityPrimary = upper(answers.get("q_mobility"));
        String jointCare = upper(answers.get("q_joint_care"));
        String intensityStyle = upper(answers.get("q_intensity_style"));
        if (intensityStyle.isEmpty() && !v6EffortStyle.isEmpty()) {
            intensityStyle = switch (v6EffortStyle) {
                case "CONSERVATIVE_TECHNIQUE" -> "TRADITIONAL";
                case "PROGRESSIVE_HYPERTROPHY" -> "PYRAMIDS_PROGRESSION";
                case "TIME_EFFICIENT_DENSITY" -> "HIGH_DENSITY";
                case "HIGH_INTENSITY_ADVANCED" -> "ADVANCED_INTENSITY";
                default -> "";
            };
        }
        String squatComfort = upper(answers.get("q_squat_comfort"));
        if (squatComfort.isEmpty() && "LONG_FEMURS_TORSO_LEAN".equals(v6Anthro)) {
            squatComfort = "HIGH_LEAN_OR_STIFF";
        }
        String pressComfort = upper(answers.get("q_press_comfort"));
        if (pressComfort.isEmpty() && "LONG_ARMS_PRESS_LIMIT".equals(v6Anthro)) {
            pressComfort = "PREFER_DUMBBELLS_MACHINES";
        }
        String mobShoulders = upper(answers.get("q_mobility_shoulders"));
        if (mobShoulders.isEmpty() && v6MobilityTokens.contains("SHOULDER_OVERHEAD")) mobShoulders = "RESTRICTED";
        String mobSpine = upper(answers.get("q_mobility_spine"));
        if (mobSpine.isEmpty()) {
            if ("LOW_AXIAL".equals(v6Lumbar)) mobSpine = "LUMBAR_SENSITIVE";
            else if (v6MobilityTokens.contains("THORACIC_POSTURE")) mobSpine = "THORACIC_STIFF";
        }
        String mobHips = upper(answers.get("q_mobility_hips"));
        if (mobHips.isEmpty() && v6MobilityTokens.contains("HIP_FLEXION_ROTATION")) mobHips = "RESTRICTED";
        String mobKnees = upper(answers.get("q_mobility_knees"));
        String mobAnkles = upper(answers.get("q_mobility_ankles"));
        if (mobAnkles.isEmpty() && v6MobilityTokens.contains("ANKLE_DORSIFLEXION")) mobAnkles = "HEELS_LIFT";
        String warmupSetsPref = upper(answers.get("q_warmup_sets"));
        String trainingQuality = upper(answers.get("q_training_quality"));
        if (trainingQuality.isEmpty() && goal == TrainingGoal.GENERAL_HEALTH) {
            trainingQuality = "CONTROL_TEMPO";
        }
        String exerciseVariety = upper(answers.get("q_exercise_variety"));
        if (exerciseVariety.isEmpty()) {
            if ("PREFER_GUIDED_STABILITY".equals(v6Anthro)) exerciseVariety = "GUIDED_MACHINES";
            else if ("VARIED_ANGLES".equals(progressionModel)) exerciseVariety = "HIGH_VARIETY";
            else if ("DOUBLE_PROGRESSION".equals(progressionModel)) exerciseVariety = "CLASSIC_STAPLES";
        }
        String weakPointUpper = upper(answers.get("q_weak_point_upper"));
        if (weakPointUpper.isEmpty()) {
            if (v6FocusTokens.contains("CHEST_UPPER")) weakPointUpper = "UPPER_CHEST";
            else if (v6FocusTokens.contains("BACK_POSTURE")) weakPointUpper = "BACK_WIDTH";
            else if (v6FocusTokens.contains("SHOULDERS_3D")) weakPointUpper = "SIDE_DELTS";
            else if (v6FocusTokens.contains("ARMS")) weakPointUpper = "ARMS";
        }
        String weakPointLower = upper(answers.get("q_weak_point_lower"));
        if (weakPointLower.isEmpty()) {
            if (v6FocusTokens.contains("GLUTES_POSTERIOR")) weakPointLower = "GLUTES";
            else if (v6FocusTokens.contains("QUADS")) weakPointLower = "QUADS";
        }
        String cardioConditioning = upper(answers.get("q_cardio_conditioning"));
        if (cardioConditioning.isEmpty() && "WANT_METABOLIC_FINISHERS".equals(v6Concurrent)) {
            cardioConditioning = "METABOLIC_EMOM_AMRAP";
        }
        String sessionPace = upper(answers.get("q_session_pace"));
        String unilateralQ = upper(answers.get("q_unilateral_pref"));
        if (unilateralQ.isEmpty() && !v6Asym.isEmpty()) {
            unilateralQ = switch (v6Asym) {
                case "NOTICEABLE_ASYMMETRY" -> "YES_EVERY_DAY";
                case "BILATERAL_FOCUS" -> "MOSTLY_BILATERAL";
                default -> "SOME_UNILATERAL";
            };
        }
        String corePriority = upper(answers.get("q_core_priority"));
        if (corePriority.isEmpty() && (v6FocusTokens.contains("CORE_ABS") || v6WeakLinkTokens.contains("CORE_BRACING"))) {
            corePriority = "HIGH_DIRECT_CORE";
        }
        String gripForearms = upper(answers.get("q_grip_forearms"));
        if (gripForearms.isEmpty() && v6WeakLinkTokens.contains("GRIP_FOREARMS")) {
            gripForearms = "YES_LIMITS_PULLS";
        }
        String failureProximity = upper(answers.get("q_failure_proximity"));
        if (failureProximity.isEmpty() && !v6EffortStyle.isEmpty()) {
            failureProximity = switch (v6EffortStyle) {
                case "CONSERVATIVE_TECHNIQUE" -> "LEAVE_2_3";
                case "HIGH_INTENSITY_ADVANCED" -> "NEAR_FAILURE_SAFE";
                default -> "LEAVE_1";
            };
        }
        String scheduleConsistency = upper(answers.get("q_schedule_consistency"));
        boolean gluteMediusValgus = v6WeakLinkTokens.contains("GLUTE_MEDIUS_VALGUS");
        boolean scapularWeakLink = v6WeakLinkTokens.contains("SCAPULAR_STABILITY");
        boolean hamstringTight = v6MobilityTokens.contains("HAMSTRING_POSTERIOR");

        // 12 Brazilian Sports Profile (Ficha Técnica + Questionnaire q_practiced_sports / q_sport_focus)
        List<String> rawSportCodes = new ArrayList<>();
        if (answers.containsKey("q_practiced_sports")) {
            Set<String> qSports = parseCsvTokens(answers.get("q_practiced_sports"));
            if (!qSports.contains("NONE")) {
                rawSportCodes.addAll(qSports);
            }
        } else if (profile.practicedSports() != null) {
            rawSportCodes.addAll(profile.practicedSports());
        }
        List<SportProfile> practicedSports = SportsPerformanceCatalog.parseSports(rawSportCodes);
        String sportFocus = SportsPerformanceCatalog.normalizeSportFocus(
                answers.containsKey("q_sport_focus") ? answers.get("q_sport_focus") : profile.sportFocus()
        );
        if (!practicedSports.isEmpty() && SportsPerformanceCatalog.FOCUS_NONE.equals(sportFocus)) {
            sportFocus = (goal == TrainingGoal.ATHLETIC_PERFORMANCE)
                    ? SportsPerformanceCatalog.FOCUS_PERFORMANCE_EXPLOSION
                    : SportsPerformanceCatalog.FOCUS_COMPLEMENT_HYPERTROPHY;
        }
        boolean sportLowerConcurrentGuard = SportsPerformanceCatalog.requiresLowerConcurrentFatigueGuard(practicedSports, sportFocus);

        // Legacy V3 Biomechanical questionnaire signals (backward compatible)
        String leverArms = upper(answers.get("bio_lever_arms"));
        if (leverArms.isEmpty()) {
            if ("HIGH_LEAN_OR_STIFF".equals(squatComfort)) {
                leverArms = "LONG_FEMURS";
            } else if ("UPRIGHT_DEEP".equals(squatComfort)) {
                leverArms = "LONG_TORSO_SHORT_LIMBS";
            } else if ("PREFER_DUMBBELLS_MACHINES".equals(pressComfort)) {
                leverArms = "LONG_ARMS";
            }
        }
        String fiberProfile = upper(answers.get("bio_fiber_profile"));
        if (fiberProfile.isEmpty()) {
            if ("MAX_LOAD".equals(trainingQuality) || goal == TrainingGoal.STRENGTH) {
                fiberProfile = "FAST_TWITCH";
            } else if ("FAST_PACE".equals(trainingQuality) || goal == TrainingGoal.ENDURANCE) {
                fiberProfile = "ENDURANCE";
            }
        }
        String axialTolerance = upper(answers.get("bio_axial_tolerance"));
        if (axialTolerance.isEmpty() && ("LUMBAR_SENSITIVE".equals(mobSpine) || "LOWER_BACK".equals(jointCare))) {
            axialTolerance = "LOW";
        }
        String rirIntensity = upper(answers.get("bio_rir_intensity"));
        if (rirIntensity.isEmpty()) {
            rirIntensity = switch (failureProximity) {
                case "LEAVE_2_3" -> "RIR_2_3";
                case "NEAR_FAILURE_SAFE" -> "RIR_0";
                case "LEAVE_1" -> "RIR_1";
                default -> "";
            };
        }
        String resistanceCurve = upper(answers.get("bio_resistance_curve"));
        if (resistanceCurve.isEmpty()) {
            resistanceCurve = switch (trainingQuality) {
                case "MAX_LOAD" -> "PURE_STRENGTH";
                case "MIND_MUSCLE" -> "PEAK_CONTRACTION";
                case "CONTROL_TEMPO" -> "STRETCH_BIASED";
                default -> "";
            };
        }
        String domsMrv = upper(answers.get("bio_doms_mrv"));
        if (domsMrv.isEmpty()) {
            domsMrv = switch (volumeTolerance) {
                case "LOW_VOLUME" -> "LOW_MRV";
                case "HIGH_VOLUME" -> "HIGH_MRV";
                default -> "";
            };
        }
        String progressionStyle = upper(answers.get("bio_progression_style"));
        if (progressionStyle.isEmpty()) {
            if ("PYRAMIDS_PROGRESSION".equals(intensityStyle)) {
                progressionStyle = "PROGRESSIVE_RAMP".equals(warmupSetsPref) ? "WAVE_ASCENDING" : "REVERSE_PYRAMID";
            } else if ("PROGRESSIVE_RAMP".equals(warmupSetsPref)) {
                progressionStyle = "WAVE_ASCENDING";
            } else if ("ADVANCED_INTENSITY".equals(intensityStyle)) {
                progressionStyle = "CLUSTER_SPEED";
            } else if ("TRADITIONAL".equals(intensityStyle)) {
                progressionStyle = "DOUBLE_STRAIGHT";
            }
        }
        String sessionDensity = upper(answers.get("bio_session_density"));
        if (sessionDensity.isEmpty()) {
            if ("HIGH_DENSITY".equals(intensityStyle)) {
                sessionDensity = "SHORT_DYNAMIC".equals(sessionPace) ? "MYO_REST_PAUSE" : "ANTAGONIST_SUPERSET";
            } else if ("ADVANCED_INTENSITY".equals(intensityStyle) || "LIGHT_FINISHER".equals(cardioConditioning)) {
                sessionDensity = "METABOLIC_FINISHER";
            } else if ("TRADITIONAL".equals(intensityStyle)) {
                sessionDensity = "TRADITIONAL";
            }
        }
        String unilateralPref = upper(answers.get("bio_asymmetry_unilateral"));
        if (unilateralPref.isEmpty() && "YES_EVERY_DAY".equals(unilateralQ)) {
            unilateralPref = "MANDATORY_UNILATERAL";
        }
        String chronobiology = upper(answers.get("bio_chronobiology"));

        boolean restrictedOverhead = "RESTRICTED".equals(upper(answers.get("bio_overhead_mobility")))
                || "RESTRICTED".equals(mobShoulders)
                || "SHOULDERS_SCAPULA".equals(mobilityPrimary)
                || "SHOULDER_SENSITIVE".equals(pressComfort);
        boolean limitedAnkle = "LIMITED".equals(upper(answers.get("bio_ankle_dorsiflexion")))
                || "HEELS_LIFT".equals(mobAnkles)
                || "ANKLES".equals(mobilityPrimary);
        String lowerDominance = upper(answers.get("bio_lower_dominance"));
        boolean gripLimited = "YES_LIMITS".equals(upper(answers.get("bio_grip_limit")))
                || "YES_LIMITS_PULLS".equals(gripForearms);
        boolean pressTricepsTakeover = "TRICEPS_DELTS_TAKEOVER".equals(upper(answers.get("bio_press_dominance")))
                || "PREFER_DUMBBELLS_MACHINES".equals(pressComfort);
        boolean upperChestLag = "YES_PRIORITY".equals(upper(answers.get("bio_upper_chest_lag")))
                || "UPPER_CHEST".equals(weakPointUpper)
                || "CHEST_SHOULDERS".equals(focusArea);
        String backEmphasis = upper(answers.get("bio_back_emphasis"));
        if (backEmphasis.isEmpty() && ("BACK_WIDTH".equals(weakPointUpper) || "BACK_POSTURE".equals(focusArea))) {
            backEmphasis = "LAT_WIDTH";
        }
        String deltEmphasis = upper(answers.get("bio_delt_emphasis"));
        if (deltEmphasis.isEmpty()) {
            if ("SIDE_DELTS".equals(weakPointUpper) || "CHEST_SHOULDERS".equals(focusArea)) {
                deltEmphasis = "LATERAL_3D";
            } else if ("THORACIC_STIFF".equals(mobSpine) || "BACK_POSTURE".equals(focusArea)) {
                deltEmphasis = "REAR_POSTURE";
            }
        }
        String posteriorEmphasis = upper(answers.get("bio_posterior_emphasis"));
        if (posteriorEmphasis.isEmpty()) {
            if ("GLUTES".equals(weakPointLower) || "LEGS_GLUTES".equals(focusArea)) {
                posteriorEmphasis = "GLUTES_FOCUS";
            } else if ("HAMSTRINGS".equals(weakPointLower)) {
                posteriorEmphasis = "HAMSTRINGS_FOCUS";
            }
        }
        String plateauHistory = upper(answers.getOrDefault("bio_plateau_history", answers.get("q22_plateau_history")));
        String machineFatiguePref = upper(answers.getOrDefault("bio_machine_under_fatigue", answers.get("q14_equipment_preference")));
        if (machineFatiguePref.isEmpty()) {
            if ("GUIDED_MACHINES".equals(exerciseVariety)) {
                machineFatiguePref = "MACHINES_CABLES";
            } else if ("FREE_DUMBBELLS".equals(exerciseVariety)) {
                machineFatiguePref = "FREE_WEIGHTS";
            }
        }
        String eccentricTut = upper(answers.get("bio_eccentric_tut"));
        boolean metabolicPump = "YES_PUMP".equals(upper(answers.get("bio_metabolic_pump")))
                || "ADVANCED_INTENSITY".equals(intensityStyle)
                || "LIGHT_FINISHER".equals(cardioConditioning);
        boolean prehabCuff = "YES_INCLUDE".equals(upper(answers.get("bio_prehab_cuff")))
                || "MODERATE_TIGHT".equals(mobShoulders)
                || "RESTRICTED".equals(mobShoulders)
                || "SHOULDERS_SCAPULA".equals(mobilityPrimary)
                || scapularWeakLink;
        String coreBias = upper(answers.get("bio_core_bias"));
        if (coreBias.isEmpty() && ("CORE_ABS".equals(focusArea) || "HIGH_DIRECT_CORE".equals(corePriority) || v6WeakLinkTokens.contains("CORE_BRACING"))) {
            coreBias = "ANTI_EXTENSION";
        }
        boolean highConcurrentCardio = "HIGH_CONCURRENT".equals(upper(answers.get("bio_cardio_block")))
                || "HIGH_CONCURRENT_SPORT".equals(v6Concurrent);
        boolean undulatingHlm = "UNDULATING_HLM".equals(upper(answers.get("bio_undulation_deload")));
        boolean fullSpecialization = "FULL_SPECIALIZATION".equals(upper(answers.get("bio_specialization_intensity")));
        boolean minimalistMastery = "MINIMALIST_MASTERY".equals(upper(answers.get("bio_mental_focus")))
                || "CLASSIC_STAPLES".equals(exerciseVariety);
        boolean highVarietyRequested = "HIGH_VARIETY".equals(exerciseVariety);

        boolean lowAxialPreference = "LOW".equals(axialTolerance)
                || "LONG_FEMURS".equals(leverArms)
                || "LUMBAR_SENSITIVE".equals(mobSpine)
                || "HIPS_LOWER_BACK".equals(mobilityPrimary)
                || highConcurrentCardio;
        boolean highAxialPreference = "HIGH".equals(axialTolerance) || "LONG_TORSO_SHORT_LIMBS".equals(leverArms);
        boolean stretchBiasedPreference = "STRETCH_BIASED".equals(resistanceCurve) || "ADVANCED_INTENSITY".equals(intensityStyle);
        boolean peakContractionPreference = "PEAK_CONTRACTION".equals(resistanceCurve);
        boolean pureStrengthPreference = "PURE_STRENGTH".equals(resistanceCurve) || "MAX_LOAD".equals(trainingQuality);
        boolean mandatoryUnilateral = "MANDATORY_UNILATERAL".equals(unilateralPref)
                || "NOTICEABLE".equalsIgnoreCase(answers.get("q15_unilateral_balance"));
        boolean earlyMorningChrono = "EARLY_MORNING".equals(chronobiology);

        boolean conservativeTechniques = "CONSERVATIVE".equalsIgnoreCase(answers.get("q18_technique_tolerance"))
                || "TRADITIONAL".equals(intensityStyle)
                || goal == TrainingGoal.GENERAL_HEALTH
                || postInjuryRehab
                || recentSedentary
                || hypertensionCaution
                || cardioCaution
                || ("RIR_2_3".equals(rirIntensity) && "TRADITIONAL".equals(sessionDensity) && "DOUBLE_STRAIGHT".equals(progressionStyle));
        boolean highCadenceFocus = "HIGH".equalsIgnoreCase(answers.get("q19_mind_muscle"))
                || "SENSITIVE".equalsIgnoreCase(answers.get("q13_joint_tolerance"))
                || "LOVE_TUT".equals(eccentricTut)
                || "CONTROL_TEMPO".equals(trainingQuality)
                || "MILD_DISCOMFORT".equals(mobKnees)
                || postInjuryRehab
                || goal == TrainingGoal.GENERAL_HEALTH
                || peakContractionPreference;
        boolean shortDurationDensity = (profile.sessionDurationMinutes() <= 40
                || "ANTAGONIST_SUPERSET".equals(sessionDensity)
                || "MYO_REST_PAUSE".equals(sessionDensity)
                || "HIGH_DENSITY".equals(intensityStyle)
                || "FAST_PACE".equals(trainingQuality))
                && profile.fitnessLevel() != FitnessLevel.BEGINNER
                && !recoveryRestricted
                && !"TRADITIONAL".equals(intensityStyle);

        // Merge joint care + injuries + mobility knee/shoulder/lumbar sensitivities
        List<String> combinedInjuries = new ArrayList<>(profile.injuriesLimitations());
        if (!jointCare.isEmpty() && !"NONE".equals(jointCare)) {
            combinedInjuries.add(jointCare);
        }
        if ("SENSITIVE".equals(mobKnees)) {
            combinedInjuries.add("KNEES");
        }
        if ("LUMBAR_SENSITIVE".equals(mobSpine)) {
            combinedInjuries.add("LOWER_BACK");
        }
        if ("SHOULDER_SENSITIVE".equals(pressComfort)) {
            combinedInjuries.add("SHOULDERS");
        }
        Set<InjuryArea> injuryFlags = InjuryGuardrailEngine.parseFlags(combinedInjuries, answers.get("q09_injuries"));

        // Merge priority muscles from q_focus_areas (multi-select), q_focus, q_weak_point_upper/lower, and profile
        List<String> priorityTokens = new ArrayList<>();
        if (!v6FocusTokens.isEmpty() && !v6FocusTokens.contains("BALANCED")) {
            priorityTokens.addAll(v6FocusTokens);
        } else if (!focusArea.isEmpty() && !"BALANCED".equals(focusArea)) {
            priorityTokens.add(focusArea);
        } else {
            priorityTokens.addAll(profile.priorityMuscleGroups());
        }
        if (!weakPointUpper.isEmpty() && !"BALANCED".equals(weakPointUpper)) {
            priorityTokens.add(weakPointUpper);
        }
        if (!weakPointLower.isEmpty() && !"BALANCED".equals(weakPointLower)) {
            priorityTokens.add(weakPointLower);
        }
        List<MuscleGroup> priorityMuscles = parsePriorityMuscles(
                priorityTokens,
                answers.get("q10_priority_muscle"),
                answers.get("q16_lagging_area")
        );

        // Days per week: Questionnaire q_days ALWAYS takes precedence over profile default
        Integer effectiveDays = parseDaysSafe(answers.get("q_days"));
        if (effectiveDays == null) {
            effectiveDays = profile.daysPerWeek();
        }
        if (effectiveDays == null) {
            effectiveDays = parseDaysSafe(answers.get("q03_days_per_week"));
        }

        // Split preference: Questionnaire q_split_pref ALWAYS takes precedence over profile.preferredSplitType!
        // When q_split_pref == "AUTO", explicitly ignore profile.preferredSplitType so AUTO works genuinely!
        SplitType preferredSplit = null;
        boolean explicitAutoFromQuestionnaire = false;
        String qSplitPref = upper(answers.get("q_split_pref"));
        if (!qSplitPref.isEmpty()) {
            if ("AUTO".equals(qSplitPref)) {
                explicitAutoFromQuestionnaire = true;
            } else {
                preferredSplit = mapQuestionnaireSplitPref(qSplitPref, effectiveDays);
            }
        } else {
            preferredSplit = profile.preferredSplitType();
            if (preferredSplit == null) {
                String qSplit = answers.get("q06_split_style");
                if (qSplit != null && !"AUTO".equalsIgnoreCase(qSplit)) {
                    preferredSplit = parseEnumSafe(SplitType.class, qSplit);
                } else if ((fullSpecialization || "YES".equalsIgnoreCase(answers.get("q21_specialization_desire"))) && !priorityMuscles.isEmpty()) {
                    preferredSplit = SplitType.SPECIALIZATION;
                } else if ("YES".equalsIgnoreCase(answers.get("q29_anterior_posterior_pref"))) {
                    preferredSplit = SplitType.ANTERIOR_POSTERIOR;
                } else if (("STRENGTH_PLATEAU".equals(plateauHistory) || undulatingHlm)
                        && (effectiveDays == null || effectiveDays == 3)) {
                    preferredSplit = SplitType.HLM;
                }
            }
        }

        // Mobility needs & warmup drill count
        Set<MobilityArea> mobilityAreas = EnumSet.noneOf(MobilityArea.class);
        if ("SHOULDERS_SCAPULA".equals(mobilityPrimary) || "MODERATE_TIGHT".equals(mobShoulders) || "RESTRICTED".equals(mobShoulders)) {
            mobilityAreas.add(MobilityArea.SHOULDERS);
        }
        if ("HIPS_LOWER_BACK".equals(mobilityPrimary) || "THORACIC_STIFF".equals(mobSpine) || "LUMBAR_SENSITIVE".equals(mobSpine)
                || "MODERATE_TIGHT".equals(mobHips) || "RESTRICTED".equals(mobHips)) {
            mobilityAreas.add(MobilityArea.HIPS_SPINE);
        }
        if ("KNEES".equals(mobilityPrimary) || "MILD_DISCOMFORT".equals(mobKnees) || "SENSITIVE".equals(mobKnees)) {
            mobilityAreas.add(MobilityArea.KNEES);
        }
        if ("ANKLES".equals(mobilityPrimary) || "HEELS_LIFT".equals(mobAnkles)) {
            mobilityAreas.add(MobilityArea.ANKLES);
        }
        if ("FULL_BODY_MOBILITY".equals(mobilityPrimary)) {
            mobilityAreas.add(MobilityArea.SHOULDERS);
            mobilityAreas.add(MobilityArea.HIPS_SPINE);
            mobilityAreas.add(MobilityArea.ANKLES);
        }

        int warmupDrillCount = 0;
        if ("FULL_RAMP_MOBILITY".equals(warmupPref)) {
            warmupDrillCount = effectiveDurationMinutes <= 30 ? 1 : 2;
        } else if ("QUICK_SPECIFIC".equals(warmupPref)) {
            warmupDrillCount = 1;
        } else if (warmupPref.isEmpty() && !mobilityAreas.isEmpty()) {
            warmupDrillCount = 1;
        }
        // PROACTIVE PHYSIOTHERAPY RULE: Active injuries or post-injury rehab ALWAYS trigger targeted mobility/activation warm-up drills!
        if (!injuryFlags.isEmpty() || postInjuryRehab) {
            int minRehabWarmup = effectiveDurationMinutes >= 45 ? 2 : 1;
            warmupDrillCount = Math.max(warmupDrillCount, minRehabWarmup);
        }
        if (hamstringTight) {
            mobilityAreas.add(MobilityArea.HIPS_SPINE);
        }
        if (injuryFlags.contains(InjuryArea.ANKLES_FEET)) {
            mobilityAreas.add(MobilityArea.ANKLES);
        }
        if (injuryFlags.contains(InjuryArea.KNEES)) {
            mobilityAreas.add(MobilityArea.KNEES);
        }
        if (injuryFlags.contains(InjuryArea.LOWER_BACK) || injuryFlags.contains(InjuryArea.HIPS)) {
            mobilityAreas.add(MobilityArea.HIPS_SPINE);
        }
        if (injuryFlags.contains(InjuryArea.SHOULDERS) || injuryFlags.contains(InjuryArea.NECK_CERVICAL)) {
            mobilityAreas.add(MobilityArea.SHOULDERS);
        }

        boolean favorMachinesFromQuestionnaire = "MACHINES_CABLES".equals(machineFatiguePref)
                || lowAxialPreference
                || gripLimited;
        boolean favorFreeWeightsFromQuestionnaire = "FREE_WEIGHTS".equals(machineFatiguePref)
                || highAxialPreference;

        return new ResolvedContext(
                goal,
                equipmentAccess,
                stressLevel,
                recoveryCapacity,
                sleepHours,
                lowSleep,
                recoveryRestricted,
                conservativeTechniques,
                highCadenceFocus,
                shortDurationDensity,
                lowSorenessTolerance,
                injuryFlags,
                priorityMuscles,
                preferredSplit,
                effectiveDays,
                favorMachinesFromQuestionnaire,
                favorFreeWeightsFromQuestionnaire,
                leverArms,
                fiberProfile,
                axialTolerance,
                rirIntensity,
                resistanceCurve,
                domsMrv,
                progressionStyle,
                sessionDensity,
                lowAxialPreference,
                highAxialPreference,
                stretchBiasedPreference,
                peakContractionPreference,
                pureStrengthPreference,
                mandatoryUnilateral,
                earlyMorningChrono,
                restrictedOverhead,
                limitedAnkle,
                lowerDominance,
                gripLimited,
                pressTricepsTakeover,
                upperChestLag,
                backEmphasis,
                deltEmphasis,
                posteriorEmphasis,
                plateauHistory,
                metabolicPump,
                prehabCuff,
                coreBias,
                minimalistMastery,
                explicitAutoFromQuestionnaire,
                focusArea,
                intensityStyle,
                warmupPref,
                warmupDrillCount,
                mobilityAreas,
                cardioConditioning,
                sessionPace,
                highVarietyRequested,
                weakPointUpper,
                weakPointLower,
                corePriority,
                scheduleConsistency,
                environmentMode,
                effectiveDurationMinutes,
                recentSedentary,
                hypertensionCaution,
                cardioCaution,
                postInjuryRehab,
                gluteMediusValgus,
                scapularWeakLink,
                progressionModel,
                practicedSports,
                sportFocus,
                sportLowerConcurrentGuard,
                SportsMedicineKnowledgeEngine.evaluate(
                        calculateBmi(profile.weightKg(), profile.heightCm()),
                        profile.age(),
                        profile.sex(),
                        sleepHours,
                        stressLevel,
                        recoveryCapacity,
                        injuryFlags,
                        hypertensionCaution,
                        cardioCaution,
                        recentSedentary,
                        postInjuryRehab
                )
        );
    }

    private static Set<String> parseCsvTokens(String raw) {
        Set<String> out = new LinkedHashSet<>();
        if (raw == null || raw.isBlank()) {
            return out;
        }
        for (String part : raw.split(",")) {
            String tk = part.trim().toUpperCase(Locale.ROOT);
            if (!tk.isEmpty()) {
                out.add(tk);
            }
        }
        return out;
    }

    private static Integer parseIntRangeSafe(String raw, int min, int max) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            int parsed = Integer.parseInt(raw.trim());
            return (parsed >= min && parsed <= max) ? parsed : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private Integer parseDaysSafe(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            int parsed = Integer.parseInt(raw.trim());
            return (parsed >= 1 && parsed <= 7) ? parsed : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private SplitType mapQuestionnaireSplitPref(String pref, Integer requestedDays) {
        return switch (pref) {
            case "FULL_BODY" -> SplitType.FULL_BODY;
            case "UPPER_LOWER" -> SplitType.UPPER_LOWER;
            case "PUSH_PULL_LEGS", "PPL" -> (requestedDays != null && requestedDays == 5)
                    ? SplitType.PPLUL
                    : SplitType.PUSH_PULL_LEGS;
            case "CLASSIC_ABC" -> {
                if (requestedDays != null && requestedDays == 5) {
                    yield SplitType.ABCDE;
                }
                if (requestedDays != null && requestedDays == 4) {
                    yield SplitType.ABCD;
                }
                yield SplitType.ABC;
            }
            case "SPECIALIZATION" -> SplitType.SPECIALIZATION;
            default -> parseEnumSafe(SplitType.class, pref);
        };
    }

    private List<ClassifiedExercise> filterCatalogByEquipmentAndInjuries(
            List<ClassifiedExercise> fullCatalog,
            ResolvedContext ctx,
            BiometricProfileInput profile,
            boolean forHomeSession
    ) {
        List<ClassifiedExercise> equipFiltered;
        if (forHomeSession) {
            if (!profile.homeEquipment().isEmpty()) {
                equipFiltered = fullCatalog.stream()
                        .filter(c -> EquipmentCatalog.isAllowedAtHome(c.exercise(), profile.homeEquipment()))
                        .toList();
            } else if (ctx.equipmentAccess() == EquipmentAccess.HOME_DUMBBELLS
                    || ctx.equipmentAccess() == EquipmentAccess.HOME_BARBELL
                    || ctx.equipmentAccess() == EquipmentAccess.MINIMAL_BANDS) {
                equipFiltered = fullCatalog.stream()
                        .filter(c -> matchesEquipmentAccess(c.exercise().getEquipment(), ctx.equipmentAccess()))
                        .toList();
            } else {
                List<ClassifiedExercise> strictHome = fullCatalog.stream()
                        .filter(c -> HomeCalisthenicsEngine.isZeroEquipmentHomeExercise(c.exercise()))
                        .toList();
                equipFiltered = strictHome.size() >= 6
                        ? strictHome
                        : fullCatalog.stream()
                                .filter(c -> matchesEquipmentAccess(c.exercise().getEquipment(), EquipmentAccess.CALISTHENICS))
                                .toList();
            }
        } else {
            // Commercial Gym mode: apply full gym (or equipmentAccess) AND exclude every machine in missingGymEquipment!
            equipFiltered = fullCatalog.stream()
                    .filter(c -> matchesEquipmentAccess(c.exercise().getEquipment(), ctx.equipmentAccess()))
                    .filter(c -> EquipmentCatalog.isAllowedInGym(c.exercise(), profile.missingGymEquipment()))
                    .toList();
        }

        List<ClassifiedExercise> cleanEquip = equipFiltered.stream()
                .filter(this::isCleanWorkingExercise)
                .toList();
        List<ClassifiedExercise> base = cleanEquip.size() >= 6
                ? cleanEquip
                : (equipFiltered.size() >= 6 ? equipFiltered : fullCatalog);

        if (ctx.injuryFlags().isEmpty() && !ctx.restrictedOverhead()) {
            return base;
        }

        List<ClassifiedExercise> injurySafe = base.stream()
                .filter(c -> !conflictsWithInjuries(c, ctx.injuryFlags(), ctx.restrictedOverhead()))
                .toList();

        return injurySafe.size() >= 6 ? injurySafe : base;
    }

    private boolean isCleanWorkingExercise(ClassifiedExercise candidate) {
        String name = candidate.exercise().getNameEn().toLowerCase(Locale.ROOT);
        String bp = candidate.exercise().getBodyPart().toLowerCase(Locale.ROOT);
        if ("neck".equals(bp)) {
            return false;
        }
        return !name.contains("stretch")
                && !name.contains("foam roll")
                && !name.contains("roller")
                && !name.contains("mobility")
                && !name.contains("warm-up")
                && !name.contains("warmup");
    }

    private boolean matchesEquipmentAccess(String equipment, EquipmentAccess access) {
        if (access == null || access == EquipmentAccess.FULL_GYM) {
            return true;
        }
        String eq = equipment == null ? "" : equipment.trim().toLowerCase(Locale.ROOT);
        return switch (access) {
            case FULL_GYM -> true;
            case HOME_DUMBBELLS -> HOME_DUMBBELLS_EQUIPMENTS.contains(eq);
            case HOME_BARBELL -> HOME_BARBELL_EQUIPMENTS.contains(eq);
            case CALISTHENICS -> CALISTHENICS_EQUIPMENTS.contains(eq);
            case MINIMAL_BANDS -> MINIMAL_BANDS_EQUIPMENTS.contains(eq);
        };
    }

    private boolean conflictsWithInjuries(ClassifiedExercise candidate, Set<InjuryArea> flags, boolean restrictedOverhead) {
        return InjuryGuardrailEngine.isContraindicated(
                candidate.exercise(),
                candidate.biomechanics(),
                flags,
                restrictedOverhead
        );
    }

    private void validateInputs(BiometricProfileInput profile, List<Exercise> catalog, AppLanguage lang) {
        if (profile == null) {
            throw new BusinessRuleException("invalid-biometric-profile",
                    tr(lang, "Perfil biométrico é obrigatório.", "Biometric profile is required.", "El perfil biométrico es obligatorio."));
        }
        if (catalog == null || catalog.isEmpty()) {
            throw new BusinessRuleException("empty-exercise-catalog",
                    tr(lang,
                            "Catálogo de exercícios está vazio; não é possível gerar um plano de treino.",
                            "Exercise catalog is empty; unable to generate a workout plan.",
                            "El catálogo de ejercicios está vacío; no es posible generar un plan de entrenamiento."));
        }
        if (profile.weightKg() == null
                || profile.weightKg().compareTo(MIN_WEIGHT_KG) < 0
                || profile.weightKg().compareTo(MAX_WEIGHT_KG) > 0) {
            throw new BusinessRuleException("invalid-biometric-profile",
                    tr(lang, "Peso deve estar entre 20 kg e 400 kg.", "Weight must be between 20 kg and 400 kg.", "El peso debe estar entre 20 kg y 400 kg."));
        }
        if (profile.heightCm() == null
                || profile.heightCm().compareTo(MIN_HEIGHT_CM) < 0
                || profile.heightCm().compareTo(MAX_HEIGHT_CM) > 0) {
            throw new BusinessRuleException("invalid-biometric-profile",
                    tr(lang, "Altura deve estar entre 80 cm e 260 cm.", "Height must be between 80 cm and 260 cm.", "La altura debe estar entre 80 cm y 260 cm."));
        }
        if (profile.age() < MIN_AGE || profile.age() > MAX_AGE) {
            throw new BusinessRuleException("invalid-biometric-profile",
                    tr(lang, "Idade deve estar entre 13 e 120 anos.", "Age must be between 13 and 120 years.", "La edad debe estar entre 13 y 120 años."));
        }
        if (profile.sex() == null) {
            throw new BusinessRuleException("invalid-biometric-profile",
                    tr(lang, "Sexo biológico é obrigatório.", "Biological sex is required.", "El sexo biológico es obligatorio."));
        }
        if (profile.fitnessLevel() == null) {
            throw new BusinessRuleException("invalid-biometric-profile",
                    tr(lang, "Nível de condicionamento é obrigatório.", "Fitness level is required.", "El nivel de condición física es obligatorio."));
        }
        if (profile.sessionDurationMinutes() < MIN_DURATION_MINUTES
                || profile.sessionDurationMinutes() > MAX_DURATION_MINUTES) {
            throw new BusinessRuleException("invalid-biometric-profile",
                    tr(lang, "Duração da sessão deve estar entre 15 e 240 minutos.", "Session duration must be between 15 and 240 minutes.", "La duración de la sesión debe estar entre 15 y 240 minutos."));
        }
        if (profile.daysPerWeek() != null && (profile.daysPerWeek() < 1 || profile.daysPerWeek() > 7)) {
            throw new BusinessRuleException("invalid-biometric-profile",
                    tr(lang, "Frequência semanal deve estar entre 1 e 7 dias.", "Weekly frequency must be between 1 and 7 days.", "La frecuencia semanal debe estar entre 1 y 7 días."));
        }
    }

    private BigDecimal calculateBmi(BigDecimal weightKg, BigDecimal heightCm) {
        BigDecimal heightMeters = heightCm.divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
        BigDecimal heightSquared = heightMeters.multiply(heightMeters);
        return weightKg.divide(heightSquared, 1, RoundingMode.HALF_UP);
    }

    private SplitSelection selectSplit(BiometricProfileInput profile, ResolvedContext ctx) {
        // Explicit split preference from questionnaire or profile (non-AUTO)
        boolean explicitDaysFromQuiz = profile.questionnaireAnswers() != null
                && profile.questionnaireAnswers().containsKey("q_days");

        if (profile.fitnessLevel() == FitnessLevel.BEGINNER) {
            Integer reqDays = ctx.effectiveDays();
            if (reqDays != null && explicitDaysFromQuiz) {
                // Always honor explicit weekly availability chosen in the questionnaire!
                SplitSelection adapted = resolveSplitForRequestedDays(ctx.preferredSplit(), reqDays, profile, ctx, true);
                return adapted;
            }
            if (ctx.preferredSplit() != null) {
                if (ctx.preferredSplit() == SplitType.FULL_BODY) {
                    int days = reqDays != null ? Math.max(2, Math.min(3, reqDays)) : 3;
                    return new SplitSelection(SplitType.FULL_BODY, days, true);
                }
                if (ctx.preferredSplit() == SplitType.AB) {
                    return new SplitSelection(SplitType.AB, reqDays != null && reqDays == 2 ? 2 : 4, true);
                }
                if (ctx.preferredSplit() == SplitType.UPPER_LOWER) {
                    return new SplitSelection(SplitType.UPPER_LOWER, 4, true);
                }
                if (ctx.preferredSplit() == SplitType.PUSH_PULL_LEGS || ctx.preferredSplit() == SplitType.ABC) {
                    int days = reqDays != null && reqDays >= 5 ? 4 : 3;
                    return new SplitSelection(ctx.preferredSplit(), days == 4 ? 4 : 3, true);
                }
            }
            if (reqDays != null) {
                if (reqDays == 4) {
                    SplitType fourDay = ctx.preferredSplit() == SplitType.AB ? SplitType.AB : SplitType.UPPER_LOWER;
                    return new SplitSelection(fourDay, 4, true);
                }
                if (reqDays <= 3) {
                    return new SplitSelection(SplitType.FULL_BODY, reqDays, true);
                }
                return new SplitSelection(SplitType.UPPER_LOWER, 4, true);
            }
            return new SplitSelection(SplitType.FULL_BODY, 3, false);
        }

        if (ctx.preferredSplit() != null) {
            SplitType preferred = ctx.preferredSplit();
            if (ctx.effectiveDays() != null) {
                return resolveSplitForRequestedDays(preferred, ctx.effectiveDays(), profile, ctx, true);
            }
            int days = resolveDaysForExplicitSplit(preferred, null);
            return new SplitSelection(preferred, days, true);
        }

        if (profile.age() >= 60 && ctx.effectiveDays() == null) {
            return new SplitSelection(SplitType.FULL_BODY, 3, false);
        }

        // Smart AUTO split selection driven by days + goal + focus + intensity + level + recovery
        boolean hasQuestionnaireFocusOrAuto = ctx.explicitAutoFromQuestionnaire()
                || (!ctx.focusArea().isEmpty() && !"BALANCED".equals(ctx.focusArea()))
                || !ctx.intensityStyle().isEmpty();

        if (ctx.effectiveDays() != null) {
            int requested = ctx.effectiveDays();
            boolean preferFullBodyAt3 = profile.age() >= 60
                    || profile.sessionDurationMinutes() < 40
                    || ctx.goal() == TrainingGoal.FAT_LOSS
                    || ctx.goal() == TrainingGoal.ENDURANCE
                    || "FLEXIBLE_ROTATING".equals(ctx.scheduleConsistency());
            boolean strongSpecializationFocus = "LEGS_GLUTES".equals(ctx.focusArea())
                    || "CHEST_SHOULDERS".equals(ctx.focusArea())
                    || "BACK_POSTURE".equals(ctx.focusArea());

            SplitType type = switch (requested) {
                case 1, 2 -> (requested == 2 && hasQuestionnaireFocusOrAuto && strongSpecializationFocus)
                        ? SplitType.AB
                        : SplitType.FULL_BODY;
                case 3 -> {
                    if (ctx.goal() == TrainingGoal.STRENGTH || ctx.pureStrengthPreference()) {
                        yield SplitType.HLM;
                    }
                    if (preferFullBodyAt3) {
                        yield SplitType.FULL_BODY;
                    }
                    if ("ARMS".equals(ctx.focusArea()) || "CHEST_SHOULDERS".equals(ctx.focusArea())) {
                        yield SplitType.ABC;
                    }
                    yield SplitType.PUSH_PULL_LEGS;
                }
                case 4 -> {
                    if (hasQuestionnaireFocusOrAuto) {
                        if ("ARMS".equals(ctx.focusArea())) {
                            yield SplitType.TORSO_LIMBS;
                        }
                        if (strongSpecializationFocus) {
                            yield SplitType.SPECIALIZATION;
                        }
                        if (ctx.goal() == TrainingGoal.FAT_LOSS || ctx.goal() == TrainingGoal.ENDURANCE) {
                            yield SplitType.ANTERIOR_POSTERIOR;
                        }
                        if ("ADVANCED_INTENSITY".equals(ctx.intensityStyle()) && profile.fitnessLevel() == FitnessLevel.ADVANCED) {
                            yield SplitType.ABCD;
                        }
                    }
                    yield SplitType.UPPER_LOWER;
                }
                case 5 -> {
                    if (hasQuestionnaireFocusOrAuto) {
                        if (strongSpecializationFocus) {
                            yield SplitType.SPECIALIZATION;
                        }
                        if ("ADVANCED_INTENSITY".equals(ctx.intensityStyle()) || "ARMS".equals(ctx.focusArea())) {
                            yield SplitType.ABCDE;
                        }
                        yield SplitType.PPLUL;
                    }
                    yield (profile.sessionDurationMinutes() <= 40 && profile.age() < 60)
                            ? SplitType.PPLUL
                            : SplitType.FIVE_DAYS;
                }
                case 6 -> {
                    if (hasQuestionnaireFocusOrAuto
                            && ("CHEST_SHOULDERS".equals(ctx.focusArea())
                            || "BACK_POSTURE".equals(ctx.focusArea())
                            || "ARMS".equals(ctx.focusArea()))) {
                        yield SplitType.ARNOLD_SPLIT;
                    }
                    yield SplitType.PUSH_PULL_LEGS;
                }
                case 7 -> SplitType.CUSTOM;
                default -> throw new BusinessRuleException("invalid-biometric-profile", "Days per week must be 1..7.");
            };
            return new SplitSelection(type, requested, true);
        }

        if (profile.sessionDurationMinutes() <= 40 && profile.age() < 60) {
            return new SplitSelection(SplitType.UPPER_LOWER, 4, false);
        }

        if (ctx.goal() == TrainingGoal.STRENGTH && profile.fitnessLevel() != FitnessLevel.BEGINNER) {
            return new SplitSelection(SplitType.HLM, 3, false);
        }

        if (hasQuestionnaireFocusOrAuto && ("LEGS_GLUTES".equals(ctx.focusArea())
                || "CHEST_SHOULDERS".equals(ctx.focusArea())
                || "BACK_POSTURE".equals(ctx.focusArea()))) {
            return new SplitSelection(SplitType.SPECIALIZATION, 4, false);
        }
        if (hasQuestionnaireFocusOrAuto && "ARMS".equals(ctx.focusArea())) {
            return new SplitSelection(SplitType.TORSO_LIMBS, 4, false);
        }

        if (profile.fitnessLevel() == FitnessLevel.INTERMEDIATE) {
            return new SplitSelection(SplitType.UPPER_LOWER, 4, false);
        }
        if (profile.sessionDurationMinutes() >= 50) {
            return new SplitSelection(SplitType.FIVE_DAYS, 5, false);
        }
        return new SplitSelection(SplitType.UPPER_LOWER, 4, false);
    }

    /**
     * Always honors the athlete's requested weekly frequency (1..7 days) while pairing it
     * with the closest biomechanically sound split to their preferred style.
     * Example: if someone wants 5 days/week and clicked Full Body or Upper/Lower,
     * we NEVER drop them down to 3 days — we upgrade cleanly to a 5-day structure (PPLUL/ABCDE/Specialization).
     */
    private SplitSelection resolveSplitForRequestedDays(
            SplitType preferred,
            int requestedDays,
            BiometricProfileInput profile,
            ResolvedContext ctx,
            boolean explicitlyRequested
    ) {
        int days = Math.max(1, Math.min(7, requestedDays));
        if (preferred == null) {
            SplitType auto = switch (days) {
                case 1, 2 -> SplitType.FULL_BODY;
                case 3 -> profile.fitnessLevel() == FitnessLevel.BEGINNER ? SplitType.FULL_BODY : SplitType.PUSH_PULL_LEGS;
                case 4 -> SplitType.UPPER_LOWER;
                case 5 -> SplitType.PPLUL;
                case 6 -> SplitType.PUSH_PULL_LEGS;
                default -> SplitType.CUSTOM;
            };
            return new SplitSelection(auto, days, explicitlyRequested);
        }

        SplitType matched = switch (days) {
            case 1 -> SplitType.FULL_BODY;
            case 2 -> (preferred == SplitType.AB || preferred == SplitType.UPPER_LOWER) ? SplitType.AB : SplitType.FULL_BODY;
            case 3 -> switch (preferred) {
                case FULL_BODY, HLM, ABC, THREE_DAYS, PUSH_PULL_LEGS, ARNOLD_SPLIT -> preferred;
                case UPPER_LOWER, AB, TORSO_LIMBS, ANTERIOR_POSTERIOR, ABCD -> SplitType.FULL_BODY;
                case SPECIALIZATION -> SplitType.ABC;
                default -> SplitType.PUSH_PULL_LEGS;
            };
            case 4 -> switch (preferred) {
                case UPPER_LOWER, AB, ABCD, TORSO_LIMBS, ANTERIOR_POSTERIOR, SPECIALIZATION -> preferred;
                case FULL_BODY -> SplitType.UPPER_LOWER;
                case ABC, THREE_DAYS, ABCDE, FIVE_DAYS -> SplitType.ABCD;
                case PUSH_PULL_LEGS, PPLUL -> SplitType.UPPER_LOWER;
                default -> SplitType.UPPER_LOWER;
            };
            case 5 -> switch (preferred) {
                case PPLUL, ABCDE, FIVE_DAYS, SPECIALIZATION -> preferred;
                case FULL_BODY, UPPER_LOWER, AB, PUSH_PULL_LEGS, TORSO_LIMBS, ANTERIOR_POSTERIOR -> SplitType.PPLUL;
                case ABC, THREE_DAYS, ABCD -> SplitType.ABCDE;
                default -> SplitType.PPLUL;
            };
            case 6 -> switch (preferred) {
                case PUSH_PULL_LEGS, ARNOLD_SPLIT, ABC, THREE_DAYS -> preferred;
                case FULL_BODY, UPPER_LOWER, PPLUL -> SplitType.PUSH_PULL_LEGS;
                default -> SplitType.PUSH_PULL_LEGS;
            };
            default -> SplitType.CUSTOM;
        };
        return new SplitSelection(matched, days, explicitlyRequested);
    }

    private int resolveDaysForExplicitSplit(SplitType splitType, Integer requestedDays) {
        return switch (splitType) {
            case FULL_BODY -> requestedDays != null ? Math.max(1, Math.min(3, requestedDays)) : 3;
            case AB -> (requestedDays != null && requestedDays == 2) ? 2 : 4;
            case UPPER_LOWER, ABCD, TORSO_LIMBS, ANTERIOR_POSTERIOR -> 4;
            case HLM -> 3;
            case ABC, THREE_DAYS -> (requestedDays != null && requestedDays == 6) ? 6 : 3;
            case PUSH_PULL_LEGS -> (requestedDays != null && requestedDays <= 3) ? 3 : 6;
            case ARNOLD_SPLIT -> (requestedDays != null && requestedDays <= 3) ? 3 : 6;
            case ABCDE, FIVE_DAYS, PPLUL -> 5;
            case SPECIALIZATION -> (requestedDays != null && requestedDays == 5) ? 5 : 4;
            case CUSTOM -> requestedDays != null ? Math.max(1, Math.min(7, requestedDays)) : 5;
        };
    }

    private RestCalibration calibrateRest(BiometricProfileInput profile, ResolvedContext ctx, BigDecimal bmi) {
        int baseCompound = switch (profile.fitnessLevel()) {
            case BEGINNER -> 75;
            case INTERMEDIATE -> 105;
            case ADVANCED -> 135;
        };
        int baseAccessory = switch (profile.fitnessLevel()) {
            case BEGINNER -> 60;
            case INTERMEDIATE -> 75;
            case ADVANCED -> 80;
        };

        int ageAdjustment = 0;
        if (profile.age() >= 55) {
            ageAdjustment = 20;
        } else if (profile.age() >= 45) {
            ageAdjustment = 10;
        }

        int recoveryAdjustment = 0;
        if (ctx.stressLevel() == StressLevel.HIGH
                || ctx.recoveryCapacity() == RecoveryCapacity.LOW
                || ctx.lowSleep()) {
            recoveryAdjustment = 15;
        } else if (profile.age() >= 50 && ageAdjustment < 15) {
            recoveryAdjustment = 10;
        }

        int goalAdjustment = (ctx.goal() == TrainingGoal.STRENGTH || ctx.pureStrengthPreference()) ? 20 : 0;
        int paceAdjustment = "FULL_REST".equals(ctx.sessionPace()) ? 15
                : ("SHORT_DYNAMIC".equals(ctx.sessionPace()) ? -15 : 0);
        int fiberAdjustment = "FAST_TWITCH".equals(ctx.fiberProfile()) ? 15
                : ("ENDURANCE".equals(ctx.fiberProfile()) ? -10 : 0);
        int bmiCompoundAdjustment = bmi.compareTo(HIGH_BMI_THRESHOLD) >= 0 ? 15 : 0;
        int durationAdjustment = profile.sessionDurationMinutes() <= 35 ? -15 : 0;
        // Biological sex physiology: women recover faster between submaximal accessory sets
        int femaleAccessoryRecoveryBonus = (profile.sex() == Sex.FEMALE
                && ctx.goal() != TrainingGoal.STRENGTH
                && !ctx.recoveryRestricted()
                && profile.age() < 50) ? -10 : 0;

        // Medical & clinical physiology rest calibration (hypertension / cardiorespiratory caution; BMI already factored above)
        int medicalExtraRest = 0;
        if (ctx.medicalProfile() != null
                && (ctx.medicalProfile().hypertensionGuard() || ctx.medicalProfile().cardiorespiratoryCaution())) {
            medicalExtraRest += 15;
        }

        int compoundRest = clampAndRoundRest(
                baseCompound + ageAdjustment + recoveryAdjustment + goalAdjustment + paceAdjustment + fiberAdjustment + bmiCompoundAdjustment + durationAdjustment + medicalExtraRest
        );
        int accessoryRest = clampAndRoundRest(
                baseAccessory + ageAdjustment + recoveryAdjustment + (paceAdjustment / 2) + (fiberAdjustment / 2) + durationAdjustment + femaleAccessoryRecoveryBonus + (medicalExtraRest / 2)
        );

        return new RestCalibration(
                compoundRest,
                accessoryRest,
                ageAdjustment,
                recoveryAdjustment,
                bmiCompoundAdjustment,
                durationAdjustment
        );
    }

    private int clampAndRoundRest(int rawSeconds) {
        int clamped = Math.max(MIN_REST_SECONDS, Math.min(MAX_REST_SECONDS, rawSeconds));
        int rounded = ((clamped + 2) / 5) * 5;
        return Math.max(MIN_REST_SECONDS, Math.min(MAX_REST_SECONDS, rounded));
    }

    private int calculateWarmupSeconds(BiometricProfileInput profile, ResolvedContext ctx) {
        if (profile.sessionDurationMinutes() <= 25) {
            return 180;
        }
        if (profile.sessionDurationMinutes() <= 40) {
            return 240;
        }
        if ((profile.age() >= 55 || ctx.earlyMorningChrono()) && profile.sessionDurationMinutes() >= 45) {
            return 360;
        }
        return 300;
    }

    private BuiltDayResult buildTrainingDay(
            DayBlueprint blueprint,
            BiometricProfileInput profile,
            ResolvedContext ctx,
            BigDecimal bmi,
            RestCalibration rest,
            boolean advancedModesAllowed,
            int warmupSeconds,
            int transitionSeconds,
            List<ClassifiedExercise> workingCatalog,
            List<ClassifiedExercise> fullCatalog,
            boolean isHomeDay,
            Map<UUID, Integer> weeklyUsageCount,
            Map<UUID, BigDecimal> calibratedWeightsByExercise,
            AppLanguage lang
    ) {
        int budgetMinutes = profile.sessionDurationMinutes();
        int maxExercises = resolveMaxExercisesForDuration(budgetMinutes, blueprint.slots().size());
        int minBalancedSlots = Math.min(budgetMinutes <= 25 ? 3 : 4, blueprint.slots().size());

        // When explicit warmup/mobility exercises are prepended into the item list, avoid double-counting generic warmup time
        int effectiveOverheadWarmupSeconds = ctx.warmupDrillCount() > 0 ? Math.min(warmupSeconds, 60) : warmupSeconds;

        List<DraftItem> drafts = new ArrayList<>();
        Set<UUID> usedInDay = new HashSet<>();
        Set<String> usedSubPatternsInDay = new HashSet<>();

        // Prepend 1-2 real scientific warmup, mobility & injury-rehab exercises from the catalog when requested or injured
        if (ctx.warmupDrillCount() > 0) {
            List<DraftItem> warmupDrills = buildWarmupMobilityDrills(
                    blueprint,
                    profile,
                    ctx,
                    workingCatalog,
                    fullCatalog,
                    isHomeDay,
                    usedInDay,
                    weeklyUsageCount,
                    lang
            );
            for (DraftItem drill : warmupDrills) {
                if (fitsBudget(drafts, drill, effectiveOverheadWarmupSeconds, transitionSeconds, budgetMinutes)) {
                    drafts.add(drill);
                    usedInDay.add(drill.exercise.exercise().getId());
                }
            }
        }
        int warmupPrependedCount = drafts.size();
        int maxTotalExercises = Math.min(maxExercises + warmupPrependedCount, 9);

        int baseCompoundSets = resolveInitialSets(profile, ctx, blueprint.intensityTag(), true);
        int baseSecondaryCompoundSets = resolveSecondaryCompoundSets(profile, ctx, blueprint.intensityTag());
        int baseAccessorySets = resolveInitialSets(profile, ctx, blueprint.intensityTag(), false);

        boolean assignedCluster = false;
        boolean assignedRestPauseOrMyo = false;
        int supersetPairCounter = 0;

        List<SlotSpec> effectiveSlots = applyTherapeuticSlotRebalancing(new ArrayList<>(blueprint.slots()), ctx);
        boolean hasCoreSlot = effectiveSlots.stream().anyMatch(s -> s.candidateGroups().contains(MuscleGroup.CORE));
        if (("HIGH_DIRECT_CORE".equals(ctx.corePriority()) || "CORE_ABS".equals(ctx.focusArea())) && !hasCoreSlot) {
            effectiveSlots.add(SlotSpec.accessory(MuscleGroup.CORE));
        } else if ("MINIMAL".equals(ctx.corePriority()) && effectiveSlots.size() > 4 && !ctx.injuryFlags().contains(InjuryArea.LOWER_BACK)) {
            boolean isLowerOrFullDay = effectiveSlots.stream().anyMatch(
                    s -> s.candidateGroups().contains(MuscleGroup.QUADS)
                            || s.candidateGroups().contains(MuscleGroup.HAMSTRINGS_GLUTES)
                            || s.candidateGroups().contains(MuscleGroup.LOWER_ANY)
            );
            if (!isLowerOrFullDay) {
                effectiveSlots.removeIf(s -> s.candidateGroups().contains(MuscleGroup.CORE));
            }
        }

        for (SlotSpec slot : effectiveSlots) {
            if (drafts.size() >= maxTotalExercises) {
                break;
            }
            ClassifiedExercise selected = selectExerciseForSlot(
                    slot, profile, ctx, bmi, workingCatalog, fullCatalog, isHomeDay, usedInDay, usedSubPatternsInDay, weeklyUsageCount
            );
            if (selected == null) {
                continue;
            }

            boolean treatAsCompound = slot.compoundSlot() && selected.compound();
            boolean primaryCompoundSlot = slot.primaryClusterEligible() && treatAsCompound;
            int desiredSets = primaryCompoundSlot
                    ? baseCompoundSets
                    : (treatAsCompound ? baseSecondaryCompoundSets : baseAccessorySets);
            DraftItem candidate = createDraftItem(
                    selected,
                    slot,
                    blueprint.intensityTag(),
                    treatAsCompound,
                    desiredSets,
                    profile,
                    ctx,
                    rest,
                    advancedModesAllowed,
                    assignedCluster,
                    assignedRestPauseOrMyo,
                    lang
            );

            if (fitsBudget(drafts, candidate, effectiveOverheadWarmupSeconds, transitionSeconds, budgetMinutes)) {
                drafts.add(candidate);
                usedInDay.add(selected.exercise().getId());
                usedSubPatternsInDay.add(resolveMovementSubPattern(selected));
                if (candidate.setMode == SetMode.CLUSTER) {
                    assignedCluster = true;
                } else if (candidate.setMode == SetMode.REST_PAUSE) {
                    assignedRestPauseOrMyo = true;
                }
                continue;
            }

            if (candidate.setMode != SetMode.STANDARD) {
                DraftItem standardCandidate = downgradeToStandard(candidate, profile, ctx, rest, blueprint.intensityTag(), lang);
                if (fitsBudget(drafts, standardCandidate, effectiveOverheadWarmupSeconds, transitionSeconds, budgetMinutes)) {
                    drafts.add(standardCandidate);
                    usedInDay.add(selected.exercise().getId());
                    usedSubPatternsInDay.add(resolveMovementSubPattern(selected));
                    continue;
                }
                candidate = standardCandidate;
            }

            boolean fitted = false;
            for (int reducedSets = candidate.setsCount - 1; reducedSets >= 2; reducedSets--) {
                DraftItem smaller = candidate.withSetsCount(reducedSets);
                if (fitsBudget(drafts, smaller, effectiveOverheadWarmupSeconds, transitionSeconds, budgetMinutes)) {
                    drafts.add(smaller);
                    usedInDay.add(selected.exercise().getId());
                    usedSubPatternsInDay.add(resolveMovementSubPattern(selected));
                    fitted = true;
                    break;
                }
            }
            if (fitted) {
                continue;
            }

            if (drafts.size() - warmupPrependedCount < minBalancedSlots) {
                DraftItem minimalCandidate = candidate.withSetsCount(2);
                if (tryMakeRoomByReducingExistingSets(drafts, minimalCandidate, effectiveOverheadWarmupSeconds, transitionSeconds, budgetMinutes)) {
                    drafts.add(minimalCandidate);
                    usedInDay.add(selected.exercise().getId());
                    usedSubPatternsInDay.add(resolveMovementSubPattern(selected));
                }
            }
        }

        if (advancedModesAllowed && !ctx.recoveryRestricted()
                && (ctx.shortDurationDensity() || blueprint.supersetFriendly() || "ANTAGONIST_SUPERSET".equals(ctx.sessionDensity()))) {
            supersetPairCounter = applySafeSupersetPairing(drafts, supersetPairCounter, warmupPrependedCount, lang);
        }

        // Apply optional EMOM/AMRAP metabolic conditioning finisher when requested in deep questionnaire
        if (advancedModesAllowed && !ctx.recoveryRestricted()
                && "METABOLIC_EMOM_AMRAP".equals(ctx.cardioConditioning())
                && drafts.size() > warmupPrependedCount + 1) {
            applyMetabolicTimedFinisher(drafts, warmupPrependedCount, effectiveOverheadWarmupSeconds, transitionSeconds, budgetMinutes, lang);
        }

        // Apply optional FST-7 pump finisher on last safe isolation for ADVANCED_INTENSITY
        if (advancedModesAllowed && !ctx.recoveryRestricted()
                && "ADVANCED_INTENSITY".equals(ctx.intensityStyle())
                && profile.fitnessLevel() == FitnessLevel.ADVANCED
                && drafts.size() > warmupPrependedCount + 2) {
            applySafeFst7Finisher(drafts, warmupPrependedCount, effectiveOverheadWarmupSeconds, transitionSeconds, budgetMinutes, lang);
        }

        if (drafts.isEmpty()) {
            ClassifiedExercise fallback = selectExerciseForSlot(
                    blueprint.slots().get(0), profile, ctx, bmi, workingCatalog, fullCatalog, isHomeDay, usedInDay, usedSubPatternsInDay, weeklyUsageCount
            );
            if (fallback == null) {
                fallback = fullCatalog.get(0);
            }
            int fallbackRest = Math.min(rest.accessoryRest(), 60);
            DraftItem emergency = new DraftItem(
                    fallback,
                    false,
                    false,
                    false,
                    SetMode.STANDARD,
                    TrainingTechnique.STRAIGHT_SETS,
                    null,
                    null,
                    2,
                    resolveRoleReps(profile.fitnessLevel(), ctx, blueprint.intensityTag(), false, false, fallback),
                    null,
                    fallbackRest,
                    null,
                    null,
                    buildItemNote(TrainingTechnique.STRAIGHT_SETS, false, profile, ctx, fallback, lang)
            );
            while (estimateMinutes(List.of(emergency), effectiveOverheadWarmupSeconds, transitionSeconds) > budgetMinutes
                    && emergency.setsCount > 1) {
                emergency = emergency.withSetsCount(emergency.setsCount - 1);
            }
            drafts.add(emergency);
            usedInDay.add(fallback.exercise().getId());
        }

        if (budgetMinutes >= 55 && profile.age() < 65 && !ctx.recoveryRestricted() && !"LOW_MRV".equals(ctx.domsMrv())) {
            expandVolumeWithinBudget(drafts, profile, ctx, effectiveOverheadWarmupSeconds, transitionSeconds, budgetMinutes);
        }

        for (DraftItem draft : drafts) {
            UUID exId = draft.exercise.exercise().getId();
            weeklyUsageCount.merge(exId, 1, Integer::sum);
        }

        List<GeneratedItem> items = new ArrayList<>(drafts.size());
        boolean dayUsedCluster = false;
        boolean dayUsedRestPause = false;
        Set<TrainingTechnique> techniquesUsed = new LinkedHashSet<>();

        for (int idx = 0; idx < drafts.size(); idx++) {
            DraftItem d = drafts.get(idx);
            DraftItem safe = d.warmupDrill ? d : enforceTechniqueSafety(d, profile, ctx, rest, blueprint.intensityTag(), lang);
            if (safe.setMode == SetMode.CLUSTER) {
                dayUsedCluster = true;
            } else if (safe.setMode == SetMode.REST_PAUSE) {
                dayUsedRestPause = true;
            }
            techniquesUsed.add(safe.trainingTechnique);
            UUID exId = safe.exercise.exercise().getId();
            BigDecimal historicalCalibrated = calibratedWeightsByExercise.get(exId);
            BigDecimal suggestedTargetWeight = safe.warmupDrill
                    ? null
                    : (historicalCalibrated != null
                            ? historicalCalibrated
                            : estimateInitialTargetWeight(safe.exercise, profile));
            String finalNotes = safe.notes;
            if (!safe.warmupDrill && historicalCalibrated != null) {
                String calibratedTag = tr(lang,
                        " Carga calibrada automaticamente pelo seu histórico real de treinos.",
                        " Load auto-calibrated from your real training history.",
                        " Carga calibrada automáticamente según tu historial real.");
                finalNotes = (finalNotes != null ? finalNotes : "") + calibratedTag;
            }
            Integer resolvedWorkSeconds = safe.workSeconds != null
                    ? safe.workSeconds
                    : computeCadenceWorkSeconds(
                            safe.repsTarget,
                            safe.cadence,
                            safe.setMode,
                            safe.compound,
                            safe.exercise.exercise().getNameEn()
                    );
            items.add(new GeneratedItem(
                    exId,
                    idx,
                    safe.setMode,
                    safe.trainingTechnique,
                    safe.cadence,
                    safe.supersetGroup,
                    safe.setsCount,
                    safe.repsTarget,
                    resolvedWorkSeconds,
                    safe.restSeconds,
                    safe.intraRestSeconds,
                    safe.clustersPerSet,
                    suggestedTargetWeight,
                    finalNotes
            ));
        }

        int estimatedMinutes = estimateMinutes(drafts, effectiveOverheadWarmupSeconds, transitionSeconds);
        String dayNotes = blueprint.notes() + " " + tr(lang,
                "Tempo estimado: %d min (aquecimento de %d min incluso).",
                "Estimated duration: %d min (includes %d min warm-up).",
                "Tiempo estimado: %d min (incluye %d min de calentamiento)."
        ).formatted(estimatedMinutes, Math.max(1, (warmupPrependedCount > 0 ? warmupPrependedCount * 3 : warmupSeconds / 60)));

        GeneratedDay day = new GeneratedDay(
                blueprint.dayOfWeek(),
                blueprint.name(),
                false,
                dayNotes,
                estimatedMinutes,
                items
        );
        return new BuiltDayResult(day, dayUsedCluster, dayUsedRestPause, techniquesUsed);
    }

    private DraftItem createDraftItem(
            ClassifiedExercise selected,
            SlotSpec slot,
            IntensityTag intensityTag,
            boolean treatAsCompound,
            int setsCount,
            BiometricProfileInput profile,
            ResolvedContext ctx,
            RestCalibration rest,
            boolean advancedModesAllowed,
            boolean alreadyHasCluster,
            boolean alreadyHasRestPauseOrMyo,
            AppLanguage lang
    ) {
        boolean primaryCompound = slot.primaryClusterEligible() && treatAsCompound;
        int roleRest = resolveRoleRest(rest, profile, ctx, primaryCompound, treatAsCompound, selected);
        String roleReps = resolveRoleReps(profile.fitnessLevel(), ctx, intensityTag, primaryCompound, treatAsCompound, selected);

        // Crossing Rule 1: Beginner -> ONLY STRAIGHT_SETS and TEMPO_TRAINING (both SetMode.STANDARD)
        if (profile.fitnessLevel() == FitnessLevel.BEGINNER) {
            boolean useTempo = !treatAsCompound && slot.restPauseEligible();
            TrainingTechnique technique = useTempo ? TrainingTechnique.TEMPO_TRAINING : TrainingTechnique.STRAIGHT_SETS;
            String cadence = useTempo ? "3-1-1-0" : null;
            return new DraftItem(
                    selected,
                    treatAsCompound,
                    primaryCompound,
                    SetMode.STANDARD,
                    technique,
                    cadence,
                    null,
                    setsCount,
                    roleReps,
                    roleRest,
                    null,
                    null,
                    buildItemNote(technique, treatAsCompound, profile, ctx, selected, lang)
            );
        }

        // Crossing Rule 3: Age >= 50 OR high stress / low recovery / < 6.5h sleep
        if (ctx.recoveryRestricted()) {
            if (advancedModesAllowed
                    && profile.age() < 60
                    && !alreadyHasCluster
                    && primaryCompound
                    && isTechniqueAllowedForExercise(TrainingTechnique.CLUSTER_SET, selected)) {
                int clusterRest = clampAndRoundRest(rest.compoundRest() + 20);
                return new DraftItem(
                        selected,
                        true,
                        true,
                        SetMode.CLUSTER,
                        TrainingTechnique.CLUSTER_SET,
                        null,
                        null,
                        Math.min(setsCount, 3),
                        "3x3",
                        clusterRest,
                        25,
                        3,
                        tr(lang,
                                "Cluster Set moderado: 3 blocos de 3 reps com 25s entre blocos preservando técnica limpa e recuperação.",
                                "Moderate Cluster Set: 3x3 clusters with 25s mini-rests preserving crisp form and recovery.",
                                "Cluster Set moderado: 3 bloques de 3 reps con 25s entre bloques cuidando técnica y recuperación.")
                );
            }

            boolean useTempo = !treatAsCompound || ctx.highCadenceFocus() || intensityTag == IntensityTag.LIGHT;
            TrainingTechnique technique = useTempo ? TrainingTechnique.TEMPO_TRAINING : TrainingTechnique.STRAIGHT_SETS;
            String cadence = useTempo ? "3-1-1-0" : null;
            return new DraftItem(
                    selected,
                    treatAsCompound,
                    primaryCompound,
                    SetMode.STANDARD,
                    technique,
                    cadence,
                    null,
                    setsCount,
                    roleReps,
                    roleRest,
                    null,
                    null,
                    buildItemNote(technique, treatAsCompound, profile, ctx, selected, lang)
            );
        }

        // Primary compound progression techniques
        if (advancedModesAllowed && primaryCompound) {
            boolean clusterRequested = "CLUSTER_SPEED".equals(ctx.progressionStyle())
                    || "STRENGTH_PLATEAU".equals(ctx.plateauHistory())
                    || profile.fitnessLevel() == FitnessLevel.ADVANCED
                    || intensityTag == IntensityTag.HEAVY;

            if ("REVERSE_PYRAMID".equals(ctx.progressionStyle())
                    && isTechniqueAllowedForExercise(TrainingTechnique.REVERSE_PYRAMID, selected)) {
                int rptRest = clampAndRoundRest(rest.compoundRest() + 20);
                return new DraftItem(
                        selected,
                        true,
                        true,
                        SetMode.STANDARD,
                        TrainingTechnique.REVERSE_PYRAMID,
                        null,
                        null,
                        Math.min(setsCount, 3),
                        "6-8-10",
                        rptRest,
                        null,
                        null,
                        buildItemNote(TrainingTechnique.REVERSE_PYRAMID, true, profile, ctx, selected, lang)
                );
            }

            if ("WAVE_ASCENDING".equals(ctx.progressionStyle()) || ctx.earlyMorningChrono()) {
                TrainingTechnique rampTech = ("WAVE_ASCENDING".equals(ctx.progressionStyle())
                        && profile.fitnessLevel() == FitnessLevel.ADVANCED
                        && isTechniqueAllowedForExercise(TrainingTechnique.WAVE_LOADING, selected))
                        ? TrainingTechnique.WAVE_LOADING
                        : TrainingTechnique.ASCENDING_PYRAMID;
                if (isTechniqueAllowedForExercise(rampTech, selected)) {
                    return new DraftItem(
                            selected,
                            true,
                            true,
                            SetMode.STANDARD,
                            rampTech,
                            null,
                            null,
                            Math.min(setsCount, 4),
                            rampTech == TrainingTechnique.WAVE_LOADING ? "6-4-2" : "12-10-8-6",
                            rest.compoundRest(),
                            null,
                            null,
                            buildItemNote(rampTech, true, profile, ctx, selected, lang)
                    );
                }
            }

            if (clusterRequested
                    && !alreadyHasCluster
                    && isTechniqueAllowedForExercise(TrainingTechnique.CLUSTER_SET, selected)) {
                int clusterRest = clampAndRoundRest(rest.compoundRest() + 25);
                return new DraftItem(
                        selected,
                        true,
                        true,
                        SetMode.CLUSTER,
                        TrainingTechnique.CLUSTER_SET,
                        null,
                        null,
                        Math.min(setsCount, 4),
                        "3x3",
                        clusterRest,
                        20,
                        3,
                        tr(lang,
                                "Série Cluster (%s): 3 blocos de 3 reps com 20s entre blocos para manter força e técnica sob carga alta.",
                                "Cluster Set (%s): 3 blocks of 3 reps with 20s mini-rests maintaining crisp power under heavy load.",
                                "Serie Cluster (%s): 3 bloques de 3 reps con 20s entre bloques manteniendo fuerza y técnica bajo carga alta."
                        ).formatted(effortCue(ctx, profile, lang))
                );
            }
        }

        // Stretch-mediated hypertrophy: apply LENGTHENED_PARTIALS on safe stretch-biased accessories
        if (advancedModesAllowed
                && (ctx.stretchBiasedPreference() || "VOLUME_PLATEAU".equals(ctx.plateauHistory()))
                && !treatAsCompound
                && selected.biomechanics().stretchBiased()
                && isTechniqueAllowedForExercise(TrainingTechnique.LENGTHENED_PARTIALS, selected)) {
            return new DraftItem(
                    selected,
                    false,
                    false,
                    SetMode.STANDARD,
                    TrainingTechnique.LENGTHENED_PARTIALS,
                    null,
                    null,
                    setsCount,
                    tr(lang, "10 + 5 parciais", "10 + 5 partials", "10 + 5 parciales"),
                    roleRest,
                    null,
                    null,
                    buildItemNote(TrainingTechnique.LENGTHENED_PARTIALS, false, profile, ctx, selected, lang)
            );
        }

        // Short duration (<= 40 min) or explicit MYO/REST-PAUSE density rule on isolations/machines
        if (advancedModesAllowed
                && (ctx.shortDurationDensity() || "MYO_REST_PAUSE".equals(ctx.sessionDensity()))
                && !treatAsCompound
                && selected.exerciseTypeCategory() != ExerciseTypeCategory.COMPOUND
                && !selected.barbellSquatOrDeadlift()) {
            if (!alreadyHasRestPauseOrMyo
                    && slot.restPauseEligible()
                    && (profile.sessionDurationMinutes() > 30 || profile.fitnessLevel() == FitnessLevel.INTERMEDIATE)) {
                TrainingTechnique densityTech = ("MYO_REST_PAUSE".equals(ctx.sessionDensity())
                        || (profile.sessionDurationMinutes() <= 40 && ctx.goal() != null))
                        ? TrainingTechnique.MYO_REPS
                        : TrainingTechnique.REST_PAUSE;
                if (isTechniqueAllowedForExercise(densityTech, selected)) {
                    int intraRest = densityTech == TrainingTechnique.MYO_REPS
                            ? 12
                            : (profile.fitnessLevel() == FitnessLevel.ADVANCED ? 15 : 20);
                    int rpRest = clampAndRoundRest(rest.accessoryRest() + 10);
                    String reps = densityTech == TrainingTechnique.MYO_REPS ? "12-15 + 4x4" : "10+4+4";
                    String note = densityTech == TrainingTechnique.MYO_REPS
                            ? tr(lang,
                                    "Myo-Reps (%s): série de ativação 12-15 reps + minisséries de 4 reps com 12s de microdescanso.",
                                    "Myo-Reps (%s): 12-15 rep activation set + 4-rep mini-sets with 12s micro-rests.",
                                    "Myo-Reps (%s): serie de activación 12-15 reps + miniseries de 4 reps con 12s de microdescanso."
                            ).formatted(effortCue(ctx, profile, lang))
                            : tr(lang,
                                    "Rest-Pause (%s): vá próximo ao limite técnico, pause %ds e complete dois miniblocos adicionais.",
                                    "Rest-Pause (%s): take opening bout near technical limit, rest %ds, and complete two mini-bouts.",
                                    "Rest-Pause (%s): llega cerca del límite técnico, pausa %ds y completa dos minibloques adicionales."
                            ).formatted(effortCue(ctx, profile, lang), intraRest);
                    return new DraftItem(
                            selected,
                            false,
                            false,
                            SetMode.REST_PAUSE,
                            densityTech,
                            null,
                            null,
                            Math.min(setsCount, 3),
                            reps,
                            rpRest,
                            intraRest,
                            null,
                            note
                    );
                }
            }
        }

        // Metabolic finisher Drop-Set when requested on safe machine/isolation
        if (advancedModesAllowed
                && ("METABOLIC_FINISHER".equals(ctx.sessionDensity()) || ctx.metabolicPump())
                && !alreadyHasRestPauseOrMyo
                && slot.restPauseEligible()
                && !treatAsCompound
                && isTechniqueAllowedForExercise(TrainingTechnique.DROP_SET, selected)) {
            return new DraftItem(
                    selected,
                    false,
                    false,
                    SetMode.DROPSET,
                    TrainingTechnique.DROP_SET,
                    null,
                    null,
                    Math.min(setsCount, 3),
                    "10+10",
                    roleRest,
                    null,
                    null,
                    buildItemNote(TrainingTechnique.DROP_SET, false, profile, ctx, selected, lang)
            );
        }

        // Standard Rest-Pause on eligible accessory (non-compound, machine/isolation)
        if (advancedModesAllowed
                && !alreadyHasRestPauseOrMyo
                && slot.restPauseEligible()
                && !treatAsCompound
                && isTechniqueAllowedForExercise(TrainingTechnique.REST_PAUSE, selected)) {
            int intraRest = profile.fitnessLevel() == FitnessLevel.ADVANCED ? 15 : 20;
            int rpRest = clampAndRoundRest(rest.accessoryRest() + 15);
            return new DraftItem(
                    selected,
                    false,
                    false,
                    SetMode.REST_PAUSE,
                    TrainingTechnique.REST_PAUSE,
                    null,
                    null,
                    Math.min(setsCount, 3),
                    "10+4+4",
                    rpRest,
                    intraRest,
                    null,
                    tr(lang,
                            "Série Rest-Pause (%s): faça a série principal próxima do limite técnico, pause %ds e complete dois miniblocos adicionais.",
                            "Rest-Pause Set (%s): perform main bout near technical limit, rest %ds, and complete two additional mini-bouts.",
                            "Serie Rest-Pause (%s): realiza la serie principal cerca del límite técnico, pausa %ds y completa dos minibloques."
                    ).formatted(effortCue(ctx, profile, lang), intraRest)
            );
        }

        // Tempo / Peak Contraction / Paused / Straight sets (explicit cadence ONLY for tempo/paused/peak/eccentric!)
        TrainingTechnique technique = TrainingTechnique.STRAIGHT_SETS;
        String cadence = null;
        if (ctx.peakContractionPreference() && !treatAsCompound
                && isTechniqueAllowedForExercise(TrainingTechnique.PEAK_CONTRACTION, selected)) {
            technique = TrainingTechnique.PEAK_CONTRACTION;
            cadence = "2-0-1-2";
        } else if (ctx.highCadenceFocus() || intensityTag == IntensityTag.LIGHT) {
            technique = TrainingTechnique.TEMPO_TRAINING;
            cadence = "3-1-1-0";
        } else if ((intensityTag == IntensityTag.MEDIUM || ctx.stretchBiasedPreference())
                && primaryCompound) {
            technique = TrainingTechnique.PAUSED_REPS;
            cadence = "2-2-1-0";
        }

        return new DraftItem(
                selected,
                treatAsCompound,
                primaryCompound,
                SetMode.STANDARD,
                technique,
                cadence,
                null,
                setsCount,
                roleReps,
                roleRest,
                null,
                null,
                buildItemNote(technique, treatAsCompound, profile, ctx, selected, lang)
        );
    }

    /**
     * Proactively rebalances workout slots to strengthen the protective musculature
     * around the athlete's reported injuries (evidence-based sports physiotherapy):
     *  - Knee injury -> emphasizes Glutes/Hip Abductors + Hamstrings + Calves first
     *  - Ankle/Foot injury -> guarantees controlled Calves (soleus HSR) + Glute/Hip stability
     *  - Lower-back injury -> guarantees McGill anti-extension Core stabilization slot
     *  - Shoulder/Cervical injury -> guarantees Rear Delt / Rotator Cuff / Scapular stability slot
     */
    private List<SlotSpec> applyTherapeuticSlotRebalancing(List<SlotSpec> slots, ResolvedContext ctx) {
        if ((ctx.injuryFlags().isEmpty() && !ctx.gluteMediusValgus() && !ctx.scapularWeakLink()) || slots.isEmpty()) {
            return slots;
        }
        boolean isLowerDay = slots.stream().flatMap(s -> s.candidateGroups().stream())
                .anyMatch(g -> g == MuscleGroup.QUADS || g == MuscleGroup.HAMSTRINGS_GLUTES || g == MuscleGroup.LOWER_ANY);
        boolean isUpperDay = slots.stream().flatMap(s -> s.candidateGroups().stream())
                .anyMatch(g -> g == MuscleGroup.CHEST || g == MuscleGroup.BACK_VERTICAL || g == MuscleGroup.BACK_HORIZONTAL
                        || g == MuscleGroup.BACK_ANY || g == MuscleGroup.SHOULDERS_PRESS || g == MuscleGroup.SHOULDERS_ISOLATION);

        List<SlotSpec> rebalanced = new ArrayList<>(slots);

        // KNEE REHAB: prioritize protective kinetic chain (glutes + hamstrings + calves) before high-shear quad slots
        if (isLowerDay && ctx.injuryFlags().contains(InjuryArea.KNEES)) {
            int quadCount = 0;
            for (int i = 0; i < rebalanced.size(); i++) {
                SlotSpec s = rebalanced.get(i);
                boolean isQuadPrimary = s.candidateGroups().size() == 1 && s.candidateGroups().get(0) == MuscleGroup.QUADS;
                if (isQuadPrimary) {
                    quadCount++;
                    if (quadCount == 1) {
                        // First slot becomes Glute/Posterior foundation (protects kneecap & ACL!)
                        rebalanced.set(i, SlotSpec.primaryCompound(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY));
                    } else if (quadCount >= 3) {
                        rebalanced.set(i, SlotSpec.accessory(MuscleGroup.HAMSTRINGS_GLUTES));
                    }
                }
            }
            boolean hasCalf = rebalanced.stream().anyMatch(s -> s.candidateGroups().contains(MuscleGroup.CALVES));
            if (!hasCalf) {
                rebalanced.add(Math.min(rebalanced.size(), 4), SlotSpec.accessory(MuscleGroup.CALVES));
            }
        }

        // ANKLE / FOOT REHAB: guarantee seated soleus/calf HSR + hip/glute stability on lower days
        if (isLowerDay && ctx.injuryFlags().contains(InjuryArea.ANKLES_FEET)) {
            boolean hasCalf = rebalanced.stream().anyMatch(s -> s.candidateGroups().contains(MuscleGroup.CALVES));
            if (!hasCalf) {
                rebalanced.add(Math.min(rebalanced.size(), 3), SlotSpec.accessory(MuscleGroup.CALVES));
            }
            boolean hasGluteHam = rebalanced.stream().anyMatch(s -> s.candidateGroups().contains(MuscleGroup.HAMSTRINGS_GLUTES));
            if (!hasGluteHam) {
                rebalanced.add(Math.min(rebalanced.size(), 2), SlotSpec.compound(MuscleGroup.HAMSTRINGS_GLUTES));
            }
        }

        // GLUTE MEDIUS VALGUS or HIP INJURY: guarantee glute/hip abductor work on lower days
        if (isLowerDay && (ctx.gluteMediusValgus() || ctx.injuryFlags().contains(InjuryArea.HIPS))) {
            long gluteSlots = rebalanced.stream().filter(s -> s.candidateGroups().contains(MuscleGroup.HAMSTRINGS_GLUTES)).count();
            if (gluteSlots < 2) {
                rebalanced.add(Math.min(rebalanced.size(), 3), SlotSpec.accessory(MuscleGroup.HAMSTRINGS_GLUTES));
            }
        }

        // LUMBAR REHAB: guarantee McGill anti-extension Core slot on lower and back days
        if (ctx.injuryFlags().contains(InjuryArea.LOWER_BACK)) {
            boolean isBackOrLower = isLowerDay || slots.stream().flatMap(s -> s.candidateGroups().stream())
                    .anyMatch(g -> g == MuscleGroup.BACK_ANY || g == MuscleGroup.BACK_HORIZONTAL || g == MuscleGroup.BACK_VERTICAL);
            boolean hasCore = rebalanced.stream().anyMatch(s -> s.candidateGroups().contains(MuscleGroup.CORE));
            if (isBackOrLower && !hasCore) {
                rebalanced.add(SlotSpec.accessory(MuscleGroup.CORE));
            }
        }

        // SHOULDER / CERVICAL / SCAPULAR REHAB: guarantee rotator cuff / rear delt / scapular slot on upper days
        if (isUpperDay && (ctx.injuryFlags().contains(InjuryArea.SHOULDERS)
                || ctx.injuryFlags().contains(InjuryArea.NECK_CERVICAL)
                || ctx.scapularWeakLink())) {
            boolean hasShoulderIso = rebalanced.stream().anyMatch(s -> s.candidateGroups().contains(MuscleGroup.SHOULDERS_ISOLATION));
            if (!hasShoulderIso) {
                rebalanced.add(Math.min(rebalanced.size(), 4), SlotSpec.accessory(MuscleGroup.SHOULDERS_ISOLATION));
            }
        }

        return rebalanced;
    }

    private List<DraftItem> buildWarmupMobilityDrills(
            DayBlueprint blueprint,
            BiometricProfileInput profile,
            ResolvedContext ctx,
            List<ClassifiedExercise> workingCatalog,
            List<ClassifiedExercise> fullCatalog,
            boolean isHomeDay,
            Set<UUID> usedInDay,
            Map<UUID, Integer> weeklyUsageCount,
            AppLanguage lang
    ) {
        int needed = ctx.warmupDrillCount();
        if (needed <= 0 && !ctx.practicedSports().isEmpty() && !"NONE".equals(ctx.warmupPref())) {
            needed = 1;
        }
        if (needed <= 0) {
            return List.of();
        }
        boolean isLowerDay = blueprint.slots().stream()
                .limit(3)
                .flatMap(s -> s.candidateGroups().stream())
                .anyMatch(g -> g == MuscleGroup.QUADS || g == MuscleGroup.HAMSTRINGS_GLUTES || g == MuscleGroup.LOWER_ANY);
        boolean isUpperDay = blueprint.slots().stream()
                .limit(3)
                .flatMap(s -> s.candidateGroups().stream())
                .anyMatch(g -> g == MuscleGroup.CHEST || g == MuscleGroup.BACK_VERTICAL || g == MuscleGroup.BACK_HORIZONTAL
                        || g == MuscleGroup.BACK_ANY || g == MuscleGroup.SHOULDERS_PRESS || g == MuscleGroup.SHOULDERS_ISOLATION);

        // Equipment-safe mobility pool (includes stretches & rehab drills that workingCatalog excluded as non-working exercises!)
        List<ClassifiedExercise> equipSafeMobilityPool = fullCatalog.stream()
                .filter(c -> {
                    if (isHomeDay) {
                        if (!profile.homeEquipment().isEmpty()) {
                            return EquipmentCatalog.isAllowedAtHome(c.exercise(), profile.homeEquipment());
                        }
                        if (ctx.equipmentAccess() != EquipmentAccess.FULL_GYM && ctx.equipmentAccess() != EquipmentAccess.CALISTHENICS) {
                            return matchesEquipmentAccess(c.exercise().getEquipment(), ctx.equipmentAccess());
                        }
                        return EquipmentCatalog.isAllowedAtHome(c.exercise(), List.of());
                    }
                    return matchesEquipmentAccess(c.exercise().getEquipment(), ctx.equipmentAccess())
                            && EquipmentCatalog.isAllowedInGym(c.exercise(), profile.missingGymEquipment());
                })
                .toList();
        if (equipSafeMobilityPool.isEmpty()) {
            equipSafeMobilityPool = workingCatalog;
        }

        List<DraftItem> drills = new ArrayList<>(needed);
        Set<UUID> pickedIds = new HashSet<>(usedInDay);

        for (int i = 0; i < needed; i++) {
            boolean preferMobilityFocus = (i == 0 && (!ctx.mobilityAreas().isEmpty() || !ctx.injuryFlags().isEmpty())) || (i == 1);
            ClassifiedExercise best = pickWarmupExercise(
                    equipSafeMobilityPool, workingCatalog, pickedIds, weeklyUsageCount, ctx, isLowerDay, isUpperDay, preferMobilityFocus
            );
            if (best == null) {
                break;
            }
            pickedIds.add(best.exercise().getId());

            String nameLower = best.exercise().getNameEn().toLowerCase(Locale.ROOT);
            boolean isStaticHold = nameLower.contains("stretch") || nameLower.contains("plank") || nameLower.contains("pose") || nameLower.contains("hold");
            TrainingTechnique technique = isStaticHold ? TrainingTechnique.STRAIGHT_SETS : TrainingTechnique.TEMPO_TRAINING;
            String cadence = isStaticHold ? null : "3-1-2-0";
            String repsTarget = isStaticHold ? "30s" : "12-15";

            boolean isInjuryRehabDrill = !ctx.injuryFlags().isEmpty()
                    && InjuryRehabCatalog.scoreRehabWarmupMatch(best.exercise(), ctx.injuryFlags(), isLowerDay, isUpperDay) > 0;
            String focusLabel = resolveWarmupFocusLabel(best.exercise(), ctx, isLowerDay, isUpperDay, lang);
            String note = isInjuryRehabDrill
                    ? tr(lang,
                            "Aquecimento e mobilidade (%s): 2 séries leves, lentas e confortáveis (sem dor acima de 3/10) para preparar e proteger a articulação antes do treino.",
                            "Joint-care warm-up & mobility (%s): 2 light, slow, comfortable sets (discomfort ≤ 3/10) to prepare and protect the joint before main sets.",
                            "Calentamiento y movilidad (%s): 2 series ligeras y lentas sin dolor (≤ 3/10) para preparar y proteger la articulación antes del entrenamiento."
                    ).formatted(focusLabel)
                    : tr(lang,
                            "Aquecimento e mobilidade (%s): 2 séries leves e controladas para preparar as articulações e ativar a musculatura antes das cargas principais.",
                            "Warm-up & mobility (%s): 2 light, controlled sets to lubricate joints and activate target muscles before working loads.",
                            "Calentamiento y movilidad (%s): 2 series ligeras y controladas para preparar las articulaciones y activar la musculatura antes de las cargas principales."
                    ).formatted(focusLabel);

            drills.add(new DraftItem(
                    best,
                    false,
                    false,
                    true,
                    SetMode.STANDARD,
                    technique,
                    cadence,
                    null,
                    2,
                    repsTarget,
                    null,
                    30,
                    null,
                    null,
                    note
            ));
        }
        return drills;
    }

    private ClassifiedExercise pickWarmupExercise(
            List<ClassifiedExercise> primaryMobilityPool,
            List<ClassifiedExercise> fallbackPool,
            Set<UUID> excludedIds,
            Map<UUID, Integer> weeklyUsageCount,
            ResolvedContext ctx,
            boolean isLowerDay,
            boolean isUpperDay,
            boolean preferMobilityFocus
    ) {
        ClassifiedExercise best = pickBestWarmupFromPool(
                primaryMobilityPool, excludedIds, weeklyUsageCount, ctx, isLowerDay, isUpperDay, preferMobilityFocus
        );
        if (best != null) {
            return best;
        }
        return pickBestWarmupFromPool(
                fallbackPool, excludedIds, weeklyUsageCount, ctx, isLowerDay, isUpperDay, preferMobilityFocus
        );
    }

    private ClassifiedExercise pickBestWarmupFromPool(
            List<ClassifiedExercise> pool,
            Set<UUID> excludedIds,
            Map<UUID, Integer> weeklyUsageCount,
            ResolvedContext ctx,
            boolean isLowerDay,
            boolean isUpperDay,
            boolean preferMobilityFocus
    ) {
        ClassifiedExercise best = null;
        int bestScore = Integer.MIN_VALUE;

        for (ClassifiedExercise c : pool) {
            if (excludedIds.contains(c.exercise().getId())) {
                continue;
            }
            if (c.heavyAxialBarbell() || c.barbellSquatOrDeadlift()) {
                continue;
            }
            if ((!ctx.injuryFlags().isEmpty() || ctx.restrictedOverhead())
                    && conflictsWithInjuries(c, ctx.injuryFlags(), ctx.restrictedOverhead())) {
                continue;
            }
            String name = c.exercise().getNameEn().toLowerCase(Locale.ROOT);
            String eq = c.exercise().getEquipment().toLowerCase(Locale.ROOT);
            String bp = c.exercise().getBodyPart().toLowerCase(Locale.ROOT);

            // Never pick heavy barbell bench/row/overhead press as a warmup drill
            if (eq.contains("barbell") && (name.contains("bench press") || name.contains("overhead press")
                    || name.contains("bent over row") || name.contains("deadlift") || name.contains("squat"))) {
                continue;
            }

            int score = 0;
            boolean isStretchOrMobility = name.contains("stretch") || name.contains("mobility")
                    || name.contains("roller") || name.contains("dead bug") || name.contains("glute bridge")
                    || name.contains("face pull") || name.contains("plank") || name.contains("pelvic tilt")
                    || name.contains("cat") || name.contains("world's greatest") || name.contains("band")
                    || name.contains("scapular") || name.contains("circle") || name.contains("rotation");

            if (isStretchOrMobility) {
                score += preferMobilityFocus ? 80 : 55;
            }
            if ("body weight".equals(eq) || "band".equals(eq) || "resistance band".equals(eq) || "cable".equals(eq) || "roller".equals(eq)) {
                score += 35;
            } else if ("dumbbell".equals(eq)) {
                score += 15;
            } else if (eq.contains("barbell") || eq.contains("smith") || eq.contains("sled")) {
                score -= 40;
            }

            // Strict regional anatomy guard: never assign lower-body stretches on Upper-only days, nor upper-only on Lower-only days!
            boolean upperOnlyDay = isUpperDay && !isLowerDay;
            boolean lowerOnlyDay = isLowerDay && !isUpperDay;
            boolean isLowerMobility = "upper legs".equals(bp) || "lower legs".equals(bp)
                    || name.contains("calf") || name.contains("ankle") || name.contains("hamstring")
                    || name.contains("quad") || name.contains("glute") || name.contains("groin");
            boolean isUpperMobility = "shoulders".equals(bp) || "chest".equals(bp) || "upper arms".equals(bp)
                    || "neck".equals(bp) || name.contains("face pull") || name.contains("shoulder")
                    || name.contains("rotator") || name.contains("scapular") || name.contains("chest");

            if (upperOnlyDay && isLowerMobility && !isUpperMobility) {
                continue;
            }
            if (lowerOnlyDay && isUpperMobility && !isLowerMobility) {
                continue;
            }

            // Clinical physiotherapy warm-up match takes top priority whenever user has an active injury!
            int rehabWarmupScore = InjuryRehabCatalog.scoreRehabWarmupMatch(c.exercise(), ctx.injuryFlags(), isLowerDay, isUpperDay);
            score += rehabWarmupScore;

            // Real curated mobility exercises, active mobility vs static flexibility separation & sport prehab
            if (c.exercise().getExternalId() != null && c.exercise().getExternalId().startsWith("mob-")) {
                score += 24;
            }
            score += HumanKinesiologyAndExerciseBrain.scoreForGoalAndStimulus(
                    c.kinesiology(), ctx.goal(), false, true
            );
            if (!ctx.practicedSports().isEmpty()) {
                score += SportsPerformanceCatalog.scoreMobilityForSports(c.exercise(), ctx.practicedSports(), isLowerDay, isUpperDay);
            }

            // Match user's reported stiff joints ONLY when relevant to today's regional focus
            if (ctx.mobilityAreas().contains(MobilityArea.SHOULDERS) && !lowerOnlyDay
                    && (name.contains("external rotation") || name.contains("scapula") || name.contains("rear delt")
                    || name.contains("reverse fly") || name.contains("shoulder") || "shoulders".equals(bp))) {
                score += 60;
            }
            if (ctx.mobilityAreas().contains(MobilityArea.HIPS_SPINE)
                    && (name.contains("glute bridge") || name.contains("dead bug") || name.contains("hip")
                    || name.contains("plank") || name.contains("pelvic") || name.contains("piriformis")
                    || name.contains("frog") || "waist".equals(bp))) {
                score += isLowerDay ? 60 : 28;
            }
            if (ctx.mobilityAreas().contains(MobilityArea.KNEES) && !upperOnlyDay
                    && (name.contains("glute bridge") || name.contains("abduction") || name.contains("hamstring stretch")
                    || name.contains("leg curl") || name.contains("circles knee"))) {
                score += 55;
            }
            if (ctx.mobilityAreas().contains(MobilityArea.ANKLES) && !upperOnlyDay
                    && (name.contains("ankle") || name.contains("calf stretch") || name.contains("peroneal")
                    || name.contains("tibialis") || name.contains("calf") || "lower legs".equals(bp))) {
                score += 70;
            }

            // Match the day's regional focus
            if (isLowerDay && ("upper legs".equals(bp) || "lower legs".equals(bp) || "waist".equals(bp)
                    || name.contains("glute bridge") || name.contains("dead bug") || name.contains("hip"))) {
                score += 30;
            }
            if (isUpperDay && ("shoulders".equals(bp) || "back".equals(bp) || "chest".equals(bp)
                    || name.contains("face pull") || name.contains("plank") || name.contains("push-up"))) {
                score += 30;
            }

            if (c.exercise().hasRealMediaUploaded()) {
                score += 15;
            }
            score -= weeklyUsageCount.getOrDefault(c.exercise().getId(), 0) * 20;

            if (score > bestScore) {
                bestScore = score;
                best = c;
            }
        }
        return best;
    }

    private String resolveWarmupFocusLabel(
            Exercise exercise,
            ResolvedContext ctx,
            boolean isLowerDay,
            boolean isUpperDay,
            AppLanguage lang
    ) {
        if (exercise != null) {
            String name = exercise.getNameEn() == null ? "" : exercise.getNameEn().toLowerCase(Locale.ROOT);
            String bp = exercise.getBodyPart() == null ? "" : exercise.getBodyPart().toLowerCase(Locale.ROOT);
            String target = exercise.getTargetMuscle() == null ? "" : exercise.getTargetMuscle().toLowerCase(Locale.ROOT);
            if ("lower legs".equals(bp) || name.contains("calf") || name.contains("ankle")
                    || name.contains("peroneal") || name.contains("tibialis") || target.contains("calves")) {
                return tr(lang, "tornozelos e panturrilhas", "ankles & calves", "tobillos y pantorrillas");
            }
            if ("lower arms".equals(bp) || name.contains("wrist") || target.contains("forearm")) {
                return tr(lang, "punhos e antebraços", "wrists & forearms", "muñecas y antebrazos");
            }
            if ("neck".equals(bp) || name.contains("neck")) {
                return tr(lang, "cervical e postura", "neck & posture", "cervical y postura");
            }
            if ("shoulders".equals(bp) || name.contains("shoulder") || name.contains("scapula")
                    || name.contains("rotator") || name.contains("rear delt") || name.contains("reverse fly")) {
                return tr(lang, "ombros e escápulas", "shoulders & scapula", "hombros y escápulas");
            }
            if (name.contains("plank") || name.contains("dead bug") || name.contains("pallof")
                    || name.contains("bird dog") || "waist".equals(bp)) {
                return tr(lang, "core e coluna", "core & spine", "core y columna");
            }
            if (name.contains("glute") || name.contains("piriformis") || name.contains("abduct")
                    || name.contains("adduct") || name.contains("hip") || name.contains("pelvic") || name.contains("groin")) {
                return tr(lang, "quadril e glúteos", "hips & glutes", "cadera y glúteos");
            }
            if ("upper legs".equals(bp) || name.contains("hamstring") || name.contains("quad") || name.contains("knee")) {
                return tr(lang, "joelhos e pernas", "knees & legs", "rodillas y piernas");
            }
            if ("chest".equals(bp) || "back".equals(bp)) {
                return tr(lang, "tronco e ombros", "upper torso & shoulders", "torso y hombros");
            }
        }
        if (ctx.mobilityAreas().contains(MobilityArea.SHOULDERS) && isUpperDay) {
            return tr(lang, "ombros e escápulas", "shoulders & scapula", "hombros y escápulas");
        }
        if (ctx.mobilityAreas().contains(MobilityArea.ANKLES) && isLowerDay) {
            return tr(lang, "tornozelos e panturrilhas", "ankles & calves", "tobillos y pantorrillas");
        }
        if (ctx.mobilityAreas().contains(MobilityArea.KNEES) && isLowerDay) {
            return tr(lang, "estabilidade de joelhos", "knee stability", "estabilidad de rodillas");
        }
        if (ctx.mobilityAreas().contains(MobilityArea.HIPS_SPINE)) {
            return tr(lang, "quadril e coluna", "hips & spine", "cadera y columna");
        }
        if (isLowerDay) {
            return tr(lang, "membros inferiores e core", "lower body & core", "tren inferior y core");
        }
        return tr(lang, "membros superiores e postura", "upper body & posture", "tren superior y postura");
    }

    private void applyMetabolicTimedFinisher(
            List<DraftItem> drafts,
            int startIndex,
            int warmupSeconds,
            int transitionSeconds,
            int budgetMinutes,
            AppLanguage lang
    ) {
        for (int i = drafts.size() - 1; i >= startIndex; i--) {
            DraftItem d = drafts.get(i);
            if (d.warmupDrill || d.compound || d.exercise.barbellSquatOrDeadlift()) {
                continue;
            }
            if (isTechniqueAllowedForExercise(TrainingTechnique.EMOM, d.exercise)) {
                DraftItem emom = new DraftItem(
                        d.exercise,
                        false,
                        false,
                        false,
                        SetMode.EMOM,
                        TrainingTechnique.EMOM,
                        null,
                        null,
                        Math.min(d.setsCount, 4),
                        "10-12 / min",
                        40,
                        20,
                        null,
                        null,
                        tr(lang,
                                "Finalizador EMOM: realize a série a cada minuto durante 40s e descanse os 20s restantes.",
                                "EMOM Finisher: perform crisp reps at the top of each minute (~40s work, 20s rest).",
                                "Remate EMOM: realiza las repeticiones al inicio de cada minuto (~40s trabajo, 20s descanso).")
                );
                List<DraftItem> trial = new ArrayList<>(drafts);
                trial.set(i, emom);
                if (estimateMinutes(trial, warmupSeconds, transitionSeconds) <= budgetMinutes) {
                    drafts.set(i, emom);
                }
                return;
            }
        }
    }

    private void applySafeFst7Finisher(
            List<DraftItem> drafts,
            int startIndex,
            int warmupSeconds,
            int transitionSeconds,
            int budgetMinutes,
            AppLanguage lang
    ) {
        for (int i = drafts.size() - 1; i >= startIndex; i--) {
            DraftItem d = drafts.get(i);
            if (d.warmupDrill || d.compound || d.setMode != SetMode.STANDARD || d.exercise.barbellSquatOrDeadlift()) {
                continue;
            }
            if (isTechniqueAllowedForExercise(TrainingTechnique.FST_7, d.exercise)) {
                DraftItem fst7 = new DraftItem(
                        d.exercise,
                        false,
                        false,
                        false,
                        SetMode.STANDARD,
                        TrainingTechnique.FST_7,
                        null,
                        null,
                        7,
                        "10-12",
                        null,
                        35,
                        null,
                        null,
                        tr(lang,
                                "Finalizador FST-7: 7 séries com intervalos curtos de 35s em isolamento seguro para máximo fluxo sanguíneo.",
                                "FST-7 Finisher: 7 crisp sets with 35s short rests on a safe isolation for maximal pump.",
                                "Remate FST-7: 7 series limpias con descansos cortos de 35s en aislamiento seguro.")
                );
                List<DraftItem> trial = new ArrayList<>(drafts);
                trial.set(i, fst7);
                if (estimateMinutes(trial, warmupSeconds, transitionSeconds) <= budgetMinutes) {
                    drafts.set(i, fst7);
                }
                return;
            }
        }
    }

    private int applySafeSupersetPairing(List<DraftItem> drafts, int pairCounter, int startIndex, AppLanguage lang) {
        List<Integer> eligibleIndices = new ArrayList<>();
        for (int i = startIndex; i < drafts.size(); i++) {
            DraftItem d = drafts.get(i);
            if (!d.warmupDrill
                    && d.setMode == SetMode.STANDARD
                    && d.trainingTechnique == TrainingTechnique.STRAIGHT_SETS
                    && !d.compound
                    && isTechniqueAllowedForExercise(TrainingTechnique.SUPER_SET, d.exercise)) {
                eligibleIndices.add(i);
            }
        }
        Set<Integer> paired = new HashSet<>();
        for (int a = 0; a < eligibleIndices.size(); a++) {
            int idxA = eligibleIndices.get(a);
            if (paired.contains(idxA)) {
                continue;
            }
            for (int b = a + 1; b < eligibleIndices.size(); b++) {
                int idxB = eligibleIndices.get(b);
                if (paired.contains(idxB)) {
                    continue;
                }
                if (drafts.get(idxA).exercise.primaryGroup() != drafts.get(idxB).exercise.primaryGroup()) {
                    pairCounter++;
                    String groupLabel = "SS-" + pairCounter;
                    drafts.set(idxA, drafts.get(idxA).asSuperset(groupLabel, lang));
                    drafts.set(idxB, drafts.get(idxB).asSuperset(groupLabel, lang));
                    paired.add(idxA);
                    paired.add(idxB);
                    break;
                }
            }
        }
        if (pairCounter == 0 && eligibleIndices.size() == 1) {
            int idxA = eligibleIndices.get(0);
            for (int i = startIndex; i < drafts.size(); i++) {
                if (i == idxA) {
                    continue;
                }
                DraftItem other = drafts.get(i);
                if (!other.warmupDrill
                        && other.setMode == SetMode.STANDARD
                        && other.trainingTechnique == TrainingTechnique.STRAIGHT_SETS
                        && !other.exercise.barbellSquatOrDeadlift()
                        && isTechniqueAllowedForExercise(TrainingTechnique.SUPER_SET, other.exercise)
                        && other.exercise.primaryGroup() != drafts.get(idxA).exercise.primaryGroup()) {
                    pairCounter++;
                    String groupLabel = "SS-" + pairCounter;
                    drafts.set(idxA, drafts.get(idxA).asSuperset(groupLabel, lang));
                    drafts.set(i, other.asSuperset(groupLabel, lang));
                    break;
                }
            }
        }
        return pairCounter;
    }

    private boolean isTechniqueAllowedForExercise(TrainingTechnique technique, ClassifiedExercise exercise) {
        if (exercise.barbellSquatOrDeadlift() && FORBIDDEN_ON_BARBELL_SQUAT_OR_DEADLIFT.contains(technique)) {
            return false;
        }
        SetTechniqueProfile profile = TechniqueCatalog.get(technique);
        return profile.allows(exercise.exerciseTypeCategory());
    }

    private DraftItem enforceTechniqueSafety(
            DraftItem item,
            BiometricProfileInput profile,
            ResolvedContext ctx,
            RestCalibration rest,
            IntensityTag intensityTag,
            AppLanguage lang
    ) {
        boolean invalidForBeginner = profile.fitnessLevel() == FitnessLevel.BEGINNER
                && item.trainingTechnique != TrainingTechnique.STRAIGHT_SETS
                && item.trainingTechnique != TrainingTechnique.TEMPO_TRAINING;
        boolean invalidForRecovery = ctx.recoveryRestricted()
                && HIGH_FATIGUE_FORBIDDEN_FOR_RECOVERY.contains(item.trainingTechnique);
        boolean invalidForExercise = !isTechniqueAllowedForExercise(item.trainingTechnique, item.exercise);

        if (invalidForBeginner || invalidForRecovery || invalidForExercise) {
            return downgradeToStandard(item, profile, ctx, rest, intensityTag, lang);
        }
        return item;
    }

    private DraftItem downgradeToStandard(
            DraftItem item,
            BiometricProfileInput profile,
            ResolvedContext ctx,
            RestCalibration rest,
            IntensityTag intensityTag,
            AppLanguage lang
    ) {
        int restSec = resolveRoleRest(rest, profile, ctx, item.primaryCompound, item.compound, item.exercise);
        String reps = resolveRoleReps(profile.fitnessLevel(), ctx, intensityTag, item.primaryCompound, item.compound, item.exercise);
        return new DraftItem(
                item.exercise,
                item.compound,
                item.primaryCompound,
                SetMode.STANDARD,
                TrainingTechnique.STRAIGHT_SETS,
                null,
                null,
                item.setsCount,
                reps,
                restSec,
                null,
                null,
                buildItemNote(TrainingTechnique.STRAIGHT_SETS, item.compound, profile, ctx, item.exercise, lang)
        );
    }

    private boolean tryMakeRoomByReducingExistingSets(
            List<DraftItem> drafts,
            DraftItem candidate,
            int warmupSeconds,
            int transitionSeconds,
            int budgetMinutes
    ) {
        List<DraftItem> workingCopy = new ArrayList<>(drafts);
        boolean reduced = true;
        while (reduced && !fitsBudget(workingCopy, candidate, warmupSeconds, transitionSeconds, budgetMinutes)) {
            reduced = false;
            for (int i = workingCopy.size() - 1; i >= 0; i--) {
                DraftItem current = workingCopy.get(i);
                if (current.setsCount > 2) {
                    workingCopy.set(i, current.withSetsCount(current.setsCount - 1));
                    reduced = true;
                    if (fitsBudget(workingCopy, candidate, warmupSeconds, transitionSeconds, budgetMinutes)) {
                        break;
                    }
                }
            }
        }
        if (fitsBudget(workingCopy, candidate, warmupSeconds, transitionSeconds, budgetMinutes)) {
            drafts.clear();
            drafts.addAll(workingCopy);
            return true;
        }
        return false;
    }

    private void expandVolumeWithinBudget(
            List<DraftItem> drafts,
            BiometricProfileInput profile,
            ResolvedContext ctx,
            int warmupSeconds,
            int transitionSeconds,
            int budgetMinutes
    ) {
        int mrvBonus = "HIGH_MRV".equals(ctx.domsMrv()) ? 1 : 0;
        int maxCompoundSets = switch (profile.fitnessLevel()) {
            case BEGINNER -> 3;
            case INTERMEDIATE -> 4 + mrvBonus;
            case ADVANCED -> 5 + mrvBonus;
        };
        int maxAccessorySets = switch (profile.fitnessLevel()) {
            case BEGINNER -> 3;
            case INTERMEDIATE -> 4;
            case ADVANCED -> 4 + mrvBonus;
        };
        if (profile.age() >= 60) {
            maxCompoundSets = Math.min(maxCompoundSets, 3);
            maxAccessorySets = Math.min(maxAccessorySets, 3);
        }

        boolean improved = true;
        while (improved) {
            improved = false;
            for (int i = 0; i < drafts.size(); i++) {
                DraftItem current = drafts.get(i);
                if (current.warmupDrill) {
                    continue;
                }
                int cap = current.compound ? maxCompoundSets : maxAccessorySets;
                if (current.setMode == SetMode.CLUSTER) {
                    cap = Math.min(cap, 4);
                } else if (current.setMode == SetMode.REST_PAUSE || current.setMode == SetMode.DROPSET
                        || current.setMode == SetMode.EMOM || current.setMode == SetMode.AMRAP) {
                    cap = Math.min(cap, 3);
                } else if (current.trainingTechnique == TrainingTechnique.FST_7) {
                    cap = Math.min(cap, 7);
                }
                if (current.setsCount >= cap) {
                    continue;
                }
                DraftItem bumped = current.withSetsCount(current.setsCount + 1);
                List<DraftItem> trial = new ArrayList<>(drafts);
                trial.set(i, bumped);
                if (estimateMinutes(trial, warmupSeconds, transitionSeconds) <= budgetMinutes) {
                    drafts.set(i, bumped);
                    improved = true;
                }
            }
        }
    }

    private boolean fitsBudget(
            List<DraftItem> existing,
            DraftItem candidate,
            int warmupSeconds,
            int transitionSeconds,
            int budgetMinutes
    ) {
        List<DraftItem> combined = new ArrayList<>(existing.size() + 1);
        combined.addAll(existing);
        combined.add(candidate);
        return estimateMinutes(combined, warmupSeconds, transitionSeconds) <= budgetMinutes;
    }

    private int estimateMinutes(List<DraftItem> items, int warmupSeconds, int transitionSeconds) {
        int totalSeconds = warmupSeconds;
        for (DraftItem item : items) {
            totalSeconds += estimateItemSeconds(item);
        }
        if (items.size() > 1) {
            totalSeconds += (items.size() - 1) * transitionSeconds;
        }
        return (int) Math.ceil(totalSeconds / 60.0);
    }

    private int estimateItemSeconds(DraftItem item) {
        int interSetRest = Math.max(0, item.setsCount - 1) * item.restSeconds;
        return switch (item.setMode) {
            case CLUSTER -> {
                int clusters = item.clustersPerSet != null ? item.clustersPerSet : 3;
                int intra = item.intraRestSeconds != null ? item.intraRestSeconds : 20;
                int perSet = clusters * CLUSTER_MINI_SET_WORK_SECONDS + (clusters - 1) * intra;
                yield item.setsCount * perSet + interSetRest;
            }
            case REST_PAUSE -> {
                int intra = item.intraRestSeconds != null ? item.intraRestSeconds : 20;
                int perSet = REST_PAUSE_WORK_SECONDS + 2 * intra;
                yield item.setsCount * perSet + interSetRest;
            }
            case EMOM, AMRAP -> {
                int work = item.workSeconds != null ? item.workSeconds : 40;
                yield item.setsCount * work + interSetRest;
            }
            default -> {
                int work = item.warmupDrill ? 25 : (item.compound ? COMPOUND_WORK_SECONDS : ACCESSORY_WORK_SECONDS);
                yield item.setsCount * work + interSetRest;
            }
        };
    }

    private int resolveMaxExercisesForDuration(int budgetMinutes, int blueprintSlots) {
        int cap = ifDurationCap(budgetMinutes);
        return Math.min(cap, blueprintSlots);
    }

    private int ifDurationCap(int budgetMinutes) {
        if (budgetMinutes <= 20) {
            return 3;
        }
        if (budgetMinutes <= 30) {
            return 4;
        }
        if (budgetMinutes <= 45) {
            return 6;
        }
        if (budgetMinutes <= 65) {
            return 7;
        }
        return 8;
    }

    private int resolveInitialSets(BiometricProfileInput profile, ResolvedContext ctx, IntensityTag tag, boolean compound) {
        if (profile.sessionDurationMinutes() <= 25) {
            return 2;
        }
        if ("LOW_MRV".equals(ctx.domsMrv())) {
            return compound ? 3 : 2;
        }
        if ("HIGH_MRV".equals(ctx.domsMrv()) && profile.sessionDurationMinutes() >= 45 && !ctx.recoveryRestricted()) {
            return compound ? 4 : 3;
        }
        if (profile.age() >= 60 || tag == IntensityTag.LIGHT) {
            return 3;
        }
        if (ctx.goal() == TrainingGoal.FAT_LOSS || ctx.goal() == TrainingGoal.ENDURANCE) {
            return 3;
        }
        return switch (profile.fitnessLevel()) {
            case BEGINNER -> 3;
            case INTERMEDIATE -> (compound && profile.sessionDurationMinutes() >= 55) ? 4 : 3;
            case ADVANCED -> (compound && profile.sessionDurationMinutes() >= 45) ? 4 : 3;
        };
    }

    private int resolveSecondaryCompoundSets(BiometricProfileInput profile, ResolvedContext ctx, IntensityTag tag) {
        if (profile.sessionDurationMinutes() <= 25) {
            return 2;
        }
        return 3;
    }

    private int resolveRoleRest(
            RestCalibration rest,
            BiometricProfileInput profile,
            ResolvedContext ctx,
            boolean primaryCompound,
            boolean compound,
            ClassifiedExercise selected
    ) {
        if (primaryCompound) {
            if (ctx.goal() == TrainingGoal.FAT_LOSS || ctx.goal() == TrainingGoal.ENDURANCE) {
                return clampAndRoundRest(75 + rest.ageAdjustment() + rest.recoveryAdjustment() + rest.durationAdjustment());
            }
            return rest.compoundRest();
        }
        if (compound) {
            if (ctx.goal() == TrainingGoal.FAT_LOSS || ctx.goal() == TrainingGoal.ENDURANCE) {
                return clampAndRoundRest(60 + rest.ageAdjustment() + rest.recoveryAdjustment() + rest.durationAdjustment());
            }
            if (ctx.goal() == TrainingGoal.STRENGTH || ctx.pureStrengthPreference()) {
                return clampAndRoundRest(rest.compoundRest() - 15);
            }
            int secondaryBase = (rest.compoundRest() + rest.accessoryRest()) / 2;
            return clampAndRoundRest(secondaryBase);
        }
        if (selected.primaryGroup() == MuscleGroup.CALVES || selected.primaryGroup() == MuscleGroup.CORE) {
            // Respect senior/recovery rest floors while keeping calves/core crisp (45-60s for healthy adults)
            int baseSmall = profile.age() >= 55 ? rest.accessoryRest() : Math.min(rest.accessoryRest(), 60);
            return clampAndRoundRest(baseSmall);
        }
        return rest.accessoryRest();
    }

    private String resolveRoleReps(
            FitnessLevel level,
            ResolvedContext ctx,
            IntensityTag tag,
            boolean primaryCompound,
            boolean compound,
            ClassifiedExercise selected
    ) {
        // Calves & Core always get higher endurance/hypertrophy reps (never 4-6!)
        if (selected.primaryGroup() == MuscleGroup.CALVES || selected.primaryGroup() == MuscleGroup.CORE) {
            return "15-20";
        }

        // Isolation / Accessory exercises NEVER get 4-6 heavy compound rep ranges
        if (!compound) {
            if (ctx.goal() == TrainingGoal.ENDURANCE || "ENDURANCE".equals(ctx.fiberProfile())) {
                return "15-20";
            }
            if (ctx.goal() == TrainingGoal.FAT_LOSS || level == FitnessLevel.BEGINNER || tag == IntensityTag.LIGHT) {
                return "12-15";
            }
            return "10-15";
        }

        // Primary Compound (Slot 0)
        if (primaryCompound) {
            if (tag == IntensityTag.HEAVY || ctx.goal() == TrainingGoal.STRENGTH || ctx.pureStrengthPreference()) {
                return "4-6";
            }
            if (ctx.goal() == TrainingGoal.FAT_LOSS || ctx.goal() == TrainingGoal.ENDURANCE || tag == IntensityTag.LIGHT) {
                return "10-12";
            }
            if ("FAST_TWITCH".equals(ctx.fiberProfile())) {
                return "5-7";
            }
            if ("ENDURANCE".equals(ctx.fiberProfile())) {
                return "10-12";
            }
            return switch (level) {
                case BEGINNER -> "10-12";
                case INTERMEDIATE -> "6-10";
                case ADVANCED -> "6-8";
            };
        }

        // Secondary Compound / Unilateral (Slots 1-2)
        if (tag == IntensityTag.HEAVY || ctx.goal() == TrainingGoal.STRENGTH || ctx.pureStrengthPreference()) {
            return "6-8";
        }
        if (ctx.goal() == TrainingGoal.FAT_LOSS || ctx.goal() == TrainingGoal.ENDURANCE || tag == IntensityTag.LIGHT) {
            return "12-15";
        }
        if ("ENDURANCE".equals(ctx.fiberProfile())) {
            return "12-15";
        }
        return switch (level) {
            case BEGINNER -> "10-12";
            case INTERMEDIATE, ADVANCED -> "8-12";
        };
    }

    private String effortCue(ResolvedContext ctx, BiometricProfileInput profile, AppLanguage lang) {
        if (profile.fitnessLevel() == FitnessLevel.BEGINNER || profile.age() >= 60) {
            return tr(lang, "2 a 3 reps de reserva", "2–3 reps in reserve", "2 a 3 reps de reserva");
        }
        if ("RIR_0".equals(ctx.rirIntensity()) && !ctx.recoveryRestricted()) {
            return tr(lang, "esforço máximo controlado", "maximum controlled effort", "esfuerzo máximo controlado");
        }
        if ("RIR_2_3".equals(ctx.rirIntensity()) || ctx.recoveryRestricted()) {
            return tr(lang, "2 a 3 reps de reserva", "2–3 reps in reserve", "2 a 3 reps de reserva");
        }
        return tr(lang, "1 rep de reserva", "1 rep in reserve", "1 rep de reserva");
    }

    private String buildItemNote(
            TrainingTechnique technique,
            boolean compound,
            BiometricProfileInput profile,
            ResolvedContext ctx,
            ClassifiedExercise selected,
            AppLanguage lang
    ) {
        String effort = effortCue(ctx, profile, lang);
        String bioCue = "";
        if (selected.biomechanics().stretchBiased() && ctx.stretchBiasedPreference()) {
            bioCue = tr(lang, " Enfatize o ponto alongado.", " Emphasize the stretched position.", " Enfatiza la fase estirada.");
        } else if (selected.biomechanics().unilateral() && ctx.mandatoryUnilateral()) {
            bioCue = tr(lang, " Inicie pelo lado mais fraco.", " Start with your weaker side.", " Empieza por el lado más débil.");
        } else if (ctx.gripLimited() && (selected.primaryGroup() == MuscleGroup.BACK_VERTICAL || selected.primaryGroup() == MuscleGroup.BACK_HORIZONTAL)) {
            bioCue = tr(lang, " Use straps se a pegada limitar.", " Use lifting straps if grip limits.", " Usa correas si el agarre limita.");
        }

        String sub = resolveMovementSubPattern(selected);
        String executionCue = buildExecutionCoachingCue(selected, ctx, lang);
        String clinicalCautionCue = "";
        if (ctx.hypertensionCaution()) {
            clinicalCautionCue = tr(lang,
                    " Respiração: expire durante o esforço sem prender o ar.",
                    " Breathing: exhale smoothly during effort without holding your breath.",
                    " Respiración: exhala durante el esfuerzo sin contener el aire.");
        }
        String progressionCue = ("CORE_PLANK".equals(sub) || "STRETCH_MOBILITY".equals(sub))
                ? ""
                : (compound
                        ? tr(lang, " Ao fechar o topo das repetições com boa técnica, suba +2,5 kg.", " Once you hit the top of the rep range cleanly, add +2.5 kg.", " Al completar el tope de repeticiones con buena técnica, sube +2,5 kg.")
                        : tr(lang, " Ao fechar todas as séries limpas, aumente a menor carga disponível (+1 a +2 kg).", " Once all sets feel clean at the top range, add the smallest load step (+1–2 kg).", " Al cerrar todas las series limpias, sube el menor incremento (+1–2 kg)."));
        String fullBioCue = executionCue + bioCue + clinicalCautionCue + progressionCue;

        return switch (technique) {
            case TEMPO_TRAINING -> tr(lang,
                    "Cadência controlada (%s): %s.%s",
                    "Controlled tempo (%s): %s.%s",
                    "Cadencia controlada (%s): %s.%s"
            ).formatted(effort, cadencePhaseDescription(sub, lang), fullBioCue);
            case PAUSED_REPS -> tr(lang,
                    "Repetições pausadas (%s): pause 2s no ponto de maior alongamento sem usar impulso.%s",
                    "Paused reps (%s): dead-stop 2s pause in the stretched position to remove bounce.%s",
                    "Repeticiones pausadas (%s): pausa 2s en el punto estirado eliminando el rebote.%s"
            ).formatted(effort, fullBioCue);
            case LENGTHENED_PARTIALS -> tr(lang,
                    "Parciais Alongadas (%s): após as repetições completas, faça 4–6 repetições curtas na fase mais alongada.%s",
                    "Lengthened Partials (%s): after full repetitions, complete 4–6 controlled partials in the stretched half.%s",
                    "Parciales Estiradas (%s): tras las repeticiones completas, realiza 4–6 parciales en la mitad estirada.%s"
            ).formatted(effort, fullBioCue);
            case PEAK_CONTRACTION -> tr(lang,
                    "Contração de Pico (%s): segure 2s contraindo firme no ponto de contração máxima.%s",
                    "Peak Contraction (%s): hold a firm 2s squeeze at peak contraction of each repetition.%s",
                    "Contracción Pico (%s): sostén 2s de contracción firme en el punto máximo.%s"
            ).formatted(effort, fullBioCue);
            case REVERSE_PYRAMID -> tr(lang,
                    "Pirâmide Decrescente (%s): série mais pesada primeiro após 2 séries leves de aquecimento, depois reduza ~10%%.%s",
                    "Reverse Pyramid (%s): heaviest top set first after 2 light warm-up sets, then drop ~10%%.%s",
                    "Pirámide Inversa (%s): serie más pesada primero tras 2 series ligeras de calentamiento y reduce ~10%%.%s"
            ).formatted(effort, fullBioCue);
            case ASCENDING_PYRAMID -> tr(lang,
                    "Pirâmide Crescente (%s): aumente a carga aos poucos aquecendo bem as articulações.%s",
                    "Ascending Pyramid (%s): ramp load progressively to warm joints safely into top effort.%s",
                    "Pirámide Ascendente (%s): sube carga progresivamente preparando las articulaciones con seguridad.%s"
            ).formatted(effort, fullBioCue);
            case WAVE_LOADING -> tr(lang,
                    "Ondas de Carga (%s): ondas 6-4-2 para construir força com técnica limpa.%s",
                    "Wave Loading (%s): 6-4-2 load waves building crisp strength.%s",
                    "Ondas de Carga (%s): ondas 6-4-2 construyendo fuerza con calidad.%s"
            ).formatted(effort, fullBioCue);
            case DROP_SET -> tr(lang,
                    "Drop-Set (%s): ao chegar ao limite técnico, reduza ~25%% da carga e continue sem descanso.%s",
                    "Drop-Set (%s): at technical limit, strip ~25%% load immediately and continue without rest.%s",
                    "Drop-Set (%s): al llegar al límite técnico, reduce 25%% la carga de inmediato sin pausa.%s"
            ).formatted(effort, fullBioCue);
            case SUPER_SET -> tr(lang,
                    "Super-Set (%s): alterne com o exercício pareado mantendo transição ágil.%s",
                    "Super-Set (%s): alternate directly with the paired exercise using brisk transitions.%s",
                    "Súper-Serie (%s): alterna con el ejercicio emparejado con transición ágil.%s"
            ).formatted(effort, fullBioCue);
            default -> {
                if (profile.fitnessLevel() == FitnessLevel.BEGINNER || profile.age() >= 60) {
                    yield compound
                            ? tr(lang,
                                    "Esforço alvo (%s): priorize amplitude controlada e postura estável.%s",
                                    "Target effort (%s): prioritize controlled range of motion and stable posture.%s",
                                    "Esfuerzo objetivo (%s): prioriza recorrido controlado y postura estable.%s"
                            ).formatted(effort, fullBioCue)
                            : tr(lang,
                                    "Esforço alvo (%s): movimento contínuo e controlado sem impulso.%s",
                                    "Target effort (%s): smooth controlled repetitions avoiding momentum.%s",
                                    "Esfuerzo objetivo (%s): movimiento continuo y controlado sin impulso.%s"
                            ).formatted(effort, fullBioCue);
                }
                yield compound
                        ? tr(lang,
                                "Esforço alvo (%s): mantenha trajetória limpa e controle em todas as séries.%s",
                                "Target effort (%s): controlled progression keeping a clean path across every set.%s",
                                "Esfuerzo objetivo (%s): progresión controlada manteniendo trayectoria limpia.%s"
                        ).formatted(effort, fullBioCue)
                        : tr(lang,
                                "Esforço alvo (%s): %s.%s",
                                "Target effort (%s): %s.%s",
                                "Esfuerzo objetivo (%s): %s.%s"
                        ).formatted(effort, smoothControlPhrase(sub, lang), fullBioCue);
            }
        };
    }

    private String cadencePhaseDescription(String sub, AppLanguage lang) {
        return switch (sub) {
            case "HIP_ABDUCTION" -> tr(lang,
                    "abra as pernas com firmeza, segure 1s aberto e volte fechando em 3s",
                    "press legs outward crisply, hold 1s open, and return closed in 3s",
                    "abre las piernas con firmeza, sostén 1s y vuelve cerrando en 3s");
            case "HIP_ADDUCTION" -> tr(lang,
                    "feche as pernas contraindo a parte interna, segure 1s e volte abrindo em 3s",
                    "squeeze legs inward crisply, hold 1s closed, and return open in 3s",
                    "cierra las piernas con firmeza, sostén 1s y vuelve abriendo en 3s");
            case "CHEST_FLY" -> tr(lang,
                    "feche os braços contraindo o peitoral, segure 1s no centro e abra em 3s",
                    "bring arms together squeezing chest, pause 1s, and open slowly in 3s",
                    "cierra los brazos contrayendo el pecho, sostén 1s y abre en 3s");
            case "HORIZONTAL_ROW" -> tr(lang,
                    "puxe firme aproximando as escápulas, segure 1s e estenda voltando em 3s",
                    "pull crisply squeezing shoulder blades, pause 1s, and return in 3s",
                    "tira firme juntando escápulas, sostén 1s y vuelve estirando en 3s");
            case "VERTICAL_PULL" -> tr(lang,
                    "puxe firme levando os cotovelos para baixo, segure 1s e controle a subida em 3s",
                    "pull down crisply driving elbows to ribs, pause 1s, and control the return in 3s",
                    "tira firme llevando los codos abajo, sostén 1s y vuelve controlando en 3s");
            case "LEG_CURL" -> tr(lang,
                    "flexione os joelhos contraindo os posteriores, segure 1s e volte estendendo em 3s",
                    "curl smoothly squeezing hamstrings, pause 1s, and extend back in 3s",
                    "flexiona las rodillas contrayendo isquios, sostén 1s y vuelve extendiendo en 3s");
            case "LEG_EXTENSION" -> tr(lang,
                    "estenda os joelhos contraindo a coxa, segure 1s estendido e volte dobrando em 3s",
                    "extend knees squeezing quads, pause 1s at the top, and lower back in 3s",
                    "extiende las rodillas contrayendo cuádriceps, sostén 1s y vuelve en 3s");
            case "LEG_PRESS_PATTERN" -> tr(lang,
                    "recolha a plataforma em 3s sem tirar o quadril do banco, pause 1s e empurre firme",
                    "control the sled back in 3s keeping hips planted, pause 1s, and press crisply",
                    "recoge la plataforma en 3s con cadera fija, pausa 1s y empuja firme");
            case "EXTERNAL_ROTATION" -> tr(lang,
                    "gire o antebraço com firmeza, segure 1s no final e volte devagar em 3s",
                    "rotate smoothly outward, pause 1s, and return slowly in 3s",
                    "gira el antebrazo con control, sostén 1s y vuelve despacio en 3s");
            case "TRICEP_EXT" -> tr(lang,
                    "estenda os cotovelos contraindo o tríceps, segure 1s e volte dobrando em 3s",
                    "extend elbows squeezing triceps, pause 1s, and bend back slowly in 3s",
                    "extiende los codos contrayendo tríceps, sostén 1s y vuelve en 3s");
            case "LATERAL_RAISE", "REAR_DELT" -> tr(lang,
                    "eleve conduzindo pelos cotovelos, segure 1s no topo e volte controlando em 3s",
                    "raise leading with elbows, hold 1s at shoulder height, and lower in 3s",
                    "eleva guiando con los codos, sostén 1s arriba y baja en 3s");
            case "CALF_RAISE" -> tr(lang,
                    "desça alongando em 3s, pause 1s embaixo e empurre firme na ponta dos pés",
                    "lower into a full stretch in 3s, pause 1s at the bottom, and press up crisply",
                    "baja estirando en 3s, pausa 1s abajo y empuja firme en punta de pies");
            case "CORE_PLANK", "STRETCH_MOBILITY" -> tr(lang,
                    "mantenha postura alinhada, movimento suave e respiração contínua",
                    "keep aligned posture, smooth motion, and steady breathing",
                    "mantén postura alineada, movimiento suave y respiración continua");
            case "CORE_FLEXION" -> tr(lang,
                    "contraia o abdômen de forma firme, segure 1s e volte devagar em 3s",
                    "contract your abs firmly, pause 1s, and return slowly in 3s",
                    "contrae el abdomen con firmeza, sostén 1s y vuelve despacio en 3s");
            default -> tr(lang,
                    "controle o retorno em 3s, pause 1s no alongamento e execute a força firme sem impulso",
                    "control the return in 3s, pause 1s in the stretch, and drive crisply without momentum",
                    "controla el retorno en 3s, pausa 1s en el estiramiento y empuja firme sin impulso");
        };
    }

    private String smoothControlPhrase(String sub, AppLanguage lang) {
        return switch (sub) {
            case "HIP_ABDUCTION" -> tr(lang,
                    "controle o fechamento no retorno com foco nos glúteos",
                    "control the closing return focusing on your glutes",
                    "controla el cierre en el retorno enfocando los glúteos");
            case "HIP_ADDUCTION" -> tr(lang,
                    "controle a abertura no retorno com foco na parte interna da coxa",
                    "control the opening return focusing on inner thighs",
                    "controla la apertura en el retorno enfocando aductores");
            case "CHEST_FLY" -> tr(lang,
                    "controle a abertura dos braços com foco no peitoral",
                    "control the arm opening focusing on your chest",
                    "controla la apertura de brazos enfocando el pecho");
            case "HORIZONTAL_ROW", "VERTICAL_PULL" -> tr(lang,
                    "controle o retorno alongando bem as costas sem soltar o peso",
                    "control the return stretching your back without dropping the stack",
                    "controla el retorno estirando bien la espalda");
            case "LEG_CURL" -> tr(lang,
                    "controle a extensão no retorno com foco nos posteriores de coxa",
                    "control the extension return focusing on your hamstrings",
                    "controla la extensión enfocando los isquiotibiales");
            case "LEG_EXTENSION" -> tr(lang,
                    "controle o retorno dobrando os joelhos com foco no quadríceps",
                    "control the bending return focusing on your quads",
                    "controla el retorno enfocando el cuádriceps");
            case "CORE_PLANK", "STRETCH_MOBILITY" -> tr(lang,
                    "mantenha controle corporal e respiração constante",
                    "keep steady body control and smooth breathing",
                    "mantén control corporal y respiración constante");
            default -> tr(lang,
                    "controle a volta do movimento com foco total no músculo trabalhado",
                    "control the return phase with full focus on the target muscle",
                    "controla la vuelta del movimiento enfocando el músculo trabajado");
        };
    }

    private String buildExecutionCoachingCue(ClassifiedExercise selected, ResolvedContext ctx, AppLanguage lang) {
        String sub = resolveMovementSubPattern(selected);
        String jointNote = InjuryGuardrailEngine.jointCareCue(ctx.injuryFlags(), sub, lang);

        String cue = switch (sub) {
            case "HORIZONTAL_PRESS", "INCLINE_PRESS", "DECLINE_PRESS" -> tr(lang,
                    " Execução: apoie bem as escápulas no banco, controle a volta até próximo ao peitoral e empurre firme.",
                    " Execution: retract shoulder blades into the bench, lower under control, and press crisply.",
                    " Ejecución: retrae las escápulas en el banco, baja controlado y empuja firme.");
            case "CHEST_FLY" -> tr(lang,
                    " Execução: mantenha os cotovelos semiflexionados e fixos, feche contraindo o peitoral e abra devagar.",
                    " Execution: keep a slight fixed elbow bend, squeeze across the chest, and open slowly.",
                    " Ejecución: codos semiflexionados fijos, cierra contrayendo el pecho y abre despacio.");
            case "VERTICAL_PRESS" -> tr(lang,
                    " Execução: abdômen firme e cotovelos levemente à frente do tronco, sem arquear a lombar.",
                    " Execution: brace your core, keep elbows slightly forward, and avoid arching your lower back.",
                    " Ejecución: abdomen firme, codos ligeramente adelante sin arquear la lumbar.");
            case "VERTICAL_PULL" -> tr(lang,
                    " Execução: abaixe os ombros primeiro, puxe levando os cotovelos às costelas e controle a volta.",
                    " Execution: depress shoulders first, drive elbows toward your ribs, and control the return.",
                    " Ejecución: desciende los hombros primero, lleva los codos a las costillas y controla la vuelta.");
            case "HORIZONTAL_ROW" -> tr(lang,
                    " Execução: puxe levando os cotovelos para trás, feche as escápulas e controle a volta alongando.",
                    " Execution: drive elbows back, squeeze shoulder blades together, and control the stretch.",
                    " Ejecución: lleva los codos atrás, junta las escápulas y controla el estiramiento.");
            case "SQUAT_PATTERN" -> tr(lang,
                    " Execução: pés firmes, joelhos alinhados com a ponta dos pés e amplitude confortável com coluna estável.",
                    " Execution: keep feet rooted, knees tracking over toes, and controlled depth with a stable spine.",
                    " Ejecución: pies firmes, rodillas alineadas con las puntas y profundidad controlada.");
            case "LEG_PRESS_PATTERN" -> tr(lang,
                    " Execução: pés firmes na plataforma, joelhos alinhados e quadril sempre encostado no assento ao recolher.",
                    " Execution: keep feet planted, knees aligned, and hips glued to the seat as you bend.",
                    " Ejecución: pies firmes en la plataforma, rodillas alineadas y cadera pegada al asiento.");
            case "HIP_HINGE" -> tr(lang,
                    " Execução: leve o quadril para trás com coluna neutra até sentir alongar os posteriores e retorne contraindo os glúteos.",
                    " Execution: hinge hips backward with a neutral spine until hamstrings load, then drive hips through.",
                    " Ejecución: lleva la cadera atrás con columna neutra hasta estirar isquios y vuelve contrayendo glúteos.");
            case "LUNGE_UNILATERAL" -> tr(lang,
                    " Execução: tronco estável e empurre pelo meio do pé da frente mantendo o joelho alinhado.",
                    " Execution: keep torso stable and drive through the mid-foot of the front leg.",
                    " Ejecución: tronco estable, empuja con el medio del pie delantero.");
            case "GLUTE_BRIDGE" -> tr(lang,
                    " Execução: empurre pelos calcanhares elevando o quadril até alinhar o tronco, contraia os glúteos no topo e desça devagar.",
                    " Execution: drive through your heels until torso aligns, squeeze glutes at the top, and lower slowly.",
                    " Ejecución: empuja con los talones elevando la cadera, contrae glúteos arriba y baja despacio.");
            case "HIP_ABDUCTION" -> tr(lang,
                    " Execução: tronco estável no apoio, afaste as pernas contraindo a lateral dos glúteos e volte fechando devagar.",
                    " Execution: keep torso steady, press legs outward engaging outer glutes, and close slowly.",
                    " Ejecución: tronco estable, abre las piernas activando glúteo medio y cierra despacio.");
            case "HIP_ADDUCTION" -> tr(lang,
                    " Execução: costas apoiadas, aproxime as pernas contraindo a parte interna da coxa e volte abrindo devagar.",
                    " Execution: keep back supported, squeeze legs together engaging inner thighs, and open slowly.",
                    " Ejecución: espalda apoyada, junta las piernas contrayendo aductores y abre despacio.");
            case "LEG_CURL" -> tr(lang,
                    " Execução: quadril firme no apoio sem levantar a lombar, flexione os joelhos e estenda devagar no retorno.",
                    " Execution: keep hips anchored to the pad, curl smoothly, and extend slowly on the return.",
                    " Ejecución: cadera firme en el banco, flexiona las rodillas y extiende despacio al volver.");
            case "LEG_EXTENSION" -> tr(lang,
                    " Execução: costas e quadril firmes no banco, estenda os joelhos contraindo a coxa e retorne dobrando devagar.",
                    " Execution: keep back and hips anchored, extend knees squeezing quads, and return slowly.",
                    " Ejecución: espalda y cadera firmes, extiende las rodillas contrayendo cuádriceps y vuelve despacio.");
            case "CALF_RAISE" -> tr(lang,
                    " Execução: pause 1s alongando totalmente embaixo e empurre ao máximo na ponta dos pés sem quicar.",
                    " Execution: pause 1s in the deep stretch at the bottom and press all the way up without bouncing.",
                    " Ejecución: pausa 1s estirado abajo y sube al máximo sin rebotar.");
            case "LATERAL_RAISE", "REAR_DELT" -> tr(lang,
                    " Execução: conduza pelos cotovelos até a linha dos ombros sem balançar o tronco e retorne devagar.",
                    " Execution: lead with elbows up to shoulder height without swinging your torso and lower slowly.",
                    " Ejecución: guía con los codos hasta la altura de los hombros sin balancear y baja despacio.");
            case "EXTERNAL_ROTATION" -> tr(lang,
                    " Execução: cotovelo estável junto ao tronco, gire o antebraço com controle sem erguer o ombro.",
                    " Execution: keep elbow tucked steadily to your side and rotate smoothly without shrugging.",
                    " Ejecución: codo fijo junto al torso, gira el antebrazo con control sin elevar el hombro.");
            case "BICEP_CURL" -> tr(lang,
                    " Execução: cotovelos fixos ao lado do corpo, flexione sem balançar a lombar e controle o retorno.",
                    " Execution: keep elbows steady at your sides, curl without swinging, and lower under control.",
                    " Ejecución: codos fijos a los lados, flexiona sin balancear y controla la vuelta.");
            case "TRICEP_EXT" -> tr(lang,
                    " Execução: mantenha os cotovelos firmes, estenda os braços contraindo o tríceps e retorne devagar.",
                    " Execution: keep elbows fixed, extend fully squeezing triceps, and return slowly.",
                    " Ejecución: mantén los codos firmes, extiende contrayendo tríceps y vuelve despacio.");
            case "CORE_PLANK" -> tr(lang,
                    " Execução: abdômen e glúteos contraídos, quadril alinhado e respiração contínua.",
                    " Execution: brace abs and glutes, keep hips aligned, and breathe steadily.",
                    " Ejecución: abdomen y glúteos firmes, cadera alineada y respiración continua.");
            case "CORE_FLEXION" -> tr(lang,
                    " Execução: contraia o abdômen aproximando costelas e quadril sem puxar o pescoço.",
                    " Execution: curl ribs toward hips using your abs without pulling on your neck.",
                    " Ejecución: contrae el abdomen acercando costillas y cadera sin tirar del cuello.");
            case "STRETCH_MOBILITY" -> tr(lang,
                    " Execução: movimento suave na sua amplitude confortável, respirando fundo sem dor aguda.",
                    " Execution: move smoothly within comfortable range, breathing deeply without sharp pain.",
                    " Ejecución: movimiento suave en tu rango cómodo, respirando profundo sin dolor agudo.");
            default -> "";
        };
        return cue + jointNote;
    }

    private String resolveMovementSubPattern(ClassifiedExercise c) {
        String name = c.exercise().getNameEn().toLowerCase(Locale.ROOT);
        String bp = c.exercise().getBodyPart().toLowerCase(Locale.ROOT);
        if (name.contains("stretch") || name.contains("circles") || name.contains("mobility") || name.contains("pose")) {
            return "STRETCH_MOBILITY";
        }
        if (name.contains("external rotation") || name.contains("internal rotation") || name.contains("rotator")) {
            return "EXTERNAL_ROTATION";
        }
        if (name.contains("abduct") || name.contains("clam") || name.contains("fire hydrant")) {
            return "HIP_ABDUCTION";
        }
        if (name.contains("adduct")) {
            return "HIP_ADDUCTION";
        }
        if (name.contains("leg press")) return "LEG_PRESS_PATTERN";
        if (name.contains("leg extension")) return "LEG_EXTENSION";
        if (name.contains("leg curl")) return "LEG_CURL";
        if (name.contains("lunge") || name.contains("split squat") || name.contains("step-up") || name.contains("step up")) return "LUNGE_UNILATERAL";
        if (name.contains("squat") || name.contains("hack")) return "SQUAT_PATTERN";
        if (name.contains("deadlift") || name.contains("good morning") || name.contains("back extension")) return "HIP_HINGE";
        if (name.contains("hip thrust") || name.contains("glute bridge") || name.contains("pelvic tilt")) return "GLUTE_BRIDGE";
        if (name.contains("calf") || "lower legs".equals(bp)) return "CALF_RAISE";
        if (name.contains("incline") && (name.contains("press") || name.contains("bench"))) return "INCLINE_PRESS";
        if (name.contains("decline") && (name.contains("press") || name.contains("bench"))) return "DECLINE_PRESS";
        if (name.contains("fly") || name.contains("crossover") || name.contains("pec deck")) {
            return (name.contains("rear") || name.contains("reverse") || "shoulders".equals(bp)) ? "REAR_DELT" : "CHEST_FLY";
        }
        if (name.contains("shoulder press") || name.contains("overhead press") || name.contains("military press") || name.contains("arnold press")) return "VERTICAL_PRESS";
        if (name.contains("bench press") || name.contains("chest press") || name.contains("push-up") || name.contains("dip")) return "HORIZONTAL_PRESS";
        if (name.contains("lateral raise")) return "LATERAL_RAISE";
        if (name.contains("face pull") || name.contains("rear delt") || name.contains("reverse fly")) return "REAR_DELT";
        if (name.contains("pulldown") || name.contains("pull-up") || name.contains("chin-up") || name.contains("pullover")) return "VERTICAL_PULL";
        if (name.contains("row")) return "HORIZONTAL_ROW";
        if (name.contains("tricep") || name.contains("pushdown") || name.contains("skull") || name.contains("kickback")) return "TRICEP_EXT";
        if (name.contains("curl")) return "BICEP_CURL";
        if (name.contains("plank") || name.contains("dead bug") || name.contains("pallof") || name.contains("bird dog") || name.contains("hollow")) return "CORE_PLANK";
        if ("waist".equals(bp)) return "CORE_FLEXION";
        return c.primaryGroup().name();
    }

    private BigDecimal estimateInitialTargetWeight(ClassifiedExercise c, BiometricProfileInput profile) {
        String eq = c.exercise().getEquipment().toLowerCase(Locale.ROOT);
        String sub = resolveMovementSubPattern(c);
        if (eq.equals("body weight") || eq.equals("assisted") || eq.equals("band")
                || eq.equals("resistance band") || eq.equals("roller")
                || eq.equals("stability ball") || eq.equals("bosu ball")
                || "CORE_PLANK".equals(sub) || "STRETCH_MOBILITY".equals(sub)) {
            return null;
        }
        double bw = profile.weightKg().doubleValue();
        boolean lowerBody = sub.equals("LEG_PRESS_PATTERN")
                || sub.equals("SQUAT_PATTERN")
                || sub.equals("HIP_HINGE")
                || sub.equals("GLUTE_BRIDGE")
                || sub.equals("HIP_ABDUCTION")
                || sub.equals("HIP_ADDUCTION")
                || sub.equals("LEG_EXTENSION")
                || sub.equals("LEG_CURL")
                || sub.equals("CALF_RAISE")
                || sub.equals("LUNGE_UNILATERAL");
        // Biological sex upper- vs lower-body relative strength ratios (sports science norms)
        double sexFactor = switch (profile.sex()) {
            case MALE -> 1.00;
            case FEMALE -> lowerBody ? 0.82 : 0.62;
            case OTHER, PREFER_NOT_TO_SAY -> 0.84;
        };
        double levelFactor = switch (profile.fitnessLevel()) {
            case BEGINNER -> 0.65;
            case INTERMEDIATE -> 1.0;
            case ADVANCED -> 1.3;
        };
        double ageFactor = profile.age() >= 60 ? 0.78 : (profile.age() >= 50 ? 0.88 : 1.0);
        Set<InjuryArea> profileInjuries = InjuryGuardrailEngine.parseFlags(profile.injuriesLimitations());
        double injuryFactor = InjuryGuardrailEngine.affectsJoint(c.exercise(), c.biomechanics(), profileInjuries) ? 0.80 : 1.00;

        double ratio = switch (sub) {
            case "LEG_PRESS_PATTERN" -> 1.35;
            case "SQUAT_PATTERN", "HIP_HINGE", "GLUTE_BRIDGE" -> 0.80;
            case "HORIZONTAL_PRESS", "INCLINE_PRESS", "DECLINE_PRESS" -> 0.62;
            case "VERTICAL_PULL", "HORIZONTAL_ROW" -> 0.58;
            case "LEG_EXTENSION", "LEG_CURL", "CALF_RAISE" -> 0.48;
            case "LUNGE_UNILATERAL" -> 0.36;
            case "VERTICAL_PRESS" -> 0.38;
            case "CHEST_FLY", "TRICEP_EXT", "CORE_FLEXION" -> 0.28;
            case "BICEP_CURL" -> 0.22;
            case "LATERAL_RAISE", "REAR_DELT" -> 0.13;
            default -> 0.30;
        };
        if ("dumbbell".equals(eq) || "kettlebell".equals(eq)) {
            ratio *= 0.45; // per-hand dumbbell/kettlebell load
        }
        double raw = bw * ratio * sexFactor * levelFactor * ageFactor * injuryFactor;
        double step = ("dumbbell".equals(eq) || raw < 20.0) ? 2.0 : 2.5;
        double rounded = Math.max(4.0, Math.round(raw / step) * step);
        return BigDecimal.valueOf(rounded).setScale(1, RoundingMode.HALF_UP);
    }

    private ClassifiedExercise selectExerciseForSlot(
            SlotSpec slot,
            BiometricProfileInput profile,
            ResolvedContext ctx,
            BigDecimal bmi,
            List<ClassifiedExercise> workingCatalog,
            List<ClassifiedExercise> fullCatalog,
            boolean isHomeDay,
            Set<UUID> usedInDay,
            Set<String> usedSubPatternsInDay,
            Map<UUID, Integer> weeklyUsageCount
    ) {
        for (MuscleGroup group : slot.candidateGroups()) {
            ClassifiedExercise match = pickBestInGroup(
                    group, slot.compoundSlot(), profile, ctx, bmi, workingCatalog, isHomeDay, usedInDay, usedSubPatternsInDay, weeklyUsageCount
            );
            if (match != null) {
                return match;
            }
        }
        ClassifiedExercise workingFallback = pickBestFallback(
                slot.compoundSlot(), profile, ctx, bmi, workingCatalog, isHomeDay, usedInDay, usedSubPatternsInDay, weeklyUsageCount
        );
        if (workingFallback != null) {
            return workingFallback;
        }
        return pickBestFallback(slot.compoundSlot(), profile, ctx, bmi, fullCatalog, isHomeDay, usedInDay, usedSubPatternsInDay, weeklyUsageCount);
    }

    private ClassifiedExercise pickBestInGroup(
            MuscleGroup group,
            boolean preferCompound,
            BiometricProfileInput profile,
            ResolvedContext ctx,
            BigDecimal bmi,
            List<ClassifiedExercise> catalog,
            boolean isHomeDay,
            Set<UUID> usedInDay,
            Set<String> usedSubPatternsInDay,
            Map<UUID, Integer> weeklyUsageCount
    ) {
        ClassifiedExercise best = null;
        int bestScore = Integer.MIN_VALUE;

        for (ClassifiedExercise candidate : catalog) {
            if (usedInDay.contains(candidate.exercise().getId())) {
                continue;
            }
            if (!candidate.matches(group)) {
                continue;
            }
            int score = scoreCandidate(candidate, preferCompound, profile, ctx, bmi, isHomeDay, usedSubPatternsInDay, weeklyUsageCount);
            if (score > bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        return best;
    }

    private ClassifiedExercise pickBestFallback(
            boolean preferCompound,
            BiometricProfileInput profile,
            ResolvedContext ctx,
            BigDecimal bmi,
            List<ClassifiedExercise> catalog,
            boolean isHomeDay,
            Set<UUID> usedInDay,
            Set<String> usedSubPatternsInDay,
            Map<UUID, Integer> weeklyUsageCount
    ) {
        ClassifiedExercise best = null;
        int bestScore = Integer.MIN_VALUE;

        for (ClassifiedExercise candidate : catalog) {
            if (usedInDay.contains(candidate.exercise().getId())) {
                continue;
            }
            if (candidate.primaryGroup() == MuscleGroup.CARDIO) {
                continue;
            }
            if ((!ctx.injuryFlags().isEmpty() || ctx.restrictedOverhead())
                    && conflictsWithInjuries(candidate, ctx.injuryFlags(), ctx.restrictedOverhead())) {
                continue;
            }
            int score = scoreCandidate(candidate, preferCompound, profile, ctx, bmi, isHomeDay, usedSubPatternsInDay, weeklyUsageCount);
            if (score > bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        return best;
    }

    private int scoreCandidate(
            ClassifiedExercise candidate,
            boolean preferCompound,
            BiometricProfileInput profile,
            ResolvedContext ctx,
            BigDecimal bmi,
            boolean isHomeDay,
            Set<String> usedSubPatternsInDay,
            Map<UUID, Integer> weeklyUsageCount
    ) {
        int score = 0;
        BiomechanicsProfile bio = candidate.biomechanics();

        // Strong diversity penalty so the engine NEVER picks redundant exercises (e.g. 2 Leg Presses or 2 Flat Benches) on the same day!
        if (usedSubPatternsInDay.contains(resolveMovementSubPattern(candidate))) {
            score -= 145;
        }

        if (candidate.compound() == preferCompound) {
            score += 40;
        } else {
            score -= 15;
        }

        // Strongly prefer real verified GIFs over fallback SVGs
        if (candidate.exercise().hasRealMediaUploaded()) {
            score += 25;
        }

        int weeklyUses = weeklyUsageCount.getOrDefault(candidate.exercise().getId(), 0);
        int repeatPenalty = ctx.highVarietyRequested() ? 110 : (ctx.minimalistMastery() ? 25 : 60);
        score -= weeklyUses * repeatPenalty;

        boolean favorGuidedOrLowImpact = profile.fitnessLevel() == FitnessLevel.BEGINNER
                || profile.age() >= 60
                || bmi.compareTo(VERY_HIGH_BMI_THRESHOLD) >= 0
                || ctx.favorMachinesFromQuestionnaire();

        String equipment = candidate.exercise().getEquipment();
        String nameEn = candidate.exercise().getNameEn().toLowerCase(Locale.ROOT);

        if (favorGuidedOrLowImpact) {
            if (equipment.contains("machine") || equipment.equals("cable")) {
                score += 35;
            } else if (equipment.equals("dumbbell")) {
                score += 25;
            } else if (equipment.equals("body weight")) {
                score += candidate.highDemandBodyweight() ? -25 : 20;
            } else if (equipment.contains("barbell")) {
                score -= candidate.heavyAxialBarbell() ? 35 : 10;
            }
        } else if (profile.fitnessLevel() == FitnessLevel.ADVANCED || ctx.favorFreeWeightsFromQuestionnaire()) {
            if (preferCompound && (equipment.equals("barbell") || equipment.equals("dumbbell") || equipment.equals("body weight"))) {
                score += 25;
            } else if (!preferCompound && (equipment.equals("cable") || equipment.equals("dumbbell")
                    || equipment.contains("machine") || equipment.equals("ez barbell"))) {
                score += 20;
            }
        } else {
            if (preferCompound && (equipment.equals("barbell") || equipment.equals("dumbbell")
                    || equipment.contains("machine") || equipment.equals("cable"))) {
                score += 18;
            } else if (!preferCompound && (equipment.equals("cable") || equipment.equals("dumbbell")
                    || equipment.contains("machine") || equipment.equals("ez barbell"))) {
                score += 18;
            }
        }

        // --- V3 Deep Biomechanical Scoring ---
        // 1. Anthropometry & Lever Arms
        if ("LONG_FEMURS".equals(ctx.leverArms()) || ctx.limitedAnkle()) {
            if (bio.axialFatigue() == 3 && (nameEn.contains("full squat") || nameEn.contains("back squat")
                    || (equipment.contains("barbell") && nameEn.contains("squat") && !nameEn.contains("front squat")))) {
                score -= 90;
            }
            if (nameEn.contains("leg press") || nameEn.contains("hack squat") || nameEn.contains("front squat")
                    || nameEn.contains("goblet") || bio.movementPattern() == MovementPattern.UNILATERAL_LEG) {
                score += 55;
            }
        } else if ("LONG_ARMS".equals(ctx.leverArms())) {
            if (bio.movementPattern() == MovementPattern.HORIZONTAL_PUSH && equipment.equals("barbell")) {
                score -= 20;
            }
            if ((bio.movementPattern() == MovementPattern.HORIZONTAL_PUSH || bio.movementPattern() == MovementPattern.INCLINE_PUSH)
                    && (equipment.equals("dumbbell") || equipment.contains("machine"))) {
                score += 30;
            }
        } else if ("LONG_TORSO_SHORT_LIMBS".equals(ctx.leverArms()) && !ctx.lowAxialPreference()) {
            if (equipment.contains("barbell") && candidate.compound()) {
                score += 22;
            }
        }

        // 2. Axial Tolerance & SFR (Stimulus-to-Fatigue Ratio)
        if (ctx.lowAxialPreference()) {
            if (bio.axialFatigue() == 3) {
                score -= 75;
            } else if (bio.axialFatigue() == 1) {
                score += 35 + (bio.sfrScore() * 6);
            }
        } else if (ctx.highAxialPreference() && candidate.compound()) {
            if (bio.axialFatigue() >= 2 && equipment.contains("barbell")) {
                score += 20;
            }
        } else {
            score += bio.sfrScore() * 2;
        }

        // 3. Stretch-Mediated Hypertrophy vs Peak Contraction
        if (ctx.stretchBiasedPreference()) {
            if (bio.stretchBiased()) {
                score += 55;
            }
        } else if (ctx.peakContractionPreference()) {
            if (equipment.equals("cable") || equipment.contains("machine")) {
                score += 25;
            }
        }

        // 4. Unilateral vs Bilateral Preference (q_unilateral_pref)
        if (ctx.mandatoryUnilateral()) {
            if (bio.unilateral()) {
                score += 52;
            }
        } else if ("MOSTLY_BILATERAL".equalsIgnoreCase(profile.questionnaireAnswers().get("q_unilateral_pref"))) {
            if (bio.unilateral()) {
                score -= 32;
            } else {
                score += 24;
            }
        }

        // 4b. Pressing & Squatting & Hip Comfort (q_press_comfort, q_mobility_hips, q_exercise_variety)
        String pressComfortAns = upper(profile.questionnaireAnswers().get("q_press_comfort"));
        if ("FULL_BARBELL_COMFORT".equals(pressComfortAns)
                && equipment.contains("barbell")
                && (bio.movementPattern() == MovementPattern.HORIZONTAL_PUSH
                    || bio.movementPattern() == MovementPattern.INCLINE_PUSH
                    || bio.movementPattern() == MovementPattern.VERTICAL_PUSH)) {
            score += 36;
        } else if ("PREFER_DUMBBELLS_MACHINES".equals(pressComfortAns)
                && (bio.movementPattern() == MovementPattern.HORIZONTAL_PUSH
                    || bio.movementPattern() == MovementPattern.INCLINE_PUSH
                    || bio.movementPattern() == MovementPattern.VERTICAL_PUSH)) {
            if (equipment.equals("dumbbell") || equipment.contains("machine") || equipment.equals("cable")) {
                score += 38;
            } else if (equipment.contains("barbell")) {
                score -= 35;
            }
        }

        if ("RESTRICTED".equalsIgnoreCase(profile.questionnaireAnswers().get("q_mobility_hips"))) {
            if (nameEn.contains("full squat") || nameEn.contains("deep") || nameEn.contains("bulgarian")) {
                score -= 45;
            }
            if (bio.movementPattern() == MovementPattern.GLUTE_BRIDGE || nameEn.contains("leg press") || equipment.contains("machine")) {
                score += 35;
            }
        }

        String varietyPref = upper(profile.questionnaireAnswers().get("q_exercise_variety"));
        if ("FREE_DUMBBELLS".equals(varietyPref)) {
            if (equipment.equals("dumbbell")) score += 35;
            else if (equipment.contains("barbell")) score += 20;
            else if (equipment.contains("machine")) score -= 22;
        } else if ("GUIDED_MACHINES".equals(varietyPref)) {
            if (equipment.contains("machine") || equipment.equals("cable")) score += 32;
            else if (equipment.contains("barbell")) score -= 25;
        }

        // 5. Specialized Lag Points & Regional Biases
        if (ctx.upperChestLag() && bio.movementPattern() == MovementPattern.INCLINE_PUSH) {
            score += 45;
        }
        if (ctx.pressTricepsTakeover() && (nameEn.contains("fly") || (bio.movementPattern() == MovementPattern.HORIZONTAL_PUSH && (equipment.equals("dumbbell") || equipment.contains("machine"))))) {
            score += 30;
        }
        if ("LAT_WIDTH".equals(ctx.backEmphasis()) && bio.movementPattern() == MovementPattern.VERTICAL_PULL) {
            score += 30;
        } else if ("MID_BACK_THICKNESS".equals(ctx.backEmphasis()) && bio.movementPattern() == MovementPattern.HORIZONTAL_PULL) {
            score += 30;
        }
        if ("LATERAL_3D".equals(ctx.deltEmphasis()) && bio.movementPattern() == MovementPattern.LATERAL_DELT) {
            score += 35;
        } else if ("REAR_POSTURE".equals(ctx.deltEmphasis()) && bio.movementPattern() == MovementPattern.REAR_DELT) {
            score += 40;
        }
        if ("GLUTES_FOCUS".equals(ctx.posteriorEmphasis()) && bio.movementPattern() == MovementPattern.GLUTE_BRIDGE) {
            score += 40;
        } else if ("HAMSTRINGS_FOCUS".equals(ctx.posteriorEmphasis()) && bio.movementPattern() == MovementPattern.HIP_HINGE) {
            score += 35;
        }
        if (ctx.prehabCuff() && (nameEn.contains("external rotation") || nameEn.contains("rear delt")
                || nameEn.contains("reverse fly") || nameEn.contains("scapula push"))) {
            score += 48;
        }
        if (ctx.gluteMediusValgus() && (nameEn.contains("abduction") || nameEn.contains("glute bridge") || nameEn.contains("hip thrust"))) {
            score += 52;
        }
        if (ctx.hypertensionCaution() && (candidate.heavyAxialBarbell() || candidate.highDemandBodyweight())) {
            score -= 65;
        }
        if (isHomeDay && !profile.homeEquipment().isEmpty()) {
            score += EquipmentCatalog.homeEquipmentUtilizationBonus(candidate.exercise(), profile.homeEquipment());
        }
        if ("ANTI_EXTENSION".equals(ctx.coreBias()) && bio.movementPattern() == MovementPattern.CORE_ANTI_EXT) {
            score += 40;
        } else if ("SPINAL_FLEXION".equals(ctx.coreBias()) && bio.movementPattern() == MovementPattern.CORE_FLEXION) {
            score += 40;
        }
        if ("QUADS".equals(ctx.weakPointLower()) && bio.movementPattern() == MovementPattern.KNEE_DOMINANT) {
            score += 35;
        }
        if ("ARMS".equals(ctx.weakPointUpper()) && (candidate.primaryGroup() == MuscleGroup.BICEPS || candidate.primaryGroup() == MuscleGroup.TRICEPS)) {
            score += 25;
        }
        if ("CALVES".equals(ctx.weakPointLower()) && candidate.primaryGroup() == MuscleGroup.CALVES) {
            score += 30;
        }

        if (profile.age() >= 55 && candidate.heavyAxialBarbell()) {
            score -= 18;
        }

        if (ctx.equipmentAccess() != EquipmentAccess.FULL_GYM
                && matchesEquipmentAccess(equipment, ctx.equipmentAccess())) {
            score += 45;
        }

        if (!ctx.injuryFlags().isEmpty() || ctx.restrictedOverhead()) {
            if (conflictsWithInjuries(candidate, ctx.injuryFlags(), ctx.restrictedOverhead())) {
                score -= 500;
            } else {
                score += InjuryGuardrailEngine.jointFriendlyBonus(candidate.exercise(), bio, ctx.injuryFlags());
            }
        }

        if (nameEn.contains("burpee") || nameEn.contains("jumping jack")) {
            score -= 20;
        }

        // Clinical Exercise Medicine & Human Kinesiology Brain scoring (every exercise evaluated!)
        score += SportsMedicineKnowledgeEngine.scoreMedicalSuitability(
                candidate.exercise(),
                bio,
                ctx.medicalProfile()
        );
        score += HumanKinesiologyAndExerciseBrain.scoreForGoalAndStimulus(
                candidate.kinesiology(),
                ctx.goal(),
                ctx.stretchBiasedPreference(),
                false
        );

        // Sport-specific S&C exercise carryover for Brazil's top 12 sports
        if (!ctx.practicedSports().isEmpty()) {
            score += SportsPerformanceCatalog.scoreExerciseForSports(
                    candidate.exercise(),
                    ctx.practicedSports(),
                    ctx.sportFocus()
            );
            if (ctx.sportLowerConcurrentGuard() && candidate.heavyAxialBarbell()) {
                score -= 10;
            }
        }

        // --- V4 Staple Exercise Quality Tier Scoring (Tier 1 Gold Standards >> Tier 2 Proven >> Tier 3 Obscure) ---
        score += scoreExerciseQualityTier(nameEn, equipment, ctx);

        return score;
    }

    private int scoreExerciseQualityTier(String nameEn, String equipment, ResolvedContext ctx) {
        int tierScore = 0;
        String cleanName = nameEn.replaceAll("\\s+", " ").trim();

        // Tier 1 Gold-Standard Gym Staples
        if (TIER_1_STAPLES.contains(cleanName)) {
            tierScore += 85;
        } else {
            // Tier 2 Proven clean core gym patterns (short, clear, practical)
            boolean provenPattern = (cleanName.contains("bench press")
                    || cleanName.contains("incline press")
                    || cleanName.contains("chest press")
                    || cleanName.contains("lat pulldown")
                    || cleanName.contains("seated row")
                    || cleanName.contains("bent over row")
                    || cleanName.contains("leg press")
                    || cleanName.contains("leg curl")
                    || cleanName.contains("leg extension")
                    || cleanName.contains("romanian deadlift")
                    || cleanName.contains("hip thrust")
                    || cleanName.contains("bulgarian split squat")
                    || cleanName.contains("shoulder press")
                    || cleanName.contains("overhead press")
                    || cleanName.contains("lateral raise")
                    || cleanName.contains("face pull")
                    || cleanName.contains("hammer curl")
                    || cleanName.contains("preacher curl")
                    || cleanName.contains("incline curl")
                    || cleanName.contains("triceps pushdown")
                    || cleanName.contains("calf raise"));
            if (provenPattern) {
                tierScore += 35;
            }
        }

        // Heavily penalize niche, gimmicky, or awkward exercises when cleaner staples exist
        for (String badKeyword : NICHE_PENALTY_KEYWORDS) {
            if (cleanName.contains(badKeyword)) {
                tierScore -= 160;
                break;
            }
        }
        if (cleanName.contains("inverted") && !cleanName.contains("inverted row")) {
            tierScore -= 90;
        }
        if (cleanName.contains("behind neck") || cleanName.contains("behind the neck")) {
            tierScore -= 85;
        }
        if (ctx.equipmentAccess() == EquipmentAccess.FULL_GYM
                && ("band".equals(equipment) || "resistance band".equals(equipment)
                || "bosu ball".equals(equipment) || "stability ball".equals(equipment)
                || "medicine ball".equals(equipment) || "roller".equals(equipment))) {
            tierScore -= 75;
        }
        if (cleanName.contains("(male)") || cleanName.contains("(female)")
                || cleanName.contains("pov)") || cleanName.contains("v. 2") || cleanName.contains("version 2")) {
            tierScore -= 25;
        }
        int wordCount = cleanName.split(" ").length;
        if (wordCount > 5) {
            tierScore -= (wordCount - 5) * 15;
        }

        return tierScore;
    }

    private static final java.util.concurrent.ConcurrentHashMap<UUID, ClassifiedExercise> CLASSIFIED_CACHE =
            new java.util.concurrent.ConcurrentHashMap<>(1536);

    public static int clearCache() {
        int size = CLASSIFIED_CACHE.size();
        CLASSIFIED_CACHE.clear();
        return size;
    }

    private ClassifiedExercise classifyExercise(Exercise exercise) {
        UUID id = exercise.getId();
        if (id != null) {
            ClassifiedExercise cached = CLASSIFIED_CACHE.get(id);
            if (cached != null && cached.exercise().getNameEn().equals(exercise.getNameEn())) {
                return cached;
            }
        }
        BiomechanicsProfile bio = ExerciseBiomechanicsClassifier.classify(exercise);
        KinesiologyProfile kin = HumanKinesiologyAndExerciseBrain.analyze(exercise, bio);
        String bodyPart = exercise.getBodyPart();
        String target = exercise.getTargetMuscle();
        String nameEn = exercise.getNameEn().toLowerCase(Locale.ROOT);
        MuscleGroup primary = resolvePrimaryGroup(bodyPart, target, nameEn);
        ClassifiedExercise result = new ClassifiedExercise(exercise, primary, bio, kin);
        if (id != null && CLASSIFIED_CACHE.size() < 1536) {
            CLASSIFIED_CACHE.put(id, result);
        }
        return result;
    }

    private MuscleGroup resolvePrimaryGroup(String bodyPart, String target, String nameEn) {
        if (nameEn.contains("snatch") || nameEn.contains("clean and jerk") || nameEn.contains("power clean")
                || nameEn.contains("burpee") || nameEn.contains("jumping jack")) {
            return MuscleGroup.CARDIO;
        }
        if (bodyPart.equals("chest") || target.equals("pectorals")) {
            return MuscleGroup.CHEST;
        }
        if (bodyPart.equals("back")) {
            if (nameEn.contains("deadlift") || nameEn.contains("good morning")) {
                return MuscleGroup.HAMSTRINGS_GLUTES;
            }
            if (nameEn.contains("face pull") || nameEn.contains("rear delt")) {
                return MuscleGroup.SHOULDERS_ISOLATION;
            }
            if (nameEn.contains("pulldown") || nameEn.contains("pull-up") || nameEn.contains("pull up")
                    || nameEn.contains("chin-up") || nameEn.contains("chin up") || nameEn.contains("pullover")) {
                return MuscleGroup.BACK_VERTICAL;
            }
            return MuscleGroup.BACK_HORIZONTAL;
        }
        if (bodyPart.equals("upper legs")) {
            if (nameEn.contains("leg curl") || nameEn.contains("romanian") || nameEn.contains("stiff")
                    || nameEn.contains("deadlift") || nameEn.contains("hip thrust")
                    || nameEn.contains("glute bridge") || nameEn.contains("glute kickback")) {
                return MuscleGroup.HAMSTRINGS_GLUTES;
            }
            if (target.equals("quads") || nameEn.contains("squat") || nameEn.contains("leg press")
                    || nameEn.contains("leg extension") || nameEn.contains("lunge") || nameEn.contains("step-up")) {
                return MuscleGroup.QUADS;
            }
            return MuscleGroup.HAMSTRINGS_GLUTES;
        }
        if (bodyPart.equals("shoulders") || target.equals("delts")) {
            if (nameEn.contains("press")) {
                return MuscleGroup.SHOULDERS_PRESS;
            }
            return MuscleGroup.SHOULDERS_ISOLATION;
        }
        if (bodyPart.equals("upper arms")) {
            if (nameEn.contains("tricep") || nameEn.contains("pushdown") || nameEn.contains("skull")
                    || nameEn.contains("kickback") || nameEn.contains("dip") || nameEn.contains("french")) {
                return MuscleGroup.TRICEPS;
            }
            if (target.equals("biceps") || nameEn.contains("curl")) {
                return MuscleGroup.BICEPS;
            }
            return MuscleGroup.TRICEPS;
        }
        if (bodyPart.equals("lower legs") || target.equals("calves")) {
            return MuscleGroup.CALVES;
        }
        if (bodyPart.equals("waist") || target.equals("abs")) {
            return MuscleGroup.CORE;
        }
        if (bodyPart.equals("lower arms") || target.equals("forearms")) {
            return MuscleGroup.FOREARMS;
        }
        return MuscleGroup.CARDIO;
    }

    // -------------------------------------------------------------------------
    // Localized Blueprints (PT-BR, EN, ES)
    // -------------------------------------------------------------------------
    private List<DayBlueprint> buildWeekBlueprints(
            SplitType splitType,
            int daysPerWeek,
            List<MuscleGroup> priorityMuscles,
            AppLanguage lang
    ) {
        return switch (splitType) {
            case FULL_BODY -> buildFullBodyBlueprints(daysPerWeek, lang);
            case AB -> buildAbBlueprints(daysPerWeek, lang);
            case UPPER_LOWER -> buildUpperLowerBlueprints(lang);
            case ABC, THREE_DAYS -> buildAbcBlueprints(daysPerWeek, lang);
            case ABCD -> buildAbcdBlueprints(lang);
            case ABCDE -> buildAbcdeBlueprints(lang);
            case FIVE_DAYS, PPLUL -> buildFiveDaysPplUpperLowerBlueprints(lang);
            case PUSH_PULL_LEGS -> buildPplBlueprints(daysPerWeek, lang);
            case ARNOLD_SPLIT -> buildArnoldSplitBlueprints(daysPerWeek, lang);
            case TORSO_LIMBS -> buildTorsoLimbsBlueprints(lang);
            case ANTERIOR_POSTERIOR -> buildAnteriorPosteriorBlueprints(lang);
            case HLM -> buildHlmBlueprints(lang);
            case SPECIALIZATION -> buildSpecializationBlueprints(daysPerWeek, priorityMuscles, lang);
            case CUSTOM -> buildCustomBlueprints(daysPerWeek, lang);
        };
    }

    private List<DayBlueprint> buildFullBodyBlueprints(int daysPerWeek, AppLanguage l) {
        int[] trainingDays = switch (daysPerWeek) {
            case 1 -> new int[]{1};
            case 2 -> new int[]{1, 4};
            default -> new int[]{1, 3, 5};
        };

        List<List<SlotSpec>> templates = List.of(
                List.of(
                        SlotSpec.primaryCompound(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                        SlotSpec.compound(MuscleGroup.CHEST),
                        SlotSpec.compound(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY),
                        SlotSpec.compound(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                        SlotSpec.restPauseAccessory(MuscleGroup.SHOULDERS_ISOLATION, MuscleGroup.SHOULDERS_ANY),
                        SlotSpec.accessory(MuscleGroup.CORE),
                        SlotSpec.accessory(MuscleGroup.TRICEPS, MuscleGroup.BICEPS)
                ),
                List.of(
                        SlotSpec.primaryCompound(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                        SlotSpec.compound(MuscleGroup.BACK_VERTICAL, MuscleGroup.BACK_ANY),
                        SlotSpec.compound(MuscleGroup.CHEST),
                        SlotSpec.compound(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                        SlotSpec.restPauseAccessory(MuscleGroup.BICEPS, MuscleGroup.TRICEPS),
                        SlotSpec.accessory(MuscleGroup.SHOULDERS_PRESS, MuscleGroup.SHOULDERS_ANY),
                        SlotSpec.accessory(MuscleGroup.CORE)
                ),
                List.of(
                        SlotSpec.primaryCompound(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                        SlotSpec.compound(MuscleGroup.SHOULDERS_PRESS, MuscleGroup.SHOULDERS_ANY),
                        SlotSpec.compound(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY),
                        SlotSpec.compound(MuscleGroup.CHEST),
                        SlotSpec.compound(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                        SlotSpec.restPauseAccessory(MuscleGroup.TRICEPS, MuscleGroup.BICEPS),
                        SlotSpec.accessory(MuscleGroup.CALVES, MuscleGroup.CORE)
                )
        );

        List<DayBlueprint> result = new ArrayList<>();
        for (int i = 0; i < trainingDays.length; i++) {
            char label = (char) ('A' + i);
            result.add(new DayBlueprint(
                    trainingDays[i],
                    tr(l, "Full Body " + label, "Full Body " + label, "Cuerpo Completo " + label),
                    tr(l,
                            "Sessão de corpo inteiro equilibrada entre membros inferiores, empurrar, puxar e core.",
                            "Balanced full-body session covering lower body, push, pull, and core.",
                            "Sesión de cuerpo completo equilibrada entre tren inferior, empuje, tirón y core."),
                    templates.get(i % templates.size()),
                    IntensityTag.STANDARD,
                    false
            ));
        }
        return result;
    }

    private List<DayBlueprint> buildAbBlueprints(int daysPerWeek, AppLanguage l) {
        List<DayBlueprint> upperLower = buildUpperLowerBlueprints(l);
        if (daysPerWeek <= 2) {
            return List.of(
                    new DayBlueprint(1, tr(l, "Treino A — Superiores", "Workout A — Upper Body", "Entreno A — Tren Superior"),
                            upperLower.get(0).notes(), upperLower.get(0).slots(), IntensityTag.STANDARD, false),
                    new DayBlueprint(4, tr(l, "Treino B — Inferiores e Core", "Workout B — Lower Body & Core", "Entreno B — Tren Inferior y Core"),
                            upperLower.get(1).notes(), upperLower.get(1).slots(), IntensityTag.STANDARD, false)
            );
        }
        return List.of(
                new DayBlueprint(1, tr(l, "Treino A1 — Superiores", "Workout A1 — Upper Body", "Entreno A1 — Tren Superior"),
                        upperLower.get(0).notes(), upperLower.get(0).slots(), IntensityTag.STANDARD, false),
                new DayBlueprint(2, tr(l, "Treino B1 — Inferiores", "Workout B1 — Lower Body", "Entreno B1 — Tren Inferior"),
                        upperLower.get(1).notes(), upperLower.get(1).slots(), IntensityTag.STANDARD, false),
                new DayBlueprint(4, tr(l, "Treino A2 — Superiores", "Workout A2 — Upper Body", "Entreno A2 — Tren Superior"),
                        upperLower.get(2).notes(), upperLower.get(2).slots(), IntensityTag.STANDARD, false),
                new DayBlueprint(5, tr(l, "Treino B2 — Inferiores", "Workout B2 — Lower Body", "Entreno B2 — Tren Inferior"),
                        upperLower.get(3).notes(), upperLower.get(3).slots(), IntensityTag.STANDARD, false)
        );
    }

    private List<DayBlueprint> buildUpperLowerBlueprints(AppLanguage l) {
        return List.of(
                new DayBlueprint(
                        1,
                        tr(l, "Upper A — Força e Base", "Upper A — Strength & Base", "Superior A — Fuerza y Base"),
                        tr(l, "Ênfase em compostos de empurrar e puxar para membros superiores.",
                                "Focus on multi-joint pushing and pulling patterns for the upper body.",
                                "Énfasis en compuestos de empuje y tirón para el tren superior."),
                        List.of(
                                SlotSpec.primaryCompound(MuscleGroup.CHEST),
                                SlotSpec.compound(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY),
                                SlotSpec.compound(MuscleGroup.SHOULDERS_PRESS, MuscleGroup.SHOULDERS_ANY),
                                SlotSpec.compound(MuscleGroup.BACK_VERTICAL, MuscleGroup.BACK_ANY),
                                SlotSpec.restPauseAccessory(MuscleGroup.SHOULDERS_ISOLATION, MuscleGroup.SHOULDERS_ANY),
                                SlotSpec.accessory(MuscleGroup.TRICEPS),
                                SlotSpec.accessory(MuscleGroup.BICEPS)
                        ),
                        IntensityTag.STANDARD,
                        false
                ),
                new DayBlueprint(
                        2,
                        tr(l, "Lower A — Quadríceps e Core", "Lower A — Quads & Core", "Inferior A — Cuádriceps y Core"),
                        tr(l, "Ênfase em padrão de agachamento, posteriores de coxa e estabilização de core.",
                                "Knee-dominant focus paired with hamstring work and core stabilization.",
                                "Énfasis en patrón de sentadilla, isquiotibiales y estabilidad de core."),
                        List.of(
                                SlotSpec.primaryCompound(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                                SlotSpec.compound(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                                SlotSpec.compound(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                                SlotSpec.restPauseAccessory(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                                SlotSpec.accessory(MuscleGroup.CALVES),
                                SlotSpec.accessory(MuscleGroup.CORE),
                                SlotSpec.accessory(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY)
                        ),
                        IntensityTag.STANDARD,
                        false
                ),
                new DayBlueprint(
                        4,
                        tr(l, "Upper B — Volume e Detalhes", "Upper B — Volume & Angles", "Superior B — Volumen y Ángulos"),
                        tr(l, "Variação de ângulos para dorsais, peitoral, deltoides e braços.",
                                "Varied angles for lats, chest, deltoids, and arms.",
                                "Variación de ángulos para dorsales, pectoral, deltoides y brazos."),
                        List.of(
                                SlotSpec.primaryCompound(MuscleGroup.BACK_VERTICAL, MuscleGroup.BACK_ANY),
                                SlotSpec.compound(MuscleGroup.CHEST),
                                SlotSpec.compound(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY),
                                SlotSpec.restPauseAccessory(MuscleGroup.SHOULDERS_ISOLATION, MuscleGroup.SHOULDERS_ANY),
                                SlotSpec.accessory(MuscleGroup.BICEPS),
                                SlotSpec.accessory(MuscleGroup.TRICEPS),
                                SlotSpec.accessory(MuscleGroup.CHEST, MuscleGroup.SHOULDERS_ANY)
                        ),
                        IntensityTag.STANDARD,
                        false
                ),
                new DayBlueprint(
                        5,
                        tr(l, "Lower B — Posteriores e Glúteos", "Lower B — Posterior Chain & Glutes", "Inferior B — Posteriores y Glúteos"),
                        tr(l, "Ênfase em cadeia posterior, glúteos, quadríceps unilateral e panturrilhas.",
                                "Posterior-chain focus with glutes, unilateral quads, and calves.",
                                "Énfasis en cadena posterior, glúteos, cuádriceps unilateral y pantorrillas."),
                        List.of(
                                SlotSpec.primaryCompound(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                                SlotSpec.compound(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                                SlotSpec.compound(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                                SlotSpec.restPauseAccessory(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                                SlotSpec.accessory(MuscleGroup.CALVES),
                                SlotSpec.accessory(MuscleGroup.CORE),
                                SlotSpec.accessory(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY)
                        ),
                        IntensityTag.STANDARD,
                        false
                )
        );
    }

    private List<DayBlueprint> buildAbcBlueprints(int daysPerWeek, AppLanguage l) {
        List<SlotSpec> chestTriceps = List.of(
                SlotSpec.primaryCompound(MuscleGroup.CHEST),
                SlotSpec.compound(MuscleGroup.CHEST),
                SlotSpec.accessory(MuscleGroup.CHEST),
                SlotSpec.restPauseAccessory(MuscleGroup.TRICEPS),
                SlotSpec.accessory(MuscleGroup.TRICEPS),
                SlotSpec.accessory(MuscleGroup.CORE)
        );
        List<SlotSpec> backBiceps = List.of(
                SlotSpec.primaryCompound(MuscleGroup.BACK_VERTICAL, MuscleGroup.BACK_ANY),
                SlotSpec.compound(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY),
                SlotSpec.compound(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY),
                SlotSpec.restPauseAccessory(MuscleGroup.BICEPS),
                SlotSpec.accessory(MuscleGroup.BICEPS),
                SlotSpec.accessory(MuscleGroup.FOREARMS, MuscleGroup.CORE)
        );
        List<SlotSpec> legsShoulders = List.of(
                SlotSpec.primaryCompound(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                SlotSpec.compound(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                SlotSpec.compound(MuscleGroup.SHOULDERS_PRESS, MuscleGroup.SHOULDERS_ANY),
                SlotSpec.restPauseAccessory(MuscleGroup.SHOULDERS_ISOLATION, MuscleGroup.SHOULDERS_ANY),
                SlotSpec.accessory(MuscleGroup.CALVES),
                SlotSpec.accessory(MuscleGroup.CORE)
        );
        if (daysPerWeek <= 3) {
            return List.of(
                    new DayBlueprint(1, tr(l, "Treino A — Peito e Tríceps", "Workout A — Chest & Triceps", "Entreno A — Pecho y Tríceps"),
                            tr(l, "Sessão focada em peitoral e tríceps.", "Dedicated chest and triceps session.", "Sesión enfocada en pecho y tríceps."),
                            chestTriceps, IntensityTag.STANDARD, false),
                    new DayBlueprint(3, tr(l, "Treino B — Costas e Bíceps", "Workout B — Back & Biceps", "Entreno B — Espalda y Bíceps"),
                            tr(l, "Sessão focada em dorsais, remadas e bíceps.", "Dedicated lats, rows, and biceps session.", "Sesión enfocada en dorsales, remos y bíceps."),
                            backBiceps, IntensityTag.STANDARD, false),
                    new DayBlueprint(5, tr(l, "Treino C — Pernas e Ombros", "Workout C — Legs & Shoulders", "Entreno C — Piernas y Hombros"),
                            tr(l, "Sessão completa de inferiores e deltoides.", "Complete lower-body and deltoid session.", "Sesión completa de tren inferior y deltoides."),
                            legsShoulders, IntensityTag.STANDARD, false)
            );
        }
        return List.of(
                new DayBlueprint(1, tr(l, "Treino A1 — Peito e Tríceps", "Workout A1 — Chest & Triceps", "Entreno A1 — Pecho y Tríceps"),
                        tr(l, "Bloco 1 de peitoral e tríceps.", "Block 1 chest and triceps.", "Bloque 1 de pecho y tríceps."), chestTriceps, IntensityTag.STANDARD, false),
                new DayBlueprint(2, tr(l, "Treino B1 — Costas e Bíceps", "Workout B1 — Back & Biceps", "Entreno B1 — Espalda y Bíceps"),
                        tr(l, "Bloco 1 de costas e bíceps.", "Block 1 back and biceps.", "Bloque 1 de espalda y bíceps."), backBiceps, IntensityTag.STANDARD, false),
                new DayBlueprint(3, tr(l, "Treino C1 — Pernas e Ombros", "Workout C1 — Legs & Shoulders", "Entreno C1 — Piernas y Hombros"),
                        tr(l, "Bloco 1 de pernas e ombros.", "Block 1 legs and shoulders.", "Bloque 1 de piernas y hombros."), legsShoulders, IntensityTag.STANDARD, false),
                new DayBlueprint(4, tr(l, "Treino A2 — Peito e Tríceps", "Workout A2 — Chest & Triceps", "Entreno A2 — Pecho y Tríceps"),
                        tr(l, "Bloco 2 variando ângulos de peito e tríceps.", "Block 2 with varied chest and triceps angles.", "Bloque 2 variando ángulos de pecho y tríceps."), chestTriceps, IntensityTag.STANDARD, false),
                new DayBlueprint(5, tr(l, "Treino B2 — Costas e Bíceps", "Workout B2 — Back & Biceps", "Entreno B2 — Espalda y Bíceps"),
                        tr(l, "Bloco 2 variando pegadas de costas e bíceps.", "Block 2 with varied back and biceps grips.", "Bloque 2 variando agarres de espalda y bíceps."), backBiceps, IntensityTag.STANDARD, false),
                new DayBlueprint(6, tr(l, "Treino C2 — Pernas e Ombros", "Workout C2 — Legs & Shoulders", "Entreno C2 — Piernas y Hombros"),
                        tr(l, "Bloco 2 de pernas, glúteos e deltoides.", "Block 2 legs, glutes, and deltoids.", "Bloque 2 de piernas, glúteos y deltoides."), legsShoulders, IntensityTag.STANDARD, false)
        );
    }

    private List<DayBlueprint> buildAbcdBlueprints(AppLanguage l) {
        return List.of(
                new DayBlueprint(1, tr(l, "Treino A — Peito e Tríceps", "Day A — Chest & Triceps", "Día A — Pecho y Tríceps"),
                        tr(l, "Foco em empurrar horizontal e extensão de tríceps.", "Horizontal pressing and triceps extensions.", "Enfoque en empuje horizontal y extensión de tríceps."),
                        pushSlots(), IntensityTag.STANDARD, false),
                new DayBlueprint(2, tr(l, "Treino B — Costas e Bíceps", "Day B — Back & Biceps", "Día B — Espalda y Bíceps"),
                        tr(l, "Foco em puxadas, remadas e flexores de cotovelo.", "Pulldowns, rows, and elbow flexors.", "Enfoque en jalones, remos y flexores de codo."),
                        pullSlots(), IntensityTag.STANDARD, false),
                new DayBlueprint(4, tr(l, "Treino C — Pernas Completo", "Day C — Full Legs", "Día C — Piernas Completo"),
                        tr(l, "Quadríceps, posteriores, glúteos e panturrilhas.", "Quads, hamstrings, glutes, and calves.", "Cuádriceps, isquiotibiales, glúteos y pantorrillas."),
                        legsSlots(), IntensityTag.STANDARD, false),
                new DayBlueprint(5, tr(l, "Treino D — Ombros, Trapézio e Core", "Day D — Shoulders, Traps & Core", "Día D — Hombros, Trapecio y Core"),
                        tr(l, "Deltoides completos, estabilidade escapular e core.", "Complete deltoids, scapular stability, and core.", "Deltoides completos, estabilidad escapular y core."),
                        List.of(
                                SlotSpec.primaryCompound(MuscleGroup.SHOULDERS_PRESS, MuscleGroup.SHOULDERS_ANY),
                                SlotSpec.restPauseAccessory(MuscleGroup.SHOULDERS_ISOLATION, MuscleGroup.SHOULDERS_ANY),
                                SlotSpec.accessory(MuscleGroup.SHOULDERS_ISOLATION, MuscleGroup.BACK_ANY),
                                SlotSpec.accessory(MuscleGroup.CORE),
                                SlotSpec.accessory(MuscleGroup.FOREARMS, MuscleGroup.BICEPS),
                                SlotSpec.accessory(MuscleGroup.CORE)
                        ), IntensityTag.STANDARD, false)
        );
    }

    private List<DayBlueprint> buildAbcdeBlueprints(AppLanguage l) {
        return List.of(
                new DayBlueprint(1, tr(l, "Treino A — Peito", "Day A — Chest", "Día A — Pecho"),
                        tr(l, "Sessão dedicada a peitoral em múltiplos ângulos.", "Dedicated multi-angle chest session.", "Sesión dedicada al pectoral en múltiples ángulos."),
                        List.of(
                                SlotSpec.primaryCompound(MuscleGroup.CHEST),
                                SlotSpec.compound(MuscleGroup.CHEST),
                                SlotSpec.compound(MuscleGroup.CHEST),
                                SlotSpec.restPauseAccessory(MuscleGroup.CHEST),
                                SlotSpec.accessory(MuscleGroup.CORE),
                                SlotSpec.accessory(MuscleGroup.TRICEPS)
                        ), IntensityTag.STANDARD, false),
                new DayBlueprint(2, tr(l, "Treino B — Costas", "Day B — Back", "Día B — Espalda"),
                        tr(l, "Sessão dedicada a largura e espessura dorsal.", "Dedicated lat width and mid-back thickness session.", "Sesión dedicada a amplitud y densidad dorsal."),
                        List.of(
                                SlotSpec.primaryCompound(MuscleGroup.BACK_VERTICAL, MuscleGroup.BACK_ANY),
                                SlotSpec.compound(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY),
                                SlotSpec.compound(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY),
                                SlotSpec.restPauseAccessory(MuscleGroup.BACK_VERTICAL, MuscleGroup.BACK_ANY),
                                SlotSpec.accessory(MuscleGroup.SHOULDERS_ISOLATION, MuscleGroup.BACK_ANY),
                                SlotSpec.accessory(MuscleGroup.CORE)
                        ), IntensityTag.STANDARD, false),
                new DayBlueprint(3, tr(l, "Treino C — Pernas Completo", "Day C — Complete Legs", "Día C — Piernas Completo"),
                        tr(l, "Sessão dedicada a inferiores e panturrilhas.", "Dedicated lower-body and calves session.", "Sesión dedicada a tren inferior y pantorrillas."),
                        legsSlots(), IntensityTag.STANDARD, false),
                new DayBlueprint(4, tr(l, "Treino D — Ombros e Core", "Day D — Shoulders & Core", "Día D — Hombros y Core"),
                        tr(l, "Sessão dedicada a deltoides anterior, lateral e posterior.", "Dedicated front, lateral, and rear deltoids.", "Sesión dedicada a deltoides anterior, lateral y posterior."),
                        List.of(
                                SlotSpec.primaryCompound(MuscleGroup.SHOULDERS_PRESS, MuscleGroup.SHOULDERS_ANY),
                                SlotSpec.compound(MuscleGroup.SHOULDERS_PRESS, MuscleGroup.SHOULDERS_ANY),
                                SlotSpec.restPauseAccessory(MuscleGroup.SHOULDERS_ISOLATION, MuscleGroup.SHOULDERS_ANY),
                                SlotSpec.accessory(MuscleGroup.SHOULDERS_ISOLATION, MuscleGroup.SHOULDERS_ANY),
                                SlotSpec.accessory(MuscleGroup.CORE),
                                SlotSpec.accessory(MuscleGroup.CORE)
                        ), IntensityTag.STANDARD, false),
                new DayBlueprint(5, tr(l, "Treino E — Braços e Antebraços", "Day E — Arms & Forearms", "Día E — Brazos y Antebrazos"),
                        tr(l, "Sessão dedicada a bíceps, tríceps e antebraços.", "Dedicated biceps, triceps, and forearms.", "Sesión dedicada a bíceps, tríceps y antebrazos."),
                        List.of(
                                SlotSpec.compound(MuscleGroup.BICEPS),
                                SlotSpec.compound(MuscleGroup.TRICEPS),
                                SlotSpec.restPauseAccessory(MuscleGroup.BICEPS),
                                SlotSpec.accessory(MuscleGroup.TRICEPS),
                                SlotSpec.accessory(MuscleGroup.BICEPS),
                                SlotSpec.accessory(MuscleGroup.FOREARMS, MuscleGroup.TRICEPS)
                        ), IntensityTag.STANDARD, true)
        );
    }

    private List<DayBlueprint> buildFiveDaysPplUpperLowerBlueprints(AppLanguage l) {
        return List.of(
                new DayBlueprint(1,
                        tr(l, "Push — Peito, Ombros e Tríceps", "Push — Chest, Shoulders & Triceps", "Empuje — Pecho, Hombros y Tríceps"),
                        tr(l, "Padrões de empurrar horizontal e vertical com acessórios de deltoides e tríceps.",
                                "Horizontal and vertical pushing paired with deltoid and triceps accessories.",
                                "Patrones de empuje horizontal y vertical con accesorios de deltoides y tríceps."),
                        pushSlots(), IntensityTag.STANDARD, false),
                new DayBlueprint(2,
                        tr(l, "Pull — Costas e Bíceps", "Pull — Back & Biceps", "Tirón — Espalda y Bíceps"),
                        tr(l, "Padrões de puxada vertical e remada com trabalho complementar de bíceps.",
                                "Vertical and horizontal pulling with complementary biceps work.",
                                "Patrones de jalón vertical y remo con trabajo complementario de bíceps."),
                        pullSlots(), IntensityTag.STANDARD, false),
                new DayBlueprint(3,
                        tr(l, "Legs — Inferiores Completo", "Legs — Complete Lower Body", "Piernas — Tren Inferior Completo"),
                        tr(l, "Combinação de quadríceps, cadeia posterior, panturrilhas e core.",
                                "Balanced quads, posterior chain, calves, and core.",
                                "Combinación de cuádriceps, cadena posterior, pantorrillas y core."),
                        legsSlots(), IntensityTag.STANDARD, false),
                new DayBlueprint(5,
                        tr(l, "Upper — Superiores Híbrido", "Upper — Hybrid Upper Body", "Superior — Tren Superior Híbrido"),
                        tr(l, "Segunda estimulação semanal equilibrada para peito, costas, ombros e braços.",
                                "Second weekly upper-body stimulus balancing chest, back, shoulders, and arms.",
                                "Segundo estímulo semanal equilibrado para pecho, espalda, hombros y brazos."),
                        List.of(
                                SlotSpec.primaryCompound(MuscleGroup.CHEST),
                                SlotSpec.compound(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY),
                                SlotSpec.compound(MuscleGroup.SHOULDERS_PRESS, MuscleGroup.SHOULDERS_ANY),
                                SlotSpec.compound(MuscleGroup.BACK_VERTICAL, MuscleGroup.BACK_ANY),
                                SlotSpec.restPauseAccessory(MuscleGroup.SHOULDERS_ISOLATION, MuscleGroup.SHOULDERS_ANY),
                                SlotSpec.accessory(MuscleGroup.BICEPS),
                                SlotSpec.accessory(MuscleGroup.TRICEPS)
                        ), IntensityTag.STANDARD, false),
                new DayBlueprint(6,
                        tr(l, "Lower — Inferiores e Core", "Lower — Lower Body & Core", "Inferior — Piernas y Core"),
                        tr(l, "Segunda estimulação semanal de membros inferiores com foco em posteriores, quadríceps e core.",
                                "Second weekly lower-body stimulus emphasizing posterior chain, quads, and core.",
                                "Segundo estímulo semanal de piernas enfocando posteriores, cuádriceps y core."),
                        List.of(
                                SlotSpec.primaryCompound(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                                SlotSpec.compound(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                                SlotSpec.compound(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                                SlotSpec.restPauseAccessory(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                                SlotSpec.accessory(MuscleGroup.CALVES),
                                SlotSpec.accessory(MuscleGroup.CORE),
                                SlotSpec.accessory(MuscleGroup.FOREARMS, MuscleGroup.CORE)
                        ), IntensityTag.STANDARD, false)
        );
    }

    private List<DayBlueprint> buildPplBlueprints(int daysPerWeek, AppLanguage l) {
        if (daysPerWeek <= 3) {
            return List.of(
                    new DayBlueprint(1, tr(l, "Push — Peito, Ombros e Tríceps", "Push — Chest, Shoulders & Triceps", "Empuje — Pecho, Hombros y Tríceps"),
                            tr(l, "Sessão de empurrar para membros superiores.", "Upper-body pushing session.", "Sesión de empuje de tren superior."), pushSlots(), IntensityTag.STANDARD, false),
                    new DayBlueprint(3, tr(l, "Pull — Costas e Bíceps", "Pull — Back & Biceps", "Tirón — Espalda y Bíceps"),
                            tr(l, "Sessão de puxar para costas, posteriores e bíceps.", "Upper-body pulling session.", "Sesión de tirón para espalda y bíceps."), pullSlots(), IntensityTag.STANDARD, false),
                    new DayBlueprint(5, tr(l, "Legs — Inferiores e Core", "Legs — Lower Body & Core", "Piernas — Tren Inferior y Core"),
                            tr(l, "Sessão completa de membros inferiores e core.", "Complete lower-body and core session.", "Sesión completa de tren inferior y core."), legsSlots(), IntensityTag.STANDARD, false)
            );
        }
        return List.of(
                new DayBlueprint(1, tr(l, "Push A — Peito e Ombros", "Push A — Chest & Shoulders", "Empuje A — Pecho y Hombros"),
                        tr(l, "Bloco A de empurrar com foco em compostos principais.", "Push block A focused on main compounds.", "Bloque A de empuje enfocado en compuestos principales."), pushSlots(), IntensityTag.STANDARD, false),
                new DayBlueprint(2, tr(l, "Pull A — Costas e Bíceps", "Pull A — Back & Biceps", "Tirón A — Espalda y Bíceps"),
                        tr(l, "Bloco A de puxar com puxada vertical e remada pesada.", "Pull block A with vertical pulls and heavy rows.", "Bloque A de tirón con jalón vertical y remo pesado."), pullSlots(), IntensityTag.STANDARD, false),
                new DayBlueprint(3, tr(l, "Legs A — Quadríceps e Posteriores", "Legs A — Quads & Hamstrings", "Piernas A — Cuádriceps e Isquios"),
                        tr(l, "Bloco A de inferiores com foco em quadríceps.", "Legs block A emphasizing knee flexion.", "Bloque A de piernas con foco en cuádriceps."), legsSlots(), IntensityTag.STANDARD, false),
                new DayBlueprint(4, tr(l, "Push B — Ombros e Peitoral", "Push B — Shoulders & Chest", "Empuje B — Hombros y Pecho"),
                        tr(l, "Bloco B de empurrar variando ângulos e estímulos.", "Push block B varying angles and stimuli.", "Bloque B de empuje variando ángulos y estímulos."), pushVariantSlots(), IntensityTag.STANDARD, false),
                new DayBlueprint(5, tr(l, "Pull B — Dorsais e Braços", "Pull B — Lats & Arms", "Tirón B — Dorsales y Brazos"),
                        tr(l, "Bloco B de puxar com variação de pegadas e acessórios.", "Pull block B varying grips and accessories.", "Bloque B de tirón variando agarres y accesorios."), pullVariantSlots(), IntensityTag.STANDARD, false),
                new DayBlueprint(6, tr(l, "Legs B — Posteriores e Glúteos", "Legs B — Posterior Chain & Glutes", "Piernas B — Posteriores y Glúteos"),
                        tr(l, "Bloco B de inferiores com foco em cadeia posterior e core.", "Legs block B focused on posterior chain and core.", "Bloque B enfocado en cadena posterior y core."), legsVariantSlots(), IntensityTag.STANDARD, false)
        );
    }

    private List<DayBlueprint> buildArnoldSplitBlueprints(int daysPerWeek, AppLanguage l) {
        List<SlotSpec> chestBack = List.of(
                SlotSpec.primaryCompound(MuscleGroup.CHEST),
                SlotSpec.compound(MuscleGroup.BACK_VERTICAL, MuscleGroup.BACK_ANY),
                SlotSpec.compound(MuscleGroup.CHEST),
                SlotSpec.compound(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY),
                SlotSpec.accessory(MuscleGroup.CHEST),
                SlotSpec.accessory(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY)
        );
        List<SlotSpec> shouldersArms = List.of(
                SlotSpec.primaryCompound(MuscleGroup.SHOULDERS_PRESS, MuscleGroup.SHOULDERS_ANY),
                SlotSpec.restPauseAccessory(MuscleGroup.SHOULDERS_ISOLATION, MuscleGroup.SHOULDERS_ANY),
                SlotSpec.accessory(MuscleGroup.BICEPS),
                SlotSpec.accessory(MuscleGroup.TRICEPS),
                SlotSpec.accessory(MuscleGroup.BICEPS),
                SlotSpec.accessory(MuscleGroup.TRICEPS)
        );
        if (daysPerWeek <= 3) {
            return List.of(
                    new DayBlueprint(1, tr(l, "Arnold — Peito e Costas", "Arnold — Chest & Back", "Arnold — Pecho y Espalda"),
                            tr(l, "Combinação antagonista de peitoral e dorsais.", "Antagonist chest and back pairing.", "Combinación antagonista de pecho y dorsales."), chestBack, IntensityTag.STANDARD, true),
                    new DayBlueprint(3, tr(l, "Arnold — Ombros e Braços", "Arnold — Shoulders & Arms", "Arnold — Hombros y Brazos"),
                            tr(l, "Deltoides completos e super-sets de bíceps e tríceps.", "Complete delts with biceps/triceps super-sets.", "Deltoides completos y súper-series de bíceps y tríceps."), shouldersArms, IntensityTag.STANDARD, true),
                    new DayBlueprint(5, tr(l, "Arnold — Pernas e Core", "Arnold — Legs & Core", "Arnold — Piernas y Core"),
                            tr(l, "Inferiores completos e estabilidade de core.", "Complete lower body and core stability.", "Tren inferior completo y estabilidad de core."), legsSlots(), IntensityTag.STANDARD, false)
            );
        }
        return List.of(
                new DayBlueprint(1, tr(l, "Arnold A — Peito e Costas", "Arnold A — Chest & Back", "Arnold A — Pecho y Espalda"),
                        tr(l, "Bloco A antagonista de peitoral e costas.", "Block A antagonist chest and back.", "Bloque A antagonista de pecho y espalda."), chestBack, IntensityTag.STANDARD, true),
                new DayBlueprint(2, tr(l, "Arnold A — Ombros e Braços", "Arnold A — Shoulders & Arms", "Arnold A — Hombros y Brazos"),
                        tr(l, "Bloco A de deltoides, bíceps e tríceps.", "Block A deltoids, biceps, and triceps.", "Bloque A de deltoides, bíceps y tríceps."), shouldersArms, IntensityTag.STANDARD, true),
                new DayBlueprint(3, tr(l, "Arnold A — Pernas e Core", "Arnold A — Legs & Core", "Arnold A — Piernas y Core"),
                        tr(l, "Bloco A de quadríceps, posteriores e panturrilhas.", "Block A quads, hamstrings, and calves.", "Bloque A de cuádriceps, posteriores y pantorrillas."), legsSlots(), IntensityTag.STANDARD, false),
                new DayBlueprint(4, tr(l, "Arnold B — Peito e Costas", "Arnold B — Chest & Back", "Arnold B — Pecho y Espalda"),
                        tr(l, "Bloco B variando ângulos antagonistas de tronco.", "Block B varying antagonist torso angles.", "Bloque B variando ángulos antagonistas de torso."), chestBack, IntensityTag.STANDARD, true),
                new DayBlueprint(5, tr(l, "Arnold B — Ombros e Braços", "Arnold B — Shoulders & Arms", "Arnold B — Hombros y Brazos"),
                        tr(l, "Bloco B de braços e deltoides com alta densidade.", "Block B high-density arms and deltoids.", "Bloque B de brazos y deltoides con alta densidad."), shouldersArms, IntensityTag.STANDARD, true),
                new DayBlueprint(6, tr(l, "Arnold B — Pernas e Core", "Arnold B — Legs & Core", "Arnold B — Piernas y Core"),
                        tr(l, "Bloco B com foco em posteriores, glúteos e core.", "Block B posterior chain, glutes, and core.", "Bloque B enfocado en posteriores, glúteos y core."), legsVariantSlots(), IntensityTag.STANDARD, false)
        );
    }

    private List<DayBlueprint> buildTorsoLimbsBlueprints(AppLanguage l) {
        List<SlotSpec> torsoA = List.of(
                SlotSpec.primaryCompound(MuscleGroup.CHEST),
                SlotSpec.compound(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY),
                SlotSpec.compound(MuscleGroup.SHOULDERS_PRESS, MuscleGroup.SHOULDERS_ANY),
                SlotSpec.compound(MuscleGroup.BACK_VERTICAL, MuscleGroup.BACK_ANY),
                SlotSpec.restPauseAccessory(MuscleGroup.SHOULDERS_ISOLATION, MuscleGroup.SHOULDERS_ANY),
                SlotSpec.accessory(MuscleGroup.CHEST)
        );
        List<SlotSpec> limbsA = List.of(
                SlotSpec.primaryCompound(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                SlotSpec.compound(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                SlotSpec.restPauseAccessory(MuscleGroup.BICEPS),
                SlotSpec.accessory(MuscleGroup.TRICEPS),
                SlotSpec.accessory(MuscleGroup.CALVES),
                SlotSpec.accessory(MuscleGroup.CORE)
        );
        List<SlotSpec> torsoB = List.of(
                SlotSpec.primaryCompound(MuscleGroup.BACK_VERTICAL, MuscleGroup.BACK_ANY),
                SlotSpec.compound(MuscleGroup.CHEST),
                SlotSpec.compound(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY),
                SlotSpec.compound(MuscleGroup.SHOULDERS_PRESS, MuscleGroup.SHOULDERS_ANY),
                SlotSpec.restPauseAccessory(MuscleGroup.SHOULDERS_ISOLATION, MuscleGroup.BACK_ANY),
                SlotSpec.accessory(MuscleGroup.CORE)
        );
        List<SlotSpec> limbsB = List.of(
                SlotSpec.primaryCompound(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                SlotSpec.compound(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                SlotSpec.restPauseAccessory(MuscleGroup.TRICEPS),
                SlotSpec.accessory(MuscleGroup.BICEPS),
                SlotSpec.accessory(MuscleGroup.CALVES),
                SlotSpec.accessory(MuscleGroup.FOREARMS, MuscleGroup.CORE)
        );
        return List.of(
                new DayBlueprint(1, tr(l, "Torso A — Peito, Costas e Ombros", "Torso A — Chest, Back & Delts", "Torso A — Pecho, Espalda y Hombros"),
                        tr(l, "Sessão focada em grandes compostos de tronco.", "Focused heavy torso compounds.", "Sesión enfocada en grandes compuestos de torso."), torsoA, IntensityTag.STANDARD, false),
                new DayBlueprint(2, tr(l, "Limbs A — Pernas e Braços", "Limbs A — Legs & Arms", "Extremidades A — Piernas y Brazos"),
                        tr(l, "Inferiores e braços descansados com alta qualidade.", "Fresh arms and lower body with top quality.", "Piernas y brazos frescos con máxima calidad."), limbsA, IntensityTag.STANDARD, true),
                new DayBlueprint(4, tr(l, "Torso B — Costas, Peito e Deltoides", "Torso B — Back, Chest & Delts", "Torso B — Espalda, Pecho y Deltoides"),
                        tr(l, "Segunda sessão de tronco com variação de ângulos.", "Second torso session with varied angles.", "Segunda sesión de torso con variación de ángulos."), torsoB, IntensityTag.STANDARD, false),
                new DayBlueprint(5, tr(l, "Limbs B — Posteriores, Quadríceps e Braços", "Limbs B — Posterior, Quads & Arms", "Extremidades B — Posteriores, Cuádriceps y Brazos"),
                        tr(l, "Segunda sessão de membros com foco em cadeia posterior e braços.", "Second limbs session emphasizing posterior chain and arms.", "Segunda sesión de extremidades enfocando posteriores y brazos."), limbsB, IntensityTag.STANDARD, true)
        );
    }

    private List<DayBlueprint> buildAnteriorPosteriorBlueprints(AppLanguage l) {
        List<SlotSpec> anteriorA = List.of(
                SlotSpec.primaryCompound(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                SlotSpec.compound(MuscleGroup.CHEST),
                SlotSpec.compound(MuscleGroup.SHOULDERS_PRESS, MuscleGroup.SHOULDERS_ANY),
                SlotSpec.restPauseAccessory(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                SlotSpec.accessory(MuscleGroup.TRICEPS),
                SlotSpec.accessory(MuscleGroup.CORE)
        );
        List<SlotSpec> posteriorA = List.of(
                SlotSpec.primaryCompound(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                SlotSpec.compound(MuscleGroup.BACK_VERTICAL, MuscleGroup.BACK_ANY),
                SlotSpec.compound(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY),
                SlotSpec.restPauseAccessory(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                SlotSpec.accessory(MuscleGroup.BICEPS),
                SlotSpec.accessory(MuscleGroup.CALVES)
        );
        List<SlotSpec> anteriorB = List.of(
                SlotSpec.primaryCompound(MuscleGroup.CHEST),
                SlotSpec.compound(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                SlotSpec.compound(MuscleGroup.CHEST),
                SlotSpec.restPauseAccessory(MuscleGroup.SHOULDERS_ISOLATION, MuscleGroup.SHOULDERS_ANY),
                SlotSpec.accessory(MuscleGroup.TRICEPS),
                SlotSpec.accessory(MuscleGroup.CORE)
        );
        List<SlotSpec> posteriorB = List.of(
                SlotSpec.primaryCompound(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY),
                SlotSpec.compound(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                SlotSpec.compound(MuscleGroup.BACK_VERTICAL, MuscleGroup.BACK_ANY),
                SlotSpec.restPauseAccessory(MuscleGroup.BICEPS),
                SlotSpec.accessory(MuscleGroup.CALVES),
                SlotSpec.accessory(MuscleGroup.FOREARMS, MuscleGroup.BACK_ANY)
        );
        return List.of(
                new DayBlueprint(1, tr(l, "Anterior A — Quadríceps, Peito e Ombros", "Anterior A — Quads, Chest & Shoulders", "Anterior A — Cuádriceps, Pecho y Hombros"),
                        tr(l, "Cadeia anterior completa com controle articular.", "Full anterior chain with joint control.", "Cadena anterior completa con control articular."), anteriorA, IntensityTag.STANDARD, false),
                new DayBlueprint(2, tr(l, "Posterior A — Posteriores, Glúteos e Costas", "Posterior A — Hamstrings, Glutes & Back", "Posterior A — Isquios, Glúteos y Espalda"),
                        tr(l, "Cadeia posterior completa com puxadas e bíceps.", "Full posterior chain with pulls and biceps.", "Cadena posterior completa con tirones y bíceps."), posteriorA, IntensityTag.STANDARD, false),
                new DayBlueprint(4, tr(l, "Anterior B — Peito, Quadríceps e Tríceps", "Anterior B — Chest, Quads & Triceps", "Anterior B — Pecho, Cuádriceps y Tríceps"),
                        tr(l, "Variação de ângulos para cadeia anterior e core.", "Anterior chain angle variation and core.", "Variación de ángulos para cadena anterior y core."), anteriorB, IntensityTag.STANDARD, false),
                new DayBlueprint(5, tr(l, "Posterior B — Costas, Posteriores e Bíceps", "Posterior B — Back, Hamstrings & Biceps", "Posterior B — Espalda, Posteriores y Bíceps"),
                        tr(l, "Variação de cadeia posterior e panturrilhas.", "Posterior chain variation and calves.", "Variación de cadena posterior y pantorrillas."), posteriorB, IntensityTag.STANDARD, false)
        );
    }

    private List<DayBlueprint> buildHlmBlueprints(AppLanguage l) {
        return List.of(
                new DayBlueprint(1,
                        tr(l, "HLM — Heavy (Pesado)", "HLM — Heavy Day", "HLM — Día Pesado"),
                        tr(l, "Sessão pesada de força em compostos principais com descansos completos.",
                                "Heavy strength session on key compounds with full rest.",
                                "Sesión pesada de fuerza en compuestos principales con descansos completos."),
                        List.of(
                                SlotSpec.primaryCompound(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                                SlotSpec.compound(MuscleGroup.CHEST),
                                SlotSpec.compound(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY),
                                SlotSpec.accessory(MuscleGroup.SHOULDERS_ISOLATION, MuscleGroup.SHOULDERS_ANY),
                                SlotSpec.accessory(MuscleGroup.CORE)
                        ), IntensityTag.HEAVY, false),
                new DayBlueprint(3,
                        tr(l, "HLM — Light (Leve e Técnico)", "HLM — Light & Technical Day", "HLM — Día Ligero y Técnico"),
                        tr(l, "Sessão leve de recuperação ativa, técnica refinada e cadência controlada.",
                                "Light active recovery session focusing on crisp technique and controlled tempo.",
                                "Sesión ligera de recuperación activa, técnica refinada y cadencia controlada."),
                        List.of(
                                SlotSpec.compound(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                                SlotSpec.compound(MuscleGroup.SHOULDERS_PRESS, MuscleGroup.SHOULDERS_ANY),
                                SlotSpec.compound(MuscleGroup.BACK_VERTICAL, MuscleGroup.BACK_ANY),
                                SlotSpec.accessory(MuscleGroup.BICEPS),
                                SlotSpec.accessory(MuscleGroup.TRICEPS),
                                SlotSpec.accessory(MuscleGroup.CALVES, MuscleGroup.CORE)
                        ), IntensityTag.LIGHT, false),
                new DayBlueprint(5,
                        tr(l, "HLM — Medium (Moderado)", "HLM — Medium Volume Day", "HLM — Día Moderado"),
                        tr(l, "Sessão moderada focada em volume de qualidade e repetições pausadas.",
                                "Moderate session targeting quality volume and paused reps.",
                                "Sesión moderada centrada en volumen de calidad y repeticiones pausadas."),
                        List.of(
                                SlotSpec.primaryCompound(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                                SlotSpec.compound(MuscleGroup.CHEST),
                                SlotSpec.compound(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                                SlotSpec.compound(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY),
                                SlotSpec.restPauseAccessory(MuscleGroup.SHOULDERS_ISOLATION, MuscleGroup.SHOULDERS_ANY),
                                SlotSpec.accessory(MuscleGroup.CORE)
                        ), IntensityTag.MEDIUM, false)
        );
    }

    private List<DayBlueprint> buildSpecializationBlueprints(int daysPerWeek, List<MuscleGroup> priorityMuscles, AppLanguage l) {
        MuscleGroup primaryFocus = priorityMuscles.isEmpty() ? MuscleGroup.CHEST : priorityMuscles.get(0);
        MuscleGroup secondaryFocus = priorityMuscles.size() > 1 ? priorityMuscles.get(1) : companionGroup(primaryFocus);
        String focusLabel = translateMuscleGroup(primaryFocus, l);

        List<SlotSpec> specSlotsA = List.of(
                SlotSpec.primaryCompound(primaryFocus),
                SlotSpec.compound(primaryFocus),
                SlotSpec.compound(secondaryFocus),
                SlotSpec.restPauseAccessory(primaryFocus),
                SlotSpec.accessory(secondaryFocus),
                SlotSpec.accessory(MuscleGroup.CORE)
        );
        List<SlotSpec> specSlotsB = List.of(
                SlotSpec.primaryCompound(secondaryFocus),
                SlotSpec.compound(primaryFocus),
                SlotSpec.restPauseAccessory(primaryFocus),
                SlotSpec.accessory(secondaryFocus),
                SlotSpec.accessory(primaryFocus),
                SlotSpec.accessory(MuscleGroup.CALVES, MuscleGroup.CORE)
        );

        List<DayBlueprint> days = new ArrayList<>();
        days.add(new DayBlueprint(1,
                tr(l, "Especialização A — ", "Specialization A — ", "Especialización A — ") + focusLabel,
                tr(l, "Sessão prioritária de alto foco mecânico para ", "High-focus priority session for ", "Sesión prioritaria de alto enfoque mecánico para ") + focusLabel.toLowerCase(Locale.ROOT) + ".",
                specSlotsA, IntensityTag.STANDARD, false));
        days.add(new DayBlueprint(2,
                tr(l, "Manutenção A — Restante do Corpo", "Maintenance A — Rest of Body", "Mantenimiento A — Resto del Cuerpo"),
                tr(l, "Volume de manutenção eficiente para os demais grupos musculares.",
                        "Lean maintenance volume for non-priority muscles.",
                        "Volumen de mantenimiento eficiente para los demás grupos musculares."),
                buildFullBodyBlueprints(3, l).get(1).slots(), IntensityTag.STANDARD, false));
        days.add(new DayBlueprint(4,
                tr(l, "Especialização B — ", "Specialization B — ", "Especialización B — ") + focusLabel,
                tr(l, "Segunda sessão semanal focada em volume e ângulos de ", "Second weekly volume and angle session for ", "Segunda sesión semanal enfocada en volumen y ángulos de ") + focusLabel.toLowerCase(Locale.ROOT) + ".",
                specSlotsB, IntensityTag.STANDARD, false));
        days.add(new DayBlueprint(5,
                tr(l, "Manutenção B — Restante do Corpo", "Maintenance B — Rest of Body", "Mantenimiento B — Resto del Cuerpo"),
                tr(l, "Manutenção equilibrada de força e condicionamento geral.",
                        "Balanced general strength and conditioning maintenance.",
                        "Mantenimiento equilibrado de fuerza y acondicionamiento general."),
                buildFullBodyBlueprints(3, l).get(2).slots(), IntensityTag.STANDARD, false));
        if (daysPerWeek >= 5) {
            days.add(new DayBlueprint(6,
                    tr(l, "Especialização C — Detalhes de ", "Specialization C — Details for ", "Especialización C — Detalles de ") + focusLabel,
                    tr(l, "Terceiro estímulo direcionado com isoladores e controle de cadência.",
                            "Third targeted stimulus using isolations and controlled tempo.",
                            "Tercer estímulo dirigido con aislados y cadencia controlada."),
                    specSlotsA, IntensityTag.LIGHT, false));
        }
        return days;
    }

    private List<DayBlueprint> buildCustomBlueprints(int daysPerWeek, AppLanguage l) {
        if (daysPerWeek <= 3) {
            return buildFullBodyBlueprints(daysPerWeek, l);
        }
        if (daysPerWeek == 4) {
            return buildUpperLowerBlueprints(l);
        }
        if (daysPerWeek == 5) {
            return buildFiveDaysPplUpperLowerBlueprints(l);
        }
        if (daysPerWeek == 6) {
            return buildPplBlueprints(6, l);
        }
        List<DayBlueprint> days = new ArrayList<>(buildPplBlueprints(6, l));
        days.add(new DayBlueprint(7,
                tr(l, "Core, Condicionamento e Acessórios", "Core, Conditioning & Accessories", "Core, Acondicionamiento y Accesorios"),
                tr(l, "Sessão complementar de core, panturrilhas, antebraços e condicionamento leve.",
                        "Complementary core, calves, forearms, and light conditioning session.",
                        "Sesión complementaria de core, pantorrillas, antebrazos y acondicionamiento suave."),
                List.of(
                        SlotSpec.accessory(MuscleGroup.CORE),
                        SlotSpec.accessory(MuscleGroup.CALVES),
                        SlotSpec.accessory(MuscleGroup.CORE),
                        SlotSpec.accessory(MuscleGroup.FOREARMS, MuscleGroup.SHOULDERS_ISOLATION),
                        SlotSpec.accessory(MuscleGroup.CARDIO, MuscleGroup.CORE)
                ), IntensityTag.LIGHT, false));
        return days;
    }

    private List<SlotSpec> pushSlots() {
        return List.of(
                SlotSpec.primaryCompound(MuscleGroup.CHEST),
                SlotSpec.compound(MuscleGroup.SHOULDERS_PRESS, MuscleGroup.SHOULDERS_ANY),
                SlotSpec.compound(MuscleGroup.CHEST),
                SlotSpec.restPauseAccessory(MuscleGroup.SHOULDERS_ISOLATION, MuscleGroup.SHOULDERS_ANY),
                SlotSpec.accessory(MuscleGroup.TRICEPS),
                SlotSpec.accessory(MuscleGroup.CHEST),
                SlotSpec.accessory(MuscleGroup.TRICEPS)
        );
    }

    private List<SlotSpec> pushVariantSlots() {
        return List.of(
                SlotSpec.primaryCompound(MuscleGroup.SHOULDERS_PRESS, MuscleGroup.SHOULDERS_ANY),
                SlotSpec.compound(MuscleGroup.CHEST),
                SlotSpec.compound(MuscleGroup.CHEST),
                SlotSpec.restPauseAccessory(MuscleGroup.SHOULDERS_ISOLATION, MuscleGroup.SHOULDERS_ANY),
                SlotSpec.accessory(MuscleGroup.TRICEPS),
                SlotSpec.accessory(MuscleGroup.TRICEPS),
                SlotSpec.accessory(MuscleGroup.CORE)
        );
    }

    private List<SlotSpec> pullSlots() {
        return List.of(
                SlotSpec.primaryCompound(MuscleGroup.BACK_VERTICAL, MuscleGroup.BACK_ANY),
                SlotSpec.compound(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY),
                SlotSpec.compound(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY),
                SlotSpec.restPauseAccessory(MuscleGroup.SHOULDERS_ISOLATION, MuscleGroup.BACK_ANY),
                SlotSpec.accessory(MuscleGroup.BICEPS),
                SlotSpec.accessory(MuscleGroup.BICEPS),
                SlotSpec.accessory(MuscleGroup.FOREARMS, MuscleGroup.CORE)
        );
    }

    private List<SlotSpec> pullVariantSlots() {
        return List.of(
                SlotSpec.primaryCompound(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY),
                SlotSpec.compound(MuscleGroup.BACK_VERTICAL, MuscleGroup.BACK_ANY),
                SlotSpec.compound(MuscleGroup.BACK_HORIZONTAL, MuscleGroup.BACK_ANY),
                SlotSpec.restPauseAccessory(MuscleGroup.BICEPS),
                SlotSpec.accessory(MuscleGroup.SHOULDERS_ISOLATION, MuscleGroup.BACK_ANY),
                SlotSpec.accessory(MuscleGroup.BICEPS),
                SlotSpec.accessory(MuscleGroup.FOREARMS, MuscleGroup.CORE)
        );
    }

    private List<SlotSpec> legsSlots() {
        return List.of(
                SlotSpec.primaryCompound(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                SlotSpec.compound(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                SlotSpec.compound(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                SlotSpec.restPauseAccessory(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                SlotSpec.accessory(MuscleGroup.CALVES),
                SlotSpec.accessory(MuscleGroup.CORE),
                SlotSpec.accessory(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY)
        );
    }

    private List<SlotSpec> legsVariantSlots() {
        return List.of(
                SlotSpec.primaryCompound(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                SlotSpec.compound(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                SlotSpec.compound(MuscleGroup.HAMSTRINGS_GLUTES, MuscleGroup.LOWER_ANY),
                SlotSpec.restPauseAccessory(MuscleGroup.QUADS, MuscleGroup.LOWER_ANY),
                SlotSpec.accessory(MuscleGroup.CALVES),
                SlotSpec.accessory(MuscleGroup.CORE),
                SlotSpec.accessory(MuscleGroup.CALVES, MuscleGroup.CORE)
        );
    }

    private MuscleGroup companionGroup(MuscleGroup primary) {
        return switch (primary) {
            case CHEST -> MuscleGroup.TRICEPS;
            case BACK_VERTICAL, BACK_HORIZONTAL, BACK_ANY -> MuscleGroup.BICEPS;
            case QUADS -> MuscleGroup.HAMSTRINGS_GLUTES;
            case HAMSTRINGS_GLUTES, LOWER_ANY -> MuscleGroup.QUADS;
            case SHOULDERS_PRESS, SHOULDERS_ISOLATION, SHOULDERS_ANY -> MuscleGroup.TRICEPS;
            case BICEPS -> MuscleGroup.TRICEPS;
            case TRICEPS -> MuscleGroup.BICEPS;
            default -> MuscleGroup.CORE;
        };
    }

    private List<MuscleGroup> parsePriorityMuscles(List<String> profilePriorities, String qPriority, String qLagging) {
        Set<MuscleGroup> groups = new LinkedHashSet<>();
        List<String> tokens = new ArrayList<>(profilePriorities);
        if (qPriority != null && !"BALANCED".equalsIgnoreCase(qPriority)) {
            tokens.add(qPriority);
        }
        if (qLagging != null && !"NONE".equalsIgnoreCase(qLagging)) {
            tokens.add(qLagging);
        }
        for (String raw : tokens) {
            if (raw == null) {
                continue;
            }
            String t = raw.trim().toLowerCase(Locale.ROOT);
            if (t.contains("chest") || t.contains("peit") || t.contains("pecho")) {
                groups.add(MuscleGroup.CHEST);
            }
            if (t.contains("back") || t.contains("costa") || t.contains("lat") || t.contains("espalda")) {
                groups.add(MuscleGroup.BACK_VERTICAL);
            }
            if (t.contains("trap") || t.contains("lombar") || t.contains("lower_back") || t.contains("rhomb")) {
                groups.add(MuscleGroup.BACK_HORIZONTAL);
            }
            if (t.contains("quad") || t.contains("perna") || t.contains("leg") || t.contains("pierna")) {
                groups.add(MuscleGroup.QUADS);
            }
            if (t.contains("glute") || t.contains("hamstring") || t.contains("posterior") || t.contains("adduct") || t.contains("abduct") || t.contains("adut") || t.contains("abdut")) {
                groups.add(MuscleGroup.HAMSTRINGS_GLUTES);
            }
            if (t.contains("shoulder") || t.contains("delt") || t.contains("ombro") || t.contains("hombro")) {
                groups.add(MuscleGroup.SHOULDERS_ISOLATION);
            }
            if (t.contains("bicep") || t.contains("forearm") || t.contains("antebra") || t.contains("arm") || t.contains("bra")) {
                groups.add(MuscleGroup.BICEPS);
            }
            if (t.contains("tricep")) {
                groups.add(MuscleGroup.TRICEPS);
            }
            if (t.contains("calv") || t.contains("panturrilha") || t.contains("pantorrilla")) {
                groups.add(MuscleGroup.CALVES);
            }
            if (t.contains("core") || t.contains("abs")) {
                groups.add(MuscleGroup.CORE);
            }
        }
        return List.copyOf(groups);
    }

    private <E extends Enum<E>> E parseEnumSafe(Class<E> enumType, String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Enum.valueOf(enumType, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static String upper(String raw) {
        return raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
    }

    private String buildPlanName(SplitType splitType, int daysPerWeek, FitnessLevel level, AppLanguage l) {
        String name = tr(l, "Plano Personalizado — ", "Custom Plan — ", "Plan Personalizado — ")
                + translateSplitType(splitType, l)
                + " (" + daysPerWeek + "x · " + translateLevel(level, l) + ")";
        return name.length() <= 120 ? name : name.substring(0, 120);
    }

    private String buildPlanDescription(
            SplitType splitType,
            int daysPerWeek,
            int maxEstimatedMinutes,
            BiometricProfileInput profile,
            AppLanguage l
    ) {
        return tr(l,
                "Rotina %s (%d dias/semana) montada sob medida para nível %s, calibrada para sessões de até %d min (estimativa máxima: %d min).",
                "%s routine (%d days/week) tailored for %s level, calibrated to %d-min sessions (max estimate: %d min).",
                "Rutina %s (%d días/semana) diseñada a medida para nivel %s, calibrada para sesiones de hasta %d min (máximo estimado: %d min)."
        ).formatted(
                translateSplitType(splitType, l),
                daysPerWeek,
                translateLevel(profile.fitnessLevel(), l).toLowerCase(Locale.ROOT),
                profile.sessionDurationMinutes(),
                maxEstimatedMinutes
        );
    }

    private String buildRationale(
            BiometricProfileInput profile,
            ResolvedContext ctx,
            BigDecimal bmi,
            SplitSelection splitSelection,
            RestCalibration rest,
            boolean advancedModesAllowed,
            boolean usedClusterMode,
            boolean usedRestPauseMode,
            Set<TrainingTechnique> usedTechniques,
            int maxEstimatedMinutes,
            AppLanguage l
    ) {
        if (l == AppLanguage.EN) {
            return buildRationaleEn(profile, ctx, bmi, splitSelection, rest, advancedModesAllowed, usedClusterMode, usedRestPauseMode, usedTechniques, maxEstimatedMinutes);
        }
        if (l == AppLanguage.ES) {
            return buildRationaleEs(profile, ctx, bmi, splitSelection, rest, advancedModesAllowed, usedClusterMode, usedRestPauseMode, usedTechniques, maxEstimatedMinutes);
        }
        return buildRationalePt(profile, ctx, bmi, splitSelection, rest, advancedModesAllowed, usedClusterMode, usedRestPauseMode, usedTechniques, maxEstimatedMinutes);
    }

    private String buildRationalePt(
            BiometricProfileInput profile,
            ResolvedContext ctx,
            BigDecimal bmi,
            SplitSelection splitSelection,
            RestCalibration rest,
            boolean advancedModesAllowed,
            boolean usedClusterMode,
            boolean usedRestPauseMode,
            Set<TrainingTechnique> usedTechniques,
            int maxEstimatedMinutes
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append(translateSplitType(splitSelection.splitType(), AppLanguage.PT_BR))
                .append(" · ").append(splitSelection.daysPerWeek()).append("x/sem · até ")
                .append(maxEstimatedMinutes).append(" min (")
                .append(profile.age()).append(" anos, sexo ")
                .append(translateSex(profile.sex(), AppLanguage.PT_BR))
                .append(", IMC ").append(bmi.toPlainString()).append("). ");

        if (!ctx.focusArea().isEmpty() && !"BALANCED".equals(ctx.focusArea())) {
            sb.append("Foco em ").append(translateFocusAreaPt(ctx.focusArea())).append(". ");
        }
        if ("HOME".equals(ctx.environmentMode())) {
            sb.append("Treino em casa configurado com: ")
                    .append(EquipmentCatalog.describeHomeGearSummary(profile.homeEquipment(), AppLanguage.PT_BR))
                    .append(". ");
        } else if ("HYBRID".equals(ctx.environmentMode())) {
            sb.append("Modo híbrido: academia nos dias principais + dia em casa usando ")
                    .append(EquipmentCatalog.describeHomeGearSummary(profile.homeEquipment(), AppLanguage.PT_BR))
                    .append(". ");
        } else if (!profile.missingGymEquipment().isEmpty()) {
            sb.append("Academia personalizada: ").append(profile.missingGymEquipment().size())
                    .append(" aparelho(s) indisponível(is) substituído(s) automaticamente. ");
        }
        if ("LONG_FEMURS".equals(ctx.leverArms()) || ctx.lowAxialPreference()) {
            sb.append("Exercícios com menor carga axial na coluna. ");
        }
        if (ctx.stretchBiasedPreference()) {
            sb.append("Prioridade em amplitude e alongamento controlado. ");
        }
        if (!ctx.injuryFlags().isEmpty()) {
            String rehabSummary = InjuryRehabCatalog.summarizeActiveRehabProtocols(
                    profile.injuriesLimitations(), ctx.injuryFlags(), AppLanguage.PT_BR
            );
            sb.append("Cuidados articulares ativos: ").append(rehabSummary).append(". ");
        }
        if (!ctx.practicedSports().isEmpty()) {
            sb.append("Preparação esportiva para ")
                    .append(SportsPerformanceCatalog.joinSportNames(ctx.practicedSports(), AppLanguage.PT_BR))
                    .append(": exercícios de transferência, mobilidade e proteção articular incluídos. ");
        }
        if (ctx.hypertensionCaution()) {
            sb.append("Atenção à respiração: mantenha fluxo contínuo sem prender o ar nas repetições. ");
        }
        if (ctx.recentSedentary()) {
            sb.append("Readaptação gradual ativa para um retorno seguro e progressivo. ");
        }
        if (ctx.cardioCaution()) {
            sb.append("Intensidade moderada e segura; recomendamos acompanhamento médico. ");
        }
        if (ctx.medicalProfile() != null && ctx.medicalProfile().mastersOsteogenesisMode()) {
            sb.append("Foco longevidade 50+: estímulo seguro para força, equilíbrio e saúde óssea. ");
        } else if (ctx.medicalProfile() != null && ctx.medicalProfile().highBmiJointOffload()) {
            sb.append("Seleção de baixo impacto para proteger joelhos e coluna. ");
        }

        sb.append("Descanso: ").append(rest.compoundRest()).append("s principais / ")
                .append(rest.accessoryRest()).append("s acessórios");
        List<String> restNotes = new ArrayList<>();
        if (rest.ageAdjustment() > 0) {
            restNotes.add("+" + rest.ageAdjustment() + "s idade");
        }
        if (rest.recoveryAdjustment() > 0) {
            restNotes.add("+" + rest.recoveryAdjustment() + "s recuperação");
        }
        if (rest.bmiCompoundAdjustment() > 0) {
            restNotes.add("+" + rest.bmiCompoundAdjustment() + "s IMC >= 30");
        }
        if (rest.durationAdjustment() < 0) {
            restNotes.add(rest.durationAdjustment() + "s sessão curta");
        }
        if (!restNotes.isEmpty()) {
            sb.append(" (").append(String.join(", ", restNotes)).append(")");
        }
        sb.append(". ");

        if (ctx.recoveryRestricted()) {
            sb.append("Como sua recuperação pede cuidado, mantivemos séries limpas.");
        } else if (!advancedModesAllowed) {
            sb.append("Séries tradicionais para evoluir carga com técnica.");
        } else if (usedClusterMode && usedRestPauseMode) {
            sb.append("Cluster nos compostos e Rest-Pause/Myo-Reps em acessórios seguros.");
        } else if (usedClusterMode) {
            sb.append("Cluster nos compostos principais para sustentar cargas altas.");
        } else if (usedRestPauseMode) {
            sb.append("Rest-Pause/Myo-Reps em acessórios seguros para otimizar o tempo.");
        } else if (usedTechniques.contains(TrainingTechnique.LENGTHENED_PARTIALS)) {
            sb.append("Parciais no alongamento em isoladores seguros.");
        } else if (usedTechniques.contains(TrainingTechnique.SUPER_SET)) {
            sb.append("Bi-sets em acessórios para manter o ritmo.");
        } else {
            sb.append("Séries tradicionais calibradas para progressão constante.");
        }
        return sb.toString();
    }

    private static String translateFocusAreaPt(String focusArea) {
        return switch (focusArea) {
            case "LEGS_GLUTES" -> "pernas e glúteos";
            case "CHEST_SHOULDERS" -> "peitoral e ombros";
            case "BACK_POSTURE" -> "costas e postura";
            case "ARMS" -> "braços (bíceps e tríceps)";
            case "CORE_ABS" -> "abdômen e core";
            default -> "desenvolvimento equilibrado";
        };
    }

    private static String translateEquipmentAccessPt(EquipmentAccess access) {
        return switch (access) {
            case HOME_DUMBBELLS -> "treino em casa com halteres";
            case HOME_BARBELL -> "treino em casa com barra e halteres";
            case CALISTHENICS -> "peso corporal em casa";
            case MINIMAL_BANDS -> "elásticos e peso corporal";
            case FULL_GYM -> "academia completa";
        };
    }

    private String buildRationaleEn(
            BiometricProfileInput profile,
            ResolvedContext ctx,
            BigDecimal bmi,
            SplitSelection splitSelection,
            RestCalibration rest,
            boolean advancedModesAllowed,
            boolean usedClusterMode,
            boolean usedRestPauseMode,
            Set<TrainingTechnique> usedTechniques,
            int maxEstimatedMinutes
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("Profile analyzed: ")
                .append(profile.age()).append(" yrs, ")
                .append(translateSex(profile.sex(), AppLanguage.EN)).append(", ")
                .append(profile.weightKg().stripTrailingZeros().toPlainString()).append(" kg, ")
                .append(profile.heightCm().stripTrailingZeros().toPlainString()).append(" cm (BMI ")
                .append(bmi.toPlainString()).append("), ")
                .append(translateLevel(profile.fitnessLevel(), AppLanguage.EN).toLowerCase(Locale.ROOT))
                .append(" level, capped at ").append(profile.sessionDurationMinutes())
                .append(" minutes per session. ");

        sb.append("Selected split: ").append(translateSplitType(splitSelection.splitType(), AppLanguage.EN))
                .append(" across ").append(splitSelection.daysPerWeek())
                .append(" weekly sessions to optimize stimulus frequency and recovery. ");

        if ("LONG_FEMURS".equals(ctx.leverArms()) || ctx.lowAxialPreference()) {
            sb.append("Ergonomic calibration active: lowered lower-back loading and prioritized comfortable, high-return movements such as leg press, supported machines, and unilateral work. ");
        }
        if (ctx.stretchBiasedPreference()) {
            sb.append("Full-range stretch emphasis active: prioritized deep-stretch exercises and Lengthened Partials on safe isolations. ");
        }
        if (ctx.mandatoryUnilateral()) {
            sb.append("Single-side work integrated to balance left/right strength differences. ");
        }
        if (ctx.warmupDrillCount() > 0) {
            sb.append("Scientific warm-up & mobility active: prepended ").append(ctx.warmupDrillCount())
                    .append(" joint-prep drill(s) at the start of every training day. ");
        }
        if (ctx.equipmentAccess() != EquipmentAccess.FULL_GYM) {
            sb.append("Catalog filtered for ").append(ctx.equipmentAccess().name()).append(" equipment access. ");
        }
        if (!ctx.injuryFlags().isEmpty()) {
            sb.append("Joint injury guardrails applied to protect sensitive joints. ");
        }

        sb.append("Rest intervals calibrated to ").append(rest.compoundRest())
                .append("s on main compounds and ").append(rest.accessoryRest()).append("s on accessories (target ")
                .append(effortCue(ctx, profile, AppLanguage.EN)).append("). ");

        if (ctx.recoveryRestricted()) {
            sb.append("Physiological recovery guardrail active: extreme fatigue methods blocked in favor of clean straight sets and controlled tempo. ");
        } else if (usedClusterMode || usedRestPauseMode) {
            sb.append("Advanced set density applied cleanly (CLUSTER / REST_PAUSE / MYO_REPS) within safe exercise categories. ");
        } else if (usedTechniques.contains(TrainingTechnique.LENGTHENED_PARTIALS)) {
            sb.append("Lengthened Partials applied on stretch-focused safe accessories. ");
        }

        sb.append("Every training day fits your ").append(profile.sessionDurationMinutes())
                .append("-minute budget with warm-up and transitions included (peak estimated session: ")
                .append(maxEstimatedMinutes).append(" min).");
        return sb.toString();
    }

    private String buildRationaleEs(
            BiometricProfileInput profile,
            ResolvedContext ctx,
            BigDecimal bmi,
            SplitSelection splitSelection,
            RestCalibration rest,
            boolean advancedModesAllowed,
            boolean usedClusterMode,
            boolean usedRestPauseMode,
            Set<TrainingTechnique> usedTechniques,
            int maxEstimatedMinutes
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("Perfil analizado: ")
                .append(profile.age()).append(" años, sexo ")
                .append(translateSex(profile.sex(), AppLanguage.ES)).append(", ")
                .append(profile.weightKg().stripTrailingZeros().toPlainString()).append(" kg, ")
                .append(profile.heightCm().stripTrailingZeros().toPlainString()).append(" cm (IMC ")
                .append(bmi.toPlainString()).append("), nivel ")
                .append(translateLevel(profile.fitnessLevel(), AppLanguage.ES).toLowerCase(Locale.ROOT))
                .append(" y límite de ").append(profile.sessionDurationMinutes())
                .append(" minutos por sesión. ");

        sb.append("División seleccionada: ").append(translateSplitType(splitSelection.splitType(), AppLanguage.ES))
                .append(" en ").append(splitSelection.daysPerWeek())
                .append(" sesiones semanales para optimizar frecuencia y recuperación. ");

        if ("LONG_FEMURS".equals(ctx.leverArms()) || ctx.lowAxialPreference()) {
            sb.append("Ajuste ergonómico activo: reducimos la carga sobre la columna priorizando ejercicios cómodos y eficientes como prensa de piernas, máquinas apoyadas y trabajo unilateral. ");
        }
        if (ctx.stretchBiasedPreference()) {
            sb.append("Énfasis en recorrido completo y estiramiento controlado: priorizamos ejercicios con mayor tensión al estirar y Parciales Estiradas en aislados seguros. ");
        }
        if (ctx.mandatoryUnilateral()) {
            sb.append("Trabajo unilateral integrado para equilibrar la fuerza entre ambos lados. ");
        }
        if (ctx.warmupDrillCount() > 0) {
            sb.append("Calentamiento científico y movilidad activos: añadimos ").append(ctx.warmupDrillCount())
                    .append(" ejercicio(s) preparatorio(s) al inicio de cada sesión. ");
        }
        if (ctx.equipmentAccess() != EquipmentAccess.FULL_GYM) {
            sb.append("Catálogo filtrado para el perfil de equipo ").append(ctx.equipmentAccess().name()).append(". ");
        }
        if (!ctx.injuryFlags().isEmpty()) {
            sb.append("Restricciones articulares aplicadas para proteger zonas sensibles. ");
        }

        sb.append("Descansos calibrados en ").append(rest.compoundRest())
                .append("s para compuestos principales y ").append(rest.accessoryRest()).append("s para accesorios (esfuerzo objetivo: ")
                .append(effortCue(ctx, profile, AppLanguage.ES)).append("). ");

        if (ctx.recoveryRestricted()) {
            sb.append("Regla de protección fisiológica activa: técnicas de fatiga extrema bloqueadas en favor de series rectas y cadencia controlada. ");
        } else if (usedClusterMode || usedRestPauseMode) {
            sb.append("Técnicas de densidad avanzada aplicadas con seguridad (CLUSTER / REST_PAUSE / MYO_REPS). ");
        } else if (usedTechniques.contains(TrainingTechnique.LENGTHENED_PARTIALS)) {
            sb.append("Parciales Estiradas aplicadas en accesorios seguros con sesgo de estiramiento. ");
        }

        sb.append("Cada sesión respeta tu límite de ").append(profile.sessionDurationMinutes())
                .append(" minutos con calentamiento y transiciones incluidos (máximo estimado: ")
                .append(maxEstimatedMinutes).append(" min).");
        return sb.toString();
    }

    private String translateLevel(FitnessLevel level, AppLanguage l) {
        return switch (level) {
            case BEGINNER -> tr(l, "Iniciante", "Beginner", "Principiante");
            case INTERMEDIATE -> tr(l, "Intermediário", "Intermediate", "Intermedio");
            case ADVANCED -> tr(l, "Avançado", "Advanced", "Avanzado");
        };
    }

    private String translateSex(Sex sex, AppLanguage l) {
        return switch (sex) {
            case MALE -> tr(l, "masculino", "male", "masculino");
            case FEMALE -> tr(l, "feminino", "female", "femenino");
            case OTHER -> tr(l, "outro", "other", "otro");
            case PREFER_NOT_TO_SAY -> tr(l, "não informado", "undisclosed", "no informado");
        };
    }

    private String translateSplitType(SplitType splitType, AppLanguage l) {
        return switch (splitType) {
            case FULL_BODY -> tr(l, "Full Body", "Full Body", "Cuerpo Completo");
            case AB -> tr(l, "AB Clássico", "Classic AB", "AB Clásico");
            case UPPER_LOWER -> tr(l, "Upper/Lower", "Upper/Lower", "Torso/Pierna");
            case ABC, THREE_DAYS -> tr(l, "ABC (3 dias)", "ABC (3 days)", "ABC (3 días)");
            case ABCD -> tr(l, "ABCD (4 dias)", "ABCD (4 days)", "ABCD (4 días)");
            case ABCDE -> tr(l, "ABCDE (5 dias)", "ABCDE (5 days)", "ABCDE (5 días)");
            case FIVE_DAYS, PPLUL -> tr(l, "PPL + Upper/Lower (5 dias)", "PPL + Upper/Lower (5 days)", "PPL + Torso/Pierna (5 días)");
            case PUSH_PULL_LEGS -> tr(l, "Push/Pull/Legs", "Push/Pull/Legs", "Empuje/Tirón/Piernas");
            case ARNOLD_SPLIT -> "Arnold Split";
            case TORSO_LIMBS -> tr(l, "Torso/Limbs", "Torso/Limbs", "Torso/Extremidades");
            case ANTERIOR_POSTERIOR -> "Anterior/Posterior";
            case HLM -> tr(l, "HLM (Heavy/Light/Medium)", "HLM (Heavy/Light/Medium)", "HLM (Pesado/Ligero/Moderado)");
            case SPECIALIZATION -> tr(l, "Especialização", "Specialization", "Especialización");
            case CUSTOM -> tr(l, "Personalizado", "Custom", "Personalizado");
        };
    }

    private String translateMuscleGroup(MuscleGroup group, AppLanguage l) {
        return switch (group) {
            case CHEST -> tr(l, "Peitoral", "Chest", "Pecho");
            case BACK_VERTICAL, BACK_HORIZONTAL, BACK_ANY -> tr(l, "Costas", "Back", "Espalda");
            case QUADS -> tr(l, "Quadríceps", "Quadriceps", "Cuádriceps");
            case HAMSTRINGS_GLUTES, LOWER_ANY -> tr(l, "Posteriores e Glúteos", "Hamstrings & Glutes", "Isquiotibiales y Glúteos");
            case SHOULDERS_PRESS, SHOULDERS_ISOLATION, SHOULDERS_ANY -> tr(l, "Ombros", "Shoulders", "Hombros");
            case BICEPS -> tr(l, "Bíceps", "Biceps", "Bíceps");
            case TRICEPS -> tr(l, "Tríceps", "Triceps", "Tríceps");
            case CALVES -> tr(l, "Panturrilhas", "Calves", "Pantorrillas");
            case CORE -> "Core";
            case FOREARMS -> tr(l, "Antebraços", "Forearms", "Antebrazos");
            case CARDIO -> tr(l, "Condicionamento", "Conditioning", "Acondicionamiento");
        };
    }

    private static String tr(AppLanguage lang, String pt, String en, String es) {
        return switch (lang) {
            case PT_BR -> pt;
            case EN -> en;
            case ES -> es;
        };
    }

    private enum MobilityArea {
        SHOULDERS,
        HIPS_SPINE,
        KNEES,
        ANKLES
    }

    private enum IntensityTag {
        STANDARD,
        HEAVY,
        LIGHT,
        MEDIUM
    }

    private enum MuscleGroup {
        CHEST,
        BACK_VERTICAL,
        BACK_HORIZONTAL,
        BACK_ANY,
        QUADS,
        HAMSTRINGS_GLUTES,
        LOWER_ANY,
        SHOULDERS_PRESS,
        SHOULDERS_ISOLATION,
        SHOULDERS_ANY,
        BICEPS,
        TRICEPS,
        CALVES,
        CORE,
        FOREARMS,
        CARDIO
    }

    private record ResolvedContext(
            TrainingGoal goal,
            EquipmentAccess equipmentAccess,
            StressLevel stressLevel,
            RecoveryCapacity recoveryCapacity,
            BigDecimal sleepHours,
            boolean lowSleep,
            boolean recoveryRestricted,
            boolean conservativeTechniquesRequested,
            boolean highCadenceFocus,
            boolean shortDurationDensity,
            boolean lowSorenessTolerance,
            Set<InjuryArea> injuryFlags,
            List<MuscleGroup> priorityMuscles,
            SplitType preferredSplit,
            Integer effectiveDays,
            boolean favorMachinesFromQuestionnaire,
            boolean favorFreeWeightsFromQuestionnaire,
            String leverArms,
            String fiberProfile,
            String axialTolerance,
            String rirIntensity,
            String resistanceCurve,
            String domsMrv,
            String progressionStyle,
            String sessionDensity,
            boolean lowAxialPreference,
            boolean highAxialPreference,
            boolean stretchBiasedPreference,
            boolean peakContractionPreference,
            boolean pureStrengthPreference,
            boolean mandatoryUnilateral,
            boolean earlyMorningChrono,
            boolean restrictedOverhead,
            boolean limitedAnkle,
            String lowerDominance,
            boolean gripLimited,
            boolean pressTricepsTakeover,
            boolean upperChestLag,
            String backEmphasis,
            String deltEmphasis,
            String posteriorEmphasis,
            String plateauHistory,
            boolean metabolicPump,
            boolean prehabCuff,
            String coreBias,
            boolean minimalistMastery,
            boolean explicitAutoFromQuestionnaire,
            String focusArea,
            String intensityStyle,
            String warmupPref,
            int warmupDrillCount,
            Set<MobilityArea> mobilityAreas,
            String cardioConditioning,
            String sessionPace,
            boolean highVarietyRequested,
            String weakPointUpper,
            String weakPointLower,
            String corePriority,
            String scheduleConsistency,
            String environmentMode,
            int effectiveDurationMinutes,
            boolean recentSedentary,
            boolean hypertensionCaution,
            boolean cardioCaution,
            boolean postInjuryRehab,
            boolean gluteMediusValgus,
            boolean scapularWeakLink,
            String progressionModel,
            List<SportProfile> practicedSports,
            String sportFocus,
            boolean sportLowerConcurrentGuard,
            MedicalTrainingProfile medicalProfile
    ) {
    }

    private record ClassifiedExercise(
            Exercise exercise,
            MuscleGroup primaryGroup,
            BiomechanicsProfile biomechanics,
            KinesiologyProfile kinesiology
    ) {
        boolean compound() {
            return biomechanics.compound();
        }

        ExerciseTypeCategory exerciseTypeCategory() {
            return biomechanics.exerciseTypeCategory();
        }

        boolean highDemandBodyweight() {
            return biomechanics.highDemandBodyweight();
        }

        boolean heavyAxialBarbell() {
            return biomechanics.heavyAxialBarbell();
        }

        boolean barbellSquatOrDeadlift() {
            return biomechanics.barbellSquatOrDeadlift();
        }

        boolean matches(MuscleGroup requested) {
            if (primaryGroup == requested) {
                return true;
            }
            return switch (requested) {
                case BACK_ANY -> primaryGroup == MuscleGroup.BACK_VERTICAL || primaryGroup == MuscleGroup.BACK_HORIZONTAL;
                case LOWER_ANY -> primaryGroup == MuscleGroup.QUADS || primaryGroup == MuscleGroup.HAMSTRINGS_GLUTES;
                case SHOULDERS_ANY -> primaryGroup == MuscleGroup.SHOULDERS_PRESS || primaryGroup == MuscleGroup.SHOULDERS_ISOLATION;
                default -> false;
            };
        }
    }

    private record SlotSpec(
            List<MuscleGroup> candidateGroups,
            boolean compoundSlot,
            boolean primaryClusterEligible,
            boolean restPauseEligible
    ) {
        static SlotSpec primaryCompound(MuscleGroup... groups) {
            return new SlotSpec(List.of(groups), true, true, false);
        }

        static SlotSpec compound(MuscleGroup... groups) {
            return new SlotSpec(List.of(groups), true, false, false);
        }

        static SlotSpec restPauseAccessory(MuscleGroup... groups) {
            return new SlotSpec(List.of(groups), false, false, true);
        }

        static SlotSpec accessory(MuscleGroup... groups) {
            return new SlotSpec(List.of(groups), false, false, false);
        }
    }

    private record DayBlueprint(
            int dayOfWeek,
            String name,
            String notes,
            List<SlotSpec> slots,
            IntensityTag intensityTag,
            boolean supersetFriendly
    ) {
    }

    private record SplitSelection(
            SplitType splitType,
            int daysPerWeek,
            boolean explicitlyRequested
    ) {
    }

    private record RestCalibration(
            int compoundRest,
            int accessoryRest,
            int ageAdjustment,
            int recoveryAdjustment,
            int bmiCompoundAdjustment,
            int durationAdjustment
    ) {
    }

    private record BuiltDayResult(
            GeneratedDay day,
            boolean usedCluster,
            boolean usedRestPause,
            Set<TrainingTechnique> techniquesUsed
    ) {
    }

    private static final class DraftItem {
        final ClassifiedExercise exercise;
        final boolean compound;
        final boolean primaryCompound;
        final boolean warmupDrill;
        final SetMode setMode;
        final TrainingTechnique trainingTechnique;
        final String cadence;
        final String supersetGroup;
        final int setsCount;
        final String repsTarget;
        final Integer workSeconds;
        final int restSeconds;
        final Integer intraRestSeconds;
        final Integer clustersPerSet;
        final String notes;

        DraftItem(
                ClassifiedExercise exercise,
                boolean compound,
                boolean primaryCompound,
                SetMode setMode,
                TrainingTechnique trainingTechnique,
                String cadence,
                String supersetGroup,
                int setsCount,
                String repsTarget,
                int restSeconds,
                Integer intraRestSeconds,
                Integer clustersPerSet,
                String notes
        ) {
            this(
                    exercise,
                    compound,
                    primaryCompound,
                    false,
                    setMode,
                    trainingTechnique,
                    cadence,
                    supersetGroup,
                    setsCount,
                    repsTarget,
                    null,
                    restSeconds,
                    intraRestSeconds,
                    clustersPerSet,
                    notes
            );
        }

        DraftItem(
                ClassifiedExercise exercise,
                boolean compound,
                boolean primaryCompound,
                boolean warmupDrill,
                SetMode setMode,
                TrainingTechnique trainingTechnique,
                String cadence,
                String supersetGroup,
                int setsCount,
                String repsTarget,
                Integer workSeconds,
                int restSeconds,
                Integer intraRestSeconds,
                Integer clustersPerSet,
                String notes
        ) {
            this.exercise = exercise;
            this.compound = compound;
            this.primaryCompound = primaryCompound;
            this.warmupDrill = warmupDrill;
            this.setMode = setMode;
            this.trainingTechnique = trainingTechnique;
            this.cadence = cadence;
            this.supersetGroup = supersetGroup;
            this.setsCount = setsCount;
            this.repsTarget = repsTarget;
            this.workSeconds = workSeconds;
            this.restSeconds = restSeconds;
            this.intraRestSeconds = intraRestSeconds;
            this.clustersPerSet = clustersPerSet;
            this.notes = notes;
        }

        DraftItem withSetsCount(int newSetsCount) {
            return new DraftItem(
                    exercise,
                    compound,
                    primaryCompound,
                    warmupDrill,
                    setMode,
                    trainingTechnique,
                    cadence,
                    supersetGroup,
                    newSetsCount,
                    repsTarget,
                    workSeconds,
                    restSeconds,
                    intraRestSeconds,
                    clustersPerSet,
                    notes
            );
        }

        DraftItem asSuperset(String groupLabel, AppLanguage lang) {
            return new DraftItem(
                    exercise,
                    compound,
                    primaryCompound,
                    warmupDrill,
                    SetMode.STANDARD,
                    TrainingTechnique.SUPER_SET,
                    cadence,
                    groupLabel,
                    setsCount,
                    repsTarget,
                    workSeconds,
                    Math.max(45, restSeconds - 15),
                    null,
                    null,
                    tr(lang,
                            "Super-Set (%s): alterne imediatamente com o exercício pareado mantendo técnica limpa.",
                            "Super-Set (%s): alternate immediately with the paired exercise keeping clean form.",
                            "Súper-Serie (%s): alterna de inmediato con el ejercicio emparejado manteniendo técnica limpia."
                    ).formatted(groupLabel)
            );
        }
    }
}
