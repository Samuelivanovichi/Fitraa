package com.fitraa.domain.engine;

import com.fitraa.domain.engine.ExerciseBiomechanicsClassifier.BiomechanicsProfile;
import com.fitraa.domain.engine.ExerciseBiomechanicsClassifier.MovementPattern;
import com.fitraa.domain.engine.HumanKinesiologyAndExerciseBrain.KinesiologyProfile;
import com.fitraa.domain.engine.HumanKinesiologyAndExerciseBrain.PrepModality;
import com.fitraa.domain.engine.SportsMedicineKnowledgeEngine.MedicalTrainingProfile;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.FitnessLevel;
import com.fitraa.domain.model.Sex;
import com.fitraa.domain.model.User;
import com.fitraa.domain.model.WeightUnit;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

/**
 * Pure domain biomechanical safety evaluator that computes personalized load ceilings
 * and progression safety thresholds for a specific user + exercise + training history.
 * Zero Spring dependencies.
 */
public final class LoadSafetyEvaluator {

    private static final double KG_TO_LB = 2.2046226218;

    public enum RiskLevel {
        SAFE,
        CAUTION,
        HIGH_RISK
    }

    public record LoadSafetyProfile(
            double recommendedMaxWeight,
            double safeProgressionCeiling,
            double cautionThresholdWeight,
            double highRiskThresholdWeight,
            String exerciseRole,
            String unit
    ) {
    }

    public record LoadRiskAssessment(
            RiskLevel riskLevel,
            double candidateWeight,
            double recommendedMaxWeight,
            double safeProgressionCeiling,
            double cautionThresholdWeight,
            double highRiskThresholdWeight,
            String exerciseRole,
            String unit
    ) {
    }

    private LoadSafetyEvaluator() {
    }

    public static LoadSafetyProfile evaluateProfile(
            User user,
            Exercise exercise,
            BigDecimal lastWeight,
            BigDecimal bestWeight,
            int sessionsCount
    ) {
        WeightUnit unit = (user != null && user.getWeightUnit() != null) ? user.getWeightUnit() : WeightUnit.KG;
        Sex sex = user != null ? user.getSex() : null;
        FitnessLevel level = user != null ? user.getFitnessLevel() : null;
        Integer age = user != null ? user.getAge() : null;
        List<String> injuries = user != null ? user.getInjuriesLimitations() : List.of();

        double bodyweightKg = resolveEffectiveLoadBodyweightKg(user, sex);
        BiomechanicsProfile bio = ExerciseBiomechanicsClassifier.classify(exercise);
        KinesiologyProfile kin = HumanKinesiologyAndExerciseBrain.analyze(exercise);
        MedicalTrainingProfile med = SportsMedicineKnowledgeEngine.evaluateForUser(user);
        String role = classifyRole(exercise, bio, kin);

        double baseMultiplier = resolveBaseMultiplier(exercise, bio, role);
        double levelFactor = resolveLevelFactor(level);
        double sexFactor = resolveSexFactor(sex, isLowerBody(exercise, bio));
        double ageFactor = resolveAgeFactor(age);
        double injuryFactor = hasRelevantInjury(injuries, exercise, bio) ? 0.80 : 1.00;
        double clinicalFactor = resolveClinicalFactor(med, bio);

        double recommendedMaxKg = Math.max(
                role.equals("MOBILITY_PREP") ? 2.0 : 5.0,
                roundToHalf(bodyweightKg * baseMultiplier * levelFactor * sexFactor * ageFactor * injuryFactor * clinicalFactor)
        );

        // User's logged weights are stored in the user's configured unit; convert to KG for uniform math
        double refWeightKg = resolveReferenceWeightKg(lastWeight, bestWeight, unit);

        double safeProgressionKg;
        double cautionKg;
        double highRiskKg;

        if (sessionsCount > 0 && refWeightKg > 0.0) {
            double minSafeStepKg = resolveMinSafeStepKg(role);
            double highStepKg = resolveHighRiskStepKg(role);

            safeProgressionKg = roundToHalf(Math.max(refWeightKg * 1.25, refWeightKg + minSafeStepKg));
            cautionKg = safeProgressionKg;
            highRiskKg = roundToHalf(Math.max(refWeightKg * 1.50, refWeightKg + highStepKg));
        } else {
            safeProgressionKg = recommendedMaxKg;
            cautionKg = recommendedMaxKg;
            highRiskKg = roundToHalf(recommendedMaxKg * 1.35);
        }

        return new LoadSafetyProfile(
                convertFromKg(recommendedMaxKg, unit),
                convertFromKg(safeProgressionKg, unit),
                convertFromKg(cautionKg, unit),
                convertFromKg(highRiskKg, unit),
                role,
                unit.name()
        );
    }

