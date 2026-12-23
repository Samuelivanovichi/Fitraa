package com.fitraa.domain.engine;

import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.ExerciseTypeCategory;
import java.util.Locale;

public final class ExerciseBiomechanicsClassifier {

    public enum MovementPattern {
        HORIZONTAL_PUSH,
        INCLINE_PUSH,
        VERTICAL_PUSH,
        VERTICAL_PULL,
        HORIZONTAL_PULL,
        KNEE_DOMINANT,
        HIP_HINGE,
        GLUTE_BRIDGE,
        UNILATERAL_LEG,
        LATERAL_DELT,
        REAR_DELT,
        BICEPS_STRETCHED,
        BICEPS_SHORTENED,
        TRICEPS_OVERHEAD,
        TRICEPS_PUSHDOWN,
        CALVES,
        FOREARMS,
        CORE_ANTI_EXT,
        CORE_FLEXION,
        CARDIO,
        GENERAL
    }

    public record BiomechanicsProfile(
            MovementPattern movementPattern,
            ExerciseTypeCategory exerciseTypeCategory,
            int axialFatigue,
            int sfrScore,
            boolean stretchBiased,
            boolean unilateral,
            boolean compound,
            boolean highDemandBodyweight,
            boolean heavyAxialBarbell,
            boolean barbellSquatOrDeadlift
    ) {
    }

    private ExerciseBiomechanicsClassifier() {
    }

    public static BiomechanicsProfile classify(Exercise exercise) {
        String bodyPart = safeLower(exercise.getBodyPart());
        String target = safeLower(exercise.getTargetMuscle());
        String nameEn = safeLower(exercise.getNameEn());
        String equipment = safeLower(exercise.getEquipment());

        boolean compound = isCompoundMovement(bodyPart, target, nameEn);
        boolean machineOrCable = isMachineOrCable(equipment);

        ExerciseTypeCategory typeCategory;
        if (compound && !machineOrCable) {
            typeCategory = ExerciseTypeCategory.COMPOUND;
        } else if (machineOrCable) {
            typeCategory = ExerciseTypeCategory.MACHINE;
        } else {
            typeCategory = ExerciseTypeCategory.ISOLATION;
        }

        MovementPattern pattern = resolveMovementPattern(bodyPart, target, nameEn);
        boolean unilateral = isUnilateral(nameEn);
        boolean stretchBiased = isStretchBiased(nameEn, target, pattern);

        boolean highDemandBodyweight = "body weight".equals(equipment) && (
                nameEn.contains("pull-up")
                        || nameEn.contains("pull up")
                        || nameEn.contains("chin-up")
                        || nameEn.contains("chin up")
                        || nameEn.contains("dip")
                        || nameEn.contains("ab wheel")
                        || nameEn.contains("hanging leg raise")
                        || nameEn.contains("burpee")
                        || nameEn.contains("handstand")
                        || nameEn.contains("muscle up")
        );

        boolean barbellSquatOrDeadlift = equipment.contains("barbell") && (
                nameEn.contains("squat") || nameEn.contains("deadlift")
        );

        boolean heavyAxialBarbell = equipment.contains("barbell") && (
                nameEn.contains("deadlift")
                        || nameEn.contains("full squat")
                        || nameEn.contains("back squat")
                        || (nameEn.contains("squat") && !nameEn.contains("front squat") && !nameEn.contains("hack"))
                        || nameEn.contains("good morning")
                        || nameEn.contains("bent over row")
                        || nameEn.contains("standing overhead press")
                        || nameEn.contains("military press")
        );

        int axialFatigue = computeAxialFatigue(nameEn, equipment, pattern, heavyAxialBarbell, machineOrCable);
        int sfrScore = computeSfrScore(axialFatigue, machineOrCable, compound, stretchBiased, nameEn);

        return new BiomechanicsProfile(
                pattern,
                typeCategory,
                axialFatigue,
                sfrScore,
                stretchBiased,
                unilateral,
                compound,
                highDemandBodyweight,
                heavyAxialBarbell,
                barbellSquatOrDeadlift
        );
    }

