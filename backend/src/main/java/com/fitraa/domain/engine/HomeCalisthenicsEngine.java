package com.fitraa.domain.engine;

import com.fitraa.domain.engine.ExerciseBiomechanicsClassifier.BiomechanicsProfile;
import com.fitraa.domain.engine.ExerciseBiomechanicsClassifier.MovementPattern;
import com.fitraa.domain.engine.HumanKinesiologyAndExerciseBrain.KinesiologyProfile;
import com.fitraa.domain.engine.HumanKinesiologyAndExerciseBrain.PrepModality;
import com.fitraa.domain.engine.SportsMedicineKnowledgeEngine.MedicalTrainingProfile;
import com.fitraa.domain.engine.SportsPerformanceCatalog.SportProfile;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.CustomWorkoutItemSpec;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.TrainingTechnique;
import com.fitraa.domain.model.User;
import com.fitraa.domain.model.WorkoutItem;
import com.fitraa.domain.model.WorkoutItemRole;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Pure-domain calisthenics substitution engine ("Treino em Casa").
 *
 * Converts a scheduled gym workout into biomechanically equivalent bodyweight
 * exercises so the user can train at home on holidays, closed-gym days, or travel
 * without modifying their permanent gym split.
 */
public final class HomeCalisthenicsEngine {

    private static final Set<String> EXCLUDED_HOME_EN_KEYWORDS = Set.of(
            "pull-up", "pull up", "chin-up", "chin up", "chin", "hanging", "parallel",
            "bar", "ring", "chair", "cable", "machine", "lever", "sled", "smith",
            "barbell", "dumbbell", "kettlebell", "band", "trx", "suspend", "strap",
            "rack", "cage", "roller", "wheel", "bosu", "ball", "bench", "dip",
            "inverted row", "assisted", "weighted", "platform", "staircase", "box",
            "towel", "balance board", "muscle up", "muscle-up", "handstand", "planche",
            "flag", "skin the cat", "stalder", "elevator", "glute-ham", "inverse leg",
            "stretch", "yoga", "pose", "jump", "plyo", "clap", "burpee", "sprint",
            "boxing", "hook", "curtsey", "curtsy", "potty", "sissy", "crab", "frog",
            "bear", "spider", "archer", "pistol", "quick feet", "toe touch", "circle",
            "ankle", "l-sit", "kick out", "swimmer", "hug keen", "maltese", "wipers",
            "janda", "wind", "bottoms-up", "groin", "butt-ups", "single arm", "one arm",
            "push and pull"
    );

    private static final Set<String> EXCLUDED_HOME_PT_KEYWORDS = Set.of(
            "máquina", "maquina", "polia", "barra", "halter", "paralelas", "argolas",
            "suspensão", "suspensao", "elástico", "elastico", "banco", "cadeira",
            "alongamento", "salto", "pliométric", "pliometric", "parada de mão",
            "parada de mao", "alças", "alcas", "toalha", "escada"
    );

    private static final List<String> GOLD_HOME_STAPLES = List.of(
            "push-up", "incline push-up", "decline push-up", "diamond push-up",
            "wide hand push up", "close-grip push-up", "kneeling push-up",
            "pike-to-cobra push-up", "pike push-up", "body-up",
            "bodyweight kneeling triceps extension", "shoulder tap push-up",
            "scapula push-up", "elbow lift - reverse push-up",
            "bodyweight standing row", "bodyweight squatting row", "hyperextension",
            "biceps leg concentration curl", "bodyweight side lying biceps curl",
            "bodyweight squat", "air squat", "split squats", "split squat",
            "forward lunge", "walking lunge", "reverse lunge", "squat to overhead reach",
            "low glute bridge on floor", "glute bridge march", "glute bridge",
            "single leg bridge with outstretched leg", "rear decline bridge",
            "pelvic tilt into bridge", "side bridge hip abduction",
            "bodyweight standing calf raise", "one leg floor calf raise", "standing calves",
            "plank", "side plank", "front plank with twist", "dead bug",
            "crunch floor", "curl-up", "cross body crunch", "lying leg-hip raise",
            "bridge - mountain climber", "oblique crunches floor", "v-sit on floor"
    );

    public record HomeSwapPreview(
            String title,
            String whyItExists,
            String howItWorks,
            List<SwappedExercisePreview> swaps,
            List<CustomWorkoutItemSpec> customItems
    ) {
    }

