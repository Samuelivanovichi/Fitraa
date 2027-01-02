package com.fitraa.domain.engine;

import com.fitraa.domain.engine.ExerciseBiomechanicsClassifier.BiomechanicsProfile;
import com.fitraa.domain.engine.ExerciseBiomechanicsClassifier.MovementPattern;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.TrainingGoal;
import java.util.Locale;

/**
 * Full-catalog Human Anatomy, Kinesiology & Exercise Physiology Brain.
 *
 * Understands EVERY single exercise in the Fitraa catalog (all 1,324 ExerciseDB lifts + 18 real
 * mobility drills) at an anatomical and biomechanical level:
 *  - Exact anatomical muscle head / regional bias (e.g. clavicular upper chest, long head triceps,
 *    soleus vs gastrocnemius, glute medius vs maximus, biarticular rectus femoris, deep core)
 *  - Joint actions, movement plane (Sagittal / Frontal / Transverse), and kinetic chain
 *  - Resistance curve / force profile (Stretch-Overloaded vs Mid-Range vs Shortened-Peak vs Ballistic RFD)
 *  - Explicit scientific distinction between ACTIVE MOBILITY (pre-workout safe), DYNAMIC ACTIVATION
 *    (pre-workout neural primer), and STATIC FLEXIBILITY (post-workout / cool-down tissue lengthening)
 *  - Quantified 0-100 transfer scores for Strength, Hypertrophy, Power/Explosiveness, Mobility,
 *    Flexibility, and Joint Safety
 *  - Clear humanized PT-BR explanation of what the exercise does to the human body
 */
public final class HumanKinesiologyAndExerciseBrain {

    public enum MovementPlane {
        SAGITTAL,
        FRONTAL,
        TRANSVERSE_ROTATIONAL,
        MULTIPLANAR
    }

    public enum KineticChain {
        CLOSED_CHAIN,
        OPEN_CHAIN,
        ISOMETRIC_BRACING,
        ARTICULAR_MOBILITY
    }

    public enum ResistanceCurve {
        STRETCH_OVERLOADED,
        MID_RANGE,
        SHORTENED_PEAK,
        BALLISTIC_RFD,
        CONTROLLED_ARTICULAR
    }

    public enum PrepModality {
        ACTIVE_MOBILITY,
        STATIC_FLEXIBILITY,
        DYNAMIC_ACTIVATION,
        WORKING_LOAD
    }

    public record KinesiologyProfile(
            String anatomicalPrimeMoverPt,
            String jointActionsPt,
            MovementPlane movementPlane,
            KineticChain kineticChain,
            ResistanceCurve resistanceCurve,
            PrepModality prepModality,
            int strengthScore,
            int hypertrophyScore,
            int powerExplosivenessScore,
            int mobilityScore,
            int flexibilityScore,
            int jointSafetyScore,
            String deepPurposeSummaryPt
    ) {
        public boolean isPreWorkoutSafe() {
            return prepModality == PrepModality.ACTIVE_MOBILITY
                    || prepModality == PrepModality.DYNAMIC_ACTIVATION;
        }

        public boolean isPostWorkoutFlexibility() {
            return prepModality == PrepModality.STATIC_FLEXIBILITY;
        }
    }

    private HumanKinesiologyAndExerciseBrain() {
    }

    private static final java.util.concurrent.ConcurrentHashMap<java.util.UUID, KinesiologyProfile> KINESIOLOGY_CACHE =
            new java.util.concurrent.ConcurrentHashMap<>(1536);

    public static int clearCache() {
        int size = KINESIOLOGY_CACHE.size();
        KINESIOLOGY_CACHE.clear();
        return size;
    }

    public static KinesiologyProfile analyze(Exercise exercise) {
        return analyze(exercise, null);
    }

