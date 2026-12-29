package com.fitraa.domain.exercise;

import com.fitraa.domain.engine.ExerciseBiomechanicsClassifier;
import com.fitraa.domain.engine.ExerciseBiomechanicsClassifier.BiomechanicsProfile;
import com.fitraa.domain.engine.ExerciseBiomechanicsClassifier.MovementPattern;
import com.fitraa.domain.engine.HumanKinesiologyAndExerciseBrain;
import com.fitraa.domain.engine.HumanKinesiologyAndExerciseBrain.KinesiologyProfile;
import com.fitraa.domain.engine.HumanKinesiologyAndExerciseBrain.PrepModality;
import com.fitraa.domain.engine.SportsPerformanceCatalog;
import com.fitraa.domain.engine.SportsPerformanceCatalog.SportProfile;
import com.fitraa.domain.model.Exercise;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Exercise-by-exercise specification classifier.
 *
 * Classifies every exercise in the catalog into:
 *  - Granular layperson-friendly muscle group (e.g. Bíceps, Tríceps, Antebraço, Ombros, Quadríceps, Posterior, Glúteos...)
 *  - Role badge (Mobilidade, Aquecimento, Atleta / Explosão, Estabilidade, Força, Hipertrofia, Cardio)
 *  - Practical plain-language benefit hints ("Bom para saltar mais", "Bom para correr mais", "Bom para explosão", ...)
 *  - Matching sports from Brazil's top 12 sports
 */
public final class ExerciseSpecificationEngine {

    public record ExerciseSpec(
            String granularGroupKey,
            String granularGroupLabelPt,
            String roleBadgeKey,
            String roleBadgeLabelPt,
            boolean realMobility,
            boolean warmupFriendly,
            boolean athleteSpecific,
            List<String> benefitHintsPt,
            List<String> sportCodes
    ) {
    }

    private ExerciseSpecificationEngine() {
    }

