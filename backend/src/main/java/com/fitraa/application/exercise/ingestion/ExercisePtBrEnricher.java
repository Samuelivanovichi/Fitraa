package com.fitraa.application.exercise.ingestion;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class ExercisePtBrEnricher {

    private static final Set<String> LOWERCASE_TITLE_WORDS_EN = Set.of(
            "a", "an", "and", "at", "by", "for", "from", "in", "into", "of", "off", "on", "or", "over", "the", "to", "with"
    );
    private static final Set<String> UPPERCASE_ACRONYMS = Set.of(
            "ez", "bosu", "jm", "v", "t", "y", "l", "w", "sz", "pov", "trx"
    );

    private static final Map<String, String> BODY_PART_PT = Map.ofEntries(
            Map.entry("back", "costas"),
            Map.entry("cardio", "sistema cardiovascular"),
            Map.entry("chest", "peitoral"),
            Map.entry("lower arms", "antebraços"),
            Map.entry("lower legs", "panturrilhas"),
            Map.entry("neck", "pescoço"),
            Map.entry("shoulders", "ombros"),
            Map.entry("upper arms", "braços"),
            Map.entry("upper legs", "coxas e glúteos"),
            Map.entry("waist", "abdômen e core")
    );

    private static final Map<String, String> BODY_PART_EN = Map.ofEntries(
            Map.entry("back", "back"),
            Map.entry("cardio", "cardiovascular system"),
            Map.entry("chest", "chest"),
            Map.entry("lower arms", "forearms"),
            Map.entry("lower legs", "calves"),
            Map.entry("neck", "neck"),
            Map.entry("shoulders", "shoulders"),
            Map.entry("upper arms", "upper arms"),
            Map.entry("upper legs", "legs and glutes"),
            Map.entry("waist", "core and abs")
    );

    private static final Map<String, String> BODY_PART_ES = Map.ofEntries(
            Map.entry("back", "espalda"),
            Map.entry("cardio", "sistema cardiovascular"),
            Map.entry("chest", "pecho"),
            Map.entry("lower arms", "antebrazos"),
            Map.entry("lower legs", "pantorrillas"),
            Map.entry("neck", "cuello"),
            Map.entry("shoulders", "hombros"),
            Map.entry("upper arms", "brazos"),
            Map.entry("upper legs", "piernas y glúteos"),
            Map.entry("waist", "abdomen y core")
    );

    private static final Map<String, String> MUSCLE_PT = Map.ofEntries(
            Map.entry("abductors", "abdutores do quadril"),
            Map.entry("abs", "reto abdominal"),
            Map.entry("adductors", "adutores da coxa"),
            Map.entry("biceps", "bíceps braquial"),
            Map.entry("calves", "panturrilhas"),
            Map.entry("cardiovascular system", "sistema cardiorrespiratório"),
            Map.entry("delts", "deltoides"),
            Map.entry("forearms", "antebraços"),
            Map.entry("glutes", "glúteos"),
            Map.entry("hamstrings", "posteriores de coxa"),
            Map.entry("lats", "grande dorsal"),
            Map.entry("levator scapulae", "levantador da escápula"),
            Map.entry("pectorals", "peitoral maior"),
            Map.entry("quads", "quadríceps"),
            Map.entry("serratus anterior", "serrátil anterior"),
            Map.entry("spine", "eretores da espinha"),
            Map.entry("traps", "trapézio"),
            Map.entry("triceps", "tríceps braquial"),
            Map.entry("upper back", "parte superior das costas"),
            Map.entry("abdominals", "abdominais"),
            Map.entry("ankle stabilizers", "estabilizadores do tornozelo"),
            Map.entry("ankles", "tornozelos"),
            Map.entry("anterior deltoids", "deltoide anterior"),
            Map.entry("back", "costas"),
            Map.entry("brachialis", "braquial"),
            Map.entry("chest", "peitoral"),
            Map.entry("core", "core"),
            Map.entry("deltoids", "deltoides"),
            Map.entry("feet", "pés"),
            Map.entry("gastrocnemius", "gastrocnêmio"),
            Map.entry("grip muscles", "músculos da pegada"),
            Map.entry("groin", "virilha e adutores"),
            Map.entry("hands", "mãos"),
            Map.entry("hip flexors", "flexores de quadril"),
            Map.entry("inner thighs", "parte interna das coxas"),
            Map.entry("lateral deltoids", "deltoide lateral"),
            Map.entry("latissimus dorsi", "grande dorsal"),
            Map.entry("lower abs", "abdômen inferior"),
            Map.entry("lower back", "lombar"),
            Map.entry("obliques", "oblíquos"),
            Map.entry("quadriceps", "quadríceps"),
            Map.entry("rear deltoids", "deltoide posterior"),
            Map.entry("rhomboids", "romboides"),
            Map.entry("rotator cuff", "manguito rotador"),
            Map.entry("shins", "tibial anterior"),
            Map.entry("shoulders", "ombros"),
            Map.entry("soleus", "sóleo"),
            Map.entry("sternocleidomastoid", "esternocleidomastoideo"),
            Map.entry("trapezius", "trapézio"),
            Map.entry("upper chest", "peitoral superior"),
            Map.entry("wrist extensors", "extensores de punho"),
            Map.entry("wrist flexors", "flexores de punho"),
            Map.entry("wrists", "punhos")
    );

    private static final Map<String, String> MUSCLE_EN = Map.ofEntries(
            Map.entry("abductors", "hip abductors"),
            Map.entry("abs", "rectus abdominis"),
            Map.entry("adductors", "hip adductors"),
            Map.entry("biceps", "biceps brachii"),
            Map.entry("calves", "calves"),
            Map.entry("cardiovascular system", "cardiovascular system"),
            Map.entry("delts", "deltoids"),
            Map.entry("forearms", "forearms"),
            Map.entry("glutes", "glutes"),
            Map.entry("hamstrings", "hamstrings"),
            Map.entry("lats", "latissimus dorsi"),
            Map.entry("levator scapulae", "levator scapulae"),
            Map.entry("pectorals", "pectoralis major"),
            Map.entry("quads", "quadriceps"),
            Map.entry("serratus anterior", "serratus anterior"),
            Map.entry("spine", "spinal erectors"),
            Map.entry("traps", "trapezius"),
            Map.entry("triceps", "triceps brachii"),
            Map.entry("upper back", "upper back"),
            Map.entry("abdominals", "abdominals"),
            Map.entry("ankle stabilizers", "ankle stabilizers"),
            Map.entry("ankles", "ankles"),
            Map.entry("anterior deltoids", "anterior deltoids"),
            Map.entry("back", "back"),
            Map.entry("brachialis", "brachialis"),
            Map.entry("chest", "chest"),
            Map.entry("core", "core"),
            Map.entry("deltoids", "deltoids"),
            Map.entry("feet", "feet"),
            Map.entry("gastrocnemius", "gastrocnemius"),
            Map.entry("grip muscles", "grip muscles"),
            Map.entry("groin", "groin"),
            Map.entry("hands", "hands"),
            Map.entry("hip flexors", "hip flexors"),
            Map.entry("inner thighs", "inner thighs"),
            Map.entry("lateral deltoids", "lateral deltoids"),
            Map.entry("latissimus dorsi", "latissimus dorsi"),
            Map.entry("lower abs", "lower abs"),
            Map.entry("lower back", "lower back"),
            Map.entry("obliques", "obliques"),
            Map.entry("quadriceps", "quadriceps"),
            Map.entry("rear deltoids", "rear deltoids"),
            Map.entry("rhomboids", "rhomboids"),
            Map.entry("rotator cuff", "rotator cuff"),
            Map.entry("shins", "tibialis anterior"),
            Map.entry("shoulders", "shoulders"),
            Map.entry("soleus", "soleus"),
            Map.entry("sternocleidomastoid", "sternocleidomastoid"),
            Map.entry("trapezius", "trapezius"),
            Map.entry("upper chest", "upper chest"),
            Map.entry("wrist extensors", "wrist extensors"),
            Map.entry("wrist flexors", "wrist flexors"),
            Map.entry("wrists", "wrists")
    );

    private static final Map<String, String> MUSCLE_ES = Map.ofEntries(
            Map.entry("abductors", "abductores de cadera"),
            Map.entry("abs", "recto abdominal"),
            Map.entry("adductors", "aductores de muslo"),
            Map.entry("biceps", "bíceps braquial"),
            Map.entry("calves", "pantorrillas"),
            Map.entry("cardiovascular system", "sistema cardiorrespiratorio"),
            Map.entry("delts", "deltoides"),
            Map.entry("forearms", "antebrazos"),
            Map.entry("glutes", "glúteos"),
            Map.entry("hamstrings", "isquiotibiales"),
            Map.entry("lats", "dorsal ancho"),
            Map.entry("levator scapulae", "elevador de la escápula"),
            Map.entry("pectorals", "pectoral mayor"),
            Map.entry("quads", "cuádriceps"),
            Map.entry("serratus anterior", "serrato anterior"),
            Map.entry("spine", "erectores espinales"),
            Map.entry("traps", "trapecio"),
            Map.entry("triceps", "tríceps braquial"),
            Map.entry("upper back", "espalda alta"),
            Map.entry("abdominals", "abdominales"),
            Map.entry("ankle stabilizers", "estabilizadores del tobillo"),
            Map.entry("ankles", "tobillos"),
            Map.entry("anterior deltoids", "deltoides anterior"),
            Map.entry("back", "espalda"),
            Map.entry("brachialis", "braquial"),
            Map.entry("chest", "pecho"),
            Map.entry("core", "core"),
            Map.entry("deltoids", "deltoides"),
            Map.entry("feet", "pies"),
            Map.entry("gastrocnemius", "gastrocnemio"),
            Map.entry("grip muscles", "músculos de agarre"),
            Map.entry("groin", "ingle y aductores"),
            Map.entry("hands", "manos"),
            Map.entry("hip flexors", "flexores de cadera"),
            Map.entry("inner thighs", "cara interna del muslo"),
            Map.entry("lateral deltoids", "deltoides lateral"),
            Map.entry("latissimus dorsi", "dorsal ancho"),
            Map.entry("lower abs", "abdomen inferior"),
            Map.entry("lower back", "zona lumbar"),
            Map.entry("obliques", "oblicuos"),
            Map.entry("quadriceps", "cuádriceps"),
            Map.entry("rear deltoids", "deltoides posterior"),
            Map.entry("rhomboids", "romboides"),
            Map.entry("rotator cuff", "manguito rotador"),
            Map.entry("shins", "tibial anterior"),
            Map.entry("shoulders", "hombros"),
            Map.entry("soleus", "sóleo"),
            Map.entry("sternocleidomastoid", "esternocleidomastoideo"),
            Map.entry("trapezius", "trapecio"),
            Map.entry("upper chest", "pectoral superior"),
            Map.entry("wrist extensors", "extensores de muñeca"),
            Map.entry("wrist flexors", "flexores de muñeca"),
            Map.entry("wrists", "muñecas")
    );

    private static final Map<String, String> EQUIPMENT_PT = Map.ofEntries(
            Map.entry("assisted", "máquina assistida"),
            Map.entry("band", "elástico"),
            Map.entry("barbell", "barra"),
            Map.entry("body weight", "peso corporal"),
            Map.entry("bosu ball", "meia bola BOSU"),
            Map.entry("cable", "polia"),
            Map.entry("dumbbell", "halteres"),
            Map.entry("elliptical machine", "elíptico"),
            Map.entry("ez barbell", "barra W"),
            Map.entry("hammer", "máquina articulada"),
            Map.entry("kettlebell", "kettlebell"),
            Map.entry("leverage machine", "máquina articulada"),
            Map.entry("medicine ball", "bola medicinal"),
            Map.entry("olympic barbell", "barra olímpica"),
            Map.entry("resistance band", "faixa elástica"),
            Map.entry("roller", "rolo de liberação"),
            Map.entry("rope", "corda"),
            Map.entry("skierg machine", "ergômetro de esqui"),
            Map.entry("sled machine", "máquina guiada"),
            Map.entry("smith machine", "máquina guiada"),
            Map.entry("stability ball", "bola suíça"),
            Map.entry("stationary bike", "bicicleta ergométrica"),
            Map.entry("stepmill machine", "simulador de escada"),
            Map.entry("tire", "pneu"),
            Map.entry("trap bar", "barra hexagonal"),
            Map.entry("upper body ergometer", "ergômetro de braços"),
            Map.entry("weighted", "carga adicional"),
            Map.entry("wheel roller", "roda abdominal")
    );

    private static final Map<String, String> EQUIPMENT_EN = Map.ofEntries(
            Map.entry("assisted", "assisted machine"),
            Map.entry("band", "resistance band"),
            Map.entry("barbell", "barbell"),
            Map.entry("body weight", "bodyweight"),
            Map.entry("bosu ball", "BOSU ball"),
            Map.entry("cable", "cable pulley"),
            Map.entry("dumbbell", "dumbbells"),
            Map.entry("elliptical machine", "elliptical machine"),
            Map.entry("ez barbell", "EZ curl bar"),
            Map.entry("hammer", "plate-loaded leverage machine"),
            Map.entry("kettlebell", "kettlebell"),
            Map.entry("leverage machine", "leverage machine"),
            Map.entry("medicine ball", "medicine ball"),
            Map.entry("olympic barbell", "Olympic barbell"),
            Map.entry("resistance band", "resistance band"),
            Map.entry("roller", "foam roller"),
            Map.entry("rope", "rope"),
            Map.entry("skierg machine", "SkiErg machine"),
            Map.entry("sled machine", "sled machine"),
            Map.entry("smith machine", "Smith machine"),
            Map.entry("stability ball", "stability ball"),
            Map.entry("stationary bike", "stationary bike"),
            Map.entry("stepmill machine", "stepmill machine"),
            Map.entry("tire", "heavy tire"),
            Map.entry("trap bar", "trap bar"),
            Map.entry("upper body ergometer", "upper body ergometer"),
            Map.entry("weighted", "added weight"),
            Map.entry("wheel roller", "ab wheel roller")
    );

    private static final Map<String, String> EQUIPMENT_ES = Map.ofEntries(
            Map.entry("assisted", "máquina asistida"),
            Map.entry("band", "banda elástica"),
            Map.entry("barbell", "barra"),
            Map.entry("body weight", "peso corporal"),
            Map.entry("bosu ball", "semiesfera BOSU"),
            Map.entry("cable", "polea"),
            Map.entry("dumbbell", "mancuernas"),
            Map.entry("elliptical machine", "máquina elíptica"),
            Map.entry("ez barbell", "barra Z"),
            Map.entry("hammer", "máquina articulada"),
            Map.entry("kettlebell", "pesa rusa"),
            Map.entry("leverage machine", "máquina de palanca"),
            Map.entry("medicine ball", "balón medicinal"),
            Map.entry("olympic barbell", "barra olímpica"),
            Map.entry("resistance band", "banda de resistencia"),
            Map.entry("roller", "rodillo de espuma"),
            Map.entry("rope", "cuerda"),
            Map.entry("skierg machine", "ergómetro de esquí"),
            Map.entry("sled machine", "máquina guiada"),
            Map.entry("smith machine", "multipower"),
            Map.entry("stability ball", "balón suizo"),
            Map.entry("stationary bike", "bicicleta estática"),
            Map.entry("stepmill machine", "escaladora"),
            Map.entry("tire", "neumático"),
            Map.entry("trap bar", "barra hexagonal"),
            Map.entry("upper body ergometer", "ergómetro de tren superior"),
            Map.entry("weighted", "lastre adicional"),
            Map.entry("wheel roller", "rueda abdominal")
    );

    private static final Map<String, String> KNOWN_NAMES_PT = buildKnownExerciseNamesPt();
    private static final Map<String, String> KNOWN_NAMES_ES = buildKnownExerciseNamesEs();
    private static final List<PhraseRule> PHRASE_RULES_PT = buildPhraseRulesPt();
    private static final List<PhraseRule> PHRASE_RULES_ES = buildPhraseRulesEs();

    public EnrichedExerciseData enrich(ExerciseDbRecord record) {
        String rawNameEn = sanitizeSourceName(record.nameEn());
        String nameEn = formatTitleCaseEn(rawNameEn);
        ExerciseAnatomyCorrector.CorrectedAnatomy corrected = ExerciseAnatomyCorrector.correct(
                rawNameEn,
                record.bodyPart(),
                record.targetMuscle(),
                record.secondaryMuscles()
        );
        String bodyPart = corrected.bodyPart();
        String targetMuscle = corrected.targetMuscle();
        String equipment = normalize(record.equipment(), "body weight");
        List<String> secondary = corrected.secondaryMuscles();

        String namePt = (record.namePtOverride() != null && !record.namePtOverride().isBlank())
                ? record.namePtOverride().trim()
                : translateNameToPt(rawNameEn, bodyPart, targetMuscle);

        String nameEs = translateNameToEs(rawNameEn, bodyPart, targetMuscle);

        PatternKind pattern = detectPattern(rawNameEn.toLowerCase(Locale.ROOT), bodyPart, targetMuscle);
        ExerciseInstructionCatalog.CuratedGuide curated = ExerciseInstructionCatalog.find(rawNameEn);

        List<String> instructionsEn = cleanEnglishInstructions(record.instructionsEn(), nameEn, equipment, targetMuscle, pattern);
        List<String> instructionsPt = (record.instructionsPtOverride() != null && !record.instructionsPtOverride().isEmpty())
                ? cleanOverrideInstructions(record.instructionsPtOverride())
                : (curated != null && !curated.instructionsPt().isEmpty())
                        ? curated.instructionsPt()
                        : buildInstructionsPt(namePt, equipment, bodyPart, targetMuscle, pattern);
        List<String> instructionsEs = buildInstructionsEs(nameEs, equipment, bodyPart, targetMuscle, pattern);

        String explanationPt = (record.explanationPtOverride() != null && !record.explanationPtOverride().isBlank())
                ? record.explanationPtOverride().trim()
                : (curated != null && curated.explanationPt() != null && !curated.explanationPt().isBlank())
                        ? curated.explanationPt()
                        : buildExplanationPt(namePt, equipment, bodyPart, targetMuscle);
        String explanationEn = buildExplanationEn(nameEn, equipment, bodyPart, targetMuscle);
        String explanationEs = buildExplanationEs(nameEs, equipment, bodyPart, targetMuscle);

        String purposePt = (record.purposePtOverride() != null && !record.purposePtOverride().isBlank())
                ? record.purposePtOverride().trim()
                : buildPurposePt(bodyPart, targetMuscle, secondary);
        String purposeEn = buildPurposeEn(bodyPart, targetMuscle, secondary);
        String purposeEs = buildPurposeEs(bodyPart, targetMuscle, secondary);

        return new EnrichedExerciseData(
                nameEn,
                namePt,
                nameEs,
                bodyPart,
                targetMuscle,
                secondary,
                equipment,
                instructionsPt,
                instructionsEn,
                instructionsEs,
                explanationPt,
                explanationEn,
                explanationEs,
                purposePt,
                purposeEn,
                purposeEs
        );
    }

    public String translateNameToPt(String nameEn) {
        return translateNameToPt(nameEn, "", "");
    }

    public String translateNameToPt(String nameEn, String bodyPart, String targetMuscle) {
        return ExerciseNameComposer.composePt(nameEn, bodyPart, targetMuscle);
    }

    public String translateNameToEs(String nameEn) {
        return translateNameToEs(nameEn, "", "");
    }

    public String translateNameToEs(String nameEn, String bodyPart, String targetMuscle) {
        return ExerciseNameComposer.composeEs(nameEn, bodyPart, targetMuscle);
    }

    private static String sanitizeSourceName(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace("в°", "°").replace("Â°", "°").trim();
    }

    public static Map<String, String> bodyPartTranslations() {
        return BODY_PART_PT;
    }

    public static Map<String, String> muscleTranslations() {
        return MUSCLE_PT;
    }

    public static Map<String, String> equipmentTranslations() {
        return EQUIPMENT_PT;
    }

    private String applyRules(String lowercaseKey, List<PhraseRule> rules, String fallbackRaw) {
        String translated = lowercaseKey;
        for (PhraseRule rule : rules) {
            translated = rule.pattern.matcher(translated).replaceAll(rule.replacement);
        }
        translated = translated
                .replaceAll("\\s*[-–—]\\s*", " ")
                .replaceAll("\\s+", " ")
                .replaceAll("\\s+,", ",")
                .replaceAll("\\(\\s+", "(")
                .replaceAll("\\s+\\)", ")")
                .replaceAll("\\(\\)", "")
                .replaceAll("^(de|com|con|na|no|en|para|a|o|el|la)\\s+", "")
                .trim();

        if (translated.isBlank()) {
            return capitalizeFirst(fallbackRaw);
        }
        return capitalizeFirst(translated);
    }

    private static String formatTitleCaseEn(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String[] tokens = raw.trim().replaceAll("\\s+", " ").split(" ");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < tokens.length; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(formatTitleTokenEn(tokens[i], i == 0 || i == tokens.length - 1));
        }
        return sb.toString();
    }

    private static String formatTitleTokenEn(String token, boolean forceCapitalize) {
        if (token.isEmpty()) {
            return token;
        }
        // Handle parenthesized tokens like (male)
        if (token.startsWith("(") && token.length() > 1) {
            return "(" + formatTitleTokenEn(token.substring(1), true);
        }
        if (token.contains("-")) {
            String[] parts = token.split("-", -1);
            StringBuilder joined = new StringBuilder();
            for (int i = 0; i < parts.length; i++) {
                if (i > 0) {
                    joined.append('-');
                }
                joined.append(formatTitleTokenEn(parts[i], true));
            }
            return joined.toString();
        }
        String cleanAlpha = token.replaceAll("[^a-zA-Z]", "").toLowerCase(Locale.ROOT);
        if (UPPERCASE_ACRONYMS.contains(cleanAlpha)) {
            return token.toUpperCase(Locale.ROOT);
        }
        String lower = token.toLowerCase(Locale.ROOT);
        if (!forceCapitalize && LOWERCASE_TITLE_WORDS_EN.contains(lower)) {
            return lower;
        }
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    // -------------------------------------------------------------------------
    // Movement Pattern Detection (drives fluent 4-step PT-BR / ES / EN instructions)
    // -------------------------------------------------------------------------
    private enum PatternKind {
        HORIZONTAL_PUSH,
        VERTICAL_PUSH,
        CHEST_FLY,
        VERTICAL_PULL,
        HORIZONTAL_ROW,
        SQUAT_LEG_PRESS,
        HIP_HINGE,
        GLUTE_THRUST,
        UNILATERAL_LEG,
        LEG_EXTENSION,
        LEG_CURL,
        HIP_ABDUCTION_ADDUCTION,
        SHOULDER_RAISE,
        BICEPS_CURL,
        TRICEPS_EXT,
        CALVES,
        FOREARM_WRIST,
        CORE_STATIC,
        CORE_DYNAMIC,
        STRETCH_MOBILITY,
        CARDIO_CONDITIONING,
        GENERAL_STRENGTH
    }

    private PatternKind detectPattern(String nameLower, String bodyPart, String target) {
        if (nameLower.contains("stretch") || nameLower.contains("roller") && !nameLower.contains("wheel")
                || nameLower.contains("pose") || nameLower.contains("yoga") || nameLower.contains("piriformis")) {
            return PatternKind.STRETCH_MOBILITY;
        }
        if ("cardio".equals(bodyPart) || "cardiovascular system".equals(target)
                || nameLower.contains("sprint") || nameLower.contains("run") || nameLower.contains("bike")
                || nameLower.contains("elliptical") || nameLower.contains("burpee") || nameLower.contains("jump rope")
                || nameLower.contains("skierg") || nameLower.contains("stepmill") || nameLower.contains("jumping jack")
                || nameLower.contains("mountain climber")) {
            return PatternKind.CARDIO_CONDITIONING;
        }
        if ("lower legs".equals(bodyPart) || "calves".equals(target) || nameLower.contains("calf")) {
            return PatternKind.CALVES;
        }
        if ("lower arms".equals(bodyPart) || "forearms".equals(target) || nameLower.contains("wrist") || nameLower.contains("finger")) {
            return PatternKind.FOREARM_WRIST;
        }
        if ("waist".equals(bodyPart) || "abs".equals(target)) {
            if (nameLower.contains("plank") || nameLower.contains("pallof") || nameLower.contains("dead bug")
                    || nameLower.contains("rollout") || nameLower.contains("wheel") || nameLower.contains("flag")
                    || nameLower.contains("bridge") || nameLower.contains("isometric")) {
                return PatternKind.CORE_STATIC;
            }
            return PatternKind.CORE_DYNAMIC;
        }
        if ("biceps".equals(target) || (nameLower.contains("curl") && !"hamstrings".equals(target) && !"upper legs".equals(bodyPart))) {
            return PatternKind.BICEPS_CURL;
        }
        if ("triceps".equals(target) || nameLower.contains("pushdown") || nameLower.contains("skull")
                || nameLower.contains("tricep") || nameLower.contains("kickback") && "upper arms".equals(bodyPart)) {
            return PatternKind.TRICEPS_EXT;
        }
        if (nameLower.contains("fly") || nameLower.contains("crossover") || nameLower.contains("pec deck")) {
            return PatternKind.CHEST_FLY;
        }
        if ("chest".equals(bodyPart) || "pectorals".equals(target)) {
            return PatternKind.HORIZONTAL_PUSH;
        }
        if ("shoulders".equals(bodyPart) || "delts".equals(target)) {
            if (nameLower.contains("press") || nameLower.contains("jerk") || nameLower.contains("thruster") || nameLower.contains("handstand")) {
                return PatternKind.VERTICAL_PUSH;
            }
            return PatternKind.SHOULDER_RAISE;
        }
        if ("back".equals(bodyPart) || "lats".equals(target) || "upper back".equals(target) || "traps".equals(target)) {
            if (nameLower.contains("deadlift") || nameLower.contains("good morning") || nameLower.contains("hyperextension") || nameLower.contains("back extension")) {
                return PatternKind.HIP_HINGE;
            }
            if (nameLower.contains("pulldown") || nameLower.contains("pull-up") || nameLower.contains("pull up")
                    || nameLower.contains("chin-up") || nameLower.contains("chin up") || nameLower.contains("pullover")) {
                return PatternKind.VERTICAL_PULL;
            }
            return PatternKind.HORIZONTAL_ROW;
        }
        if ("abductors".equals(target) || "adductors".equals(target) || nameLower.contains("abduction") || nameLower.contains("adduction")) {
            return PatternKind.HIP_ABDUCTION_ADDUCTION;
        }
        if (nameLower.contains("leg extension")) {
            return PatternKind.LEG_EXTENSION;
        }
        if (nameLower.contains("leg curl") || nameLower.contains("hamstring curl")) {
            return PatternKind.LEG_CURL;
        }
        if (nameLower.contains("hip thrust") || nameLower.contains("glute bridge") || nameLower.contains("glute kickback")) {
            return PatternKind.GLUTE_THRUST;
        }
        if (nameLower.contains("lunge") || nameLower.contains("split squat") || nameLower.contains("bulgarian")
                || nameLower.contains("step-up") || nameLower.contains("step up") || nameLower.contains("pistol")
                || nameLower.contains("single leg") || nameLower.contains("one leg")) {
            return PatternKind.UNILATERAL_LEG;
        }
        if (nameLower.contains("deadlift") || nameLower.contains("romanian") || nameLower.contains("stiff")
                || nameLower.contains("good morning") || nameLower.contains("swing")) {
            return PatternKind.HIP_HINGE;
        }
        if (nameLower.contains("squat") || nameLower.contains("leg press") || "quads".equals(target)) {
            return PatternKind.SQUAT_LEG_PRESS;
        }
        return PatternKind.GENERAL_STRENGTH;
    }

    // -------------------------------------------------------------------------
    // 100% Pure, Fluent PT-BR 4-Step Instructions (ZERO mixed English!)
    // -------------------------------------------------------------------------
    private List<String> buildInstructionsPt(
            String namePt,
            String equipment,
            String bodyPart,
            String targetMuscle,
            PatternKind pattern
    ) {
        String eq = EQUIPMENT_PT.getOrDefault(equipment, "equipamento selecionado");
        String target = MUSCLE_PT.getOrDefault(targetMuscle, "grupo muscular alvo");

        return switch (pattern) {
            case HORIZONTAL_PUSH -> List.of(
                    "Posicione-se com estabilidade usando %s, retraia levemente as escápulas e mantenha os pés firmes no apoio para iniciar %s.".formatted(eq, namePt),
                    "Empurre a carga em trajetória controlada até quase estender os cotovelos, direcionando a força pelo %s sem elevar os ombros.".formatted(target),
                    "Sustente um breve controle no topo mantendo o core ativado e a coluna neutra, preservando a tensão contínua na musculatura.",
                    "Retorne na fase excêntrica de forma lenta e cadenciada até o alongamento confortável do peitoral, inspirando na descida e expirando ao empurrar."
            );
            case CHEST_FLY -> List.of(
                    "Ajuste a postura com %s mantendo leve flexão fixa nos cotovelos, peito aberto e escápulas estabilizadas para executar %s.".formatted(eq, namePt),
                    "Aproxime os braços em arco amplo à frente do tronco, concentrando a adução horizontal diretamente sobre %s.".formatted(target),
                    "Realize uma breve contração de pico no ponto de fechamento sem bater as cargas nem perder o alinhamento dos punhos.",
                    "Abra os braços de maneira controlada na fase excêntrica até sentir alongamento firme sem forçar a cápsula anterior do ombro, expirando ao fechar."
            );
            case VERTICAL_PUSH -> List.of(
                    "Estabilize o tronco e o core utilizando %s, alinhando punhos sobre os cotovelos antes de iniciar %s.".formatted(eq, namePt),
                    "Empurre a carga verticalmente acima da cabeça em linha equilibrada, concentrando o trabalho em %s sem hiperestender a lombar.".formatted(target),
                    "Mantenha controle firme no ponto mais alto com escápulas estáveis, evitando travar bruscamente os cotovelos.",
                    "Desça a carga lentamente de volta à linha dos ombros sob controle excêntrico contínuo, inspirando na descida e expirando na subida."
            );
            case VERTICAL_PULL -> List.of(
                    "Ajuste a pegada com %s, estabilize o quadril e inicie com depressão escapular ativa para preparar %s.".formatted(eq, namePt),
                    "Puxe conduzindo os cotovelos em direção às costelas para recrutar diretamente %s sem balançar o tronco.".formatted(target),
                    "Segure por um instante no ponto de máxima contração mantendo o peito projetado e os ombros afastados das orelhas.",
                    "Estenda os braços de volta de maneira lenta e controlada até o alongamento completo da dorsal, expirando na puxada e inspirando no retorno."
            );
            case HORIZONTAL_ROW -> List.of(
                    "Alinhe a coluna neutra e firme o core com %s, mantendo o tronco estável antes de iniciar %s.".formatted(eq, namePt),
                    "Traga a carga em direção ao abdômen ou peitoral baixo puxando pelos cotovelos, concentrando o esforço em %s.".formatted(target),
                    "Aperte as escápulas no pico da contração evitando compensações lombares ou encolhimento excessivo do trapézio.",
                    "Retorne à posição alongada controlando a fase excêntrica do início ao fim, expirando ao remar e inspirando ao estender."
            );
            case SQUAT_LEG_PRESS -> List.of(
                    "Posicione os pés de forma simétrica e estável com %s, ative o abdômen e alinhe os joelhos na direção das pontas dos pés para %s.".formatted(eq, namePt),
                    "Desça com controle profundo respeitando sua mobilidade articular até atingir o máximo alongamento seguro de %s.".formatted(target),
                    "Empurre com firmeza pelo meio do pé e calcanhar estendendo joelhos e quadril de maneira coordenada sem colapsar os joelhos para dentro.",
                    "Mantenha cadência controlada em cada repetição, inspirando com firmeza antes de descer e expirando ao vencer a fase concêntrica."
            );
            case HIP_HINGE -> List.of(
                    "Posicione os pés na largura do quadril com %s, destrave levemente os joelhos e mantenha a coluna rigorosamente neutra em %s.".formatted(eq, namePt),
                    "Projete o quadril para trás alongando %s sob tensão contínua enquanto mantém a carga próxima ao centro de gravidade.".formatted(target),
                    "Estenda o quadril com potência controlada contraindo glúteos e posteriores ao finalizar o movimento sem hiperestender a lombar.",
                    "Controle rigorosamente a descida excêntrica a cada repetição, inspirando no alongamento e expirando durante a extensão do quadril."
            );
            case GLUTE_THRUST -> List.of(
                    "Apoie corretamente o tronco e posicione os pés com estabilidade usando %s para preparar %s.".formatted(eq, namePt),
                    "Eleve ou estenda o quadril de forma controlada mantendo a pelve neutra para isolar o recrutamento de %s.".formatted(target),
                    "Sustente uma breve contração máxima no topo do movimento evitando arquear excessivamente a região lombar.",
                    "Retorne lentamente na fase excêntrica mantendo tensão constante até a próxima repetição, expirando no esforço e inspirando no retorno."
            );
            case UNILATERAL_LEG -> List.of(
                    "Estruture a base unilateral com %s mantendo o tronco ereto, quadril alinhado e olhar à frente para executar %s.".formatted(eq, namePt),
                    "Desça verticalmente com equilíbrio distribuindo o peso na perna da frente para estimular diretamente %s.".formatted(target),
                    "Empurre o chão com firmeza retornando ao topo sem perder o alinhamento do joelho e do tornozelo.",
                    "Controle a descida em cadência constante e complete o mesmo número de repetições em ambos os lados com respiração ritmada."
            );
            case LEG_EXTENSION -> List.of(
                    "Ajuste o encosto e o rolo de apoio com %s alinhando o eixo do joelho ao pivô do equipamento para %s.".formatted(eq, namePt),
                    "Estenda os joelhos de forma fluida e sem impulso balístico para concentrar a tensão mecânica em %s.".formatted(target),
                    "Sustente uma contração firme no topo por um segundo mantendo o quadril totalmente apoiado no assento.",
                    "Desça a carga lentamente controlando toda a fase excêntrica sem deixar os pesos baterem, expirando na extensão e inspirando na descida."
            );
            case LEG_CURL -> List.of(
                    "Ajuste o apoio sobre os tornozelos com %s e estabilize o quadril contra o banco para iniciar %s.".formatted(eq, namePt),
                    "Flexione os joelhos em trajetória contínua puxando o rolo com foco direto em %s.".formatted(target),
                    "Realize uma pausa curta no ponto de contração máxima evitando desencostar a pelve do apoio.",
                    "Estenda as pernas lentamente na fase excêntrica preservando a tensão muscular, expirando na flexão e inspirando no retorno."
            );
            case HIP_ABDUCTION_ADDUCTION -> List.of(
                    "Estabilize a pelve e a coluna usando %s, mantendo postura alinhada durante toda a execução de %s.".formatted(eq, namePt),
                    "Mova as pernas em amplitude controlada contra a resistência para recrutar diretamente %s.".formatted(target),
                    "Faça uma breve pausa no pico de contração sem utilizar balanço do tronco para ganhar impulso.",
                    "Retorne lentamente à posição inicial sob controle excêntrico contínuo, mantendo respiração fluida."
            );
            case SHOULDER_RAISE -> List.of(
                    "Mantenha a postura ereta, escápulas neutras e core firme com %s antes de iniciar %s.".formatted(eq, namePt),
                    "Eleve os braços de forma controlada até a linha dos ombros direcionando a tensão exatamente para %s.".formatted(target),
                    "Pause brevemente no topo evitando encolher o trapézio ou inclinar o tronco para compensar a carga.",
                    "Abaixe os braços devagar resistindo à gravidade na fase excêntrica, expirando na elevação e inspirando na descida."
            );
            case BICEPS_CURL -> List.of(
                    "Estabilize o tronco e posicione os cotovelos próximos às costelas com %s para iniciar %s.".formatted(eq, namePt),
                    "Flexione os cotovelos em trajetória limpa mantendo os punhos neutros para concentrar o trabalho em %s.".formatted(target),
                    "Contraia firmemente o bíceps no ponto mais alto sem projetar os ombros para frente nem balançar a lombar.",
                    "Desça a carga lentamente até o alongamento completo na fase excêntrica, expirando na subida e inspirando no retorno."
            );
            case TRICEPS_EXT -> List.of(
                    "Ajuste a postura mantendo os braços estáveis e os cotovelos alinhados com %s para executar %s.".formatted(eq, namePt),
                    "Estenda os cotovelos de forma controlada concentrando toda a alavanca muscular em %s.".formatted(target),
                    "Mantenha uma contração firme no final da extensão evitando abrir excessivamente os cotovelos ou usar o peso do corpo.",
                    "Retorne lentamente à posição de maior alongamento do tríceps com respiração coordenada, expirando ao estender e inspirando ao dobrar."
            );
            case CALVES -> List.of(
                    "Apoie a ponta dos pés com firmeza usando %s, mantendo tornozelos alinhados e joelhos estáveis em %s.".formatted(eq, namePt),
                    "Eleve os calcanhares o máximo possível pressionando o solo para recrutar intensamente %s.".formatted(target),
                    "Sustente uma pausa de um segundo no pico de contração evitando quicar na base do movimento.",
                    "Desça os calcanhares lentamente até o alongamento máximo confortável na fase excêntrica, expirando ao subir e inspirando ao descer."
            );
            case FOREARM_WRIST -> List.of(
                    "Apoie os antebraços com firmeza e ajuste a pegada em %s para isolar a articulação do punho em %s.".formatted(eq, namePt),
                    "Execute a flexão ou extensão do punho com amplitude completa concentrando o estímulo em %s.".formatted(target),
                    "Controle o ponto máximo de contração sem mover os cotovelos ou compensar com os ombros.",
                    "Retorne lentamente na fase excêntrica mantendo cadência uniforme e respiração constante."
            );
            case CORE_STATIC -> List.of(
                    "Alinhe cabeça, coluna e pelve com %s ativando abdômen e glúteos antes de sustentar %s.".formatted(eq, namePt),
                    "Mantenha o tronco firme contra qualquer rotação ou arqueamento lombar, concentrando a estabilização em %s.".formatted(target),
                    "Preserve a tensão isométrica contínua evitando prender a respiração ou deixar o quadril cair.",
                    "Finalize o tempo ou a repetição com controle total mantendo inspiração e expiração cadenciadas pelo diafragma."
            );
            case CORE_DYNAMIC -> List.of(
                    "Posicione o corpo de forma estável com %s e realize leve retroversão pélvica para ativar %s em %s.".formatted(eq, target, namePt),
                    "Execute a flexão ou rotação controlada do tronco aproximando costelas e pelve sem puxar o pescoço.",
                    "Contraia o abdômen por um instante no pico do movimento esvaziando o ar para maximizar o recrutamento.",
                    "Retorne lentamente à posição inicial controlando a fase excêntrica, inspirando no retorno e expirando na contração."
            );
            case STRETCH_MOBILITY -> List.of(
                    "Adote a posição inicial de forma confortável com %s mantendo a coluna alinhada para iniciar %s.".formatted(eq, namePt),
                    "Avance gradualmente na amplitude até perceber um alongamento suave e controlado em %s, sem dor aguda.".formatted(target),
                    "Sustente a posição relaxando a musculatura antagonista e mantendo o alinhamento articular estável.",
                    "Respire lenta e profundamente durante todo o ciclo e retorne suavemente à posição neutra ao concluir."
            );
            case CARDIO_CONDITIONING -> List.of(
                    "Prepare a postura atlética e ajuste o ritmo inicial com %s para iniciar %s com segurança articular.".formatted(eq, namePt),
                    "Execute o movimento em cadência constante e coordenada estimulando %s com absorção suave de impacto.".formatted(target),
                    "Mantenha o core estabilizado e os ombros relaxados para preservar eficiência mecânica mesmo sob fadiga.",
                    "Controle a respiração de forma ritmada e reduza gradualmente a intensidade ao finalizar o bloco."
            );
            case GENERAL_STRENGTH -> List.of(
                    "Ajuste a postura inicial e a estabilidade articular com %s antes de iniciar %s.".formatted(eq, namePt),
                    "Realize a fase concêntrica em trajetória firme e controlada direcionando o esforço para %s.".formatted(target),
                    "Sustente um breve controle no ponto de pico evitando impulsos bruscos ou desalinhamento da coluna.",
                    "Retorne lentamente na fase excêntrica mantendo tensão contínua, expirando no esforço e inspirando no retorno."
            );
        };
    }

    // -------------------------------------------------------------------------
    // 100% Pure, Fluent ES 4-Step Instructions (ZERO mixed English!)
    // -------------------------------------------------------------------------
    private List<String> buildInstructionsEs(
            String nameEs,
            String equipment,
            String bodyPart,
            String targetMuscle,
            PatternKind pattern
    ) {
        String eq = EQUIPMENT_ES.getOrDefault(equipment, "el equipamiento seleccionado");
        String target = MUSCLE_ES.getOrDefault(targetMuscle, "el músculo objetivo");

        return switch (pattern) {
            case HORIZONTAL_PUSH -> List.of(
                    "Colócate con estabilidad utilizando %s, retrae suavemente las escápulas y apoya firmemente los pies para iniciar %s.".formatted(eq, nameEs),
                    "Empuja la carga en una trayectoria controlada hasta casi extender los codos, enfocando la fuerza en %s sin elevar los hombros.".formatted(target),
                    "Mantén un breve control en el punto superior con el core firme y la columna neutra, sosteniendo tensión continua.",
                    "Desciende en la fase excéntrica de forma lenta y controlada hasta estirar cómodamente el pecho, inhalando al bajar y exhalando al empujar."
            );
            case CHEST_FLY -> List.of(
                    "Ajusta la postura con %s manteniendo una ligera flexión fija en los codos y las escápulas estables para realizar %s.".formatted(eq, nameEs),
                    "Junta los brazos en un arco amplio frente al torso, concentrando la aducción directamente sobre %s.".formatted(target),
                    "Realiza una breve contracción máxima al cerrar sin chocar las cargas ni perder la alineación de las muñecas.",
                    "Abre los brazos lentamente en la fase excéntrica hasta sentir un estiramiento firme y seguro, exhalando al cerrar e inhalando al abrir."
            );
            case VERTICAL_PUSH -> List.of(
                    "Estabiliza el torso y el core utilizando %s, alineando las muñecas sobre los codos antes de iniciar %s.".formatted(eq, nameEs),
                    "Empuja la carga verticalmente por encima de la cabeza en línea equilibrada, activando %s sin hiperextender la zona lumbar.".formatted(target),
                    "Controla firmemente el punto más alto con hombros estables y evitando bloquear bruscamente los codos.",
                    "Baja la carga de forma lenta y controlada hacia la altura de los hombros, inhalando al descender y exhalando al empujar."
            );
            case VERTICAL_PULL -> List.of(
                    "Ajusta el agarre con %s, fija la cadera y comienza con una depresión escapular activa para ejecutar %s.".formatted(eq, nameEs),
                    "Tira llevando los codos hacia los costados para reclutar directamente %s sin balancear el torso.".formatted(target),
                    "Sostén un instante en el punto de máxima contracción manteniendo el pecho abierto y los hombros lejos de las orejas.",
                    "Extiende los brazos lentamente hasta estirar por completo la espalda, exhalando al tirar e inhalando al regresar."
            );
            case HORIZONTAL_ROW -> List.of(
                    "Alinea la columna neutra y activa el core con %s manteniendo el tronco estable antes de iniciar %s.".formatted(eq, nameEs),
                    "Acerca la carga hacia el abdomen o el pecho bajo tirando desde los codos, concentrando el esfuerzo en %s.".formatted(target),
                    "Junta las escápulas en el punto máximo evitando compensaciones lumbares o encoger el cuello.",
                    "Regresa a la posición estirada controlando la fase excéntrica de principio a fin, exhalando al remar e inhalando al extender."
            );
            case SQUAT_LEG_PRESS -> List.of(
                    "Coloca los pies de forma simétrica y estable con %s, activa el abdomen y alinea las rodillas con las puntas de los pies para %s.".formatted(eq, nameEs),
                    "Desciende con control profundo respetando tu movilidad articular hasta lograr un estiramiento seguro de %s.".formatted(target),
                    "Empuja con firmeza desde la planta del pie extendiendo rodillas y cadera de manera coordinada sin colapsar las rodillas hacia adentro.",
                    "Mantén una cadencia controlada en cada repetición, inhalando antes de bajar y exhalando al superar la subida."
            );
            case HIP_HINGE -> List.of(
                    "Coloca los pies al ancho de la cadera con %s, desbloquea ligeramente las rodillas y mantén la columna neutra en %s.".formatted(eq, nameEs),
                    "Lleva la cadera hacia atrás estirando %s bajo tensión continua mientras mantienes la carga cerca del cuerpo.".formatted(target),
                    "Extiende la cadera con firmeza contrayendo glúteos e isquiotibiales sin hiperextender la zona lumbar.",
                    "Controla la bajada excéntrica en cada repetición, inhalando al descender y exhalando al extender la cadera."
            );
            case GLUTE_THRUST -> List.of(
                    "Apoya correctamente la espalda y estabiliza los pies con %s para preparar %s.".formatted(eq, nameEs),
                    "Eleva o extiende la cadera con control manteniendo la pelvis neutra para aislar el trabajo en %s.".formatted(target),
                    "Sostén una breve contracción máxima en el punto superior sin arquear en exceso la espalda baja.",
                    "Desciende lentamente en la fase excéntrica conservando tensión muscular continua, exhalando al subir e inhalando al bajar."
            );
            case UNILATERAL_LEG -> List.of(
                    "Establece una base unilateral firme con %s manteniendo el torso erguido y la cadera alineada para %s.".formatted(eq, nameEs),
                    "Desciende verticalmente con equilibrio cargando la pierna adelantada para estimular directamente %s.".formatted(target),
                    "Empuja el suelo con firmeza regresando arriba sin perder la estabilidad de la rodilla y el tobillo.",
                    "Controla la fase excéntrica con cadencia uniforme y completa las mismas repeticiones con ambas piernas."
            );
            case LEG_EXTENSION -> List.of(
                    "Ajusta el respaldo y el rodillo con %s alineando la rodilla con el eje de la máquina para %s.".formatted(eq, nameEs),
                    "Extiende las rodillas de manera fluida sin impulso brusco para concentrar la tensión mecánica en %s.".formatted(target),
                    "Sostén una contracción firme durante un segundo en la parte superior manteniendo la cadera apoyada.",
                    "Baja el peso lentamente controlando toda la fase excéntrica sin golpear las placas, exhalando al extender e inhalando al bajar."
            );
            case LEG_CURL -> List.of(
                    "Ajusta el rodillo sobre los tobillos con %s y estabiliza la cadera contra el banco para iniciar %s.".formatted(eq, nameEs),
                    "Flexiona las rodillas de forma continua concentrando el esfuerzo directamente en %s.".formatted(target),
                    "Realiza una pausa breve en el punto máximo de contracción sin despegar la pelvis del apoyo.",
                    "Extiende las piernas lentamente en la fase excéntrica manteniendo tensión constante, exhalando al flexionar e inhalando al volver."
            );
            case HIP_ABDUCTION_ADDUCTION -> List.of(
                    "Estabiliza la pelvis y la columna usando %s con una postura alineada durante todo %s.".formatted(eq, nameEs),
                    "Mueve las piernas con amplitud controlada contra la resistencia para reclutar directamente %s.".formatted(target),
                    "Haz una breve pausa en la contracción máxima evitando balancear el tronco.",
                    "Regresa despacio a la posición inicial bajo control excéntrico continuo y respiración fluida."
            );
            case SHOULDER_RAISE -> List.of(
                    "Mantén la postura erguida, escápulas neutras y core activo con %s antes de comenzar %s.".formatted(eq, nameEs),
                    "Eleva los brazos de forma controlada hasta la línea de los hombros dirigiendo la tensión hacia %s.".formatted(target),
                    "Haz una pausa breve arriba evitando encoger el trapecio o inclinar el torso para generar impulso.",
                    "Baja los brazos lentamente resistiendo la gravedad en la fase excéntrica, exhalando al subir e inhalando al bajar."
            );
            case BICEPS_CURL -> List.of(
                    "Estabiliza el tronco y mantén los codos cerca de los costados con %s para ejecutar %s.".formatted(eq, nameEs),
                    "Flexiona los codos en una trayectoria limpia manteniendo las muñecas neutras para aislar %s.".formatted(target),
                    "Contrae firmemente el bíceps en el punto superior sin adelantar los hombros ni balancear la espalda.",
                    "Desciende la carga lentamente hasta el estiramiento completo, exhalando al subir e inhalando al bajar."
            );
            case TRICEPS_EXT -> List.of(
                    "Ajusta la postura manteniendo los brazos firmes y los codos alineados con %s para iniciar %s.".formatted(eq, nameEs),
                    "Extiende los codos de forma controlada concentrando toda la palanca muscular sobre %s.".formatted(target),
                    "Sostén una contracción firme al final de la extensión evitando abrir los codos o impulsarte con el torso.",
                    "Regresa lentamente hasta estirar por completo el tríceps, exhalando al extender e inhalando al flexionar."
            );
            case CALVES -> List.of(
                    "Apoya firmemente la parte anterior del pie con %s manteniendo tobillos alineados y rodillas estables en %s.".formatted(eq, nameEs),
                    "Eleva los talones al máximo empujando con control para activar intensamente %s.".formatted(target),
                    "Sostén una pausa de un segundo en la contracción superior evitando rebotar en la base.",
                    "Baja los talones lentamente hasta un estiramiento profundo y cómodo, exhalando al subir e inhalando al bajar."
            );
            case FOREARM_WRIST -> List.of(
                    "Apoya los antebrazos con estabilidad y ajusta el agarre en %s para aislar la muñeca durante %s.".formatted(eq, nameEs),
                    "Realiza la flexión o extensión de muñeca con recorrido completo enfocando el estímulo en %s.".formatted(target),
                    "Controla el punto máximo de contracción sin mover los codos ni compensar con los hombros.",
                    "Regresa lentamente en la fase excéntrica manteniendo ritmo uniforme y respiración constante."
            );
            case CORE_STATIC -> List.of(
                    "Alinea cabeza, columna y pelvis con %s activando abdomen y glúteos antes de sostener %s.".formatted(eq, nameEs),
                    "Mantén el tronco rígido evitando rotación o arqueamiento lumbar, concentrando la estabilidad en %s.".formatted(target),
                    "Conserva la tensión isométrica continua sin contener la respiración ni dejar caer la cadera.",
                    "Finaliza el tiempo o la repetición con pleno control manteniendo una respiración diafragmática rítmica."
            );
            case CORE_DYNAMIC -> List.of(
                    "Coloca el cuerpo con estabilidad utilizando %s y realiza una ligera retroversión pélvica para activar %s en %s.".formatted(eq, target, nameEs),
                    "Ejecuta la flexión o rotación controlada del tronco acercando costillas y pelvis sin tirar del cuello.",
                    "Contrae firmemente el abdomen durante un instante en el punto máximo exhalando el aire.",
                    "Regresa lentamente a la posición inicial controlando la fase excéntrica, inhalando al volver y exhalando al contraer."
            );
            case STRETCH_MOBILITY -> List.of(
                    "Adopta la posición inicial de forma cómoda con %s manteniendo la columna alineada para %s.".formatted(eq, nameEs),
                    "Avanza gradualmente en el rango de movimiento hasta percibir un estiramiento suave y controlado en %s, sin dolor agudo.".formatted(target),
                    "Sostén la postura relajando la musculatura y conservando una alineación articular estable.",
                    "Respira lenta y profundamente durante todo el ciclo y regresa suavemente a la posición neutra."
            );
            case CARDIO_CONDITIONING -> List.of(
                    "Prepara una postura atlética y ajusta el ritmo inicial con %s para iniciar %s con seguridad articular.".formatted(eq, nameEs),
                    "Ejecuta el movimiento con cadencia constante y coordinada estimulando %s con impacto controlado.".formatted(target),
                    "Mantén el core estable y los hombros relajados para conservar eficiencia técnica bajo fatiga.",
                    "Controla la respiración de manera rítmica y reduce gradualmente la intensidad al terminar el bloque."
            );
            case GENERAL_STRENGTH -> List.of(
                    "Ajusta la postura inicial y la estabilidad articular utilizando %s antes de iniciar %s.".formatted(eq, nameEs),
                    "Ejecuta la fase concéntrica en una trayectoria firme y controlada dirigiendo el esfuerzo hacia %s.".formatted(target),
                    "Sostén un breve control en el punto máximo evitando impulsos bruscos o desalineación lumbar.",
                    "Desciende lentamente en la fase excéntrica manteniendo tensión continua, exhalando en el esfuerzo e inhalando al volver."
            );
        };
    }

    // -------------------------------------------------------------------------
    // Clean Authentic English Instructions (stripping "Step:N " prefixes)
    // -------------------------------------------------------------------------
    private List<String> cleanEnglishInstructions(
            List<String> rawInstructionsEn,
            String nameEn,
            String equipment,
            String targetMuscle,
            PatternKind pattern
    ) {
        if (rawInstructionsEn != null && !rawInstructionsEn.isEmpty()) {
            List<String> cleaned = new ArrayList<>();
            for (String raw : rawInstructionsEn) {
                if (raw == null || raw.isBlank()) {
                    continue;
                }
                String step = raw.trim().replaceFirst("(?i)^step\\s*:?\\s*\\d+\\s*[\\.:\\-]?\\s*", "").trim();
                if (!step.isBlank()) {
                    cleaned.add(capitalizeFirst(step));
                }
            }
            if (!cleaned.isEmpty()) {
                return List.copyOf(cleaned);
            }
        }
        String eq = EQUIPMENT_EN.getOrDefault(equipment, equipment);
        String target = MUSCLE_EN.getOrDefault(targetMuscle, targetMuscle);
        return List.of(
                "Set up in a stable position with %s, bracing your core and aligning your joints before starting %s.".formatted(eq, nameEn),
                "Perform the concentric phase along a controlled path, focusing mechanical tension directly on the %s.".formatted(target),
                "Pause briefly at peak contraction while maintaining neutral spinal alignment and avoiding momentum.",
                "Lower back under steady eccentric control to the starting stretch, inhaling on the return and exhaling through effort."
        );
    }

    // -------------------------------------------------------------------------
    // 3-Language Explanations & Purposes
    // -------------------------------------------------------------------------
    private String buildExplanationPt(String namePt, String equipment, String bodyPart, String targetMuscle) {
        String equipmentLabel = EQUIPMENT_PT.getOrDefault(equipment, equipment);
        String bodyPartLabel = BODY_PART_PT.getOrDefault(bodyPart, bodyPart);
        String muscleLabel = MUSCLE_PT.getOrDefault(targetMuscle, targetMuscle);

        if ("body weight".equals(equipment)) {
            return "%s é um exercício com peso corporal direcionado à região de %s, executado com controle de amplitude e estabilização ativa para solicitar prioritariamente %s."
                    .formatted(namePt, bodyPartLabel, muscleLabel);
        }
        if ("cardio".equals(bodyPart)) {
            return "%s é um exercício de condicionamento executado com %s para estimular o %s com cadência estável e controle respiratório."
                    .formatted(namePt, equipmentLabel, muscleLabel);
        }
        return "%s é um exercício de força executado com %s para a região de %s, estruturado para gerar tensão controlada e recrutamento direto de %s."
                .formatted(namePt, equipmentLabel, bodyPartLabel, muscleLabel);
    }

    private String buildExplanationEn(String nameEn, String equipment, String bodyPart, String targetMuscle) {
        String equipmentLabel = EQUIPMENT_EN.getOrDefault(equipment, equipment);
        String bodyPartLabel = BODY_PART_EN.getOrDefault(bodyPart, bodyPart);
        String muscleLabel = MUSCLE_EN.getOrDefault(targetMuscle, targetMuscle);

        if ("body weight".equals(equipment)) {
            return "%s is a bodyweight movement targeting the %s region, performed with controlled range of motion and active stabilization to primarily load the %s."
                    .formatted(nameEn, bodyPartLabel, muscleLabel);
        }
        if ("cardio".equals(bodyPart)) {
            return "%s is a conditioning exercise performed with %s to challenge the %s with steady cadence and rhythmic breathing."
                    .formatted(nameEn, equipmentLabel, muscleLabel);
        }
        return "%s is a strength exercise performed with %s for the %s region, designed to create controlled mechanical tension and direct recruitment of the %s."
                .formatted(nameEn, equipmentLabel, bodyPartLabel, muscleLabel);
    }

    private String buildExplanationEs(String nameEs, String equipment, String bodyPart, String targetMuscle) {
        String equipmentLabel = EQUIPMENT_ES.getOrDefault(equipment, equipment);
        String bodyPartLabel = BODY_PART_ES.getOrDefault(bodyPart, bodyPart);
        String muscleLabel = MUSCLE_ES.getOrDefault(targetMuscle, targetMuscle);

        if ("body weight".equals(equipment)) {
            return "%s es un ejercicio con peso corporal dirigido a la región de %s, ejecutado con rango controlado y estabilización activa para solicitar principalmente %s."
                    .formatted(nameEs, bodyPartLabel, muscleLabel);
        }
        if ("cardio".equals(bodyPart)) {
            return "%s es un ejercicio de acondicionamiento ejecutado con %s para estimular el %s con cadencia estable y control respiratorio."
                    .formatted(nameEs, equipmentLabel, muscleLabel);
        }
        return "%s es un ejercicio de fuerza realizado con %s para la región de %s, diseñado para generar tensión mecánica controlada y reclutamiento directo de %s."
                .formatted(nameEs, equipmentLabel, bodyPartLabel, muscleLabel);
    }

    private String buildPurposePt(String bodyPart, String targetMuscle, List<String> secondaryMuscles) {
        String bodyPartLabel = BODY_PART_PT.getOrDefault(bodyPart, bodyPart);
        String targetLabel = MUSCLE_PT.getOrDefault(targetMuscle, targetMuscle);

        if (secondaryMuscles.isEmpty()) {
            return "Desenvolver força, controle motor e hipertrofia com foco principal em %s (região de %s)."
                    .formatted(targetLabel, bodyPartLabel);
        }

        String secondaryLabel = secondaryMuscles.stream()
                .map(m -> MUSCLE_PT.getOrDefault(m, m))
                .distinct()
                .collect(Collectors.joining(", "));

        return "Trabalhar prioritariamente %s na região de %s, com atuação secundária e estabilizadora de %s."
                .formatted(targetLabel, bodyPartLabel, secondaryLabel);
    }

    private String buildPurposeEn(String bodyPart, String targetMuscle, List<String> secondaryMuscles) {
        String bodyPartLabel = BODY_PART_EN.getOrDefault(bodyPart, bodyPart);
        String targetLabel = MUSCLE_EN.getOrDefault(targetMuscle, targetMuscle);

        if (secondaryMuscles.isEmpty()) {
            return "Develop strength, motor control, and hypertrophy primarily targeting the %s (%s region)."
                    .formatted(targetLabel, bodyPartLabel);
        }

        String secondaryLabel = secondaryMuscles.stream()
                .map(m -> MUSCLE_EN.getOrDefault(m, m))
                .distinct()
                .collect(Collectors.joining(", "));

        return "Primarily target the %s within the %s region, with secondary and stabilizing support from %s."
                .formatted(targetLabel, bodyPartLabel, secondaryLabel);
    }

    private String buildPurposeEs(String bodyPart, String targetMuscle, List<String> secondaryMuscles) {
        String bodyPartLabel = BODY_PART_ES.getOrDefault(bodyPart, bodyPart);
        String targetLabel = MUSCLE_ES.getOrDefault(targetMuscle, targetMuscle);

        if (secondaryMuscles.isEmpty()) {
            return "Desarrollar fuerza, control motor e hipertrofia con enfoque principal en %s (región de %s)."
                    .formatted(targetLabel, bodyPartLabel);
        }

        String secondaryLabel = secondaryMuscles.stream()
                .map(m -> MUSCLE_ES.getOrDefault(m, m))
                .distinct()
                .collect(Collectors.joining(", "));

        return "Trabajar prioritariamente %s en la región de %s, con apoyo secundario y estabilizador de %s."
                .formatted(targetLabel, bodyPartLabel, secondaryLabel);
    }

    private List<String> cleanOverrideInstructions(List<String> rawList) {
        return rawList.stream()
                .filter(s -> s != null && !s.isBlank())
                .map(String::trim)
                .toList();
    }

    private static String normalize(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private static String capitalizeFirst(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }
        return text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
    }

    // -------------------------------------------------------------------------
    // Curated Exact Exercise Names (PT-BR & ES)
    // -------------------------------------------------------------------------
    private static Map<String, String> buildKnownExerciseNamesPt() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("barbell bench press", "Supino Reto com Barra");
        map.put("barbell incline bench press", "Supino Inclinado com Barra");
        map.put("barbell decline bench press", "Supino Declinado com Barra");
        map.put("dumbbell bench press", "Supino Reto com Halteres");
        map.put("dumbbell incline bench press", "Supino Inclinado com Halteres");
        map.put("dumbbell decline bench press", "Supino Declinado com Halteres");
        map.put("dumbbell fly", "Crucifixo Reto com Halteres");
        map.put("dumbbell incline fly", "Crucifixo Inclinado com Halteres");
        map.put("cable standing fly", "Crucifixo em Pé na Polia");
        map.put("push-up", "Flexão de Braços");
        map.put("chest dip", "Mergulho nas Paralelas (Peitoral)");
        map.put("lever chest press", "Supino na Máquina Articulada");
        map.put("lever seated fly", "Peck Deck (Crucifixo Máquina)");
        map.put("pull-up", "Barra Fixa Pronada");
        map.put("chin-up", "Barra Fixa Supinada");
        map.put("cable lat pulldown", "Puxada Frontal na Polia");
        map.put("cable pulldown", "Puxada na Polia");
        map.put("barbell bent over row", "Remada Curvada com Barra");
        map.put("dumbbell bent over row", "Remada Curvada com Halteres");
        map.put("cable seated row", "Remada Baixa Sentada na Polia");
        map.put("barbell deadlift", "Levantamento Terra com Barra");
        map.put("cable face pull", "Puxada Facial na Polia");
        map.put("barbell shrug", "Encolhimento de Ombros com Barra");
        map.put("barbell full squat", "Agachamento Livre com Barra");
        map.put("barbell front squat", "Agachamento Frontal com Barra");
        map.put("barbell squat", "Agachamento Livre com Barra");
        map.put("sled 45 degrees leg press", "Leg Press 45°");
        map.put("sled 45° leg press", "Leg Press 45°");
        map.put("dumbbell bulgarian split squat", "Agachamento Búlgaro com Halteres");
        map.put("lever leg extension", "Cadeira Extensora");
        map.put("barbell romanian deadlift", "Levantamento Terra Romeno com Barra");
        map.put("dumbbell romanian deadlift", "Stiff com Halteres");
        map.put("lever lying leg curl", "Mesa Flexora");
        map.put("lever seated leg curl", "Cadeira Flexora");
        map.put("barbell hip thrust", "Elevação Pélvica com Barra");
        map.put("glute bridge", "Ponte de Glúteos");
        map.put("dumbbell lunge", "Avanço com Halteres");
        map.put("lever standing calf raise", "Panturrilha em Pé na Máquina");
        map.put("lever seated calf raise", "Panturrilha Sentada na Máquina");
        map.put("barbell standing overhead press", "Desenvolvimento Militar com Barra");
        map.put("dumbbell seated shoulder press", "Desenvolvimento Sentado com Halteres");
        map.put("dumbbell lateral raise", "Elevação Lateral com Halteres");
        map.put("cable lateral raise", "Elevação Lateral na Polia");
        map.put("dumbbell rear delt fly", "Crucifixo Invertido com Halteres");
        map.put("barbell upright row", "Remada Alta com Barra");
        map.put("barbell curl", "Rosca Direta com Barra");
        map.put("ez barbell curl", "Rosca Direta com Barra W");
        map.put("dumbbell alternate bicep curl", "Rosca Alternada com Halteres");
        map.put("dumbbell hammer curl", "Rosca Martelo com Halteres");
        map.put("dumbbell incline curl", "Rosca Inclinada com Halteres");
        map.put("dumbbell concentration curl", "Rosca Concentrada com Halter");
        map.put("ez barbell preacher curl", "Rosca Scott com Barra W");
        map.put("cable pushdown", "Tríceps Pulley na Polia");
        map.put("cable rope triceps pushdown", "Tríceps Corda na Polia");
        map.put("ez barbell lying triceps extension", "Tríceps Testa com Barra W");
        map.put("dumbbell overhead triceps extension", "Tríceps Francês com Halter");
        map.put("triceps dip", "Mergulho nas Paralelas (Tríceps)");
        map.put("barbell wrist curl", "Rosca de Punho com Barra");
        map.put("barbell reverse curl", "Rosca Inversa com Barra");
        map.put("plank", "Prancha Isométrica");
        map.put("cable kneeling crunch", "Abdominal Ajoelhado na Polia");
        map.put("hanging leg raise", "Elevação de Pernas na Barra Fixa");
        map.put("russian twist", "Rotação Russa");
        map.put("dead bug", "Inseto Morto (Estabilização de Core)");
        map.put("ab wheel rollout", "Roda Abdominal");
        map.put("kettlebell swing", "Balanço com Kettlebell");
        map.put("burpee", "Burpee");
        map.put("mountain climber", "Escalador");
        map.put("jumping jack", "Polichinelo");
        map.put("jump rope", "Pular Corda");
        map.put("goblet squat", "Agachamento Cálice com Halter");
        return map;
    }

    private static Map<String, String> buildKnownExerciseNamesEs() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("barbell bench press", "Press de Banca Plano con Barra");
        map.put("barbell incline bench press", "Press de Banca Inclinado con Barra");
        map.put("barbell decline bench press", "Press de Banca Declinado con Barra");
        map.put("dumbbell bench press", "Press de Banca Plano con Mancuernas");
        map.put("dumbbell incline bench press", "Press de Banca Inclinado con Mancuernas");
        map.put("dumbbell decline bench press", "Press de Banca Declinado con Mancuernas");
        map.put("dumbbell fly", "Aperturas Planas con Mancuernas");
        map.put("dumbbell incline fly", "Aperturas Inclinadas con Mancuernas");
        map.put("cable standing fly", "Cruces en Polea de Pie");
        map.put("push-up", "Flexiones de Brazos");
        map.put("chest dip", "Fondos en Paralelas para Pecho");
        map.put("lever chest press", "Press de Pecho en Máquina Articulada");
        map.put("lever seated fly", "Aperturas en Máquina Peck Deck");
        map.put("pull-up", "Dominadas Pronas");
        map.put("chin-up", "Dominadas Supinas");
        map.put("cable lat pulldown", "Jalón al Pecho en Polea");
        map.put("cable pulldown", "Jalón en Polea");
        map.put("barbell bent over row", "Remo Inclinado con Barra");
        map.put("dumbbell bent over row", "Remo Inclinado con Mancuernas");
        map.put("cable seated row", "Remo Sentado en Polea Baja");
        map.put("barbell deadlift", "Peso Muerto con Barra");
        map.put("cable face pull", "Tirón a la Cara en Polea");
        map.put("barbell shrug", "Encogimientos de Hombros con Barra");
        map.put("barbell full squat", "Sentadilla Profunda con Barra");
        map.put("barbell front squat", "Sentadilla Frontal con Barra");
        map.put("barbell squat", "Sentadilla Libre con Barra");
        map.put("sled 45 degrees leg press", "Prensa de Piernas 45°");
        map.put("sled 45° leg press", "Prensa de Piernas 45°");
        map.put("dumbbell bulgarian split squat", "Sentadilla Búlgara con Mancuernas");
        map.put("lever leg extension", "Extensión de Cuádriceps en Máquina");
        map.put("barbell romanian deadlift", "Peso Muerto Rumano con Barra");
        map.put("dumbbell romanian deadlift", "Peso Muerto Rumano con Mancuernas");
        map.put("lever lying leg curl", "Curl Femoral Tumbado en Máquina");
        map.put("lever seated leg curl", "Curl Femoral Sentado en Máquina");
        map.put("barbell hip thrust", "Empuje de Cadera con Barra");
        map.put("glute bridge", "Puente de Glúteos");
        map.put("dumbbell lunge", "Zancadas con Mancuernas");
        map.put("lever standing calf raise", "Elevación de Talones de Pie en Máquina");
        map.put("lever seated calf raise", "Elevación de Talones Sentado en Máquina");
        map.put("barbell standing overhead press", "Press Militar de Pie con Barra");
        map.put("dumbbell seated shoulder press", "Press de Hombros Sentado con Mancuernas");
        map.put("dumbbell lateral raise", "Elevaciones Laterales con Mancuernas");
        map.put("cable lateral raise", "Elevaciones Laterales en Polea");
        map.put("dumbbell rear delt fly", "Pájaros Posteriores con Mancuernas");
        map.put("barbell upright row", "Remo al Mentón con Barra");
        map.put("barbell curl", "Curl de Bíceps con Barra");
        map.put("ez barbell curl", "Curl de Bíceps con Barra Z");
        map.put("dumbbell alternate bicep curl", "Curl Alterno de Bíceps con Mancuernas");
        map.put("dumbbell hammer curl", "Curl Martillo con Mancuernas");
        map.put("dumbbell incline curl", "Curl Inclinado con Mancuernas");
        map.put("dumbbell concentration curl", "Curl Concentrado con Mancuerna");
        map.put("ez barbell preacher curl", "Curl Predicador con Barra Z");
        map.put("cable pushdown", "Extensión de Tríceps en Polea");
        map.put("cable rope triceps pushdown", "Extensión de Tríceps con Cuerda en Polea");
        map.put("ez barbell lying triceps extension", "Press Francés Tumbado con Barra Z");
        map.put("dumbbell overhead triceps extension", "Extensión de Tríceps sobre la Cabeza con Mancuerna");
        map.put("triceps dip", "Fondos en Paralelas para Tríceps");
        map.put("barbell wrist curl", "Curl de Muñeca con Barra");
        map.put("barbell reverse curl", "Curl Inverso con Barra");
        map.put("plank", "Plancha Isométrica");
        map.put("cable kneeling crunch", "Abdominales de Rodillas en Polea");
        map.put("hanging leg raise", "Elevación de Piernas Colgado");
        map.put("russian twist", "Giro Ruso");
        map.put("dead bug", "Bicho Muerto (Estabilidad de Core)");
        map.put("ab wheel rollout", "Rueda Abdominal");
        map.put("kettlebell swing", "Balanceo con Pesa Rusa");
        map.put("burpee", "Burpee");
        map.put("mountain climber", "Escalador");
        map.put("jumping jack", "Saltos de Tijera");
        map.put("jump rope", "Salto a la Cuerda");
        map.put("goblet squat", "Sentadilla Copa con Mancuerna");
        return map;
    }

    // -------------------------------------------------------------------------
    // Comprehensive Ordered Phrase & Word Rules — PT-BR (covers all 525 words!)
    // -------------------------------------------------------------------------
    private static List<PhraseRule> buildPhraseRulesPt() {
        Map<String, String> m = new LinkedHashMap<>();

        // Special multi-word phrases & idioms (longest first)
        m.put("world's greatest stretch", "alongamento completo de mobilidade");
        m.put("worlds greatest stretch", "alongamento completo de mobilidade");
        m.put("greatest stretch", "alongamento completo de mobilidade");
        m.put("upward facing dog", "postura do cachorro olhando para cima");
        m.put("skin the cat", "rotação completa na barra");
        m.put("around the world", "círculos amplos com braços");
        m.put("all fours", "quatro apoios");
        m.put("turkish get up", "levantamento turco");
        m.put("turkish get-up", "levantamento turco");
        m.put("bulgarian split squat", "agachamento búlgaro");
        m.put("romanian deadlift", "levantamento terra romeno");
        m.put("straight leg deadlift", "stiff pernas estendidas");
        m.put("stiff leg deadlift", "stiff");
        m.put("sumo deadlift", "levantamento terra sumô");
        m.put("front squat", "agachamento frontal");
        m.put("hack squat", "agachamento hack");
        m.put("split squat", "agachamento afundo");
        m.put("goblet squat", "agachamento cálice");
        m.put("sissy squat", "agachamento sissy");
        m.put("pistol squat", "agachamento pistola");
        m.put("cossack squat", "agachamento cossaco");
        m.put("zercher squat", "agachamento Zercher");
        m.put("jefferson squat", "agachamento Jefferson");
        m.put("frankenstein squat", "agachamento frontal braços estendidos");
        m.put("overhead squat", "agachamento acima da cabeça");
        m.put("box squat", "agachamento na caixa");
        m.put("full squat", "agachamento completo");
        m.put("incline bench press", "supino inclinado");
        m.put("decline bench press", "supino declinado");
        m.put("close-grip bench press", "supino pegada fechada");
        m.put("close grip bench press", "supino pegada fechada");
        m.put("wide-grip bench press", "supino pegada aberta");
        m.put("wide grip bench press", "supino pegada aberta");
        m.put("bench press", "supino reto");
        m.put("chest press", "supino máquina");
        m.put("floor press", "supino no solo");
        m.put("guillotine bench press", "supino guilhotina");
        m.put("svend press", "pressão peitoral com anilha");
        m.put("tate press", "extensão de tríceps Tate");
        m.put("jm press", "supino fechado JM para tríceps");
        m.put("pallof press", "estabilização antirrotação Pallof");
        m.put("military press", "desenvolvimento militar");
        m.put("arnold press", "desenvolvimento Arnold");
        m.put("bradford press", "desenvolvimento Bradford");
        m.put("cuban press", "rotação e desenvolvimento cubano");
        m.put("shoulder press", "desenvolvimento de ombros");
        m.put("overhead press", "desenvolvimento acima da cabeça");
        m.put("push press", "desenvolvimento com impulso");
        m.put("leg wide press", "leg press pés afastados");
        m.put("calf press", "panturrilha no leg press");
        m.put("leg press", "leg press");
        m.put("lat pulldown", "puxada frontal");
        m.put("wide-grip pulldown", "puxada pegada aberta");
        m.put("wide grip pulldown", "puxada pegada aberta");
        m.put("bent over row", "remada curvada");
        m.put("bent-over row", "remada curvada");
        m.put("pendlay row", "remada Pendlay");
        m.put("renegade row", "remada renegada");
        m.put("upright row", "remada alta");
        m.put("inverted row", "remada invertida");
        m.put("t-bar row", "remada cavalinho");
        m.put("t bar row", "remada cavalinho");
        m.put("seated row", "remada sentada");
        m.put("face pull", "puxada facial");
        m.put("muscle up", "subida completa na barra");
        m.put("muscle-up", "subida completa na barra");
        m.put("pull-up", "barra fixa pronada");
        m.put("pull up", "barra fixa pronada");
        m.put("pull-ups", "barra fixa pronada");
        m.put("pull ups", "barra fixa pronada");
        m.put("chin-up", "barra fixa supinada");
        m.put("chin up", "barra fixa supinada");
        m.put("chin-ups", "barra fixa supinada");
        m.put("push-up", "flexão de braços");
        m.put("push up", "flexão de braços");
        m.put("push-ups", "flexão de braços");
        m.put("push ups", "flexão de braços");
        m.put("sit-up", "abdominal completo");
        m.put("sit up", "abdominal completo");
        m.put("sit-ups", "abdominal completo");
        m.put("step-up", "subida no degrau");
        m.put("step up", "subida no degrau");
        m.put("step-ups", "subida no degrau");
        m.put("v-up", "abdominal canivete");
        m.put("v up", "abdominal canivete");
        m.put("otis-up", "abdominal com elevação de carga");
        m.put("otis up", "abdominal com elevação de carga");
        m.put("rear delt fly", "crucifixo invertido");
        m.put("rear delt raise", "elevação posterior de ombros");
        m.put("lateral raise", "elevação lateral");
        m.put("front raise", "elevação frontal");
        m.put("calf raise", "elevação de panturrilha");
        m.put("leg raise", "elevação de pernas");
        m.put("knee raise", "elevação de joelhos");
        m.put("hip thrust", "elevação pélvica");
        m.put("glute bridge", "ponte de glúteos");
        m.put("glute kickback", "extensão de quadril coice");
        m.put("leg extension", "extensão de pernas");
        m.put("leg curl", "flexão de pernas");
        m.put("hamstring curl", "flexão de posteriores");
        m.put("hip adduction", "adução de quadril");
        m.put("hip abduction", "abdução de quadril");
        m.put("concentration curl", "rosca concentrada");
        m.put("preacher curl", "rosca Scott");
        m.put("peacher curl", "rosca Scott");
        m.put("hammer curl", "rosca martelo");
        m.put("zottman curl", "rosca Zottman");
        m.put("spider curl", "rosca aranha");
        m.put("drag curl", "rosca arrastada");
        m.put("reverse curl", "rosca inversa");
        m.put("wrist curl", "rosca de punho");
        m.put("bicep curl", "rosca bíceps");
        m.put("biceps curl", "rosca bíceps");
        m.put("triceps pushdown", "tríceps pulley");
        m.put("tricep pushdown", "tríceps pulley");
        m.put("skull crusher", "tríceps testa");
        m.put("skullcrusher", "tríceps testa");
        m.put("triceps extension", "extensão de tríceps");
        m.put("tricep extension", "extensão de tríceps");
        m.put("triceps kickback", "tríceps coice");
        m.put("triceps dip", "mergulho para tríceps");
        m.put("chest dip", "mergulho para peitoral");
        m.put("back extension", "extensão lombar");
        m.put("hyperextension", "hiperextensão lombar");
        m.put("good morning", "flexão de quadril bom dia");
        m.put("ab wheel rollout", "roda abdominal");
        m.put("russian twist", "rotação russa");
        m.put("side plank", "prancha lateral");
        m.put("dead bug", "inseto morto estabilização de core");
        m.put("mountain climber", "escalador");
        m.put("jumping jack", "polichinelo");
        m.put("jump rope", "pular corda");
        m.put("box jump", "salto na caixa");
        m.put("high knees", "corrida com joelhos altos");
        m.put("farmer walk", "caminhada do fazendeiro");
        m.put("farmers walk", "caminhada do fazendeiro");
        m.put("clean and press", "arremesso e desenvolvimento");
        m.put("clean and jerk", "arremesso olímpico");
        m.put("battling ropes", "corda naval");
        m.put("bear crawl", "caminhada do urso");
        m.put("crab walk", "caminhada do caranguejo");
        m.put("flutter kicks", "tesoura vertical abdominal");
        m.put("scissor kicks", "tesoura horizontal abdominal");
        m.put("windshield wipers", "limpador de para-brisa abdominal");
        m.put("pelvic tilt", "inclinação pélvica");
        m.put("spell caster", "rotação diagonal de tronco");
        m.put("wind sprints", "tiros de velocidade");
        m.put("captains chair", "cadeira abdominal");
        m.put("captain's chair", "cadeira abdominal");
        m.put("range of motion", "amplitude de movimento");
        m.put("bottoms up", "base invertida");
        m.put("side to side", "lateral alternado");
        m.put("back and forth", "vai e vem");
        m.put("hand to hand", "mão a mão");
        m.put("hands and knees", "quatro apoios");
        m.put("on exercise ball", "na bola suíça");
        m.put("on stability ball", "na bola suíça");
        m.put("on bosu ball", "no BOSU");
        m.put("on bench", "no banco");
        m.put("on floor", "no solo");
        m.put("on knees", "ajoelhado");
        m.put("between benches", "entre bancos");
        m.put("against wall", "na parede");
        m.put("with towel", "com toalha");
        m.put("with rope", "com corda");
        m.put("with strap", "com alça");
        m.put("with straps", "com alças");
        m.put("with resistance band", "com faixa elástica");
        m.put("with band", "com elástico");
        m.put("with v-bar", "com barra V");
        m.put("with v bar", "com barra V");
        m.put("with stirrups", "com estribos");
        m.put("body weight", "peso corporal");
        m.put("bodyweight", "peso corporal");
        m.put("single-arm", "unilateral");
        m.put("single arm", "unilateral");
        m.put("one-arm", "unilateral");
        m.put("one arm", "unilateral");
        m.put("two-arm", "bilateral");
        m.put("two arm", "bilateral");
        m.put("single-leg", "unilateral de perna");
        m.put("single leg", "unilateral de perna");
        m.put("one-leg", "unilateral de perna");
        m.put("one leg", "unilateral de perna");
        m.put("one legged", "unilateral de perna");
        m.put("close-grip", "pegada fechada");
        m.put("close grip", "pegada fechada");
        m.put("wide-grip", "pegada aberta");
        m.put("wide grip", "pegada aberta");
        m.put("narrow-grip", "pegada estreita");
        m.put("narrow grip", "pegada estreita");
        m.put("reverse-grip", "pegada supinada");
        m.put("reverse grip", "pegada supinada");
        m.put("mixed grip", "pegada mista");
        m.put("neutral grip", "pegada neutra");
        m.put("parallel grip", "pegada paralela");
        m.put("underhand", "pegada supinada");
        m.put("overhand", "pegada pronada");
        m.put("palms up", "palmas para cima");
        m.put("palms down", "palmas para baixo");
        m.put("palms in", "palmas voltadas para dentro");
        m.put("behind neck", "atrás da nuca");
        m.put("behind the neck", "atrás da nuca");
        m.put("behind back", "atrás das costas");
        m.put("bent-over", "curvado");
        m.put("bent over", "curvado");
        m.put("olympic barbell", "barra olímpica");
        m.put("ez barbell", "barra W");
        m.put("ez-bar", "barra W");
        m.put("ez bar", "barra W");
        m.put("trap bar", "barra hexagonal");
        m.put("smith machine", "máquina guiada");
        m.put("leverage machine", "máquina articulada");
        m.put("sled machine", "máquina guiada");
        m.put("stability ball", "bola suíça");
        m.put("exercise ball", "bola suíça");
        m.put("bosu ball", "meia bola BOSU");
        m.put("medicine ball", "bola medicinal");
        m.put("tennis ball", "bola de tênis");
        m.put("resistance band", "faixa elástica");
        m.put("stationary bike", "bicicleta ergométrica");
        m.put("elliptical machine", "elíptico");
        m.put("stepmill machine", "simulador de escada");
        m.put("wheel roller", "roda abdominal");
        m.put("parallel bars", "barras paralelas");
        m.put("v-bar", "barra V");
        m.put("t-bar", "barra T");
        m.put("v. 2", "versão 2");
        m.put("v.2", "versão 2");
        m.put("v 2", "versão 2");
        m.put("v. 3", "versão 3");
        m.put("v 3", "versão 3");
        m.put("upper body", "membros superiores");
        m.put("lower body", "membros inferiores");
        m.put("rectus femoris", "reto femoral");
        m.put("pectoralis major", "peitoral maior");
        m.put("gluteus", "glúteos");
        m.put("anti-gravity", "antigravidade");
        m.put("anti gravity", "antigravidade");
        m.put("multi-planar", "multiplanar");

        // Equipment & Apparatus single words
        m.put("dumbbells", "com halteres");
        m.put("dumbbell", "com halteres");
        m.put("barbell", "com barra");
        m.put("kettlebell", "com kettlebell");
        m.put("cable", "na polia");
        m.put("pulley", "na polia");
        m.put("smith", "na máquina guiada");
        m.put("lever", "na máquina articulada");
        m.put("sled", "na máquina guiada");
        m.put("sledge", "na máquina guiada");
        m.put("band", "com elástico");
        m.put("ropes", "com cordas");
        m.put("rope", "com corda");
        m.put("machine", "na máquina");
        m.put("benches", "bancos");
        m.put("bench", "no banco");
        m.put("floor", "no solo");
        m.put("ground", "no solo");
        m.put("wall", "na parede");
        m.put("chair", "na cadeira");
        m.put("box", "na caixa");
        m.put("stepbox", "no degrau");
        m.put("platform", "na plataforma");
        m.put("board", "na prancha");
        m.put("rack", "no suporte");
        m.put("cage", "na gaiola");
        m.put("ball", "bola");
        m.put("bosu", "BOSU");
        m.put("wheel", "roda");
        m.put("rollerout", "extensão com roda");
        m.put("rollerer", "rolo");
        m.put("roller", "rolo");
        m.put("towel", "toalha");
        m.put("tire", "pneu");
        m.put("bike", "bicicleta");
        m.put("bicycle", "bicicleta");
        m.put("treadmill", "esteira");
        m.put("elliptical", "elíptico");
        m.put("stepmill", "simulador de escada");
        m.put("ergometer", "ergômetro");
        m.put("skierg", "ergômetro de esqui");
        m.put("skier", "esquiador");
        m.put("ski", "esqui");
        m.put("ring", "argolas");
        m.put("landmine", "barra articulada no solo");
        m.put("straps", "alças");
        m.put("strap", "alça");
        m.put("stirrups", "estribos");
        m.put("handle", "pegador");
        m.put("attachment", "acessório");
        m.put("pad", "apoio acolchoado");
        m.put("gripper", "mola de pegada");
        m.put("bars", "barras");
        m.put("bar", "barra");
        m.put("ez", "barra W");
        m.put("sz", "barra W");
        m.put("cambered", "barra curvada");
        m.put("equipment", "equipamento");

        // Movements & Actions
        m.put("pullover", "pullover");
        m.put("pulldown", "puxada");
        m.put("pushdown", "extensão na polia");
        m.put("deadlift", "levantamento terra");
        m.put("squatting", "agachando");
        m.put("squats", "agachamento");
        m.put("squat", "agachamento");
        m.put("squad", "agachamento");
        m.put("lunge", "avanço");
        m.put("shrug", "encolhimento de ombros");
        m.put("crunches", "abdominal");
        m.put("crunch", "abdominal");
        m.put("plank", "prancha");
        m.put("rollout", "extensão abdominal");
        m.put("twisting", "com rotação");
        m.put("twisted", "com rotação");
        m.put("twists", "rotação de tronco");
        m.put("twist", "rotação de tronco");
        m.put("swing", "balanço");
        m.put("burpee", "burpee");
        m.put("dips", "mergulho");
        m.put("dip", "mergulho");
        m.put("row", "remada");
        m.put("flyes", "crucifixo");
        m.put("fly", "crucifixo");
        m.put("curls", "rosca");
        m.put("curl", "rosca");
        m.put("presses", "pressão");
        m.put("press", "pressão");
        m.put("raises", "elevação");
        m.put("raise", "elevação");
        m.put("raised", "elevado");
        m.put("extension", "extensão");
        m.put("extended", "estendido");
        m.put("flexion", "flexão");
        m.put("flexor", "flexor");
        m.put("rotational", "rotacional");
        m.put("rotation", "rotação");
        m.put("rotary", "rotativo");
        m.put("rotate", "rotação");
        m.put("kickbacks", "coice");
        m.put("kickback", "coice");
        m.put("kicks", "chutes");
        m.put("kick", "chute");
        m.put("stretch", "alongamento");
        m.put("walking", "caminhada");
        m.put("walk", "caminhada");
        m.put("march", "marcha");
        m.put("runners", "corrida");
        m.put("run", "corrida");
        m.put("sprints", "tiro de corrida");
        m.put("sprint", "tiro de corrida");
        m.put("jumps", "salto");
        m.put("jump", "salto");
        m.put("hops", "saltitos");
        m.put("step", "passo no degrau");
        m.put("push", "empurrar");
        m.put("pull", "puxada");
        m.put("lift", "elevação");
        m.put("lifting", "elevação");
        m.put("thrusts", "impulso pélvico");
        m.put("thrust", "elevação pélvica");
        m.put("bridge", "ponte");
        m.put("crossovers", "cruzado");
        m.put("crossover", "cruzado");
        m.put("cross", "cruzado");
        m.put("clean", "arremesso");
        m.put("snatch", "arranco");
        m.put("jerk", "arremesso");
        m.put("thruster", "agachamento com desenvolvimento");
        m.put("throw", "arremesso");
        m.put("slam", "arremesso ao solo");
        m.put("catch", "recepção");
        m.put("pass", "passe");
        m.put("carry", "carregada");
        m.put("drag", "arrastada");
        m.put("crawl", "deslocamento no solo");
        m.put("climb", "escalada");
        m.put("climber", "escalador");
        m.put("swimmer", "nado");
        m.put("skater", "patinador");
        m.put("boxing", "boxe");
        m.put("hook", "gancho");
        m.put("judo", "judô");
        m.put("bends", "inclinação");
        m.put("bend", "inclinação");
        m.put("tilt", "inclinação");
        m.put("lean", "inclinação");
        m.put("reach", "alcance");
        m.put("touchers", "toques");
        m.put("touch", "toque");
        m.put("tap", "toque");
        m.put("hug", "abraço");
        m.put("squeeze", "compressão");
        m.put("clap", "palma");
        m.put("flip", "virada");
        m.put("slide", "deslizamento");
        m.put("drive", "impulso");
        m.put("fallout", "extensão suspensa");
        m.put("release", "liberação");
        m.put("abduction", "abdução");
        m.put("abductor", "abdutor");
        m.put("adduction", "adução");
        m.put("adductor", "adutor");
        m.put("pronation", "pronação");
        m.put("pronated", "pronado");
        m.put("pronate", "pronação");
        m.put("supination", "supinação");
        m.put("supinated", "supinado");
        m.put("rocking", "balanço");
        m.put("circles", "círculos");
        m.put("circular", "circular");
        m.put("cycle", "ciclo");
        m.put("saw", "serra");
        m.put("seesaw", "gangorra");
        m.put("windmill", "moinho");
        m.put("jackknife", "canivete");
        m.put("knife", "canivete");
        m.put("cocoons", "casulo abdominal");
        m.put("wipers", "limpador abdominal");
        m.put("pike", "elevação de quadril em V");
        m.put("tuck", "encolhimento");
        m.put("straddle", "pernas afastadas");
        m.put("planche", "prancha avançada");
        m.put("handstand", "parada de mão");
        m.put("flag", "bandeira");
        m.put("crab", "caranguejo");
        m.put("frog", "sapo");
        m.put("cobra", "cobra");
        m.put("sphinx", "esfinge");
        m.put("superman", "super-homem");
        m.put("inchworm", "lagarta");
        m.put("gorilla", "gorila");
        m.put("bear", "urso");
        m.put("donkey", "burrinho");
        m.put("stork", "cegonha");
        m.put("butterfly", "borboleta");
        m.put("archer", "arqueiro");
        m.put("diamond", "diamante");
        m.put("star", "estrela");
        m.put("clock", "relógio");
        m.put("pyramid", "pirâmide");
        m.put("elevator", "elevador");
        m.put("monster", "monstro");
        m.put("prisoner", "mãos atrás da cabeça");
        m.put("waiter", "garçom");
        m.put("hindu", "hindu");
        m.put("korean", "coreano");
        m.put("maltese", "maltês");
        m.put("russian", "russo");
        m.put("cuban", "cubano");
        m.put("french", "francês");
        m.put("curtsey", "reverência cruzada");
        m.put("rocky", "Rocky");
        m.put("janda", "Janda");
        m.put("scott", "Scott");
        m.put("preacher", "Scott");
        m.put("peacher", "Scott");
        m.put("concentration", "concentrada");
        m.put("hammer", "martelo");
        m.put("spider", "aranha");
        m.put("gironda", "Gironda");
        m.put("thibaudeau", "Thibaudeau");
        m.put("london", "Londres");
        m.put("hyght", "Hyght");
        m.put("stalder", "Stalder");
        m.put("kayak", "caiaque");
        m.put("bowling", "boliche");
        m.put("pirate", "pirata");
        m.put("slingers", "estilingue");
        m.put("potty", "profundo");
        m.put("blaster", "intenso");
        m.put("crusher", "testa");
        m.put("skull", "testa");
        m.put("iron", "ferro");
        m.put("goblet", "cálice");
        m.put("romanian", "romeno");
        m.put("sumo", "sumô");
        m.put("hack", "hack");
        m.put("sissy", "sissy");
        m.put("pistol", "pistola");
        m.put("zercher", "Zercher");
        m.put("jefferson", "Jefferson");
        m.put("arnold", "Arnold");
        m.put("military", "militar");
        m.put("kipping", "com impulso");
        m.put("hyper", "hiperextensão");
        m.put("hang", "suspenso");
        m.put("hanging", "suspenso");
        m.put("suspended", "suspenso");
        m.put("sit", "sentado");
        m.put("seated", "sentado");
        m.put("sitted", "sentado");
        m.put("standing", "em pé");
        m.put("lying", "deitado");
        m.put("reclining", "reclinado");
        m.put("kneeling", "ajoelhado");
        m.put("prone", "em decúbito ventral");
        m.put("supine", "em decúbito dorsal");
        m.put("incline", "inclinado");
        m.put("decline", "declinado");
        m.put("flat", "reto");
        m.put("angled", "angulado");
        m.put("angle", "ângulo");
        m.put("diagonal", "diagonal");
        m.put("vertical", "vertical");
        m.put("horizontal", "horizontal");
        m.put("overhead", "acima da cabeça");
        m.put("upright", "vertical");
        m.put("inverted", "invertido");
        m.put("inverse", "inverso");
        m.put("reversed", "invertido");
        m.put("reverse", "invertido");
        m.put("revers", "invertido");
        m.put("alternating", "alternado");
        m.put("alternate", "alternado");
        m.put("unilateral", "unilateral");
        m.put("contralateral", "contralateral");
        m.put("single", "unilateral");
        m.put("one", "unilateral");
        m.put("two", "bilateral");
        m.put("double", "duplo");
        m.put("both", "ambos");
        m.put("twin", "duplo");
        m.put("three", "três");
        m.put("multiple", "múltiplo");
        m.put("wide", "aberta");
        m.put("close", "fechada");
        m.put("closer", "fechada");
        m.put("narrow", "estreita");
        m.put("neutral", "neutra");
        m.put("parallel", "paralela");
        m.put("mixed", "mista");
        m.put("gripless", "sem pegada");
        m.put("grip", "pegada");
        m.put("stance", "base");
        m.put("stride", "passada");
        m.put("position", "posição");
        m.put("pose", "postura");
        m.put("style", "estilo");
        m.put("variation", "variação");
        m.put("sequence", "sequência");
        m.put("stabilization", "estabilização");
        m.put("balance", "equilíbrio");
        m.put("response", "resposta");
        m.put("motion", "movimento");
        m.put("exercise", "exercício");
        m.put("trainer", "treinador");
        m.put("power", "potência");
        m.put("speed", "velocidade");
        m.put("quick", "rápido");
        m.put("dynamic", "dinâmico");
        m.put("isometric", "isométrico");
        m.put("plyo", "pliométrico");
        m.put("negative", "excêntrico negativo");
        m.put("assisted", "assistido");
        m.put("weighted", "com carga adicional");
        m.put("supported", "apoiado");
        m.put("support", "apoio");
        m.put("fixed", "fixo");
        m.put("modified", "modificado");
        m.put("basic", "básico");
        m.put("intermediate", "intermediário");
        m.put("advanced", "avançado");
        m.put("pro", "avançado");
        m.put("self", "auto");
        m.put("impossible", "extremo");
        m.put("depth", "em profundidade");
        m.put("deep", "profundo");
        m.put("full", "completo");
        m.put("half", "meio");
        m.put("quarter", "quarto de");
        m.put("semi", "semi");
        m.put("short", "curto");
        m.put("big", "amplo");
        m.put("high", "alto");
        m.put("low", "baixo");
        m.put("lower", "inferior");
        m.put("upper", "superior");
        m.put("middle", "médio");
        m.put("front", "frontal");
        m.put("rear", "posterior");
        m.put("posterior", "posterior");
        m.put("side", "lateral");
        m.put("lateral", "lateral");
        m.put("inner", "interno");
        m.put("inside", "interno");
        m.put("outer", "externo");
        m.put("outside", "externo");
        m.put("internal", "interno");
        m.put("external", "externo");
        m.put("forward", "para frente");
        m.put("backward", "para trás");
        m.put("behind", "atrás");
        m.put("above", "acima");
        m.put("under", "abaixo");
        m.put("between", "entre");
        m.put("across", "cruzado");
        m.put("apart", "afastado");
        m.put("against", "contra");
        m.put("through", "através");
        m.put("around", "em volta");
        m.put("over", "sobre");
        m.put("off", "fora do");
        m.put("out", "para fora");
        m.put("in", "interno");
        m.put("into", "em");
        m.put("up", "para cima");
        m.put("ups", "elevações");
        m.put("down", "para baixo");
        m.put("left", "esquerdo");
        m.put("straight", "reto");
        m.put("stiff", "pernas estendidas");
        m.put("split", "afundo");
        m.put("elevated", "elevado");
        m.put("outstretched", "estendido");
        m.put("clasped", "entrelaçadas");
        m.put("astride", "afastado");
        m.put("facing", "voltado");
        m.put("bent", "flexionado");
        m.put("drop", "queda");
        m.put("pin", "com pino");
        m.put("plus", "plus");
        m.put("point", "apoios");
        m.put("degrees", "graus");
        m.put("air", "no ar");
        m.put("yoga", "ioga");
        m.put("staircase", "escada");
        m.put("figure", "figura");
        m.put("reps", "repetições");
        m.put("can", "latinha");
        m.put("breeding", "abertura");
        m.put("supper", "superior");
        m.put("keens", "joelhos");
        m.put("depresor", "depressor");
        m.put("retractor", "retrator");
        m.put("pov", "vista lateral");
        m.put("male", "masculino");
        m.put("female", "feminino");

        // Anatomy terms
        m.put("chest", "peitoral");
        m.put("pec", "peitoral");
        m.put("sternum", "esterno");
        m.put("back", "costas");
        m.put("lat", "dorsal");
        m.put("scapular", "escapular");
        m.put("scapula", "escápula");
        m.put("spine", "coluna");
        m.put("shoulder", "ombro");
        m.put("deltoid", "deltoide");
        m.put("delt", "deltoide");
        m.put("biceps", "bíceps");
        m.put("bicep", "bíceps");
        m.put("triceps", "tríceps");
        m.put("tricep", "tríceps");
        m.put("elbow", "cotovelo");
        m.put("wrist", "punho");
        m.put("palms", "palmas");
        m.put("palm", "palma");
        m.put("hands", "mãos");
        m.put("hand", "mão");
        m.put("finger", "dedos");
        m.put("arms", "braços");
        m.put("arm", "braço");
        m.put("legs", "pernas");
        m.put("leg", "perna");
        m.put("legged", "perna");
        m.put("quads", "quadríceps");
        m.put("quad", "quadríceps");
        m.put("hamstring", "posterior de coxa");
        m.put("ham", "posterior de coxa");
        m.put("femoral", "femoral");
        m.put("glutes", "glúteos");
        m.put("glute", "glúteo");
        m.put("butt", "glúteos");
        m.put("hip", "quadril");
        m.put("groin", "virilha");
        m.put("piriformis", "piriforme");
        m.put("knees", "joelhos");
        m.put("knee", "joelho");
        m.put("calves", "panturrilhas");
        m.put("calf", "panturrilha");
        m.put("tibialis", "tibial anterior");
        m.put("peroneals", "fibulares");
        m.put("ankles", "tornozelos");
        m.put("ankle", "tornozelo");
        m.put("heel", "calcanhar");
        m.put("toe", "ponta dos pés");
        m.put("feet", "pés");
        m.put("abdominal", "abdominal");
        m.put("ab", "abdominal");
        m.put("oblique", "oblíquo");
        m.put("neck", "pescoço");
        m.put("head", "cabeça");
        m.put("face", "facial");
        m.put("body", "corporal");
        m.put("muscle", "muscular");
        m.put("pelvic", "pélvico");
        m.put("olympic", "olímpico");

        // Function words (last)
        m.put("with", "com");
        m.put("on", "no");
        m.put("to", "para");
        m.put("from", "de");
        m.put("and", "e");
        m.put("of", "de");
        m.put("the", "");
        m.put("a", "");
        m.put("get", "levantamento");
        m.put("good", "bom");
        m.put("morning", "dia");
        m.put("world", "mundo");
        m.put("dog", "cachorro");
        m.put("cat", "gato");
        m.put("skin", "rotação");
        m.put("dead", "estabilização");
        m.put("bug", "core");
        m.put("jack", "polichinelo");
        m.put("wind", "velocidade");
        m.put("spell", "rotação");
        m.put("caster", "diagonal");
        m.put("forth", "frente");
        m.put("all", "todos");
        m.put("fours", "quatro apoios");
        m.put("trap", "hexagonal");
        m.put("v", "V");
        m.put("t", "T");
        m.put("y", "Y");
        m.put("l", "L");
        m.put("w", "W");

        return compileRules(m);
    }

    // -------------------------------------------------------------------------
    // Comprehensive Ordered Phrase & Word Rules — ES (covers all 525 words!)
    // -------------------------------------------------------------------------
    private static List<PhraseRule> buildPhraseRulesEs() {
        Map<String, String> m = new LinkedHashMap<>();

        // Special multi-word phrases & idioms (longest first)
        m.put("world's greatest stretch", "estiramiento completo de movilidad");
        m.put("worlds greatest stretch", "estiramiento completo de movilidad");
        m.put("greatest stretch", "estiramiento completo de movilidad");
        m.put("upward facing dog", "postura del perro mirando arriba");
        m.put("skin the cat", "rotación completa colgado");
        m.put("around the world", "círculos amplios con brazos");
        m.put("all fours", "cuadrupedia");
        m.put("turkish get up", "levantamiento turco");
        m.put("turkish get-up", "levantamiento turco");
        m.put("bulgarian split squat", "sentadilla búlgara");
        m.put("romanian deadlift", "peso muerto rumano");
        m.put("straight leg deadlift", "peso muerto piernas rígidas");
        m.put("stiff leg deadlift", "peso muerto piernas rígidas");
        m.put("sumo deadlift", "peso muerto sumo");
        m.put("front squat", "sentadilla frontal");
        m.put("hack squat", "sentadilla hack");
        m.put("split squat", "sentadilla dividida");
        m.put("goblet squat", "sentadilla copa");
        m.put("sissy squat", "sentadilla sissy");
        m.put("pistol squat", "sentadilla pistola");
        m.put("cossack squat", "sentadilla cosaca");
        m.put("zercher squat", "sentadilla Zercher");
        m.put("jefferson squat", "sentadilla Jefferson");
        m.put("frankenstein squat", "sentadilla frontal brazos extendidos");
        m.put("overhead squat", "sentadilla sobre la cabeza");
        m.put("box squat", "sentadilla al cajón");
        m.put("full squat", "sentadilla profunda");
        m.put("incline bench press", "press de banca inclinado");
        m.put("decline bench press", "press de banca declinado");
        m.put("close-grip bench press", "press de banca agarre cerrado");
        m.put("close grip bench press", "press de banca agarre cerrado");
        m.put("wide-grip bench press", "press de banca agarre ancho");
        m.put("wide grip bench press", "press de banca agarre ancho");
        m.put("bench press", "press de banca");
        m.put("chest press", "press de pecho");
        m.put("floor press", "press en el suelo");
        m.put("guillotine bench press", "press guillotina");
        m.put("svend press", "press pectoral con disco");
        m.put("tate press", "extensión de tríceps Tate");
        m.put("jm press", "press cerrado JM para tríceps");
        m.put("pallof press", "press antirrotación Pallof");
        m.put("military press", "press militar");
        m.put("arnold press", "press Arnold");
        m.put("bradford press", "press Bradford");
        m.put("cuban press", "press cubano");
        m.put("shoulder press", "press de hombros");
        m.put("overhead press", "press sobre la cabeza");
        m.put("push press", "press con impulso");
        m.put("leg wide press", "prensa de piernas pies abiertos");
        m.put("calf press", "elevación de talones en prensa");
        m.put("leg press", "prensa de piernas");
        m.put("lat pulldown", "jalón al pecho");
        m.put("wide-grip pulldown", "jalón agarre ancho");
        m.put("wide grip pulldown", "jalón agarre ancho");
        m.put("bent over row", "remo inclinado");
        m.put("bent-over row", "remo inclinado");
        m.put("pendlay row", "remo Pendlay");
        m.put("renegade row", "remo renegado");
        m.put("upright row", "remo al mentón");
        m.put("inverted row", "remo invertido");
        m.put("t-bar row", "remo en barra T");
        m.put("t bar row", "remo en barra T");
        m.put("seated row", "remo sentado");
        m.put("face pull", "tirón a la cara");
        m.put("muscle up", "subida explosiva en barra");
        m.put("muscle-up", "subida explosiva en barra");
        m.put("pull-up", "dominadas pronas");
        m.put("pull up", "dominadas pronas");
        m.put("pull-ups", "dominadas pronas");
        m.put("pull ups", "dominadas pronas");
        m.put("chin-up", "dominadas supinas");
        m.put("chin up", "dominadas supinas");
        m.put("chin-ups", "dominadas supinas");
        m.put("push-up", "flexiones de brazos");
        m.put("push up", "flexiones de brazos");
        m.put("push-ups", "flexiones de brazos");
        m.put("push ups", "flexiones de brazos");
        m.put("sit-up", "abdominales completos");
        m.put("sit up", "abdominales completos");
        m.put("sit-ups", "abdominales completos");
        m.put("step-up", "subida al cajón");
        m.put("step up", "subida al cajón");
        m.put("step-ups", "subida al cajón");
        m.put("v-up", "abdominales en V");
        m.put("v up", "abdominales en V");
        m.put("otis-up", "abdominal con elevación de carga");
        m.put("otis up", "abdominal con elevación de carga");
        m.put("rear delt fly", "pájaros posteriores");
        m.put("rear delt raise", "elevación posterior de hombros");
        m.put("lateral raise", "elevación lateral");
        m.put("front raise", "elevación frontal");
        m.put("calf raise", "elevación de talones");
        m.put("leg raise", "elevación de piernas");
        m.put("knee raise", "elevación de rodillas");
        m.put("hip thrust", "empuje de cadera");
        m.put("glute bridge", "puente de glúteos");
        m.put("glute kickback", "patada de glúteo");
        m.put("leg extension", "extensión de piernas");
        m.put("leg curl", "curl femoral");
        m.put("hamstring curl", "curl de isquiotibiales");
        m.put("hip adduction", "aducción de cadera");
        m.put("hip abduction", "abducción de cadera");
        m.put("concentration curl", "curl concentrado");
        m.put("preacher curl", "curl predicador");
        m.put("peacher curl", "curl predicador");
        m.put("hammer curl", "curl martillo");
        m.put("zottman curl", "curl Zottman");
        m.put("spider curl", "curl araña");
        m.put("drag curl", "curl arrastrado");
        m.put("reverse curl", "curl inverso");
        m.put("wrist curl", "curl de muñeca");
        m.put("bicep curl", "curl de bíceps");
        m.put("biceps curl", "curl de bíceps");
        m.put("triceps pushdown", "extensión de tríceps en polea");
        m.put("tricep pushdown", "extensión de tríceps en polea");
        m.put("skull crusher", "press francés rompecráneos");
        m.put("skullcrusher", "press francés rompecráneos");
        m.put("triceps extension", "extensión de tríceps");
        m.put("tricep extension", "extensión de tríceps");
        m.put("triceps kickback", "patada de tríceps");
        m.put("triceps dip", "fondos para tríceps");
        m.put("chest dip", "fondos para pecho");
        m.put("back extension", "extensión lumbar");
        m.put("hyperextension", "hiperextensión lumbar");
        m.put("good morning", "buenos días lumbar");
        m.put("ab wheel rollout", "rueda abdominal");
        m.put("russian twist", "giro ruso");
        m.put("side plank", "plancha lateral");
        m.put("dead bug", "bicho muerto estabilidad de core");
        m.put("mountain climber", "escalador");
        m.put("jumping jack", "saltos de tijera");
        m.put("jump rope", "salto a la cuerda");
        m.put("box jump", "salto al cajón");
        m.put("high knees", "carrera con rodillas altas");
        m.put("farmer walk", "paseo del granjero");
        m.put("farmers walk", "paseo del granjero");
        m.put("clean and press", "cargada y press");
        m.put("clean and jerk", "dos tiempos olímpico");
        m.put("battling ropes", "cuerdas de batalla");
        m.put("bear crawl", "paso del oso");
        m.put("crab walk", "caminata del cangrejo");
        m.put("flutter kicks", "patadas alternas abdominales");
        m.put("scissor kicks", "tijeras abdominales");
        m.put("windshield wipers", "limpiaparabrisas abdominal");
        m.put("pelvic tilt", "basculación pélvica");
        m.put("spell caster", "giro diagonal de tronco");
        m.put("wind sprints", "sprints de velocidad");
        m.put("captains chair", "silla de capitán");
        m.put("captain's chair", "silla de capitán");
        m.put("range of motion", "rango de movimiento");
        m.put("bottoms up", "base invertida");
        m.put("side to side", "de lado a lado");
        m.put("back and forth", "adelante y atrás");
        m.put("hand to hand", "mano a mano");
        m.put("hands and knees", "cuadrupedia");
        m.put("on exercise ball", "en balón suizo");
        m.put("on stability ball", "en balón suizo");
        m.put("on bosu ball", "en BOSU");
        m.put("on bench", "en banco");
        m.put("on floor", "en el suelo");
        m.put("on knees", "de rodillas");
        m.put("between benches", "entre bancos");
        m.put("against wall", "contra la pared");
        m.put("with towel", "con toalla");
        m.put("with rope", "con cuerda");
        m.put("with strap", "con correa");
        m.put("with straps", "con correas");
        m.put("with resistance band", "con banda elástica");
        m.put("with band", "con banda");
        m.put("with v-bar", "con barra V");
        m.put("with v bar", "con barra V");
        m.put("with stirrups", "con estribos");
        m.put("body weight", "peso corporal");
        m.put("bodyweight", "peso corporal");
        m.put("single-arm", "unilateral");
        m.put("single arm", "unilateral");
        m.put("one-arm", "a un brazo");
        m.put("one arm", "a un brazo");
        m.put("two-arm", "a dos brazos");
        m.put("two arm", "a dos brazos");
        m.put("single-leg", "a una pierna");
        m.put("single leg", "a una pierna");
        m.put("one-leg", "a una pierna");
        m.put("one leg", "a una pierna");
        m.put("one legged", "a una pierna");
        m.put("close-grip", "agarre cerrado");
        m.put("close grip", "agarre cerrado");
        m.put("wide-grip", "agarre ancho");
        m.put("wide grip", "agarre ancho");
        m.put("narrow-grip", "agarre estrecho");
        m.put("narrow grip", "agarre estrecho");
        m.put("reverse-grip", "agarre supino");
        m.put("reverse grip", "agarre supino");
        m.put("mixed grip", "agarre mixto");
        m.put("neutral grip", "agarre neutro");
        m.put("parallel grip", "agarre paralelo");
        m.put("underhand", "agarre supino");
        m.put("overhand", "agarre prono");
        m.put("palms up", "palmas arriba");
        m.put("palms down", "palmas abajo");
        m.put("palms in", "palmas hacia adentro");
        m.put("behind neck", "tras nuca");
        m.put("behind the neck", "tras nuca");
        m.put("behind back", "detrás de la espalda");
        m.put("bent-over", "inclinado");
        m.put("bent over", "inclinado");
        m.put("olympic barbell", "barra olímpica");
        m.put("ez barbell", "barra Z");
        m.put("ez-bar", "barra Z");
        m.put("ez bar", "barra Z");
        m.put("trap bar", "barra hexagonal");
        m.put("smith machine", "en multipower");
        m.put("leverage machine", "en máquina articulada");
        m.put("sled machine", "en máquina guiada");
        m.put("stability ball", "balón suizo");
        m.put("exercise ball", "balón suizo");
        m.put("bosu ball", "semiesfera BOSU");
        m.put("medicine ball", "balón medicinal");
        m.put("tennis ball", "pelota de tenis");
        m.put("resistance band", "banda de resistencia");
        m.put("stationary bike", "bicicleta estática");
        m.put("elliptical machine", "elíptica");
        m.put("stepmill machine", "escaladora");
        m.put("wheel roller", "rueda abdominal");
        m.put("parallel bars", "barras paralelas");
        m.put("v-bar", "barra V");
        m.put("t-bar", "barra T");
        m.put("v. 2", "versión 2");
        m.put("v.2", "versión 2");
        m.put("v 2", "versión 2");
        m.put("v. 3", "versión 3");
        m.put("v 3", "versión 3");
        m.put("upper body", "tren superior");
        m.put("lower body", "tren inferior");
        m.put("rectus femoris", "recto femoral");
        m.put("pectoralis major", "pectoral mayor");
        m.put("gluteus", "glúteos");
        m.put("anti-gravity", "antigravedad");
        m.put("anti gravity", "antigravedad");

        // Equipment single words
        m.put("dumbbells", "con mancuernas");
        m.put("dumbbell", "con mancuernas");
        m.put("barbell", "con barra");
        m.put("kettlebell", "con pesa rusa");
        m.put("cable", "en polea");
        m.put("pulley", "en polea");
        m.put("smith", "en multipower");
        m.put("lever", "en máquina articulada");
        m.put("sled", "en máquina guiada");
        m.put("sledge", "en máquina guiada");
        m.put("band", "con banda");
        m.put("ropes", "con cuerdas");
        m.put("rope", "con cuerda");
        m.put("machine", "en máquina");
        m.put("benches", "bancos");
        m.put("bench", "en banco");
        m.put("floor", "en el suelo");
        m.put("ground", "en el suelo");
        m.put("wall", "en pared");
        m.put("chair", "en silla");
        m.put("box", "en cajón");
        m.put("stepbox", "en escalón");
        m.put("platform", "en plataforma");
        m.put("board", "en tabla");
        m.put("rack", "en soporte");
        m.put("cage", "en jaula");
        m.put("ball", "balón");
        m.put("bosu", "BOSU");
        m.put("wheel", "rueda");
        m.put("rollerout", "extensión con rueda");
        m.put("rollerer", "rodillo");
        m.put("roller", "rodillo");
        m.put("towel", "toalla");
        m.put("tire", "neumático");
        m.put("bike", "bicicleta");
        m.put("bicycle", "bicicleta");
        m.put("treadmill", "cinta de correr");
        m.put("elliptical", "elíptica");
        m.put("stepmill", "escaladora");
        m.put("ergometer", "ergómetro");
        m.put("skierg", "ergómetro de esquí");
        m.put("skier", "esquiador");
        m.put("ski", "esquí");
        m.put("ring", "anillas");
        m.put("landmine", "barra anclada");
        m.put("straps", "correas");
        m.put("strap", "correa");
        m.put("stirrups", "estribos");
        m.put("handle", "agarre");
        m.put("attachment", "accesorio");
        m.put("pad", "almohadilla");
        m.put("gripper", "pinza de agarre");
        m.put("bars", "barras");
        m.put("bar", "barra");
        m.put("ez", "barra Z");
        m.put("sz", "barra Z");
        m.put("cambered", "barra curvada");
        m.put("equipment", "equipo");

        // Movements & Actions
        m.put("pullover", "pullover");
        m.put("pulldown", "jalón");
        m.put("pushdown", "extensión en polea");
        m.put("deadlift", "peso muerto");
        m.put("squatting", "en sentadilla");
        m.put("squats", "sentadilla");
        m.put("squat", "sentadilla");
        m.put("squad", "sentadilla");
        m.put("lunge", "zancada");
        m.put("shrug", "encogimiento de hombros");
        m.put("crunches", "abdominales");
        m.put("crunch", "abdominal");
        m.put("plank", "plancha");
        m.put("rollout", "extensión abdominal");
        m.put("twisting", "con giro");
        m.put("twisted", "con giro");
        m.put("twists", "giros de tronco");
        m.put("twist", "giro de tronco");
        m.put("swing", "balanceo");
        m.put("burpee", "burpee");
        m.put("dips", "fondos");
        m.put("dip", "fondos");
        m.put("row", "remo");
        m.put("flyes", "aperturas");
        m.put("fly", "aperturas");
        m.put("curls", "curl");
        m.put("curl", "curl");
        m.put("presses", "press");
        m.put("press", "press");
        m.put("raises", "elevación");
        m.put("raise", "elevación");
        m.put("raised", "elevado");
        m.put("extension", "extensión");
        m.put("extended", "extendido");
        m.put("flexion", "flexión");
        m.put("flexor", "flexor");
        m.put("rotational", "rotacional");
        m.put("rotation", "rotación");
        m.put("rotary", "rotatorio");
        m.put("rotate", "rotación");
        m.put("kickbacks", "patada");
        m.put("kickback", "patada");
        m.put("kicks", "patadas");
        m.put("kick", "patada");
        m.put("stretch", "estiramiento");
        m.put("walking", "caminata");
        m.put("walk", "caminata");
        m.put("march", "marcha");
        m.put("runners", "carrera");
        m.put("run", "carrera");
        m.put("sprints", "esprint");
        m.put("sprint", "esprint");
        m.put("jumps", "salto");
        m.put("jump", "salto");
        m.put("hops", "saltos");
        m.put("step", "paso");
        m.put("push", "empuje");
        m.put("pull", "tirón");
        m.put("lift", "elevación");
        m.put("lifting", "elevación");
        m.put("thrusts", "empuje pélvico");
        m.put("thrust", "empuje pélvico");
        m.put("bridge", "puente");
        m.put("crossovers", "cruces");
        m.put("crossover", "cruce");
        m.put("cross", "cruzado");
        m.put("clean", "cargada");
        m.put("snatch", "arrancada");
        m.put("jerk", "envión");
        m.put("thruster", "sentadilla con press");
        m.put("throw", "lanzamiento");
        m.put("slam", "lanzamiento al suelo");
        m.put("catch", "recepción");
        m.put("pass", "pase");
        m.put("carry", "transporte");
        m.put("drag", "arrastre");
        m.put("crawl", "desplazamiento");
        m.put("climb", "escalada");
        m.put("climber", "escalador");
        m.put("swimmer", "nadador");
        m.put("skater", "patinador");
        m.put("boxing", "boxeo");
        m.put("hook", "gancho");
        m.put("judo", "judo");
        m.put("bends", "inclinación");
        m.put("bend", "inclinación");
        m.put("tilt", "inclinación");
        m.put("lean", "inclinación");
        m.put("reach", "alcance");
        m.put("touchers", "toques");
        m.put("touch", "toque");
        m.put("tap", "toque");
        m.put("hug", "abrazo");
        m.put("squeeze", "compresión");
        m.put("clap", "palmada");
        m.put("flip", "volteo");
        m.put("slide", "deslizamiento");
        m.put("drive", "impulso");
        m.put("fallout", "extensión en suspensión");
        m.put("release", "liberación");
        m.put("abduction", "abducción");
        m.put("abductor", "abductor");
        m.put("adduction", "aducción");
        m.put("adductor", "aductor");
        m.put("pronation", "pronación");
        m.put("pronated", "pronado");
        m.put("pronate", "pronación");
        m.put("supination", "supinación");
        m.put("supinated", "supinado");
        m.put("rocking", "balanceo");
        m.put("circles", "círculos");
        m.put("circular", "circular");
        m.put("cycle", "ciclo");
        m.put("saw", "sierra");
        m.put("seesaw", "balancín");
        m.put("windmill", "molino");
        m.put("jackknife", "navaja");
        m.put("knife", "navaja");
        m.put("cocoons", "capullo abdominal");
        m.put("wipers", "limpiaparabrisas");
        m.put("pike", "elevación de cadera en V");
        m.put("tuck", "encogimiento");
        m.put("straddle", "piernas abiertas");
        m.put("planche", "plancha avanzada");
        m.put("handstand", "pino vertical");
        m.put("flag", "bandera");
        m.put("crab", "cangrejo");
        m.put("frog", "rana");
        m.put("cobra", "cobra");
        m.put("sphinx", "esfinge");
        m.put("superman", "supermán");
        m.put("inchworm", "oruga");
        m.put("gorilla", "gorila");
        m.put("bear", "oso");
        m.put("donkey", "burro");
        m.put("stork", "cigüeña");
        m.put("butterfly", "mariposa");
        m.put("archer", "arquero");
        m.put("diamond", "diamante");
        m.put("star", "estrella");
        m.put("clock", "reloj");
        m.put("pyramid", "pirámide");
        m.put("elevator", "elevador");
        m.put("monster", "monstruo");
        m.put("prisoner", "manos tras la nuca");
        m.put("waiter", "camarero");
        m.put("hindu", "hindú");
        m.put("korean", "coreano");
        m.put("maltese", "maltés");
        m.put("russian", "ruso");
        m.put("cuban", "cubano");
        m.put("french", "francés");
        m.put("curtsey", "reverencia cruzada");
        m.put("rocky", "Rocky");
        m.put("janda", "Janda");
        m.put("scott", "Scott");
        m.put("preacher", "predicador");
        m.put("peacher", "predicador");
        m.put("concentration", "concentrado");
        m.put("hammer", "martillo");
        m.put("spider", "araña");
        m.put("gironda", "Gironda");
        m.put("thibaudeau", "Thibaudeau");
        m.put("london", "Londres");
        m.put("hyght", "Hyght");
        m.put("stalder", "Stalder");
        m.put("kayak", "kayak");
        m.put("bowling", "bolos");
        m.put("pirate", "pirata");
        m.put("slingers", "honda");
        m.put("potty", "profunda");
        m.put("blaster", "intenso");
        m.put("crusher", "rompecráneos");
        m.put("skull", "rompecráneos");
        m.put("iron", "hierro");
        m.put("goblet", "copa");
        m.put("romanian", "rumano");
        m.put("sumo", "sumo");
        m.put("hack", "hack");
        m.put("sissy", "sissy");
        m.put("pistol", "pistola");
        m.put("zercher", "Zercher");
        m.put("jefferson", "Jefferson");
        m.put("arnold", "Arnold");
        m.put("military", "militar");
        m.put("kipping", "con impulso");
        m.put("hyper", "hiperextensión");
        m.put("hang", "colgado");
        m.put("hanging", "colgado");
        m.put("suspended", "en suspensión");
        m.put("sit", "sentado");
        m.put("seated", "sentado");
        m.put("sitted", "sentado");
        m.put("standing", "de pie");
        m.put("lying", "tumbado");
        m.put("reclining", "reclinado");
        m.put("kneeling", "de rodillas");
        m.put("prone", "boca abajo");
        m.put("supine", "boca arriba");
        m.put("incline", "inclinado");
        m.put("decline", "declinado");
        m.put("flat", "plano");
        m.put("angled", "en ángulo");
        m.put("angle", "ángulo");
        m.put("diagonal", "diagonal");
        m.put("vertical", "vertical");
        m.put("horizontal", "horizontal");
        m.put("overhead", "sobre la cabeza");
        m.put("upright", "vertical");
        m.put("inverted", "invertido");
        m.put("inverse", "inverso");
        m.put("reversed", "invertido");
        m.put("reverse", "inverso");
        m.put("revers", "inverso");
        m.put("alternating", "alterno");
        m.put("alternate", "alterno");
        m.put("unilateral", "unilateral");
        m.put("contralateral", "contralateral");
        m.put("single", "unilateral");
        m.put("one", "unilateral");
        m.put("two", "bilateral");
        m.put("double", "doble");
        m.put("both", "ambos");
        m.put("twin", "doble");
        m.put("three", "tres");
        m.put("multiple", "múltiple");
        m.put("wide", "ancho");
        m.put("close", "cerrado");
        m.put("closer", "cerrado");
        m.put("narrow", "estrecho");
        m.put("neutral", "neutro");
        m.put("parallel", "paralelo");
        m.put("mixed", "mixto");
        m.put("gripless", "sin agarre");
        m.put("grip", "agarre");
        m.put("stance", "postura");
        m.put("stride", "zancada");
        m.put("position", "posición");
        m.put("pose", "postura");
        m.put("style", "estilo");
        m.put("variation", "variación");
        m.put("sequence", "secuencia");
        m.put("stabilization", "estabilización");
        m.put("balance", "equilibrio");
        m.put("response", "respuesta");
        m.put("motion", "movimiento");
        m.put("exercise", "ejercicio");
        m.put("trainer", "entrenador");
        m.put("power", "potencia");
        m.put("speed", "velocidad");
        m.put("quick", "rápido");
        m.put("dynamic", "dinámico");
        m.put("isometric", "isométrico");
        m.put("plyo", "pliométrico");
        m.put("negative", "negativo excéntrico");
        m.put("assisted", "asistido");
        m.put("weighted", "con lastre");
        m.put("supported", "apoyado");
        m.put("support", "apoyo");
        m.put("fixed", "fijo");
        m.put("modified", "modificado");
        m.put("basic", "básico");
        m.put("intermediate", "intermedio");
        m.put("advanced", "avanzado");
        m.put("pro", "avanzado");
        m.put("self", "auto");
        m.put("impossible", "extremo");
        m.put("depth", "en profundidad");
        m.put("deep", "profundo");
        m.put("full", "completo");
        m.put("half", "medio");
        m.put("quarter", "cuarto de");
        m.put("semi", "semi");
        m.put("short", "corto");
        m.put("big", "amplio");
        m.put("high", "alto");
        m.put("low", "bajo");
        m.put("lower", "inferior");
        m.put("upper", "superior");
        m.put("middle", "medio");
        m.put("front", "frontal");
        m.put("rear", "posterior");
        m.put("posterior", "posterior");
        m.put("side", "lateral");
        m.put("lateral", "lateral");
        m.put("inner", "interno");
        m.put("inside", "interno");
        m.put("outer", "externo");
        m.put("outside", "externo");
        m.put("internal", "interno");
        m.put("external", "externo");
        m.put("forward", "hacia adelante");
        m.put("backward", "hacia atrás");
        m.put("behind", "detrás");
        m.put("above", "arriba");
        m.put("under", "debajo");
        m.put("between", "entre");
        m.put("across", "cruzado");
        m.put("apart", "separado");
        m.put("against", "contra");
        m.put("through", "a través");
        m.put("around", "alrededor");
        m.put("over", "sobre");
        m.put("off", "fuera de");
        m.put("out", "hacia afuera");
        m.put("in", "interno");
        m.put("into", "en");
        m.put("up", "arriba");
        m.put("ups", "elevaciones");
        m.put("down", "abajo");
        m.put("left", "izquierdo");
        m.put("straight", "recto");
        m.put("stiff", "piernas rígidas");
        m.put("split", "dividida");
        m.put("elevated", "elevado");
        m.put("outstretched", "extendido");
        m.put("clasped", "entrelazadas");
        m.put("astride", "a horcajadas");
        m.put("facing", "mirando");
        m.put("bent", "flexionado");
        m.put("drop", "caída");
        m.put("pin", "con tope");
        m.put("plus", "plus");
        m.put("point", "apoyos");
        m.put("degrees", "grados");
        m.put("air", "en el aire");
        m.put("yoga", "yoga");
        m.put("staircase", "escalera");
        m.put("figure", "figura");
        m.put("reps", "repeticiones");
        m.put("can", "lata");
        m.put("breeding", "apertura");
        m.put("supper", "superior");
        m.put("keens", "rodillas");
        m.put("depresor", "depresor");
        m.put("retractor", "retractor");
        m.put("pov", "vista lateral");
        m.put("male", "masculino");
        m.put("female", "femenino");

        // Anatomy terms
        m.put("chest", "pecho");
        m.put("pec", "pectoral");
        m.put("sternum", "esternón");
        m.put("back", "espalda");
        m.put("lat", "dorsal");
        m.put("scapular", "escapular");
        m.put("scapula", "escápula");
        m.put("spine", "columna");
        m.put("shoulder", "hombro");
        m.put("deltoid", "deltoides");
        m.put("delt", "deltoides");
        m.put("biceps", "bíceps");
        m.put("bicep", "bíceps");
        m.put("triceps", "tríceps");
        m.put("tricep", "tríceps");
        m.put("elbow", "codo");
        m.put("wrist", "muñeca");
        m.put("palms", "palmas");
        m.put("palm", "palma");
        m.put("hands", "manos");
        m.put("hand", "mano");
        m.put("finger", "dedos");
        m.put("arms", "brazos");
        m.put("arm", "brazo");
        m.put("legs", "piernas");
        m.put("leg", "pierna");
        m.put("legged", "pierna");
        m.put("quads", "cuádriceps");
        m.put("quad", "cuádriceps");
        m.put("hamstring", "isquiotibiales");
        m.put("ham", "isquiotibiales");
        m.put("femoral", "femoral");
        m.put("glutes", "glúteos");
        m.put("glute", "glúteo");
        m.put("butt", "glúteos");
        m.put("hip", "cadera");
        m.put("groin", "ingle");
        m.put("piriformis", "piriforme");
        m.put("knees", "rodillas");
        m.put("knee", "rodilla");
        m.put("calves", "pantorrillas");
        m.put("calf", "pantorrilla");
        m.put("tibialis", "tibial anterior");
        m.put("peroneals", "peroneos");
        m.put("ankles", "tobillos");
        m.put("ankle", "tobillo");
        m.put("heel", "talón");
        m.put("toe", "punta de los pies");
        m.put("feet", "pies");
        m.put("abdominal", "abdominal");
        m.put("ab", "abdominal");
        m.put("oblique", "oblicuo");
        m.put("neck", "cuello");
        m.put("head", "cabeza");
        m.put("face", "facial");
        m.put("body", "corporal");
        m.put("muscle", "muscular");
        m.put("pelvic", "pélvico");
        m.put("olympic", "olímpico");

        // Function words
        m.put("with", "con");
        m.put("on", "en");
        m.put("to", "a");
        m.put("from", "desde");
        m.put("and", "y");
        m.put("of", "de");
        m.put("the", "");
        m.put("a", "");
        m.put("get", "levantamiento");
        m.put("good", "buenos");
        m.put("morning", "días");
        m.put("world", "mundo");
        m.put("dog", "perro");
        m.put("cat", "gato");
        m.put("skin", "rotación");
        m.put("dead", "estabilidad");
        m.put("bug", "core");
        m.put("jack", "tijera");
        m.put("wind", "velocidad");
        m.put("spell", "giro");
        m.put("caster", "diagonal");
        m.put("forth", "adelante");
        m.put("all", "todos");
        m.put("fours", "cuadrupedia");
        m.put("trap", "hexagonal");
        m.put("v", "V");
        m.put("t", "T");
        m.put("y", "Y");
        m.put("l", "L");
        m.put("w", "W");

        return compileRules(m);
    }

    private static List<PhraseRule> compileRules(Map<String, String> ordered) {
        List<PhraseRule> rules = new ArrayList<>(ordered.size());
        for (Map.Entry<String, String> entry : ordered.entrySet()) {
            Pattern pattern = Pattern.compile(
                    "(?<!\\w)" + Pattern.quote(entry.getKey()) + "(?!\\w)",
                    Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS
            );
            rules.add(new PhraseRule(pattern, Matcher.quoteReplacement(entry.getValue())));
        }
        return List.copyOf(rules);
    }

    private record PhraseRule(Pattern pattern, String replacement) {
    }
}