    public static KinesiologyProfile analyze(Exercise exercise, BiomechanicsProfile precomputedBio) {
        if (exercise == null) {
            return new KinesiologyProfile(
                    "Musculatura geral",
                    "Movimento articular controlado",
                    MovementPlane.SAGITTAL,
                    KineticChain.OPEN_CHAIN,
                    ResistanceCurve.MID_RANGE,
                    PrepModality.WORKING_LOAD,
                    50, 50, 20, 10, 10, 80,
                    "Exercício geral de condicionamento e controle muscular."
            );
        }

        java.util.UUID id = exercise.getId();
        if (id != null) {
            KinesiologyProfile cached = KINESIOLOGY_CACHE.get(id);
            if (cached != null) {
                return cached;
            }
        }

        String extId = safeLower(exercise.getExternalId());
        String nameEn = safeLower(exercise.getNameEn());
        String namePt = safeLower(exercise.getNamePt());
        String bp = safeLower(exercise.getBodyPart());
        String target = safeLower(exercise.getTargetMuscle());
        String eq = safeLower(exercise.getEquipment());
        BiomechanicsProfile bio = precomputedBio != null ? precomputedBio : ExerciseBiomechanicsClassifier.classify(exercise);

        PrepModality prepModality = classifyPrepModality(extId, nameEn, eq);
        MovementPlane plane = classifyMovementPlane(nameEn, bp, target);
        KineticChain chain = classifyKineticChain(nameEn, bp, eq, prepModality);
        ResistanceCurve curve = classifyResistanceCurve(nameEn, bp, target, bio, prepModality);
        String anatomy = resolveAnatomicalPrimeMoverPt(nameEn, bp, target, bio);
        String jointActions = resolveJointActionsPt(nameEn, bp, target, bio, prepModality);

        // Quantified 0-100 transfer scores
        int mobilityScore = computeMobilityScore(extId, nameEn, prepModality);
        int flexibilityScore = computeFlexibilityScore(extId, nameEn, prepModality, bio);
        int powerScore = computePowerScore(nameEn, eq, bio, prepModality);
        int strengthScore = computeStrengthScore(nameEn, eq, bio, prepModality);
        int hypertrophyScore = computeHypertrophyScore(nameEn, eq, bio, curve, prepModality);
        int jointSafetyScore = computeJointSafetyScore(bio, eq, prepModality);

        String deepPurpose = buildDeepPurposePt(
                anatomy, jointActions, curve, prepModality,
                strengthScore, hypertrophyScore, powerScore, mobilityScore, flexibilityScore
        );

        KinesiologyProfile profile = new KinesiologyProfile(
                anatomy,
                jointActions,
                plane,
                chain,
                curve,
                prepModality,
                strengthScore,
                hypertrophyScore,
                powerScore,
                mobilityScore,
                flexibilityScore,
                jointSafetyScore,
                deepPurpose
        );
        if (id != null && KINESIOLOGY_CACHE.size() < 1536) {
            KINESIOLOGY_CACHE.put(id, profile);
        }
        return profile;
    }

    /**
     * Scores an exercise for LocalWorkoutEngine selection based on training goal, stretch-curve
     * preference, and whether this is a pre-workout prep slot or a main working slot.
     */
    public static int scoreForGoalAndStimulus(
            KinesiologyProfile kin,
            TrainingGoal goal,
            boolean stretchBiasedPreference,
            boolean preWorkoutSlot
    ) {
        if (kin == null) {
            return 0;
        }
        if (preWorkoutSlot) {
            if (kin.prepModality() == PrepModality.ACTIVE_MOBILITY) return 30;
            if (kin.prepModality() == PrepModality.DYNAMIC_ACTIVATION) return 26;
            // Behm & Chaouachi: avoid prolonged static passive stretching right before strength/power sets
            if (kin.prepModality() == PrepModality.STATIC_FLEXIBILITY) {
                return (goal == TrainingGoal.STRENGTH || goal == TrainingGoal.ATHLETIC_PERFORMANCE) ? -14 : 6;
            }
            return -20;
        }

        TrainingGoal g = goal != null ? goal : TrainingGoal.HYPERTROPHY;
        int score = switch (g) {
            case STRENGTH -> (int) Math.round(kin.strengthScore() * 0.34 + kin.powerExplosivenessScore() * 0.08);
            case HYPERTROPHY -> (int) Math.round(kin.hypertrophyScore() * 0.36 + (kin.resistanceCurve() == ResistanceCurve.STRETCH_OVERLOADED ? 8 : 0));
            case ATHLETIC_PERFORMANCE -> (int) Math.round(kin.powerExplosivenessScore() * 0.30 + kin.strengthScore() * 0.16);
            case BODY_RECOMPOSITION, FAT_LOSS -> (int) Math.round(kin.hypertrophyScore() * 0.24 + kin.strengthScore() * 0.14);
            case ENDURANCE -> (int) Math.round(kin.jointSafetyScore() * 0.18 + kin.hypertrophyScore() * 0.16);
            case GENERAL_HEALTH -> (int) Math.round(kin.jointSafetyScore() * 0.28 + kin.mobilityScore() * 0.16);
        };

        if (stretchBiasedPreference && kin.resistanceCurve() == ResistanceCurve.STRETCH_OVERLOADED) {
            score += 12;
        }
        return score;
    }

