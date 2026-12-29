package com.fitraa.domain.engine;

import com.fitraa.domain.engine.ExerciseBiomechanicsClassifier.BiomechanicsProfile;
import com.fitraa.domain.engine.InjuryGuardrailEngine.InjuryArea;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.RecoveryCapacity;
import com.fitraa.domain.model.Sex;
import com.fitraa.domain.model.StressLevel;
import com.fitraa.domain.model.User;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure-domain Sports & Exercise Medicine clinical decision engine.
 *
 * Synthesizes evidence-based medical guidelines for exercise prescription:
 *  - ACSM Guidelines for Exercise Testing & Prescription (11th ed.)
 *  - AHA / ESC Hypertension & Valsalva Hemodynamic Safety
 *  - Osteogenesis / Sarcopenia Prevention in Masters Athletes (Wolff's Law)
 *  - Tendon & Collagen Remodeling via Heavy Slow Resistance (HSR / Alfredson / Silbernagel)
 *  - Stuart McGill Lumbar Spine Hygiene (anti-flexion / anti-rotation bracing)
 *  - Mike Boyle / Gray Cook Joint-by-Joint Kinetic Chain (Mobility vs Stability alternation)
 *  - Metabolic / High-BMI Articular Cartilage Offloading
 *  - Autonomic Nervous System, Sleep & Endocrine Recovery Guardrails
 *  - Sex-Specific Neuromuscular Fatigue Resistance & Recovery Calibration
 *
 * Zero Spring dependencies.
 */
public final class SportsMedicineKnowledgeEngine {

    public enum JointNeed {
        MOBILITY,
        STABILITY
    }

    /**
     * Joint-by-Joint Kinetic Chain Model (Boyle / Cook):
     * Adjacent joints alternate between needing primary mobility and primary stability.
     * Pain at a stability joint (knee, lumbar) frequently originates from stiffness at an adjacent mobility joint (ankle, hip, thoracic).
     */
    public static final Map<String, JointNeed> JOINT_BY_JOINT_MAP;

    static {
        Map<String, JointNeed> m = new LinkedHashMap<>();
        m.put("FOOT_ARCH", JointNeed.STABILITY);
        m.put("ANKLE", JointNeed.MOBILITY);
        m.put("KNEE", JointNeed.STABILITY);
        m.put("HIP", JointNeed.MOBILITY);
        m.put("LUMBAR_SPINE", JointNeed.STABILITY);
        m.put("THORACIC_SPINE", JointNeed.MOBILITY);
        m.put("SCAPULA", JointNeed.STABILITY);
        m.put("GLENOHUMERAL_SHOULDER", JointNeed.MOBILITY);
        m.put("CERVICAL_SPINE", JointNeed.STABILITY);
        JOINT_BY_JOINT_MAP = Map.copyOf(m);
    }

    public record MedicalTrainingProfile(
            boolean hypertensionGuard,
            boolean cardiorespiratoryCaution,
            boolean highBmiJointOffload,
            boolean severeBmiOffload,
            boolean mastersOsteogenesisMode,
            boolean seniorFallPreventionMode,
            boolean anatomicalAdaptationDetraining,
            boolean tendonHsrRemodelingNeeded,
            boolean mcGillSpineHygieneNeeded,
            boolean cnsEndocrineRecoveryGuard,
            boolean femaleFasterInterSetRecovery,
            int minSafeRepsFloor,
            double maxRecommendedRpe,
            int extraInterSetRestSeconds,
            boolean blockSupramaximalValsalva,
            boolean blockHighImpactPlyo,
            boolean blockMetabolicExtremeFinishers,
            List<String> clinicalNotesPt
    ) {
    }

    private SportsMedicineKnowledgeEngine() {
    }

    /**
     * Convenience entrypoint so every Fitraa AI engine (Daily Custom, Home Calisthenics,
     * Progression Coach, Load Safety, Adaptive Routine Auditor, Supplement Advisor) evaluates
     * the exact same holistic clinical & sports-medicine profile for a user.
     */
    public static MedicalTrainingProfile evaluateForUser(User user) {
        if (user == null) {
            return evaluate(null, 28, null, null, null, null, Set.of(), false, false, false, false);
        }
        BigDecimal bmi = null;
        if (user.getWeightKg() != null && user.getHeightCm() != null && user.getHeightCm().doubleValue() >= 100.0) {
            double hMeters = user.getHeightCm().doubleValue() / 100.0;
            bmi = BigDecimal.valueOf(user.getWeightKg().doubleValue() / (hMeters * hMeters))
                    .setScale(1, RoundingMode.HALF_UP);
        }
        int age = user.getAge() != null ? user.getAge() : 28;
        List<String> rawFlags = user.getInjuriesLimitations() != null ? user.getInjuriesLimitations() : List.of();
        Set<InjuryArea> injuries = InjuryGuardrailEngine.parseFlags(rawFlags);

        boolean hypertensionFlag = false;
        boolean cardioFlag = false;
        boolean postInjuryRehabFlag = !injuries.isEmpty();
        boolean recentSedentaryFlag = user.getTrainingExperienceMonths() != null
                && user.getTrainingExperienceMonths() <= 2;

        for (String raw : rawFlags) {
            String f = safeLower(raw);
            if (f.contains("hypertension") || f.contains("hipertens") || f.contains("pressao") || f.contains("pressão")) {
                hypertensionFlag = true;
            }
            if (f.contains("cardio") || f.contains("heart") || f.contains("corac") || f.contains("asma") || f.contains("asthma")) {
                cardioFlag = true;
            }
            if (f.contains("rehab") || f.contains("pos_cirurg") || f.contains("pós") || f.contains("cirurg")) {
                postInjuryRehabFlag = true;
            }
            if (f.contains("sedentar") || f.contains("retorn")) {
                recentSedentaryFlag = true;
            }
        }

        return evaluate(
                bmi,
                age,
                user.getSex(),
                user.getSleepHoursAvg(),
                user.getStressLevel(),
                user.getRecoveryCapacity(),
                injuries,
                hypertensionFlag,
                cardioFlag,
                recentSedentaryFlag,
                postInjuryRehabFlag
        );
    }

    public static MedicalTrainingProfile evaluate(
            BigDecimal bmi,
            int age,
            Sex sex,
            BigDecimal sleepHours,
            StressLevel stressLevel,
            RecoveryCapacity recoveryCapacity,
            Set<InjuryArea> injuries,
            boolean hypertensionFlag,
            boolean cardioCautionFlag,
            boolean recentSedentaryFlag,
            boolean postInjuryRehabFlag
    ) {
        Set<InjuryArea> safeInjuries = injuries != null ? injuries : Set.of();
        double bmiVal = bmi != null ? bmi.doubleValue() : 23.0;

        boolean highBmi = bmiVal >= 30.0;
        boolean severeBmi = bmiVal >= 34.0;
        boolean masters = age >= 50;
        boolean senior = age >= 60;
        boolean lowSleep = sleepHours != null && sleepHours.doubleValue() < 6.5;
        boolean cnsGuard = lowSleep
                || stressLevel == StressLevel.HIGH
                || recoveryCapacity == RecoveryCapacity.LOW;
        boolean tendonHsr = postInjuryRehabFlag
                || safeInjuries.contains(InjuryArea.ANKLES_FEET)
                || safeInjuries.contains(InjuryArea.KNEES)
                || safeInjuries.contains(InjuryArea.SHOULDERS)
                || safeInjuries.contains(InjuryArea.WRISTS_ELBOWS);
        boolean mcGill = safeInjuries.contains(InjuryArea.LOWER_BACK)
                || safeInjuries.contains(InjuryArea.NECK_CERVICAL);
        boolean femaleRecovery = sex == Sex.FEMALE;

        int minSafeReps = 4;
        if (hypertensionFlag || cardioCautionFlag) {
            minSafeReps = Math.max(minSafeReps, 8);
        }
        if (recentSedentaryFlag || senior || postInjuryRehabFlag) {
            minSafeReps = Math.max(minSafeReps, 10);
        }

        double maxRpe = 9.0;
        if (cardioCautionFlag) {
            maxRpe = 7.0;
        } else if (hypertensionFlag || recentSedentaryFlag || postInjuryRehabFlag || senior) {
            maxRpe = 7.5;
        } else if (cnsGuard || masters) {
            maxRpe = 8.0;
        }

        int extraRest = 0;
        if (hypertensionFlag || cardioCautionFlag) extraRest += 20;
        if (severeBmi) extraRest += 25;
        else if (highBmi) extraRest += 15;
        if (senior) extraRest += 20;
        else if (masters) extraRest += 10;
        if (cnsGuard) extraRest += 15;
        if (femaleRecovery && extraRest == 0) extraRest -= 10; // Faster inter-set PCr/autonomic recovery

        boolean blockValsalva = hypertensionFlag || cardioCautionFlag || senior || mcGill;
        boolean blockImpact = highBmi || senior || cardioCautionFlag
                || safeInjuries.contains(InjuryArea.KNEES)
                || safeInjuries.contains(InjuryArea.ANKLES_FEET)
                || safeInjuries.contains(InjuryArea.LOWER_BACK)
                || safeInjuries.contains(InjuryArea.HIPS);
        boolean blockExtremeMetabolic = cardioCautionFlag || hypertensionFlag || senior || recentSedentaryFlag;

        List<String> notes = new ArrayList<>();
        if (hypertensionFlag) {
            notes.add("Controle pressórico: evite prender a respiração (Valsalva) sob carga máxima; expire sempre na fase de força.");
        }
        if (cardioCautionFlag) {
            notes.add("Cuidado cardiorrespiratório: esforço moderado contínuo (RPE ≤ 7) com aquecimento progressivo obrigatório.");
        }
        if (highBmi) {
            notes.add("Proteção de cartilagem e impacto: priorizamos cadeia fechada estável, polias e máquinas sem saltos de alto impacto.");
        }
        if (masters) {
            notes.add("Longevidade 50+: estímulo mecânico controlado para preservar massa magra, densidade óssea e saúde tendínea.");
        }
        if (recentSedentaryFlag) {
            notes.add("Readaptação anatômica: volume progressivo para os tendões acompanharem o ganho rápido de força muscular.");
        }
        if (tendonHsr) {
            notes.add("Remodelagem tendínea (HSR): controle lento na volta (3s), sem quicar no final do movimento, mantendo dor ≤ 3/10.");
        }
        if (mcGill) {
            notes.add("Higiene da coluna (McGill): estabilidade de core anti-extensão/antirrotação e apoio de tronco nas cargas principais.");
        }
        if (cnsGuard) {
            notes.add("Proteção do sistema nervoso: sono/estresse exigem séries limpas e sem exaustão extrema para sustentar evolução.");
        }

        return new MedicalTrainingProfile(
                hypertensionFlag,
                cardioCautionFlag,
                highBmi,
                severeBmi,
                masters,
                senior,
                recentSedentaryFlag,
                tendonHsr,
                mcGill,
                cnsGuard,
                femaleRecovery,
                minSafeReps,
                maxRpe,
                extraRest,
                blockValsalva,
                blockImpact,
                blockExtremeMetabolic,
                List.copyOf(notes)
        );
    }

    /**
     * Scores how medically appropriate and safe an exercise is given the athlete's clinical profile.
     */
    public static int scoreMedicalSuitability(
            Exercise exercise,
            BiomechanicsProfile bio,
            MedicalTrainingProfile med
    ) {
        if (exercise == null || med == null) {
            return 0;
        }
        String nameEn = safeLower(exercise.getNameEn());
        String equipment = safeLower(exercise.getEquipment());
        boolean isImpact = nameEn.contains("jump") || nameEn.contains("hop") || nameEn.contains("plyo")
                || nameEn.contains("burpee") || nameEn.contains("sprint") || nameEn.contains("bound");
        boolean isSupportedMachineOrCable = equipment.contains("machine") || "cable".equals(equipment)
                || nameEn.contains("chest supported") || nameEn.contains("seated") || nameEn.contains("incline bench");
        boolean isHeavyOverheadOrInverted = nameEn.contains("decline") || nameEn.contains("handstand")
                || nameEn.contains("standing overhead press") || nameEn.contains("military press")
                || nameEn.contains("snatch") || nameEn.contains("clean and jerk");

        int score = 0;

        if (med.blockHighImpactPlyo() && isImpact) {
            score -= 120;
        }
        if (med.hypertensionGuard()) {
            if (bio.heavyAxialBarbell() || isHeavyOverheadOrInverted) {
                score -= 35;
            }
            if (isSupportedMachineOrCable) {
                score += 14;
            }
        }
        if (med.cardiorespiratoryCaution()) {
            if (isImpact || nameEn.contains("thruster") || nameEn.contains("swing")) {
                score -= 60;
            }
            if (isSupportedMachineOrCable) {
                score += 16;
            }
        }
        if (med.highBmiJointOffload()) {
            if (bio.highDemandBodyweight()) {
                score -= med.severeBmiOffload() ? 90 : 50;
            }
            if (isSupportedMachineOrCable || "assisted".equals(equipment)) {
                score += 18;
            }
        }
        if (med.mastersOsteogenesisMode()) {
            if (bio.unilateral() && !isImpact) {
                score += 12; // Balance & hip-bone density stimulus
            }
            if (bio.heavyAxialBarbell() && med.seniorFallPreventionMode()) {
                score -= 25;
            }
            if (isSupportedMachineOrCable) {
                score += 10;
            }
        }
        if (med.mcGillSpineHygieneNeeded()) {
            if (nameEn.contains("dead bug") || nameEn.contains("bird dog") || nameEn.contains("pallof")
                    || nameEn.contains("side plank") || nameEn.contains("glute bridge")) {
                score += 28;
            }
            if (nameEn.contains("sit-up") || nameEn.contains("sit up") || nameEn.contains("good morning")
                    || nameEn.contains("barbell deadlift") || nameEn.contains("bent over row")) {
                score -= 80;
            }
            if (isSupportedMachineOrCable) {
                score += 15;
            }
        }
        if (med.cnsEndocrineRecoveryGuard()) {
            if (bio.axialFatigue() >= 4) {
                score -= 18;
            }
            if (bio.sfrScore() >= 75) {
                score += 12;
            }
        }
        if (med.anatomicalAdaptationDetraining() && bio.heavyAxialBarbell()) {
            score -= 22;
        }

        return score;
    }

    /**
     * Explains the Joint-by-Joint clinical reasoning when an athlete reports pain or asks about an injury.
     */
    public static String explainJointByJointImpact(InjuryArea area, AppLanguage lang) {
        if (area == null) {
            return "";
        }
        return switch (area) {
            case KNEES -> tr(lang,
                    "Pela cadeia articular (Joint-by-Joint), o joelho é uma articulação de estabilidade situada entre duas articulações de mobilidade (tornozelo e quadril). Destravar tornozelo/quadril e fortalecer glúteo médio, posteriores e panturrilha reduz diretamente a pressão sobre a patela e ligamentos.",
                    "Per the Joint-by-Joint chain, the knee is a stability joint seated between two mobility joints (ankle and hip). Improving ankle/hip mobility while strengthening glute medius, hamstrings, and calves directly unloads the kneecap and ligaments.",
                    "Según la cadena articular, la rodilla necesita estabilidad mientras tobillo y cadera necesitan movilidad.");
            case LOWER_BACK -> tr(lang,
                    "A coluna lombar exige estabilidade (controle anti-extensão e antirrotação), enquanto quadril e coluna torácica precisam de mobilidade. Quando quadril ou torácica travam, a lombar compensa e sobrecarrega os discos.",
                    "The lumbar spine requires stability (anti-extension/anti-rotation) while hips and thoracic spine require mobility. Stiff hips or thoracic spine force the lumbar discs to compensate.",
                    "La columna lumbar exige estabilidad; cuando cadera o torácica se bloquean, la lumbar compensa.");
            case SHOULDERS -> tr(lang,
                    "O ombro depende de coluna torácica móvel e escápula estável (serrátil e trapézio inferior) + manguito rotador forte para girar sem pinçar os tendões no espaço subacromial.",
                    "Shoulder health depends on thoracic mobility, scapular stability (serratus & lower traps), and rotator cuff strength to avoid subacromial impingement.",
                    "El hombro depende de movilidad torácica, escápula estable y manguito rotador fuerte.");
            case ANKLES_FEET -> tr(lang,
                    "O tornozelo precisa de dorsiflexão livre e tendão de Aquiles forte (carga lenta HSR), apoiado por tibial anterior e glúteo médio para absorver aterrissagens sem torções nem canelite.",
                    "The ankle requires free dorsiflexion and strong Achilles/soleus capacity (HSR loading) backed by anterior tibialis and glute medius to absorb impact cleanly.",
                    "El tobillo requiere buena dorsiflexión y tendón fuerte (carga lenta HSR) junto con tibial anterior y glúteo medio.");
            default -> tr(lang,
                    "O treino respeita a biomecânica articular combinando mobilidade nas articulações rígidas e estabilidade muscular controlada nas regiões sensíveis.",
                    "Training respects joint biomechanics by pairing mobility on stiff segments with controlled muscular stability on sensitive areas.",
                    "El entrenamiento equilibra movilidad articular y estabilidad muscular controlada.");
        };
    }

    private static String safeLower(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    private static String tr(AppLanguage lang, String pt, String en, String es) {
        return switch (lang != null ? lang : AppLanguage.PT_BR) {
            case PT_BR -> pt;
            case EN -> en;
            case ES -> es;
        };
    }
}