    public record SwappedExercisePreview(
            UUID originalExerciseId,
            String originalExerciseName,
            UUID homeExerciseId,
            String homeExerciseName,
            String targetMuscle,
            int setsCount,
            String repsTarget,
            int restSeconds,
            String cadence,
            String swapReason
    ) {
    }

    private HomeCalisthenicsEngine() {
    }

    public static HomeSwapPreview buildHomeSwap(
            String originalDayName,
            List<WorkoutItem> gymItems,
            Map<UUID, Exercise> exercisesById,
            List<Exercise> fullCatalog,
            AppLanguage language
    ) {
        return buildHomeSwap(originalDayName, gymItems, exercisesById, fullCatalog, language, List.of());
    }

    public static HomeSwapPreview buildHomeSwap(
            String originalDayName,
            List<WorkoutItem> gymItems,
            Map<UUID, Exercise> exercisesById,
            List<Exercise> fullCatalog,
            AppLanguage language,
            Collection<String> injuries
    ) {
        return buildHomeSwap(originalDayName, gymItems, exercisesById, fullCatalog, language, injuries, List.of());
    }

    public static HomeSwapPreview buildHomeSwap(
            String originalDayName,
            List<WorkoutItem> gymItems,
            Map<UUID, Exercise> exercisesById,
            List<Exercise> fullCatalog,
            AppLanguage language,
            Collection<String> injuries,
            Collection<String> homeEquipment
    ) {
        return buildHomeSwap(originalDayName, gymItems, exercisesById, fullCatalog, language, injuries, homeEquipment, null);
    }

    public static HomeSwapPreview buildHomeSwap(
            String originalDayName,
            List<WorkoutItem> gymItems,
            Map<UUID, Exercise> exercisesById,
            List<Exercise> fullCatalog,
            AppLanguage language,
            User user
    ) {
        return buildHomeSwap(
                originalDayName,
                gymItems,
                exercisesById,
                fullCatalog,
                language,
                user != null ? user.getInjuriesLimitations() : List.of(),
                user != null ? user.getHomeEquipment() : List.of(),
                user
        );
    }