    private static MovementPattern resolveMovementPattern(String bodyPart, String target, String nameEn) {
        if ("cardio".equals(bodyPart) || "cardiovascular system".equals(target)
                || nameEn.contains("burpee") || nameEn.contains("sprint") || nameEn.contains("jump rope")) {
            return MovementPattern.CARDIO;
        }
        if ("lower legs".equals(bodyPart) || "calves".equals(target) || nameEn.contains("calf")) {
            return MovementPattern.CALVES;
        }
        if ("lower arms".equals(bodyPart) || "forearms".equals(target) || nameEn.contains("wrist")) {
            return MovementPattern.FOREARMS;
        }
        if ("waist".equals(bodyPart) || "abs".equals(target)) {
            if (nameEn.contains("plank") || nameEn.contains("dead bug") || nameEn.contains("pallof")
                    || nameEn.contains("rollout") || nameEn.contains("wheel") || nameEn.contains("isometric")) {
                return MovementPattern.CORE_ANTI_EXT;
            }
            return MovementPattern.CORE_FLEXION;
        }
        if ("chest".equals(bodyPart) || "pectorals".equals(target)) {
            if (nameEn.contains("incline")) {
                return MovementPattern.INCLINE_PUSH;
            }
            return MovementPattern.HORIZONTAL_PUSH;
        }
        if ("shoulders".equals(bodyPart) || "delts".equals(target)) {
            if (nameEn.contains("snatch") || nameEn.contains("clean") || nameEn.contains("jerk") || nameEn.contains("swing")) {
                return MovementPattern.GENERAL;
            }
            if (nameEn.contains("rear") || nameEn.contains("reverse fly") || nameEn.contains("reverse") || nameEn.contains("face pull") || nameEn.contains("posterior")) {
                return MovementPattern.REAR_DELT;
            }
            if (nameEn.contains("lateral") || nameEn.contains("side raise")) {
                return MovementPattern.LATERAL_DELT;
            }
            if (nameEn.contains("press") || nameEn.contains("push press") || nameEn.contains("arnold") || nameEn.contains("front")) {
                return MovementPattern.VERTICAL_PUSH;
            }
            return MovementPattern.LATERAL_DELT;
        }
        if ("back".equals(bodyPart) || "lats".equals(target) || "upper back".equals(target) || "spine".equals(target) || "traps".equals(target)) {
            if (nameEn.contains("deadlift") || nameEn.contains("good morning") || nameEn.contains("hyperextension")) {
                return MovementPattern.HIP_HINGE;
            }
            if (nameEn.contains("face pull") || nameEn.contains("rear delt")) {
                return MovementPattern.REAR_DELT;
            }
            if (nameEn.contains("pulldown") || nameEn.contains("pull-up") || nameEn.contains("pull up")
                    || nameEn.contains("chin-up") || nameEn.contains("chin up") || nameEn.contains("pullover")) {
                return MovementPattern.VERTICAL_PULL;
            }
            return MovementPattern.HORIZONTAL_PULL;
        }
        if ("upper arms".equals(bodyPart) || "biceps".equals(target) || "triceps".equals(target)) {
            if ("biceps".equals(target) || nameEn.contains("curl")) {
                if (nameEn.contains("incline") || nameEn.contains("bayesian") || nameEn.contains("behind")
                        || nameEn.contains("preacher") || nameEn.contains("hammer")) {
                    return MovementPattern.BICEPS_STRETCHED;
                }
                return MovementPattern.BICEPS_SHORTENED;
            }
            if (nameEn.contains("overhead") || nameEn.contains("french") || nameEn.contains("lying")
                    || nameEn.contains("skull") || nameEn.contains("incline")) {
                return MovementPattern.TRICEPS_OVERHEAD;
            }
            return MovementPattern.TRICEPS_PUSHDOWN;
        }
        if ("upper legs".equals(bodyPart) || "quads".equals(target) || "hamstrings".equals(target) || "glutes".equals(target)) {
            if (nameEn.contains("hip thrust") || nameEn.contains("glute bridge") || nameEn.contains("glute kickback")) {
                return MovementPattern.GLUTE_BRIDGE;
            }
            if (nameEn.contains("bulgarian") || nameEn.contains("lunge") || nameEn.contains("split squat")
                    || nameEn.contains("step-up") || nameEn.contains("step up") || nameEn.contains("single leg")
                    || nameEn.contains("one leg") || nameEn.contains("pistol")) {
                return MovementPattern.UNILATERAL_LEG;
            }
            if (nameEn.contains("deadlift") || nameEn.contains("romanian") || nameEn.contains("stiff")
                    || nameEn.contains("leg curl") || nameEn.contains("hamstring") || nameEn.contains("good morning")) {
                return MovementPattern.HIP_HINGE;
            }
            return MovementPattern.KNEE_DOMINANT;
        }
        return MovementPattern.GENERAL;
    }

    private static boolean isMachineOrCable(String equipment) {
        return equipment.contains("machine")
                || "cable".equals(equipment)
                || "hammer".equals(equipment)
                || "assisted".equals(equipment);
    }

