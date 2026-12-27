package com.fitraa.domain.engine;

import com.fitraa.domain.engine.ExerciseBiomechanicsClassifier.BiomechanicsProfile;
import com.fitraa.domain.engine.ExerciseBiomechanicsClassifier.MovementPattern;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.Exercise;
import java.text.Normalizer;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * Pure domain biomechanical injury-guardrail engine.
 *
 * <p>Parses both structured joint tokens (e.g. {@code ombro}, {@code joelho}, {@code lombar},
 * {@code quadril}, {@code cervical}, {@code tornozelo}) and free-text clinical notes
 * (e.g. "hérnia L4-L5", "condromalácia patelar", "tendinite supraespinhal", "LCA",
 * "epicondilite lateral") into actionable exercise contraindications, load scaling,
 * and protective execution cues across all workout generation engines.
 */
public final class InjuryGuardrailEngine {

    public enum InjuryArea {
        SHOULDERS,
        KNEES,
        LOWER_BACK,
        WRISTS_ELBOWS,
        HIPS,
        NECK_CERVICAL,
        ANKLES_FEET,
        CHEST_STERNUM
    }

    private InjuryGuardrailEngine() {
    }

    public static Set<InjuryArea> parseFlags(Collection<String> rawInjuries, String extraRaw) {
        Set<InjuryArea> flags = EnumSet.noneOf(InjuryArea.class);
        if (rawInjuries != null) {
            for (String item : rawInjuries) {
                classifyToken(item, flags);
            }
        }
        if (extraRaw != null && !extraRaw.isBlank()) {
            classifyToken(extraRaw, flags);
        }
        return flags;
    }

    public static Set<InjuryArea> parseFlags(Collection<String> rawInjuries) {
        return parseFlags(rawInjuries, null);
    }

    private static void classifyToken(String raw, Set<InjuryArea> target) {
        if (raw == null || raw.isBlank()) {
            return;
        }
        String norm = normalize(raw);
        if (norm.equals("none") || norm.equals("nenhuma") || norm.equals("ninguna")) {
            return;
        }

        if (containsAny(norm,
                "lombar", "lower_back", "lower back", "coluna", "hernia", "protusao",
                "protrusao", "ciatico", "lombalgia", "espondil", "escoliose", "l4", "l5", "s1", "lumbar", "spine")) {
            target.add(InjuryArea.LOWER_BACK);
        }
        if (containsAny(norm,
                "joelho", "knee", "rodilla", "condromalacia", "patela", "patelar",
                "menisco", "lca", "lcp", "acl", "mcl", "ligamento cruzado", "tendinite patelar")) {
            target.add(InjuryArea.KNEES);
        }
        if (containsAny(norm,
                "ombro", "shoulder", "hombro", "manguito", "rotador", "supraespinhal",
                "infraespinhal", "bursite ombro", "bursite no ombro", "impacto subacromial",
                "clavicula", "luxacao ombro", "labrum", "acromio")) {
            target.add(InjuryArea.SHOULDERS);
        }
        if (containsAny(norm,
                "punho", "cotovelo", "wrist", "elbow", "muneca", "codo",
                "epicondilite", "tunel do carpo", "carpo", "antebraco", "tendinite punho",
                "tendinite cotovelo", "tenista", "golfista")) {
            target.add(InjuryArea.WRISTS_ELBOWS);
        }
        if (containsAny(norm,
                "quadril", "hip", "cadera", "pubalgia", "virilha", "adutor",
                "femoroacetabular", "trocanter", "bursite quadril", "bursite trocanter", "piriforme", "gluteo medio")) {
            target.add(InjuryArea.HIPS);
        }
        if (containsAny(norm,
                "cervical", "pescoco", "neck", "cuello", "trapezio travado", "torcicolo", "c4", "c5", "c6", "c7")) {
            target.add(InjuryArea.NECK_CERVICAL);
        }
        if (containsAny(norm,
                "tornozelo", "ankle", "tobillo", "pe ", "pes ", "fascite", "plantar",
                "aquiles", "achilles", "calcaneo", "entorse", "esporao", "canelite", "tibial", "fibular")) {
            target.add(InjuryArea.ANKLES_FEET);
        }
        if (containsAny(norm,
                "peitoral", "esterno", "costela", "chest", "pectoral", "sternum", "peito")) {
            target.add(InjuryArea.CHEST_STERNUM);
        }
    }