    private static HomeSwapPreview buildHomeSwap(
            String originalDayName,
            List<WorkoutItem> gymItems,
            Map<UUID, Exercise> exercisesById,
            List<Exercise> fullCatalog,
            AppLanguage language,
            Collection<String> injuries,
            Collection<String> homeEquipment,
            User user
    ) {
        AppLanguage lang = language != null ? language : AppLanguage.PT_BR;
        Set<InjuryGuardrailEngine.InjuryArea> injuryAreas = InjuryGuardrailEngine.parseFlags(injuries);
        Set<String> normalizedHomeGear = EquipmentCatalog.normalizeSet(homeEquipment);
        boolean hasCustomHomeGear = !normalizedHomeGear.isEmpty();
        MedicalTrainingProfile med = SportsMedicineKnowledgeEngine.evaluateForUser(user);
        List<SportProfile> practicedSports = SportsPerformanceCatalog.parseSports(
                user != null ? user.getPracticedSports() : List.of()
        );
        String sportFocus = SportsPerformanceCatalog.normalizeSportFocus(
                user != null ? user.getSportFocus() : null
        );

        List<Exercise> rawHomePool = fullCatalog.stream()
                .filter(e -> hasCustomHomeGear
                        ? EquipmentCatalog.isAllowedAtHome(e, normalizedHomeGear)
                        : isZeroEquipmentHomeExercise(e))
                .filter(e -> !normalize(e.getNameEn()).contains("stretch") && !normalize(e.getNameEn()).contains("circles"))
                .sorted(Comparator.comparing(Exercise::getExternalId))
                .toList();
        List<Exercise> safeHomePool = rawHomePool.stream()
                .filter(e -> {
                    BiomechanicsProfile b = ExerciseBiomechanicsClassifier.classify(e);
                    if (!injuryAreas.isEmpty() && InjuryGuardrailEngine.isContraindicated(e, b, injuryAreas, false)) {
                        return false;
                    }
                    return SportsMedicineKnowledgeEngine.scoreMedicalSuitability(e, b, med) > -65;
                })
                .toList();
        List<Exercise> homePool = safeHomePool.size() >= 4 ? safeHomePool : rawHomePool;

        if (homePool.isEmpty()) {
            // Minimal safe fallback only for tiny synthetic test catalogs (never gym machines/weights)
            homePool = fullCatalog.stream()
                    .filter(e -> "body weight".equalsIgnoreCase(e.getEquipment()))
                    .filter(e -> !containsAny(normalize(e.getNameEn()), Set.of("barbell", "dumbbell", "cable", "machine", "lever", "sled", "smith", "pull-up", "chin-up", "hanging", "parallel", "dip")))
                    .toList();
        }

        Set<UUID> usedHomeIds = new HashSet<>();
        List<SwappedExercisePreview> previews = new ArrayList<>();
        List<CustomWorkoutItemSpec> specs = new ArrayList<>();

        List<WorkoutItem> ordered = gymItems.stream()
                .sorted(Comparator.comparingInt(WorkoutItem::getOrderIndex))
                .toList();

        boolean alreadyHasPrepItem = ordered.stream()
                .anyMatch(i -> i.getItemRole() == WorkoutItemRole.MOBILITY || i.getItemRole() == WorkoutItemRole.WARMUP);

        int orderIdx = 0;

        // If user has active injuries OR practices sports (and the day lacks prep), prepend 1 active home mobility drill
        if ((!injuryAreas.isEmpty() || !practicedSports.isEmpty()) && !alreadyHasPrepItem) {
            boolean dayHasLower = ordered.stream().map(i -> exercisesById.get(i.getExerciseId()))
                    .filter(e -> e != null)
                    .anyMatch(e -> "upper legs".equalsIgnoreCase(e.getBodyPart()) || "lower legs".equalsIgnoreCase(e.getBodyPart()));
            boolean dayHasUpper = ordered.stream().map(i -> exercisesById.get(i.getExerciseId()))
                    .filter(e -> e != null)
                    .anyMatch(e -> "chest".equalsIgnoreCase(e.getBodyPart()) || "back".equalsIgnoreCase(e.getBodyPart())
                            || "shoulders".equalsIgnoreCase(e.getBodyPart()) || "upper arms".equalsIgnoreCase(e.getBodyPart()));
            Exercise prepOpener = !injuryAreas.isEmpty()
                    ? findHomeRehabOpener(fullCatalog, normalizedHomeGear, injuryAreas, dayHasLower, dayHasUpper)
                    : findHomeSportMobilityOpener(fullCatalog, normalizedHomeGear, practicedSports, dayHasLower, dayHasUpper);
            if (prepOpener != null) {
                usedHomeIds.add(prepOpener.getId());
                String prepName = pickName(prepOpener, lang);
                String sportLabel = SportsPerformanceCatalog.joinSportNames(practicedSports, lang);
                String prepReason = !injuryAreas.isEmpty()
                        ? switch (lang) {
                            case EN -> "Mobility & joint care adapted for home based on your profile (discomfort ≤ 3/10).";
                            case ES -> "Movilidad y cuidado articular en casa según tu perfil (molestia ≤ 3/10).";
                            case PT_BR -> "Mobilidade e cuidado articular em casa adaptado às suas articulações (sem dor acima de 3/10).";
                        }
                        : switch (lang) {
                            case EN -> "Active home mobility opener tailored for " + sportLabel + ".";
                            case ES -> "Movilidad activa en casa adaptada para " + sportLabel + ".";
                            case PT_BR -> "Mobilidade ativa em casa preparada para seu esporte (" + sportLabel + ").";
                        };
                boolean isHold = normalize(prepOpener.getNameEn()).contains("stretch") || normalize(prepOpener.getNameEn()).contains("plank");
                previews.add(new SwappedExercisePreview(
                        prepOpener.getId(),
                        tr(lang, "Aquecimento e Mobilidade", "Warm-Up & Mobility", "Calentamiento y Movilidad"),
                        prepOpener.getId(),
                        prepName,
                        prepOpener.getTargetMuscle(),
                        2,
                        isHold ? "30s" : "12-15",
                        30,
                        isHold ? "ISOMETRIA" : "3-1-2-0",
                        prepReason
                ));
                specs.add(new CustomWorkoutItemSpec(
                        UUID.randomUUID(),
                        prepOpener.getId(),
                        orderIdx++,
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
                        prepReason,
                        null
                ));
            }
        }

        for (WorkoutItem item : ordered) {
            Exercise orig = exercisesById.get(item.getExerciseId());
            if (orig == null) {
                continue;
            }
            boolean isMobilityOrWarmupItem = item.getItemRole() == WorkoutItemRole.MOBILITY
                    || item.getItemRole() == WorkoutItemRole.WARMUP;
            Exercise replacement = isMobilityOrWarmupItem
                    ? findBestHomePrepMatch(orig, fullCatalog, usedHomeIds, normalizedHomeGear, injuryAreas, practicedSports)
                    : findBestHomeMatch(orig, homePool, usedHomeIds, normalizedHomeGear, injuryAreas, practicedSports, sportFocus, med);
            if (replacement == null) {
                replacement = findBestHomeMatch(orig, homePool, usedHomeIds, normalizedHomeGear, injuryAreas, practicedSports, sportFocus, med);
            }
            if (replacement == null) {
                continue;
            }
            usedHomeIds.add(replacement.getId());

            String origName = pickName(orig, lang);
            String homeName = pickName(replacement, lang);
            boolean isIsometric = isIsometricHold(replacement);
            boolean usesHomeWeight = !"body weight".equalsIgnoreCase(replacement.getEquipment());
            String repsTarget = isMobilityOrWarmupItem
                    ? (isIsometric ? "30s" : item.getRepsTarget())
                    : (isIsometric ? "35-45s" : (usesHomeWeight ? item.getRepsTarget() : calibrateHomeReps(item.getRepsTarget())));
            String cadence = isIsometric ? "ISOMETRIA" : (usesHomeWeight ? "2-1-1-0" : "3-1-1-0");
            int baseRest = isMobilityOrWarmupItem
                    ? 30
                    : (usesHomeWeight
                        ? Math.min(120, Math.max(60, item.getRestSeconds()))
                        : Math.min(90, Math.max(45, item.getRestSeconds() - 15)));
            int restSeconds = Math.max(30, Math.min(150, baseRest + (isMobilityOrWarmupItem ? 0 : med.extraInterSetRestSeconds())));
            int setsCount = Math.max(2, Math.min(5, item.getSetsCount()));

            String medicalBreathCue = (!isMobilityOrWarmupItem && med.hypertensionGuard())
                    ? (lang == AppLanguage.PT_BR ? " Expire na fase de força sem prender o ar." : " Exhale during exertion without breath-holding.")
                    : "";

            String reason = isMobilityOrWarmupItem
                    ? tr(lang,
                            "Mobilidade/preparo em casa preservando a preparação articular de " + origName + ".",
                            "Home mobility/warm-up swap preserving joint preparation from " + origName + ".",
                            "Movilidad/calentamiento en casa equivalente a " + origName + ".")
                    : (usesHomeWeight
                            ? switch (lang) {
                                case EN -> "Home equivalent of " + origName + " using your configured home gear (" + replacement.getEquipment() + ")." + medicalBreathCue;
                                case ES -> "Equivalente en casa de " + origName + " usando tu equipo configurado (" + replacement.getEquipment() + ")." + medicalBreathCue;
                                case PT_BR -> "Equivalente em casa de " + origName + " aproveitando seus equipamentos cadastrados em Configurar Casa." + medicalBreathCue;
                            }
                            : switch (lang) {
                                case EN -> "Bodyweight equivalent of " + origName + " targeting " + replacement.getTargetMuscle()
                                        + " with controlled 3-1-1-0 tempo." + medicalBreathCue;
                                case ES -> "Equivalente calisténico de " + origName + " enfocando el mismo patrón motor con cadencia controlada 3-1-1-0." + medicalBreathCue;
                                case PT_BR -> "Equivalente calistênico de " + origName
                                        + ", preservando o padrão de movimento e o estímulo muscular com cadência controlada 3-1-1-0." + medicalBreathCue;
                            });

            previews.add(new SwappedExercisePreview(
                    orig.getId(),
                    origName,
                    replacement.getId(),
                    homeName,
                    replacement.getTargetMuscle(),
                    setsCount,
                    repsTarget,
                    restSeconds,
                    cadence,
                    reason
            ));

            specs.add(new CustomWorkoutItemSpec(
                    UUID.randomUUID(),
                    replacement.getId(),
                    orderIdx++,
                    SetMode.STANDARD,
                    usesHomeWeight ? TrainingTechnique.STRAIGHT_SETS : TrainingTechnique.TEMPO_TRAINING,
                    cadence,
                    null,
                    setsCount,
                    repsTarget,
                    isIsometric ? 40 : 45,
                    restSeconds,
                    null,
                    null,
                    null,
                    reason,
                    origName
            ));
        }

        String dayLabel = (originalDayName != null && !originalDayName.isBlank()) ? originalDayName : "Treino do Dia";
        String title = switch (lang) {
            case EN -> "Home Workout — " + dayLabel;
            case ES -> "Entreno en Casa — " + dayLabel;
            case PT_BR -> "Treino em Casa — " + dayLabel;
        };
        String gearSummary = EquipmentCatalog.describeHomeGearSummary(normalizedHomeGear, lang);
        String whyItExists = switch (lang) {
            case EN -> "Built for holidays, closed gyms, travel, or busy days so you never lose consistency or your training streak.";
            case ES -> "Creado para festivos, gimnasios cerrados o viajes: mantienes el estímulo muscular y tu racha activa sin perder el ritmo.";
            case PT_BR -> "Criado para dias de academia fechada, feriados, viagens ou imprevistos — você mantém o estímulo muscular, protege sua evolução e mantém sua sequência de dias ativa usando: " + gearSummary + ".";
        };
        String howItWorks = hasCustomHomeGear
                ? switch (lang) {
                    case EN -> "Each gym exercise is matched to your configured home gear (" + gearSummary + ") plus bodyweight. Your regular gym routine stays untouched.";
                    case ES -> "Cada ejercicio se adapta usando tu equipamiento de casa (" + gearSummary + ") y peso corporal. Tu rutina principal queda intacta.";
                    case PT_BR -> "Cada exercício da sua ficha foi adaptado aproveitando seus equipamentos de Configurar Casa (" + gearSummary + ") e peso corporal. Sua rotina principal continua intacta!";
                }
                : switch (lang) {
                    case EN -> "Each gym exercise is swapped for a biomechanically similar bodyweight exercise requiring zero gym equipment and controlled tempo (3-1-1-0). Your regular gym routine stays untouched.";
                    case ES -> "Cada ejercicio de gimnasio se sustituye por su equivalente casero solo con peso corporal y cadencia controlada (3-1-1-0). Tu rutina habitual no se altera.";
                    case PT_BR -> "Cada exercício da sua ficha de academia é trocado hoje por um exercício caseiro usando apenas o peso do próprio corpo (adicione elásticos, halteres ou barra em Configurações → Configurar Casa para liberar mais exercícios). Sua rotina principal continua intacta!";
                };

        return new HomeSwapPreview(title, whyItExists, howItWorks, previews, specs);
    }