    public static LoadRiskAssessment evaluateCandidateWeight(LoadSafetyProfile profile, double candidateWeight) {
        RiskLevel risk;
        if (candidateWeight <= 0.0) {
            risk = RiskLevel.SAFE;
        } else if (candidateWeight > profile.highRiskThresholdWeight()) {
            risk = RiskLevel.HIGH_RISK;
        } else if (candidateWeight > profile.cautionThresholdWeight()) {
            risk = RiskLevel.CAUTION;
        } else {
            risk = RiskLevel.SAFE;
        }
        return new LoadRiskAssessment(
                risk,
                roundToHalf(candidateWeight),
                profile.recommendedMaxWeight(),
                profile.safeProgressionCeiling(),
                profile.cautionThresholdWeight(),
                profile.highRiskThresholdWeight(),
                profile.exerciseRole(),
                profile.unit()
        );
    }

    private static String classifyRole(Exercise exercise, BiomechanicsProfile bio, KinesiologyProfile kin) {
        if (kin != null && (kin.prepModality() == PrepModality.ACTIVE_MOBILITY
                || kin.prepModality() == PrepModality.STATIC_FLEXIBILITY
                || kin.prepModality() == PrepModality.DYNAMIC_ACTIVATION)) {
            return "MOBILITY_PREP";
        }
        String equipment = safeLower(exercise.getEquipment());
        String nameEn = safeLower(exercise.getNameEn());
        String bodyPart = safeLower(exercise.getBodyPart());
        MovementPattern pattern = bio.movementPattern();

        if ("body weight".equals(equipment) && !nameEn.contains("weighted")) {
            return "BODYWEIGHT";
        }

        if (bio.unilateral() && bio.compound()) {
            return "UNILATERAL";
        }

        if (bio.compound()) {
            if (isLowerBody(exercise, bio)) {
                return "LOWER_COMPOUND";
            }
            return "UPPER_COMPOUND";
        }

        if (pattern == MovementPattern.LATERAL_DELT
                || pattern == MovementPattern.REAR_DELT
                || pattern == MovementPattern.FOREARMS
                || "lower arms".equals(bodyPart)
                || "neck".equals(bodyPart)
                || nameEn.contains("wrist")
                || nameEn.contains("lateral raise")
                || nameEn.contains("front raise")
                || nameEn.contains("face pull")
                || nameEn.contains("kickback")
                || nameEn.contains("concentration")) {
            return "SMALL_ISOLATION";
        }

        return "ISOLATION";
    }

    private static double resolveBaseMultiplier(Exercise exercise, BiomechanicsProfile bio, String role) {
        String nameEn = safeLower(exercise.getNameEn());
        String equipment = safeLower(exercise.getEquipment());
        boolean dumbbell = equipment.contains("dumbbell");

        return switch (role) {
            case "LOWER_COMPOUND" -> {
                if (nameEn.contains("leg press") || nameEn.contains("sled")) {
                    yield 2.40;
                }
                if (nameEn.contains("deadlift") || nameEn.contains("squat") || nameEn.contains("hip thrust")) {
                    yield dumbbell ? 0.90 : 1.50;
                }
                yield 1.30;
            }
            case "UPPER_COMPOUND" -> {
                if (bio.movementPattern() == MovementPattern.VERTICAL_PUSH) {
                    yield dumbbell ? 0.55 : 0.70;
                }
                yield dumbbell ? 0.80 : 1.05;
            }
            case "UNILATERAL" -> isLowerBody(exercise, bio) ? 0.70 : 0.45;
            case "ISOLATION" -> {
                if (isLowerBody(exercise, bio) || bio.movementPattern() == MovementPattern.CALVES) {
                    yield 0.75;
                }
                yield 0.45;
            }
            case "SMALL_ISOLATION" -> 0.25;
            case "BODYWEIGHT" -> 0.35;
            case "MOBILITY_PREP" -> 0.12;
            default -> 0.50;
        };
    }

    private static double resolveMinSafeStepKg(String role) {
        return switch (role) {
            case "LOWER_COMPOUND" -> 10.0;
            case "UPPER_COMPOUND", "UNILATERAL", "BODYWEIGHT" -> 5.0;
            case "ISOLATION", "SMALL_ISOLATION" -> 2.5;
            case "MOBILITY_PREP" -> 1.0;
            default -> 2.5;
        };
    }

    private static double resolveHighRiskStepKg(String role) {
        return switch (role) {
            case "LOWER_COMPOUND" -> 20.0;
            case "UPPER_COMPOUND", "BODYWEIGHT" -> 12.5;
            case "UNILATERAL" -> 10.0;
            case "ISOLATION" -> 7.5;
            case "SMALL_ISOLATION" -> 5.0;
            case "MOBILITY_PREP" -> 2.5;
            default -> 7.5;
        };
    }