    public static boolean isContraindicated(
            Exercise exercise,
            BiomechanicsProfile bio,
            Set<InjuryArea> areas,
            boolean restrictedOverhead
    ) {
        if (exercise == null) {
            return false;
        }
        String nameEn = normalize(exercise.getNameEn());
        String equipment = normalize(exercise.getEquipment());
        String bodyPart = normalize(exercise.getBodyPart());

        if (restrictedOverhead) {
            if (nameEn.contains("behind neck")
                    || (equipment.contains("barbell") && (nameEn.contains("overhead press") || nameEn.contains("military press")))) {
                return true;
            }
        }
        if (areas == null || areas.isEmpty()) {
            return false;
        }

        if (areas.contains(InjuryArea.LOWER_BACK)) {
            if (bio.heavyAxialBarbell()
                    || nameEn.contains("deadlift")
                    || nameEn.contains("stiff")
                    || nameEn.contains("good morning")
                    || nameEn.contains("hyperextension")
                    || nameEn.contains("back extension")
                    || nameEn.contains("sit-up")
                    || nameEn.contains("sit up")
                    || nameEn.contains("t-bar")
                    || nameEn.contains("t bar")
                    || nameEn.contains("kettlebell swing")
                    || nameEn.contains("snatch")
                    || nameEn.contains("clean")
                    || (equipment.contains("barbell") && (nameEn.contains("bent over row") || nameEn.contains("squat") || nameEn.contains("row")))
                    || (equipment.contains("smith") && nameEn.contains("squat"))) {
                return true;
            }
        }
        if (areas.contains(InjuryArea.KNEES)) {
            if (nameEn.contains("jump")
                    || nameEn.contains("sissy squat")
                    || nameEn.contains("full squat")
                    || nameEn.contains("deep squat")
                    || nameEn.contains("front squat")
                    || nameEn.contains("hack squat")
                    || nameEn.contains("pistol")
                    || nameEn.contains("bulgarian")
                    || nameEn.contains("split squat")
                    || nameEn.contains("lunge")
                    || nameEn.contains("step-up")
                    || nameEn.contains("step up")
                    || nameEn.contains("plyo")
                    || nameEn.contains("burpee")
                    || nameEn.contains("sprint")
                    || (equipment.contains("barbell") && nameEn.contains("squat"))) {
                return true;
            }
        }
        if (areas.contains(InjuryArea.SHOULDERS)) {
            if (nameEn.contains("behind neck")
                    || nameEn.contains("behind the neck")
                    || nameEn.contains("upright row")
                    || nameEn.contains("dip")
                    || nameEn.contains("guillotine")
                    || nameEn.contains("arnold")
                    || nameEn.contains("wide grip")
                    || nameEn.contains("handstand")
                    || nameEn.contains("muscle up")
                    || nameEn.contains("pullover")
                    || nameEn.contains("military press")
                    || nameEn.contains("push press")
                    || (equipment.contains("dumbbell") && nameEn.contains("fly") && !nameEn.contains("rear") && !nameEn.contains("reverse"))
                    || (equipment.contains("barbell") && (nameEn.contains("overhead press") || nameEn.contains("shoulder press") || nameEn.contains("incline")))) {
                return true;
            }
        }
        if (areas.contains(InjuryArea.WRISTS_ELBOWS)) {
            if (nameEn.contains("skull crusher")
                    || nameEn.contains("lying triceps extension")
                    || nameEn.contains("french press")
                    || nameEn.contains("wrist curl")
                    || nameEn.contains("reverse curl")
                    || nameEn.contains("dip")
                    || nameEn.contains("chin-up")
                    || nameEn.contains("chin up")
                    || nameEn.contains("preacher curl")
                    || (equipment.equals("barbell") && (nameEn.contains("curl") || nameEn.contains("extension")))) {
                return true;
            }
        }
        if (areas.contains(InjuryArea.HIPS)) {
            if (nameEn.contains("sumo")
                    || nameEn.contains("pistol")
                    || nameEn.contains("curtsy")
                    || nameEn.contains("cossack")
                    || nameEn.contains("deep squat")
                    || nameEn.contains("full squat")
                    || nameEn.contains("bulgarian")
                    || nameEn.contains("split squat")
                    || nameEn.contains("adduction")
                    || nameEn.contains("wide stance")
                    || nameEn.contains("jump")) {
                return true;
            }
        }
        if (areas.contains(InjuryArea.NECK_CERVICAL)) {
            if ("neck".equals(bodyPart)
                    || nameEn.contains("behind neck")
                    || nameEn.contains("behind the neck")
                    || nameEn.contains("shrug")
                    || nameEn.contains("upright row")
                    || nameEn.contains("sit-up")
                    || nameEn.contains("sit up")
                    || (equipment.contains("barbell") && (nameEn.contains("back squat") || nameEn.contains("full squat") || nameEn.contains("overhead press")))
                    || nameEn.contains("crunch")) {
                return true;
            }
        }
        if (areas.contains(InjuryArea.ANKLES_FEET)) {
            if (nameEn.contains("jump")
                    || nameEn.contains("plyo")
                    || nameEn.contains("burpee")
                    || nameEn.contains("sprint")
                    || nameEn.contains("standing calf")
                    || nameEn.contains("lunge")
                    || nameEn.contains("bulgarian")
                    || nameEn.contains("split squat")
                    || nameEn.contains("skipping")
                    || nameEn.contains("rope")) {
                return true;
            }
        }
        if (areas.contains(InjuryArea.CHEST_STERNUM)) {
            if (nameEn.contains("dip")
                    || nameEn.contains("guillotine")
                    || nameEn.contains("wide grip")
                    || nameEn.contains("pullover")
                    || (equipment.contains("barbell") && nameEn.contains("bench press"))
                    || (nameEn.contains("fly") && (equipment.contains("dumbbell") || equipment.contains("cable")))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Awards a biomechanical bonus when an exercise actively protects the user's reported
     * injury/limitation (e.g., chest-supported rows or leg press for lumbar issues, neutral/cable
     * pressing &amp; face pulls for shoulder issues, posterior-chain/isometric work for knees).
     */
    public static int jointFriendlyBonus(
            Exercise exercise,
            BiomechanicsProfile bio,
            Set<InjuryArea> areas
    ) {
        if (exercise == null || areas == null || areas.isEmpty()) {
            return 0;
        }
        String nameEn = normalize(exercise.getNameEn());
        String equipment = normalize(exercise.getEquipment());
        boolean machineOrCable = equipment.contains("machine")
                || "cable".equals(equipment)
                || "leverage machine".equals(equipment)
                || "sled machine".equals(equipment);

        int bonus = 0;

        if (areas.contains(InjuryArea.LOWER_BACK)) {
            if (nameEn.contains("chest supported")
                    || nameEn.contains("seated")
                    || nameEn.contains("lying")
                    || nameEn.contains("leg press")
                    || nameEn.contains("leg curl")
                    || nameEn.contains("leg extension")
                    || nameEn.contains("glute bridge")
                    || nameEn.contains("hip thrust")
                    || nameEn.contains("dead bug")
                    || nameEn.contains("plank")
                    || nameEn.contains("lat pulldown")) {
                bonus += 45;
            }
            if (bio.axialFatigue() == 1 && machineOrCable) {
                bonus += 30;
            } else if (bio.axialFatigue() >= 2) {
                bonus -= 45;
            }
        }

        if (areas.contains(InjuryArea.KNEES)) {
            if (nameEn.contains("glute bridge")
                    || nameEn.contains("hip thrust")
                    || nameEn.contains("leg curl")
                    || nameEn.contains("romanian deadlift")
                    || nameEn.contains("abduction")
                    || nameEn.contains("calf")) {
                bonus += 45;
            }
            if (nameEn.contains("leg press")) {
                bonus += 20;
            }
            if (nameEn.contains("leg extension")) {
                bonus -= 15;
            }
        }

        if (areas.contains(InjuryArea.SHOULDERS)) {
            if (nameEn.contains("face pull")
                    || nameEn.contains("external rotation")
                    || nameEn.contains("scapula push")
                    || nameEn.contains("neutral")
                    || nameEn.contains("hammer")
                    || nameEn.contains("chest press")
                    || nameEn.contains("cable lateral")
                    || nameEn.contains("rear delt")
                    || nameEn.contains("reverse fly")
                    || nameEn.contains("landmine")) {
                bonus += 48;
            }
            if (machineOrCable && (bio.movementPattern() == MovementPattern.HORIZONTAL_PUSH
                    || bio.movementPattern() == MovementPattern.INCLINE_PUSH
                    || bio.movementPattern() == MovementPattern.VERTICAL_PUSH)) {
                bonus += 25;
            }
        }

        // Add physiotherapy therapeutic strengthening alignment from InjuryRehabCatalog
        bonus += InjuryRehabCatalog.scoreRehabStrengthBonus(exercise, areas);

        if (areas.contains(InjuryArea.WRISTS_ELBOWS)) {
            if (nameEn.contains("hammer")
                    || nameEn.contains("neutral")
                    || nameEn.contains("rope")
                    || nameEn.contains("cable")
                    || equipment.contains("machine")) {
                bonus += 38;
            }
        }

        if (areas.contains(InjuryArea.HIPS)) {
            if (nameEn.contains("glute bridge")
                    || nameEn.contains("hip thrust")
                    || nameEn.contains("leg curl")
                    || nameEn.contains("leg extension")
                    || nameEn.contains("seated")) {
                bonus += 35;
            }
        }

        if (areas.contains(InjuryArea.NECK_CERVICAL)) {
            if (nameEn.contains("chest supported")
                    || nameEn.contains("seated")
                    || nameEn.contains("dead bug")
                    || nameEn.contains("plank")
                    || nameEn.contains("face pull")) {
                bonus += 35;
            }
        }

        if (areas.contains(InjuryArea.ANKLES_FEET)) {
            if (nameEn.contains("seated calf")
                    || nameEn.contains("rotary calf")
                    || nameEn.contains("ankle circles")
                    || nameEn.contains("abduction")
                    || nameEn.contains("seated")
                    || nameEn.contains("lying")
                    || nameEn.contains("leg curl")
                    || nameEn.contains("leg extension")
                    || nameEn.contains("hip thrust")
                    || nameEn.contains("glute bridge")) {
                bonus += 44;
            }
        }

        if (areas.contains(InjuryArea.CHEST_STERNUM)) {
            if (nameEn.contains("chest press") && machineOrCable) {
                bonus += 35;
            }
            if (nameEn.contains("neutral") || nameEn.contains("close grip")) {
                bonus += 20;
            }
        }

        return bonus;
    }

    /**
     * Returns true if the exercise loads an injured/sensitive joint enough to warrant
     * conservative (~20% lower) starting load recommendations.
     */
    public static boolean affectsJoint(Exercise exercise, BiomechanicsProfile bio, Set<InjuryArea> areas) {
        if (exercise == null || areas == null || areas.isEmpty()) {
            return false;
        }
        String bp = normalize(exercise.getBodyPart());
        MovementPattern pattern = bio.movementPattern();

        if (areas.contains(InjuryArea.LOWER_BACK)
                && (bio.axialFatigue() >= 2 || pattern == MovementPattern.HIP_HINGE || pattern == MovementPattern.KNEE_DOMINANT || "back".equals(bp))) {
            return true;
        }
        if (areas.contains(InjuryArea.KNEES)
                && ("upper legs".equals(bp) || pattern == MovementPattern.KNEE_DOMINANT || pattern == MovementPattern.UNILATERAL_LEG)) {
            return true;
        }
        if (areas.contains(InjuryArea.SHOULDERS)
                && ("shoulders".equals(bp) || "chest".equals(bp) || pattern == MovementPattern.VERTICAL_PUSH || pattern == MovementPattern.HORIZONTAL_PUSH)) {
            return true;
        }
        if (areas.contains(InjuryArea.WRISTS_ELBOWS)
                && ("upper arms".equals(bp) || "lower arms".equals(bp) || "chest".equals(bp))) {
            return true;
        }
        if (areas.contains(InjuryArea.HIPS)
                && ("upper legs".equals(bp) || pattern == MovementPattern.HIP_HINGE || pattern == MovementPattern.GLUTE_BRIDGE || pattern == MovementPattern.UNILATERAL_LEG)) {
            return true;
        }
        if (areas.contains(InjuryArea.NECK_CERVICAL)
                && ("shoulders".equals(bp) || "back".equals(bp) || "neck".equals(bp))) {
            return true;
        }
        if (areas.contains(InjuryArea.ANKLES_FEET)
                && ("lower legs".equals(bp) || pattern == MovementPattern.CALVES || pattern == MovementPattern.KNEE_DOMINANT)) {
            return true;
        }
        return areas.contains(InjuryArea.CHEST_STERNUM) && "chest".equals(bp);
    }

    public static String jointCareCue(Set<InjuryArea> areas, String subPattern, AppLanguage lang) {
        if (areas == null || areas.isEmpty()) {
            return "";
        }
        if (areas.contains(InjuryArea.SHOULDERS)
                && (subPattern.contains("PRESS") || subPattern.equals("CHEST_FLY") || subPattern.equals("LATERAL_RAISE"))) {
            return tr(lang,
                    " Cuidado com o ombro: cotovelos a ~45° sem abrir demais.",
                    " Shoulder care: keep elbows around 45°.",
                    " Cuidado de hombro: codos a ~45°.");
        }
        if (areas.contains(InjuryArea.KNEES)
                && (subPattern.equals("SQUAT_PATTERN") || subPattern.equals("LEG_PRESS_PATTERN")
                || subPattern.equals("LUNGE_UNILATERAL") || subPattern.equals("GLUTE_BRIDGE")
                || subPattern.equals("HIP_ABDUCTION") || subPattern.equals("HIP_HINGE")
                || subPattern.equals("LEG_CURL") || subPattern.equals("CALF_RAISE"))) {
            return tr(lang,
                    " Cuidado com o joelho: fortalece a musculatura protetora (glúteo, posterior e panturrilha); mantenha o movimento controlado sem dor acima de 3/10.",
                    " Knee care: strengthens the protective chain (glutes, hamstrings, calves); stay controlled with discomfort ≤ 3/10.",
                    " Cuidado de rodilla: fortalece la cadena protectora; mantén control con molestia ≤ 3/10.");
        }
        if (areas.contains(InjuryArea.LOWER_BACK)
                && (subPattern.equals("HIP_HINGE") || subPattern.equals("HORIZONTAL_ROW") || subPattern.equals("SQUAT_PATTERN"))) {
            return tr(lang,
                    " Cuidado com a lombar: abdômen firme e coluna neutra.",
                    " Lower-back care: brace your core with a neutral spine.",
                    " Cuidado lumbar: abdomen firme y columna neutra.");
        }
        if (areas.contains(InjuryArea.HIPS)
                && (subPattern.equals("SQUAT_PATTERN") || subPattern.equals("HIP_HINGE") || subPattern.equals("GLUTE_BRIDGE"))) {
            return tr(lang,
                    " Cuidado com o quadril: use amplitude confortável sem dor.",
                    " Hip care: stay within a pain-free range of motion.",
                    " Cuidado de cadera: usa un recorrido cómodo sin dolor.");
        }
        if (areas.contains(InjuryArea.WRISTS_ELBOWS)
                && (subPattern.equals("BICEP_CURL") || subPattern.equals("TRICEP_EXT") || subPattern.contains("PRESS"))) {
            return tr(lang,
                    " Cuidado com punho/cotovelo: mantenha o punho neutro e carga controlada.",
                    " Wrist/elbow care: keep wrists neutral with controlled load.",
                    " Cuidado de muñeca/codo: muñeca neutra y carga controlada.");
        }
        if (areas.contains(InjuryArea.NECK_CERVICAL)
                && (subPattern.contains("PRESS") || subPattern.equals("VERTICAL_PULL") || subPattern.equals("HORIZONTAL_ROW"))) {
            return tr(lang,
                    " Cuidado com a cervical: relaxe o trapézio e mantenha o olhar neutro.",
                    " Neck care: keep traps relaxed and gaze neutral.",
                    " Cuidado cervical: relaja el trapecio y mantén la mirada neutra.");
        }
        if (areas.contains(InjuryArea.ANKLES_FEET)
                && (subPattern.equals("CALF_RAISE") || subPattern.equals("SQUAT_PATTERN") || subPattern.equals("LEG_PRESS_PATTERN")
                || subPattern.equals("GLUTE_BRIDGE") || subPattern.equals("HIP_ABDUCTION"))) {
            return tr(lang,
                    " Cuidado com o tornozelo: movimento lento e sem impacto, fortalecendo panturrilha e estabilidade do quadril.",
                    " Ankle care: slow zero-impact movement strengthening calves and hip stability.",
                    " Cuidado de tobillo: ritmo lento sin impacto, fortaleciendo pantorrilla y cadera.");
        }
        return "";
    }

    public static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(raw.trim(), Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String needle : needles) {
            if (haystack.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private static String tr(AppLanguage lang, String pt, String en, String es) {
        if (lang == AppLanguage.EN) {
            return en;
        }
        if (lang == AppLanguage.ES) {
            return es;
        }
        return pt;
    }
}