    private static Exercise findHomeRehabOpener(
            List<Exercise> fullCatalog,
            Set<String> normalizedHomeGear,
            Set<InjuryGuardrailEngine.InjuryArea> injuryAreas,
            boolean isLowerDay,
            boolean isUpperDay
    ) {
        Exercise best = null;
        int bestScore = 0;
        for (Exercise ex : fullCatalog) {
            if (!EquipmentCatalog.isAllowedAtHome(ex, normalizedHomeGear)) {
                continue;
            }
            if (InjuryGuardrailEngine.isContraindicated(ex, ExerciseBiomechanicsClassifier.classify(ex), injuryAreas, false)) {
                continue;
            }
            int score = InjuryRehabCatalog.scoreRehabWarmupMatch(ex, injuryAreas, isLowerDay, isUpperDay);
            if (score > bestScore) {
                bestScore = score;
                best = ex;
            }
        }
        return best;
    }

    private static Exercise findHomeSportMobilityOpener(
            List<Exercise> fullCatalog,
            Set<String> normalizedHomeGear,
            List<SportProfile> practicedSports,
            boolean isLowerDay,
            boolean isUpperDay
    ) {
        Exercise best = null;
        int bestScore = 0;
        for (Exercise ex : fullCatalog) {
            if (!EquipmentCatalog.isAllowedAtHome(ex, normalizedHomeGear)) {
                continue;
            }
            KinesiologyProfile kin = HumanKinesiologyAndExerciseBrain.analyze(ex);
            if (!kin.isPreWorkoutSafe()) {
                continue;
            }
            int score = SportsPerformanceCatalog.scoreMobilityForSports(ex, practicedSports, isLowerDay, isUpperDay)
                    + (kin.prepModality() == PrepModality.ACTIVE_MOBILITY ? 14 : 6);
            if (score > bestScore) {
                bestScore = score;
                best = ex;
            }
        }
        return best;
    }