    public static ExerciseSpec classify(Exercise exercise) {
        if (exercise == null) {
            return new ExerciseSpec("ALL", "Geral", "HYPERTROPHY", "Hipertrofia", false, false, false, List.of(), List.of());
        }
        String extId = safeLower(exercise.getExternalId());
        String nameEn = safeLower(exercise.getNameEn());
        String namePt = safeLower(exercise.getNamePt());
        String bodyPart = safeLower(exercise.getBodyPart());
        String target = safeLower(exercise.getTargetMuscle());
        String equipment = safeLower(exercise.getEquipment());
        String text = nameEn + " " + namePt;

        BiomechanicsProfile bio = ExerciseBiomechanicsClassifier.classify(exercise);
        KinesiologyProfile kin = HumanKinesiologyAndExerciseBrain.analyze(exercise);

        boolean realMobility = kin.prepModality() == PrepModality.ACTIVE_MOBILITY
                || kin.prepModality() == PrepModality.STATIC_FLEXIBILITY
                || extId.startsWith("mob-")
                || nameEn.contains("stretch")
                || nameEn.contains("mobility");
        boolean staticFlexibility = kin.prepModality() == PrepModality.STATIC_FLEXIBILITY;

        boolean stabilityPrehab = nameEn.contains("external rotation")
                || nameEn.contains("internal rotation")
                || nameEn.contains("face pull")
                || nameEn.contains("scapula")
                || nameEn.contains("dead bug")
                || nameEn.contains("bird dog")
                || nameEn.contains("pallof")
                || nameEn.contains("copenhagen")
                || nameEn.contains("tibialis")
                || nameEn.contains("glute bridge")
                || nameEn.contains("plank")
                || nameEn.contains("bosu")
                || nameEn.contains("stability ball");

        boolean explosiveAthlete = nameEn.contains("jump")
                || nameEn.contains("hop")
                || nameEn.contains("bound")
                || nameEn.contains("plyo")
                || nameEn.contains("snatch")
                || nameEn.contains("clean")
                || nameEn.contains("jerk")
                || nameEn.contains("swing")
                || nameEn.contains("throw")
                || nameEn.contains("slam")
                || nameEn.contains("sprint")
                || nameEn.contains("skater")
                || nameEn.contains("turkish")
                || nameEn.contains("burpee")
                || nameEn.contains("copenhagen")
                || nameEn.contains("tibialis")
                || nameEn.contains("woodchop")
                || nameEn.contains("farmer")
                || nameEn.contains("carry");

        boolean warmupFriendly = realMobility
                || stabilityPrehab
                || equipment.equals("band")
                || equipment.equals("resistance band")
                || equipment.equals("roller")
                || (equipment.equals("body weight") && (nameEn.contains("bridge") || nameEn.contains("plank") || nameEn.contains("bird dog") || nameEn.contains("dead bug")));

        boolean isCardio = "cardio".equals(bodyPart) || "cardiovascular system".equals(target)
                || nameEn.contains("sprint") || nameEn.contains("jump rope") || nameEn.contains("burpee")
                || nameEn.contains("mountain climber") || nameEn.contains("high knee") || nameEn.contains("bike")
                || nameEn.contains("elliptical") || nameEn.contains("skierg");

        // 1. Granular layperson muscle group
        String granularKey;
        String granularLabel;
        if (realMobility) {
            granularKey = "MOBILITY";
            granularLabel = "Mobilidade";
        } else if (isCardio) {
            granularKey = "CARDIO";
            granularLabel = "Cardio e Condicionamento";
        } else if ("pectorals".equals(target) || "chest".equals(bodyPart)) {
            granularKey = "CHEST";
            granularLabel = "Peito";
        } else if ("biceps".equals(target)) {
            granularKey = "BICEPS";
            granularLabel = "Bíceps";
        } else if ("triceps".equals(target)) {
            granularKey = "TRICEPS";
            granularLabel = "Tríceps";
        } else if ("forearms".equals(target) || "lower arms".equals(bodyPart)) {
            granularKey = "FOREARMS";
            granularLabel = "Antebraço";
        } else if ("delts".equals(target) || "shoulders".equals(bodyPart)) {
            granularKey = "SHOULDERS";
            granularLabel = "Ombros";
        } else if ("traps".equals(target) || "levator scapulae".equals(target) || "neck".equals(bodyPart)) {
            granularKey = "TRAPS";
            granularLabel = "Trapézio";
        } else if ("lats".equals(target) || "upper back".equals(target) || ("back".equals(bodyPart) && !"spine".equals(target))) {
            granularKey = "BACK";
            granularLabel = "Costas (Dorsais)";
        } else if ("adductors".equals(target) || "abductors".equals(target)) {
            granularKey = "ADDUCTORS_ABDUCTORS";
            granularLabel = "Adutores e Abdutores";
        } else if ("calves".equals(target) || "lower legs".equals(bodyPart)) {
            granularKey = "CALVES";
            granularLabel = "Panturrilha";
        } else if ("hamstrings".equals(target) || bio.movementPattern() == MovementPattern.HIP_HINGE) {
            granularKey = "HAMSTRINGS";
            granularLabel = "Posterior de Coxa";
        } else if ("quads".equals(target)
                || (("glutes".equals(target) || "upper legs".equals(bodyPart))
                && (nameEn.contains("squat") || nameEn.contains("leg press") || nameEn.contains("leg extension") || nameEn.contains("hack") || nameEn.contains("lunge")))) {
            granularKey = "QUADS";
            granularLabel = "Quadríceps";
        } else if ("glutes".equals(target)) {
            granularKey = "GLUTES";
            granularLabel = "Glúteos";
        } else if ("abs".equals(target) || "serratus anterior".equals(target) || "spine".equals(target) || "waist".equals(bodyPart)) {
            granularKey = "ABS_CORE";
            granularLabel = "Abdômen e Core";
        } else {
            granularKey = "FULL_BODY";
            granularLabel = "Corpo Inteiro";
        }

        // 2. Role badge
        String roleKey;
        String roleLabel;
        if (realMobility) {
            roleKey = staticFlexibility ? "FLEXIBILITY" : "MOBILITY";
            roleLabel = staticFlexibility ? "Flexibilidade" : "Mobilidade";
        } else if (explosiveAthlete) {
            roleKey = "ATHLETE_EXPLOSIVE";
            roleLabel = "Atleta · Explosão";
        } else if (stabilityPrehab) {
            roleKey = "STABILITY_PREHAB";
            roleLabel = "Estabilidade e Proteção";
        } else if (isCardio) {
            roleKey = "CARDIO";
            roleLabel = "Cardio";
        } else if (bio.compound() && (equipment.contains("barbell") || equipment.equals("trap bar") || nameEn.contains("weighted") || nameEn.contains("pull-up") || nameEn.contains("dip"))) {
            roleKey = "STRENGTH";
            roleLabel = "Força";
        } else {
            roleKey = "HYPERTROPHY";
            roleLabel = "Hipertrofia";
        }

        // 3. Plain-language practical benefit hints (up to 3)
        Set<String> hints = new LinkedHashSet<>();

        if (realMobility) {
            hints.add(staticFlexibility ? "Flexibilidade e alongamento" : "Mobilidade real");
            if (text.contains("ankle") || text.contains("tornozelo") || text.contains("calf")) {
                hints.add("Bom para agachar e saltar melhor");
            } else if (text.contains("hip") || text.contains("quadril") || text.contains("adductor") || text.contains("frog") || text.contains("pigeon") || text.contains("cossack")) {
                hints.add("Destrava quadril e cortes");
            } else if (text.contains("thoracic") || text.contains("shoulder") || text.contains("scapular") || text.contains("ombro")) {
                hints.add("Protege ombros e postura");
            } else if (text.contains("wrist") || text.contains("punho")) {
                hints.add("Prepara punhos e antebraços");
            } else {
                hints.add("Alivia rigidez articular");
            }
        }

        // Vertical jump / impulsão
        if (!realMobility && (nameEn.contains("jump") || nameEn.contains("box") || nameEn.contains("trap bar")
                || nameEn.contains("bulgarian") || nameEn.contains("squat") || nameEn.contains("hip thrust")
                || nameEn.contains("clean") || nameEn.contains("snatch") || "calves".equals(target))) {
            hints.add("Bom para saltar mais");
        }

        // Running speed / endurance
        if (!realMobility && (bio.unilateral() && bodyPart.contains("leg")
                || "hamstrings".equals(target) || "calves".equals(target) || nameEn.contains("tibialis")
                || nameEn.contains("romanian") || nameEn.contains("nordic") || nameEn.contains("sprint")
                || nameEn.contains("step-up") || nameEn.contains("abduction"))) {
            hints.add("Bom para correr mais");
        }

        // Explosiveness / power
        if (explosiveAthlete) {
            hints.add("Bom para explosão");
        }

        // Agility / lateral cutting
        if (nameEn.contains("lateral") && bodyPart.contains("leg")
                || nameEn.contains("skater") || nameEn.contains("cossack")
                || nameEn.contains("copenhagen") || "adductors".equals(target) || "abductors".equals(target)) {
            hints.add("Bom para agilidade e cortes");
        }

        // Throwing / spike / stroke rotational power
        if (nameEn.contains("woodchop") || nameEn.contains("pallof") || nameEn.contains("medicine ball")
                || nameEn.contains("russian twist") || nameEn.contains("pullover") || nameEn.contains("landmine")) {
            hints.add("Potência de golpe e giro");
        }

        // Joint protection / prehab
        if (stabilityPrehab && !realMobility) {
            hints.add("Protege articulações");
        }

        // Grip & combat pulling
        if ("forearms".equals(target) || nameEn.contains("farmer") || nameEn.contains("carry")
                || nameEn.contains("pull-up") || nameEn.contains("chin-up") || nameEn.contains("hammer curl")) {
            hints.add("Bom para pegada e lutas");
        }

        // Posture & spine
        if (nameEn.contains("face pull") || nameEn.contains("rear delt") || nameEn.contains("reverse fly")
                || nameEn.contains("bird dog") || nameEn.contains("dead bug") || nameEn.contains("plank")
                || "upper back".equals(target)) {
            hints.add("Melhora postura e lombar");
        }

        // Max strength
        if (bio.compound() && !realMobility && !isCardio && (equipment.contains("barbell") || equipment.equals("trap bar") || equipment.equals("dumbbell") || equipment.equals("weighted"))) {
            hints.add("Bom para força");
        }

        // Conditioning
        if (isCardio) {
            hints.add("Bom para fôlego e resistência");
        }

        // Hypertrophy default if needed
        if (hints.isEmpty()) {
            hints.add("Bom para massa muscular");
        } else if (hints.size() < 2 && !realMobility && !isCardio) {
            hints.add("Bom para hipertrofia");
        }

        List<String> finalHints = new ArrayList<>(hints).subList(0, Math.min(3, hints.size()));

        // 4. Matching sports from the 12 Brazilian sports (top 4)
        List<String> matchedSports = new ArrayList<>();
        for (SportProfile sp : SportsPerformanceCatalog.getAll()) {
            int s = realMobility
                    ? SportsPerformanceCatalog.scoreMobilityForSports(exercise, List.of(sp), true, true)
                    : SportsPerformanceCatalog.scoreExerciseForSports(exercise, List.of(sp), SportsPerformanceCatalog.FOCUS_PERFORMANCE_EXPLOSION);
            if (s >= 14) {
                matchedSports.add(sp.code());
                if (matchedSports.size() >= 4) {
                    break;
                }
            }
        }

        return new ExerciseSpec(
                granularKey,
                granularLabel,
                roleKey,
                roleLabel,
                realMobility,
                warmupFriendly,
                explosiveAthlete,
                List.copyOf(finalHints),
                List.copyOf(matchedSports)
        );
    }

    private static String safeLower(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }
}