    /**
     * Prevents inflating absolute load ceilings for high-BMI athletes (BMI >= 30):
     * uses lean-adjusted reference bodyweight so cartilage & tendons are never overloaded.
     */
    private static double resolveEffectiveLoadBodyweightKg(User user, Sex sex) {
        double rawKg = resolveBodyweightKg(user != null ? user.getWeightKg() : null, sex);
        if (user != null && user.getHeightCm() != null && user.getHeightCm().doubleValue() >= 120.0) {
            double hMeters = user.getHeightCm().doubleValue() / 100.0;
            double bmi = rawKg / (hMeters * hMeters);
            if (bmi >= 30.0) {
                double idealUpperKg = 26.5 * hMeters * hMeters;
                return idealUpperKg + (rawKg - idealUpperKg) * 0.35;
            }
        }
        return rawKg;
    }

    private static double resolveClinicalFactor(MedicalTrainingProfile med, BiomechanicsProfile bio) {
        if (med == null) {
            return 1.0;
        }
        double factor = 1.0;
        if (med.hypertensionGuard() || med.cardiorespiratoryCaution()) {
            factor *= bio.heavyAxialBarbell() ? 0.80 : 0.88;
        }
        if (med.cnsEndocrineRecoveryGuard()) {
            factor *= 0.92;
        }
        if (med.anatomicalAdaptationDetraining()) {
            factor *= 0.88;
        }
        return Math.max(0.65, factor);
    }

    private static double resolveBodyweightKg(BigDecimal weightKg, Sex sex) {
        if (weightKg != null && weightKg.doubleValue() >= 20.0) {
            return weightKg.doubleValue();
        }
        return sex == Sex.FEMALE ? 60.0 : 75.0;
    }

    private static double resolveLevelFactor(FitnessLevel level) {
        if (level == null) {
            return 0.85;
        }
        return switch (level) {
            case BEGINNER -> 0.65;
            case INTERMEDIATE -> 1.00;
            case ADVANCED -> 1.45;
        };
    }

    private static double resolveSexFactor(Sex sex, boolean lowerBody) {
        if (sex == null) {
            return 0.90;
        }
        return switch (sex) {
            case MALE -> 1.00;
            case FEMALE -> lowerBody ? 0.85 : 0.70;
            case OTHER, PREFER_NOT_TO_SAY -> 0.88;
        };
    }

    private static double resolveAgeFactor(Integer age) {
        if (age == null) {
            return 1.00;
        }
        if (age < 18) {
            return 0.80;
        }
        if (age < 45) {
            return 1.00;
        }
        if (age < 55) {
            return 0.92;
        }
        if (age < 65) {
            return 0.85;
        }
        return 0.75;
    }

    private static boolean isLowerBody(Exercise exercise, BiomechanicsProfile bio) {
        String bp = safeLower(exercise.getBodyPart());
        MovementPattern p = bio.movementPattern();
        return "upper legs".equals(bp)
                || "lower legs".equals(bp)
                || p == MovementPattern.KNEE_DOMINANT
                || p == MovementPattern.HIP_HINGE
                || p == MovementPattern.GLUTE_BRIDGE
                || p == MovementPattern.UNILATERAL_LEG
                || p == MovementPattern.CALVES;
    }

    private static boolean hasRelevantInjury(List<String> injuries, Exercise exercise, BiomechanicsProfile bio) {
        if (injuries == null || injuries.isEmpty()) {
            return false;
        }
        return InjuryGuardrailEngine.affectsJoint(
                exercise,
                bio,
                InjuryGuardrailEngine.parseFlags(injuries)
        );
    }

    private static double resolveReferenceWeightKg(BigDecimal lastWeight, BigDecimal bestWeight, WeightUnit unit) {
        double last = lastWeight != null ? lastWeight.doubleValue() : 0.0;
        double best = bestWeight != null ? bestWeight.doubleValue() : 0.0;
        double refInUserUnit = Math.max(last, best);
        if (refInUserUnit <= 0.0) {
            return 0.0;
        }
        return unit == WeightUnit.LB ? (refInUserUnit / KG_TO_LB) : refInUserUnit;
    }

    private static double convertFromKg(double kg, WeightUnit unit) {
        double value = unit == WeightUnit.LB ? (kg * KG_TO_LB) : kg;
        return roundToHalf(value);
    }

    private static double roundToHalf(double value) {
        return Math.round(value * 2.0) / 2.0;
    }

    private static String safeLower(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
    }
}