    private static Exercise findBestHomePrepMatch(
            Exercise orig,
            List<Exercise> fullCatalog,
            Set<UUID> usedHomeIds,
            Set<String> normalizedHomeGear,
            Set<InjuryGuardrailEngine.InjuryArea> injuryAreas,
            List<SportProfile> practicedSports
    ) {
        if (EquipmentCatalog.isAllowedAtHome(orig, normalizedHomeGear) && !usedHomeIds.contains(orig.getId())) {
            return orig;
        }
        String origTarget = normalize(orig.getTargetMuscle());
        String origBody = normalize(orig.getBodyPart());
        Exercise best = null;
        int bestScore = Integer.MIN_VALUE;
        for (Exercise cand : fullCatalog) {
            if (usedHomeIds.contains(cand.getId()) || !EquipmentCatalog.isAllowedAtHome(cand, normalizedHomeGear)) {
                continue;
            }
            KinesiologyProfile kin = HumanKinesiologyAndExerciseBrain.analyze(cand);
            if (!kin.isPreWorkoutSafe()) {
                continue;
            }
            if (!injuryAreas.isEmpty() && InjuryGuardrailEngine.isContraindicated(cand, ExerciseBiomechanicsClassifier.classify(cand), injuryAreas, false)) {
                continue;
            }
            int score = kin.prepModality() == PrepModality.ACTIVE_MOBILITY ? 40 : 25;
            if (origTarget.equals(normalize(cand.getTargetMuscle()))) score += 50;
            if (origBody.equals(normalize(cand.getBodyPart()))) score += 25;
            if (!practicedSports.isEmpty()) {
                score += SportsPerformanceCatalog.scoreMobilityForSports(cand, practicedSports, true, true) / 2;
            }
            if (score > bestScore) {
                bestScore = score;
                best = cand;
            }
        }
        return best;
    }