    private static PrepModality classifyPrepModality(String extId, String nameEn, String eq) {
        // Explicit static flexibility holds (ideal AFTER training / cool-down or tight antagonist release)
        if (extId.equals("mob-frog-stretch") || extId.equals("mob-pigeon-glute") || extId.equals("mob-couch-hip-flexor")) {
            return PrepModality.STATIC_FLEXIBILITY;
        }
        // Explicit active mobility drills (end-range controlled articular motion — ideal BEFORE training)
        if (extId.equals("mob-ankle-wall") || extId.equals("mob-hip-9090") || extId.equals("mob-worlds-greatest")
                || extId.equals("mob-thoracic-open-book") || extId.equals("mob-cat-cow")
                || extId.equals("mob-shoulder-dislocates") || extId.equals("mob-scapular-wall-slide")
                || extId.equals("mob-cossack-shift") || extId.equals("mob-deep-squat-pry")
                || extId.equals("mob-hamstring-floss") || extId.equals("mob-wrist-prep")
                || nameEn.contains("circles") || nameEn.contains("open book")
                || nameEn.contains("cat cow") || nameEn.contains("pass through") || nameEn.contains("wall slide")
                || nameEn.contains("cossack") || nameEn.contains("leg swings")) {
            return PrepModality.ACTIVE_MOBILITY;
        }
        // Generic static stretches / poses
        if (nameEn.contains("stretch") || nameEn.contains("pose")) {
            return PrepModality.STATIC_FLEXIBILITY;
        }
        if (nameEn.contains("mobility")) {
            return PrepModality.ACTIVE_MOBILITY;
        }
        // Neuromuscular activation / prehab stability (ideal BEFORE training)
        if (extId.equals("mob-dead-bug-core") || extId.equals("mob-bird-dog")
                || extId.equals("mob-ankle-tibialis") || extId.equals("mob-copenhagen-adductor")
                || nameEn.contains("external rotation") || nameEn.contains("internal rotation")
                || nameEn.contains("scapula") || nameEn.contains("dead bug") || nameEn.contains("bird dog")
                || nameEn.contains("pallof") || nameEn.contains("copenhagen") || nameEn.contains("tibialis")
                || nameEn.contains("glute bridge")
                || (("band".equals(eq) || "resistance band".equals(eq)) && nameEn.contains("pull apart"))) {
            return PrepModality.DYNAMIC_ACTIVATION;
        }
        return PrepModality.WORKING_LOAD;
    }

    private static MovementPlane classifyMovementPlane(String nameEn, String bp, String target) {
        if (nameEn.contains("rotation") || nameEn.contains("twist") || nameEn.contains("woodchop")
                || nameEn.contains("pallof") || nameEn.contains("open book") || nameEn.contains("90/90")
                || nameEn.contains("turkish")) {
            return MovementPlane.TRANSVERSE_ROTATIONAL;
        }
        if (nameEn.contains("lateral") || nameEn.contains("side ") || nameEn.contains("abduct")
                || nameEn.contains("adduct") || nameEn.contains("cossack") || nameEn.contains("copenhagen")
                || nameEn.contains("skater") || nameEn.contains("wide-grip") || "abductors".equals(target)
                || "adductors".equals(target)) {
            return MovementPlane.FRONTAL;
        }
        if (nameEn.contains("worlds greatest") || nameEn.contains("snatch") || nameEn.contains("clean")
                || nameEn.contains("burpee") || nameEn.contains("bear crawl")) {
            return MovementPlane.MULTIPLANAR;
        }
        return MovementPlane.SAGITTAL;
    }

