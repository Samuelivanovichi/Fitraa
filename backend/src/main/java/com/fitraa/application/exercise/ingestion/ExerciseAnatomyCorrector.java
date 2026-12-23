package com.fitraa.application.exercise.ingestion;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Audits and corrects anatomical classifications (bodyPart, targetMuscle, secondaryMuscles)
 * across the ExerciseDB catalog—especially hybrid multi-joint movements and knee-dominant leg
 * exercises misclassified as upper arms or isolated glutes.
 */
public final class ExerciseAnatomyCorrector {

    public record CorrectedAnatomy(
            String bodyPart,
            String targetMuscle,
            List<String> secondaryMuscles
    ) {
    }

    private ExerciseAnatomyCorrector() {
    }

    public static CorrectedAnatomy correct(
            String rawNameEn,
            String rawBodyPart,
            String rawTargetMuscle,
            List<String> rawSecondaryMuscles
    ) {
        String name = rawNameEn == null ? "" : rawNameEn.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        String bodyPart = normalize(rawBodyPart, "general");
        String target = normalize(rawTargetMuscle, "full body");
        Set<String> secondary = new LinkedHashSet<>();
        if (rawSecondaryMuscles != null) {
            for (String m : rawSecondaryMuscles) {
                if (m != null && !m.isBlank()) {
                    secondary.add(m.trim().toLowerCase(Locale.ROOT));
                }
            }
        }

        // 1. Hybrid lower + upper exercises misclassified in ExerciseDB as upper arms
        if (name.equals("dumbbell biceps curl squat")) {
            return new CorrectedAnatomy("upper legs", "quads", List.of("biceps", "glutes", "forearms"));
        }
        if (name.equals("dumbbell lunge with bicep curl")) {
            return new CorrectedAnatomy("upper legs", "quads", List.of("biceps", "glutes", "hamstrings"));
        }
        if (name.equals("dumbbell bicep curl lunge with bowling motion")) {
            return new CorrectedAnatomy("upper legs", "quads", List.of("biceps", "glutes", "shoulders"));
        }
        if (name.equals("dumbbell forward lunge triceps extension")) {
            return new CorrectedAnatomy("upper legs", "quads", List.of("triceps", "glutes", "core"));
        }
        if (name.equals("dumbbell step up single leg balance with bicep curl")) {
            return new CorrectedAnatomy("upper legs", "quads", List.of("biceps", "glutes", "hamstrings"));
        }

        // 2. Squatting curl / squatting row keep primary upper muscle but add lower-body stabilizers
        if (name.equals("cable squatting curl")) {
            secondary.add("quads");
            secondary.add("glutes");
            secondary.add("forearms");
            return new CorrectedAnatomy("upper arms", "biceps", finalizeSecondary(secondary, "biceps"));
        }
        // 2b. Hybrid Band Squat Row / Squat to Row -> Back primary with lower body secondary
        if (name.contains("squat row") || name.contains("squatting row")) {
            secondary.add("quads");
            secondary.add("glutes");
            secondary.add("biceps");
            return new CorrectedAnatomy("back", "upper back", finalizeSecondary(secondary, "upper back"));
        }

        // 2c. Curl-Up (abdominal crunch variant) & Body-Up (triceps plank extension)
        if (name.equals("curl-up") || name.equals("curl up")) {
            return new CorrectedAnatomy("waist", "abs", finalizeSecondary(secondary, "abs"));
        }
        if (name.equals("body-up") || name.equals("body up")) {
            secondary.add("core");
            secondary.add("shoulders");
            return new CorrectedAnatomy("upper arms", "triceps", finalizeSecondary(secondary, "triceps"));
        }

        // 3. Handstand / Pike push-up is primarily shoulders/delts, not isolated upper arms or glutes
        if (name.contains("handstand push-up") || name.contains("handstand push up")
                || name.contains("pike push-up") || name.contains("pike push up")
                || name.contains("pike-to-cobra push-up")) {
            secondary.add("triceps");
            secondary.add("chest");
            secondary.add("core");
            return new CorrectedAnatomy("shoulders", "delts", finalizeSecondary(secondary, "delts"));
        }

        // 3b. Push-ups misclassified as glutes/upper legs (e.g. Outside Leg Kick Push-Up, Push-Up Inside Leg Kick)
        if ((name.contains("push-up") || name.contains("push up")) && "upper legs".equals(bodyPart)) {
            secondary.add("triceps");
            secondary.add("anterior deltoids");
            secondary.add("core");
            secondary.add("glutes");
            return new CorrectedAnatomy("chest", "pectorals", finalizeSecondary(secondary, "pectorals"));
        }

        // 4. Thrusters & clean and press & burpees ensure full multi-joint secondary muscle coverage
        if (name.contains("thruster")) {
            secondary.add("quads");
            secondary.add("glutes");
            secondary.add("triceps");
            secondary.add("core");
            return new CorrectedAnatomy("shoulders", "delts", finalizeSecondary(secondary, "delts"));
        }
        if (name.contains("clean and press")) {
            secondary.add("hamstrings");
            secondary.add("glutes");
            secondary.add("shoulders");
            secondary.add("triceps");
            secondary.add("core");
            return new CorrectedAnatomy("upper legs", "quads", finalizeSecondary(secondary, "quads"));
        }
        if (name.contains("burpee")) {
            secondary.add("quads");
            secondary.add("chest");
            secondary.add("shoulders");
            secondary.add("core");
            return new CorrectedAnatomy(bodyPart, target, finalizeSecondary(secondary, target));
        }

        // 5. Calf raises / calf presses must always be lower legs / calves
        if (name.contains("calf raise") || name.contains("calf press")) {
            return new CorrectedAnatomy("lower legs", "calves", finalizeSecondary(secondary, "calves"));
        }

        // 5b. Romanian Deadlift / Stiff-Leg Deadlift / Straight-Leg Deadlift / Good Morning -> hamstrings primary!
        if (isPrimarilyHamstringHinge(name)) {
            secondary.remove("hamstrings");
            secondary.add("glutes");
            secondary.add("lower back");
            return new CorrectedAnatomy("upper legs", "hamstrings", finalizeSecondary(secondary, "hamstrings"));
        }

        // 6. Knee-dominant squats, leg press, lunges & step-ups mislabeled as glutes
        if ("upper legs".equals(bodyPart) && "glutes".equals(target) && isPrimarilyQuadDominant(name)) {
            secondary.remove("quadriceps");
            secondary.remove("quads");
            secondary.add("glutes");
            secondary.add("hamstrings");
            return new CorrectedAnatomy("upper legs", "quads", finalizeSecondary(secondary, "quads"));
        }

        // 7. Standard compound lifts secondary coverage sanity
        if ((name.contains("deadlift") && !name.contains("stretch")) && "upper legs".equals(bodyPart)) {
            secondary.add("hamstrings");
            secondary.add("glutes");
            secondary.add("lower back");
            secondary.add("upper back");
            return new CorrectedAnatomy(bodyPart, target, finalizeSecondary(secondary, target));
        }
        if ((name.contains("pull-up") || name.contains("pull up") || name.contains("chin-up") || name.contains("chin up"))
                && "back".equals(bodyPart)) {
            secondary.add("biceps");
            secondary.add("forearms");
            return new CorrectedAnatomy("back", target, finalizeSecondary(secondary, target));
        }
        if (name.contains("bench press") && "chest".equals(bodyPart)) {
            secondary.add("triceps");
            secondary.add("anterior deltoids");
            return new CorrectedAnatomy("chest", "pectorals", finalizeSecondary(secondary, "pectorals"));
        }
        if ((name.contains("push-up") || name.contains("push up")) && "chest".equals(bodyPart)) {
            secondary.add("triceps");
            secondary.add("anterior deltoids");
            secondary.add("core");
            return new CorrectedAnatomy("chest", "pectorals", finalizeSecondary(secondary, "pectorals"));
        }

        return new CorrectedAnatomy(bodyPart, target, finalizeSecondary(secondary, target));
    }

    private static boolean isPrimarilyHamstringHinge(String name) {
        if (name.contains("stretch")) {
            return false;
        }
        return name.contains("romanian deadlift")
                || name.contains("stiff leg deadlift")
                || name.contains("straight leg deadlift")
                || name.contains("stiff leg good morning")
                || name.contains("good morning");
    }

    private static boolean isPrimarilyQuadDominant(String name) {
        if (name.contains("sumo") || name.contains("glute") || name.contains("kickback")
                || name.contains("bridge") || name.contains("thrust") || name.contains("wide press")
                || name.contains("curtsey") || name.contains("curtsy") || name.contains("turkish get up")
                || name.contains("stretch")) {
            return false;
        }
        return name.contains("leg press")
                || name.contains("squat")
                || name.contains("lunge")
                || name.contains("step up")
                || name.contains("step-up");
    }

    private static List<String> finalizeSecondary(Set<String> raw, String targetMuscle) {
        List<String> result = new ArrayList<>(raw.size());
        for (String m : raw) {
            if (!m.equalsIgnoreCase(targetMuscle)) {
                result.add(m);
            }
        }
        return List.copyOf(result);
    }

    private static String normalize(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim().toLowerCase(Locale.ROOT);
    }
}