    private static Exercise findBestHomeMatch(
            Exercise orig,
            List<Exercise> homePool,
            Set<UUID> usedHomeIds,
            Set<String> normalizedHomeGear,
            Set<InjuryGuardrailEngine.InjuryArea> injuryAreas,
            List<SportProfile> practicedSports,
            String sportFocus,
            MedicalTrainingProfile med
    ) {
        BiomechanicsProfile origBio = ExerciseBiomechanicsClassifier.classify(orig);
        KinesiologyProfile origKin = HumanKinesiologyAndExerciseBrain.analyze(orig);
        MovementPattern origPattern = origBio.movementPattern();
        String origTarget = normalize(orig.getTargetMuscle());
        String origBody = normalize(orig.getBodyPart());
        String origNameLower = normalize(orig.getNameEn());

        // If the original exercise is ALREADY allowed with the user's home gear and unused, keep it!
        boolean origAllowedAtHome = normalizedHomeGear.isEmpty()
                ? isZeroEquipmentHomeExercise(orig)
                : EquipmentCatalog.isAllowedAtHome(orig, normalizedHomeGear);
        boolean origSafe = (injuryAreas.isEmpty()
                || !InjuryGuardrailEngine.isContraindicated(orig, origBio, injuryAreas, false))
                && SportsMedicineKnowledgeEngine.scoreMedicalSuitability(orig, origBio, med) > -65;
        if (origAllowedAtHome && origSafe && !usedHomeIds.contains(orig.getId())) {
            return orig;
        }

        Exercise best = null;
        int bestScore = Integer.MIN_VALUE;

        for (Exercise candidate : homePool) {
            if (usedHomeIds.contains(candidate.getId())) {
                continue;
            }
            BiomechanicsProfile candBio = ExerciseBiomechanicsClassifier.classify(candidate);
            KinesiologyProfile candKin = HumanKinesiologyAndExerciseBrain.analyze(candidate);
            int score = scoreCandidate(origPattern, origTarget, origBody, origNameLower, candidate);
            if (!normalizedHomeGear.isEmpty()) {
                score += EquipmentCatalog.homeEquipmentUtilizationBonus(candidate, normalizedHomeGear);
            }
            if (!injuryAreas.isEmpty()) {
                score += InjuryGuardrailEngine.jointFriendlyBonus(candidate, candBio, injuryAreas);
            }
            if (!practicedSports.isEmpty()) {
                score += SportsPerformanceCatalog.scoreExerciseForSports(candidate, practicedSports, sportFocus) / 2;
            }
            score += SportsMedicineKnowledgeEngine.scoreMedicalSuitability(candidate, candBio, med);
            if (candKin.resistanceCurve() == origKin.resistanceCurve()) {
                score += 10;
            }
            if (score > bestScore) {
                bestScore = score;
                best = candidate;
            }
        }

        // Fallback allowing reuse only if pool exhausted
        if (best == null && !homePool.isEmpty()) {
            best = homePool.get(0);
        }
        return best;
    }