    private static KineticChain classifyKineticChain(String nameEn, String bp, String eq, PrepModality prep) {
        if (prep == PrepModality.ACTIVE_MOBILITY || prep == PrepModality.STATIC_FLEXIBILITY) {
            return KineticChain.ARTICULAR_MOBILITY;
        }
        if (nameEn.contains("plank") || nameEn.contains("dead bug") || nameEn.contains("bird dog")
                || nameEn.contains("pallof") || nameEn.contains("copenhagen") || nameEn.contains("wall sit")
                || nameEn.contains("isometric") || nameEn.contains("hold") || nameEn.contains("carry")) {
            return KineticChain.ISOMETRIC_BRACING;
        }
        if (nameEn.contains("squat") || nameEn.contains("lunge") || nameEn.contains("deadlift")
                || nameEn.contains("leg press") || nameEn.contains("step-up") || nameEn.contains("push-up")
                || nameEn.contains("pull-up") || nameEn.contains("chin-up") || nameEn.contains("dip")
                || nameEn.contains("hip thrust") || nameEn.contains("glute bridge") || nameEn.contains("calf raise")) {
            return KineticChain.CLOSED_CHAIN;
        }
        return KineticChain.OPEN_CHAIN;
    }

    private static ResistanceCurve classifyResistanceCurve(
            String nameEn, String bp, String target, BiomechanicsProfile bio, PrepModality prep
    ) {
        if (prep == PrepModality.ACTIVE_MOBILITY || prep == PrepModality.STATIC_FLEXIBILITY
                || prep == PrepModality.DYNAMIC_ACTIVATION) {
            return ResistanceCurve.CONTROLLED_ARTICULAR;
        }
        if (nameEn.contains("jump") || nameEn.contains("plyo") || nameEn.contains("snatch")
                || nameEn.contains("clean") || nameEn.contains("jerk") || nameEn.contains("swing")
                || nameEn.contains("throw") || nameEn.contains("slam") || nameEn.contains("sprint")
                || nameEn.contains("skater") || nameEn.contains("hop")) {
            return ResistanceCurve.BALLISTIC_RFD;
        }
        if (bio.stretchBiased()
                || nameEn.contains("romanian") || nameEn.contains("stiff") || nameEn.contains("overhead triceps")
                || nameEn.contains("incline curl") || nameEn.contains("bayesian") || nameEn.contains("fly")
                || nameEn.contains("pullover") || nameEn.contains("seated leg curl") || nameEn.contains("bulgarian")
                || nameEn.contains("squat") || nameEn.contains("calf")) {
            return ResistanceCurve.STRETCH_OVERLOADED;
        }
        if (nameEn.contains("hip thrust") || nameEn.contains("glute bridge") || nameEn.contains("kickback")
                || nameEn.contains("lateral raise") || nameEn.contains("face pull") || nameEn.contains("leg extension")
                || nameEn.contains("concentration") || nameEn.contains("spider") || nameEn.contains("shrug")
                || nameEn.contains("abduction") || nameEn.contains("adduction")) {
            return ResistanceCurve.SHORTENED_PEAK;
        }
        return ResistanceCurve.MID_RANGE;
    }