    private static boolean isCompoundMovement(String bodyPart, String target, String nameEn) {
        if ("waist".equals(bodyPart) || "lower legs".equals(bodyPart) || "lower arms".equals(bodyPart) || "cardio".equals(bodyPart)) {
            return false;
        }
        if (nameEn.contains("fly")
                || nameEn.contains("raise")
                || nameEn.contains("curl")
                || nameEn.contains("extension")
                || nameEn.contains("pushdown")
                || nameEn.contains("shrug")
                || nameEn.contains("face pull")
                || nameEn.contains("crunch")
                || nameEn.contains("plank")
                || nameEn.contains("kickback")
                || nameEn.contains("abduction")
                || nameEn.contains("adduction")) {
            return false;
        }
        return nameEn.contains("press")
                || nameEn.contains("squat")
                || nameEn.contains("deadlift")
                || nameEn.contains("row")
                || nameEn.contains("pulldown")
                || nameEn.contains("pull-up")
                || nameEn.contains("pull up")
                || nameEn.contains("chin-up")
                || nameEn.contains("chin up")
                || nameEn.contains("dip")
                || nameEn.contains("lunge")
                || nameEn.contains("thrust")
                || nameEn.contains("push-up")
                || nameEn.contains("push up")
                || nameEn.contains("step-up")
                || nameEn.contains("step up");
    }

    private static boolean isUnilateral(String nameEn) {
        return nameEn.contains("single leg")
                || nameEn.contains("single-leg")
                || nameEn.contains("one leg")
                || nameEn.contains("one-leg")
                || nameEn.contains("single arm")
                || nameEn.contains("single-arm")
                || nameEn.contains("one arm")
                || nameEn.contains("one-arm")
                || nameEn.contains("alternat")
                || nameEn.contains("bulgarian")
                || nameEn.contains("split squat")
                || nameEn.contains("lunge")
                || nameEn.contains("step-up")
                || nameEn.contains("step up")
                || nameEn.contains("pistol")
                || nameEn.contains("concentration")
                || nameEn.contains("unilateral");
    }

    private static boolean isStretchBiased(String nameEn, String target, MovementPattern pattern) {
        if (pattern == MovementPattern.BICEPS_STRETCHED
                || pattern == MovementPattern.TRICEPS_OVERHEAD
                || pattern == MovementPattern.CALVES) {
            return true;
        }
        return nameEn.contains("incline curl")
                || nameEn.contains("seated leg curl")
                || nameEn.contains("romanian deadlift")
                || nameEn.contains("stiff")
                || nameEn.contains("overhead triceps")
                || nameEn.contains("lying triceps")
                || nameEn.contains("skull")
                || nameEn.contains("fly")
                || nameEn.contains("bulgarian")
                || nameEn.contains("split squat")
                || nameEn.contains("pullover")
                || nameEn.contains("calf raise")
                || nameEn.contains("deep")
                || nameEn.contains("hack squat")
                || nameEn.contains("incline") && "pectorals".equals(target)
                || nameEn.contains("dip") && "pectorals".equals(target);
    }

    private static int computeAxialFatigue(
            String nameEn,
            String equipment,
            MovementPattern pattern,
            boolean heavyAxialBarbell,
            boolean machineOrCable
    ) {
        if (heavyAxialBarbell) {
            return 3;
        }
        if (equipment.contains("barbell") && (nameEn.contains("squat") || nameEn.contains("deadlift") || nameEn.contains("row"))) {
            return nameEn.contains("front squat") ? 2 : 3;
        }
        if (machineOrCable || nameEn.contains("seated") || nameEn.contains("lying")
                || nameEn.contains("chest supported") || nameEn.contains("leg press")
                || nameEn.contains("preacher") || nameEn.contains("hack")) {
            return 1;
        }
        if (pattern == MovementPattern.KNEE_DOMINANT
                || pattern == MovementPattern.HIP_HINGE
                || pattern == MovementPattern.VERTICAL_PUSH
                || pattern == MovementPattern.HORIZONTAL_PULL && nameEn.contains("bent")) {
            return 2;
        }
        return 1;
    }

    private static int computeSfrScore(
            int axialFatigue,
            boolean machineOrCable,
            boolean compound,
            boolean stretchBiased,
            String nameEn
    ) {
        int sfr = 3;
        if (axialFatigue == 1) {
            sfr += 1;
        } else if (axialFatigue == 3) {
            sfr -= 1;
        }
        if (machineOrCable) {
            sfr += 1;
        }
        if (stretchBiased) {
            sfr += 1;
        }
        if (nameEn.contains("burpee") || nameEn.contains("jumping jack")) {
            sfr -= 2;
        } else if (compound && axialFatigue == 3 && nameEn.contains("deadlift") && !nameEn.contains("romanian")) {
            sfr = Math.min(sfr, 2);
        }
        return Math.max(1, Math.min(5, sfr));
    }

    private static String safeLower(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
    }
}