    private static String tr(AppLanguage lang, String pt, String en, String es) {
        if (lang == AppLanguage.EN) return en;
        if (lang == AppLanguage.ES) return es;
        return pt;
    }

    private static int scoreCandidate(
            MovementPattern origPattern,
            String origTarget,
            String origBody,
            String origNameLower,
            Exercise candidate
    ) {
        BiomechanicsProfile candBio = ExerciseBiomechanicsClassifier.classify(candidate);
        String candTarget = normalize(candidate.getTargetMuscle());
        String candBody = normalize(candidate.getBodyPart());
        String candName = normalize(candidate.getNameEn());

        int score = 0;

        // 1. Primary muscle match
        if (candTarget.equals(origTarget)) {
            score += 90;
        } else if (candBody.equals(origBody)) {
            score += 45;
        } else if (isCompatibleMuscle(origTarget, candTarget, candName)) {
            score += 35;
        } else {
            score -= 60;
        }

        // 2. Movement pattern match
        if (candBio.movementPattern() == origPattern) {
            score += 60;
        } else if (isCompatiblePattern(origPattern, candBio.movementPattern())) {
            score += 25;
        }

        // 3. Specific biomechanical angle/variation affinity (pure floor/wall bodyweight only)
        if (origNameLower.contains("incline") && candName.contains("decline push")) {
            score += 40; // Decline push-up targets upper chest just like incline bench!
        } else if (origNameLower.contains("decline") && candName.contains("incline push")) {
            score += 35;
        } else if ((origNameLower.contains("overhead") || origNameLower.contains("shoulder press") || origNameLower.contains("lateral"))
                && (candName.contains("pike") || candName.contains("shoulder tap"))) {
            score += 55;
        } else if ((origNameLower.contains("bench press") || origNameLower.contains("chest press")) && candName.equals("push-up")) {
            score += 50;
        } else if ((origNameLower.contains("tricep") || origNameLower.contains("pushdown") || origNameLower.contains("skull"))
                && (candName.contains("diamond") || candName.contains("close-grip push") || candName.contains("body-up") || candName.contains("kneeling triceps"))) {
            score += 55;
        } else if ((origNameLower.contains("row") || origNameLower.contains("pulldown") || origNameLower.contains("pull-up") || origNameLower.contains("remada"))
                && (candName.contains("elbow lift") || candName.contains("bodyweight standing row") || candName.contains("bodyweight squatting row") || candName.contains("hyperextension"))) {
            score += 55;
        } else if (origNameLower.contains("curl") && "biceps".equals(origTarget)
                && (candName.contains("biceps") || candName.contains("concentration"))) {
            score += 55;
        } else if ((origNameLower.contains("squat") || origNameLower.contains("leg press") || origNameLower.contains("leg extension"))
                && (candName.contains("squat") || candName.contains("lunge") || candName.contains("split squat"))) {
            score += 50;
        } else if ((origNameLower.contains("romanian") || origNameLower.contains("stiff") || origNameLower.contains("leg curl") || origNameLower.contains("hip thrust"))
                && (candName.contains("glute bridge") || candName.contains("bridge") || candName.contains("hyperextension") || candName.contains("single leg"))) {
            score += 55;
        } else if (origNameLower.contains("calf") && candName.contains("calf")) {
            score += 65;
        }

        // 4. Gold-standard calisthenics staple bonus
        for (String staple : GOLD_HOME_STAPLES) {
            if (candName.equals(staple)) {
                score += 40;
                break;
            } else if (candName.contains(staple)) {
                score += 20;
                break;
            }
        }

        // 5. Prefer clean, non-gimmicky home movements (avoid needing pull-up bars if floor options exist, unless back/biceps)
        if (candName.contains("assisted") || candName.contains("weighted")) {
            score -= 40;
        }
        if (candName.length() > 42) {
            score -= 15;
        }

        return score;
    }