    private static String resolveAnatomicalPrimeMoverPt(
            String nameEn, String bp, String target, BiomechanicsProfile bio
    ) {
        if (nameEn.contains("tibialis")) return "Tibial anterior (estabilização do tornozelo e absorção de impacto)";
        if (nameEn.contains("external rotation")) return "Manguito rotador externo (infraespinhal e redondo menor)";
        if (nameEn.contains("scapula") || "serratus anterior".equals(target)) return "Serrátil anterior e estabilizadores escapulares";
        if (nameEn.contains("face pull") || bio.movementPattern() == MovementPattern.REAR_DELT) return "Deltoide posterior, romboides e trapézio médio";
        if (nameEn.contains("copenhagen") || "adductors".equals(target)) return "Adutores do quadril e estabilizadores pélvicos";
        if ("abductors".equals(target) || nameEn.contains("abduction")) return "Glúteo médio e mínimo (estabilidade lateral do quadril e joelho)";

        if ("pectorals".equals(target) || "chest".equals(bp)) {
            if (nameEn.contains("incline")) return "Peitoral maior (ênfase na porção clavicular/superior) e deltoide anterior";
            if (nameEn.contains("decline") || nameEn.contains("dip")) return "Peitoral maior (ênfase na porção inferior/esternal)";
            return "Peitoral maior (fibras esternais/médias) com suporte de deltoide anterior";
        }
        if ("lats".equals(target)) return "Grande dorsal (latíssimo do dorso) e redondo maior";
        if ("upper back".equals(target)) return "Romboides, trapézio médio/inferior e grande dorsal";
        if ("traps".equals(target) || "levator scapulae".equals(target)) return "Trapézio superior/médio e elevador da escápula";
        if ("spine".equals(target)) return "Eretores da espinha, multífidos e cadeia extensora posterior";
        if ("delts".equals(target) || "shoulders".equals(bp)) {
            if (nameEn.contains("lateral") || nameEn.contains("side")) return "Deltoide lateral (largura e abdução do ombro)";
            if (nameEn.contains("press") || nameEn.contains("front")) return "Deltoide anterior e lateral com estabilização escapular";
            return "Complexo deltoide e manguito rotador";
        }
        if ("biceps".equals(target)) {
            if (nameEn.contains("hammer") || nameEn.contains("reverse")) return "Braquial anterior, braquiorradial e bíceps braquial";
            if (nameEn.contains("incline") || nameEn.contains("bayesian")) return "Bíceps braquial (ênfase na cabeça longa em posição alongada)";
            if (nameEn.contains("preacher") || nameEn.contains("concentration")) return "Bíceps braquial (ênfase no pico de contração e braquial)";
            return "Bíceps braquial (cabeça longa e curta) e flexores do cotovelo";
        }
        if ("triceps".equals(target)) {
            if (nameEn.contains("overhead") || nameEn.contains("french") || nameEn.contains("skull") || nameEn.contains("lying")) {
                return "Tríceps braquial (ênfase máxima na cabeça longa em posição alongada)";
            }
            return "Tríceps braquial (cabeça lateral, medial e longa)";
        }
        if ("forearms".equals(target) || "lower arms".equals(bp)) return "Flexores/extensores do punho e braquiorradial (força de pegada)";
        if ("quads".equals(target)) {
            if (nameEn.contains("leg extension")) return "Quadríceps com recrutamento direto do reto femoral e vastos";
            if (bio.unilateral()) return "Quadríceps, glúteo máximo e glúteo médio em estabilidade unilateral";
            return "Quadríceps (vasto lateral, medial, intermédio e reto femoral) e glúteos";
        }
        if ("hamstrings".equals(target)) {
            if (nameEn.contains("seated leg curl")) return "Posteriores de coxa (bíceps femoral e semitendíneo em posição alongada no quadril)";
            if (nameEn.contains("deadlift") || nameEn.contains("romanian") || nameEn.contains("stiff")) {
                return "Posteriores de coxa (isquiotibiais), glúteo máximo e eretores lombares";
            }
            return "Posteriores de coxa (isquiotibiais) e estabilidade posterior do joelho";
        }
        if ("glutes".equals(target)) {
            if (nameEn.contains("squat") || nameEn.contains("leg press") || nameEn.contains("lunge")) {
                return "Glúteo máximo e quadríceps em extensão coordenada de quadril e joelho";
            }
            return "Glúteo máximo e estabilizadores do quadril";
        }
        if ("calves".equals(target) || "lower legs".equals(bp)) {
            if (nameEn.contains("seated")) return "Sóleo (panturrilha profunda com joelho flexionado — chave na corrida e Aquiles)";
            return "Gastrocnêmio (cabeças medial e lateral) e tendão de Aquiles";
        }
        if ("abs".equals(target) || "waist".equals(bp)) {
            if (nameEn.contains("plank") || nameEn.contains("dead bug") || nameEn.contains("pallof") || nameEn.contains("wheel")) {
                return "Core profundo anti-extensão/antirrotação (transverso abdominal, oblíquos e reto abdominal)";
            }
            if (nameEn.contains("twist") || nameEn.contains("oblique") || nameEn.contains("woodchop")) {
                return "Oblíquos internos e externos (potência rotacional de tronco)";
            }
            return "Reto abdominal e estabilizadores da parede anterior do tronco";
        }
        if ("cardio".equals(bp) || "cardiovascular system".equals(target)) {
            return "Sistema cardiorrespiratório (VO2, resistência metabólica e cadeia motora global)";
        }
        return "Cadeia muscular integrada (" + target + ")";
    }