    /**
     * Strict predicate for true zero-equipment home bodyweight exercises:
     * floor/wall bodyweight only — NEVER machines, dumbbells, barbells, cables,
     * pull-up bars, parallel bars, rings, benches, or gymnastics bar skills.
     */
    public static boolean isZeroEquipmentHomeExercise(Exercise ex) {
        if (ex == null || !"body weight".equalsIgnoreCase(ex.getEquipment())) {
            return false;
        }
        String bodyPart = normalize(ex.getBodyPart());
        if ("cardio".equals(bodyPart) || "neck".equals(bodyPart)) {
            return false;
        }
        String nameEn = normalize(ex.getNameEn());
        if (nameEn.isBlank() || containsAny(nameEn, EXCLUDED_HOME_EN_KEYWORDS)) {
            return false;
        }
        String namePt = normalize(ex.getNamePt());
        if (containsAny(namePt, EXCLUDED_HOME_PT_KEYWORDS)) {
            return false;
        }
        return true;
    }

    public static boolean isGoldHomeStaple(Exercise ex) {
        if (ex == null) return false;
        String nameEn = normalize(ex.getNameEn());
        for (String staple : GOLD_HOME_STAPLES) {
            if (nameEn.equals(staple) || nameEn.contains(staple)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsAny(String text, Set<String> keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isCompatibleMuscle(String origTarget, String candTarget, String candName) {
        if ("hamstrings".equals(origTarget) && ("glutes".equals(candTarget) || candName.contains("bridge"))) {
            return true;
        }
        if ("quads".equals(origTarget) && "glutes".equals(candTarget)) {
            return true;
        }
        if (("lats".equals(origTarget) || "upper back".equals(origTarget) || "traps".equals(origTarget))
                && ("lats".equals(candTarget) || "upper back".equals(candTarget) || "spine".equals(candTarget))) {
            return true;
        }
        if ("biceps".equals(origTarget) && ("lats".equals(candTarget) || "upper back".equals(candTarget))) {
            return true;
        }
        if ("delts".equals(origTarget) && ("pectorals".equals(candTarget) || "triceps".equals(candTarget))) {
            return true;
        }
        return false;
    }

    private static boolean isCompatiblePattern(MovementPattern a, MovementPattern b) {
        if (a == MovementPattern.KNEE_DOMINANT && b == MovementPattern.UNILATERAL_LEG) return true;
        if (a == MovementPattern.UNILATERAL_LEG && b == MovementPattern.KNEE_DOMINANT) return true;
        if (a == MovementPattern.HIP_HINGE && b == MovementPattern.GLUTE_BRIDGE) return true;
        if (a == MovementPattern.GLUTE_BRIDGE && b == MovementPattern.HIP_HINGE) return true;
        if (a == MovementPattern.VERTICAL_PULL && b == MovementPattern.HORIZONTAL_PULL) return true;
        if (a == MovementPattern.HORIZONTAL_PULL && b == MovementPattern.VERTICAL_PULL) return true;
        if (a == MovementPattern.HORIZONTAL_PUSH && (b == MovementPattern.INCLINE_PUSH || b == MovementPattern.VERTICAL_PUSH)) return true;
        if (a == MovementPattern.INCLINE_PUSH && b == MovementPattern.HORIZONTAL_PUSH) return true;
        return false;
    }

    private static boolean isIsometricHold(Exercise ex) {
        String name = normalize(ex.getNameEn());
        return name.contains("plank") || name.contains("l-sit") || name.contains("wall sit") || name.contains("isometric");
    }

    private static String calibrateHomeReps(String gymReps) {
        if (gymReps != null && gymReps.toLowerCase(Locale.ROOT).contains("s")) {
            return gymReps;
        }
        if (gymReps != null && (gymReps.startsWith("3") || gymReps.startsWith("4") || gymReps.startsWith("5"))) {
            return "10-15";
        }
        return "12-20";
    }

    private static String pickName(Exercise ex, AppLanguage lang) {
        if (lang == AppLanguage.EN) {
            return ex.getNameEn();
        }
        if (lang == AppLanguage.ES && ex.getNameEs() != null && !ex.getNameEs().isBlank()) {
            return ex.getNameEs();
        }
        return ex.getNamePt();
    }

    private static String normalize(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }
}