    private static String resolveJointActionsPt(
            String nameEn, String bp, String target, BiomechanicsProfile bio, PrepModality prep
    ) {
        if (prep == PrepModality.ACTIVE_MOBILITY) {
            if (nameEn.contains("ankle")) return "Dorsiflexão ativa do tornozelo em cadeia fechada";
            if (nameEn.contains("90/90") || nameEn.contains("hip") || nameEn.contains("cossack")) return "Rotação interna/externa e abdução ativa do quadril";
            if (nameEn.contains("thoracic") || nameEn.contains("open book")) return "Rotação e extensão segmentar da coluna torácica";
            if (nameEn.contains("shoulder") || nameEn.contains("scapular")) return "Flexão acima da cabeça e rotação superior da escápula";
            return "Mobilização articular ativa controlada em amplitude final";
        }
        if (prep == PrepModality.STATIC_FLEXIBILITY) {
            return "Alongamento estático passivo para ganho de flexibilidade tecidual e relaxamento muscular";
        }
        return switch (bio.movementPattern()) {
            case HORIZONTAL_PUSH, INCLINE_PUSH -> "Adução horizontal e flexão do ombro + extensão do cotovelo";
            case VERTICAL_PUSH -> "Flexão/abdução do ombro acima da cabeça + extensão do cotovelo";
            case VERTICAL_PULL -> "Adução/extensão do ombro + depressão escapular + flexão do cotovelo";
            case HORIZONTAL_PULL -> "Extensão horizontal do ombro + retração escapular";
            case KNEE_DOMINANT, UNILATERAL_LEG -> "Extensão coordenada de joelho e quadril sob controle postural";
            case HIP_HINGE -> "Extensão potente de quadril (dobradiça) com coluna neutra";
            case GLUTE_BRIDGE -> "Extensão terminal de quadril com pico de contração glútea";
            case LATERAL_DELT -> "Abdução do ombro no plano escapular";
            case REAR_DELT -> "Abdução horizontal e rotação externa do ombro";
            case BICEPS_STRETCHED, BICEPS_SHORTENED -> "Flexão do cotovelo e supinação do antebraço";
            case TRICEPS_OVERHEAD, TRICEPS_PUSHDOWN -> "Extensão do cotovelo (com pré-estiramento ou estabilidade da cabeça longa)";
            case CALVES -> "Flexão plantar do tornozelo com controle do ciclo alongamento-encurtamento";
            case FOREARMS -> "Flexão/extensão do punho e preensão isométrica";
            case CORE_ANTI_EXT -> "Estabilização isométrica da coluna contra hiperextensão e rotação";
            case CORE_FLEXION -> "Flexão ativa da coluna toracolombar e controle pélvico";
            case CARDIO -> "Trabalho cíclico de condicionamento metabólico e coordenação";
            default -> "Ação articular combinada de força e estabilização";
        };
    }

    private static int computeMobilityScore(String extId, String nameEn, PrepModality prep) {
        if (prep == PrepModality.ACTIVE_MOBILITY) return 96;
        if (prep == PrepModality.DYNAMIC_ACTIVATION) return 75;
        if (prep == PrepModality.STATIC_FLEXIBILITY) return 60;
        if (nameEn.contains("deep") || nameEn.contains("full squat") || nameEn.contains("bulgarian")
                || nameEn.contains("pullover") || nameEn.contains("romanian")) {
            return 45; // Loaded mobility under tension
        }
        return 20;
    }

    private static int computeFlexibilityScore(String extId, String nameEn, PrepModality prep, BiomechanicsProfile bio) {
        if (prep == PrepModality.STATIC_FLEXIBILITY) return 96;
        if (prep == PrepModality.ACTIVE_MOBILITY) return 80;
        if (bio.stretchBiased()) return 55; // Eccentric stretch-mediated fascicle lengthening
        return 15;
    }

    private static int computePowerScore(String nameEn, String eq, BiomechanicsProfile bio, PrepModality prep) {
        if (prep == PrepModality.ACTIVE_MOBILITY || prep == PrepModality.STATIC_FLEXIBILITY) return 15;
        if (nameEn.contains("jump") || nameEn.contains("snatch") || nameEn.contains("clean")
                || nameEn.contains("jerk") || nameEn.contains("plyo") || nameEn.contains("throw")
                || nameEn.contains("slam") || nameEn.contains("sprint") || nameEn.contains("skater")) {
            return 95;
        }
        if (nameEn.contains("swing") || nameEn.contains("woodchop") || nameEn.contains("trap bar")
                || nameEn.contains("hip thrust") || nameEn.contains("bulgarian") || nameEn.contains("squat")
                || nameEn.contains("deadlift") || nameEn.contains("push press")) {
            return 78;
        }
        if (bio.compound()) return 60;
        return 25;
    }

    private static int computeStrengthScore(String nameEn, String eq, BiomechanicsProfile bio, PrepModality prep) {
        if (prep != PrepModality.WORKING_LOAD) return 20;
        int base = bio.compound() ? 75 : 42;
        if (eq.contains("barbell") || "trap bar".equals(eq) || "weighted".equals(eq)) base += 18;
        else if ("dumbbell".equals(eq) || "leverage machine".equals(eq) || "sled machine".equals(eq)) base += 10;
        if (nameEn.contains("squat") || nameEn.contains("deadlift") || nameEn.contains("bench press")
                || nameEn.contains("overhead press") || nameEn.contains("pull-up") || nameEn.contains("dip")
                || nameEn.contains("bent over row")) {
            base += 10;
        }
        return Math.min(100, base);
    }

    private static int computeHypertrophyScore(
            String nameEn, String eq, BiomechanicsProfile bio, ResistanceCurve curve, PrepModality prep
    ) {
        if (prep != PrepModality.WORKING_LOAD) return 15;
        int base = Math.min(82, bio.sfrScore());
        if (curve == ResistanceCurve.STRETCH_OVERLOADED) base += 14;
        else if (curve == ResistanceCurve.MID_RANGE) base += 8;
        if ("cable".equals(eq) || eq.contains("machine") || "dumbbell".equals(eq)) base += 6;
        if (nameEn.contains("burpee") || nameEn.contains("jumping jack") || nameEn.contains("sprint")) base = 25;
        return Math.max(15, Math.min(100, base));
    }

    private static int computeJointSafetyScore(BiomechanicsProfile bio, String eq, PrepModality prep) {
        if (prep == PrepModality.ACTIVE_MOBILITY || prep == PrepModality.STATIC_FLEXIBILITY
                || prep == PrepModality.DYNAMIC_ACTIVATION) {
            return 95;
        }
        int base = 95 - (bio.axialFatigue() * 11);
        if (bio.heavyAxialBarbell()) base -= 12;
        if ("cable".equals(eq) || eq.contains("machine")) base += 10;
        return Math.max(30, Math.min(98, base));
    }

    private static String buildDeepPurposePt(
            String anatomy,
            String jointActions,
            ResistanceCurve curve,
            PrepModality prep,
            int strength,
            int hypertrophy,
            int power,
            int mobility,
            int flexibility
    ) {
        if (prep == PrepModality.ACTIVE_MOBILITY) {
            return "Mobilidade ativa (" + anatomy + "): " + jointActions
                    + ". Ideal antes do treino para ganhar amplitude com controle neuromuscular sem reduzir força.";
        }
        if (prep == PrepModality.STATIC_FLEXIBILITY) {
            return "Flexibilidade tecidual (" + anatomy + "): " + jointActions
                    + ". Ideal após o treino ou em sessões leves para soltar encurtamentos sem reduzir explosão antes de cargas pesadas.";
        }
        if (prep == PrepModality.DYNAMIC_ACTIVATION) {
            return "Pré-ativação e proteção (" + anatomy + "): " + jointActions
                    + ". Desperta estabilizadores profundos e protege articulações antes do trabalho principal.";
        }
        String curveText = switch (curve) {
            case STRETCH_OVERLOADED -> "pico de tensão na posição alongada (excelente para hipertrofia mediada por alongamento)";
            case SHORTENED_PEAK -> "pico de tensão na contração máxima";
            case BALLISTIC_RFD -> "alta taxa de produção de força rápida (potência e explosão atlética)";
            default -> "tensão contínua equilibrada ao longo da amplitude";
        };
        String primaryOutcome;
        if (power >= 85) primaryOutcome = "explosão atlética e transferência esportiva";
        else if (strength >= 88 && hypertrophy >= 80) primaryOutcome = "força máxima e hipertrofia sólida";
        else if (strength >= 88) primaryOutcome = "força máxima e progressão neural";
        else if (hypertrophy >= 80) primaryOutcome = "hipertrofia eficiente com ótima relação estímulo-fadiga";
        else primaryOutcome = "fortalecimento direcionado e equilíbrio muscular";

        return "Trabalha " + anatomy + " com " + curveText + "; foco principal em " + primaryOutcome + ".";
    }

    private static String safeLower(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }
}
