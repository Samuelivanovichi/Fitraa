package com.fitraa.application.exercise.ingestion;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Composes natural, grammatically fluent PT-BR and ES exercise names from English ExerciseDB names.
 * Replaces literal word-by-word English syntax with idiomatic Portuguese/Spanish structure:
 * [Head Movement] [Angle/Variation] [Laterality] [Position] [Grip] [Equipment Phrase] [(Attachment)]
 */
public final class ExerciseNameComposer {

    private static final Pattern PAREN_PATTERN = Pattern.compile("\\(([^)]*)\\)");
    private static final Pattern VERSION_NOISE_PATTERN = Pattern.compile("\\b(v\\.?\\s*\\d+|version\\s+\\d+)\\b", Pattern.CASE_INSENSITIVE);

    private static final Set<String> LOWERCASE_PREPOSITIONS = Set.of(
            "a", "o", "as", "os", "e", "em", "de", "do", "da", "dos", "das",
            "no", "na", "nos", "nas", "com", "para", "por", "sem", "sob", "sobre", "entre", "contra", "ao", "à", "às",
            "y", "en", "con", "del", "al", "el", "la", "los", "las", "sin", "bajo", "hacia"
    );

    private static final Set<String> UPPERCASE_TOKENS = Set.of(
            "V", "W", "Z", "T", "Y", "L", "JM", "BOSU", "TRX", "EZ", "SZ", "SVEND"
    );

    private static final Set<String> NOISE_PARENS = Set.of(
            "male", "female", "back pov", "side pov", "front pov", "version 2", "version 3",
            "v. 2", "v.2", "v 2", "v. 3", "v 3", "equipment", "s"
    );

    private static final Map<String, String> EXACT_PT = buildExactNamesPt();
    private static final Map<String, String> EXACT_ES = buildExactNamesEs();
    private static final Map<String, String> PAREN_PT = buildParenMapPt();
    private static final Map<String, String> PAREN_ES = buildParenMapEs();
    private static final Map<String, String> RESIDUAL_PT = buildResidualVocabPt();
    private static final Map<String, String> RESIDUAL_ES = buildResidualVocabEs();

    private ExerciseNameComposer() {
    }

    public static String composePt(String rawNameEn, String bodyPart, String targetMuscle) {
        String key = normalizeKey(rawNameEn);
        if (key.isBlank()) {
            return "";
        }
        String exact = EXACT_PT.get(key);
        if (exact != null) {
            return exact;
        }
        return composeGrammatical(key, normalizeMeta(bodyPart), normalizeMeta(targetMuscle), true);
    }

    public static String composeEs(String rawNameEn, String bodyPart, String targetMuscle) {
        String key = normalizeKey(rawNameEn);
        if (key.isBlank()) {
            return "";
        }
        String exact = EXACT_ES.get(key);
        if (exact != null) {
            return exact;
        }
        return composeGrammatical(key, normalizeMeta(bodyPart), normalizeMeta(targetMuscle), false);
    }

    private static String composeGrammatical(String key, String bodyPart, String targetMuscle, boolean pt) {
        // 1. Extract parenthetical attachments and strip noise parens like (male), (female), (back pov)
        List<String> attachments = new ArrayList<>();
        Matcher parenMatcher = PAREN_PATTERN.matcher(key);
        StringBuffer withoutParens = new StringBuffer();
        while (parenMatcher.find()) {
            String inner = parenMatcher.group(1).trim().toLowerCase(Locale.ROOT);
            if (!inner.isBlank() && !NOISE_PARENS.contains(inner)) {
                String translatedParen = translateParen(inner, pt);
                if (!translatedParen.isBlank()) {
                    attachments.add(translatedParen);
                }
            }
            parenMatcher.appendReplacement(withoutParens, " ");
        }
        parenMatcher.appendTail(withoutParens);

        String work = VERSION_NOISE_PATTERN.matcher(withoutParens.toString()).replaceAll(" ");
        work = work.replace("-", " ").replace("/", " ").replaceAll("\\s+", " ").trim();

        // Check exact dictionary again after stripping noise parens like (male)/(female)/v. 2
        String cleanedExact = (pt ? EXACT_PT : EXACT_ES).get(work);
        if (cleanedExact != null) {
            return appendAttachments(cleanedExact, attachments);
        }

        // Detect unilateral early so "dumbbell" -> "com Halter" (singular) vs "com Halteres" (plural)
        boolean unilateralCue = containsAnyWord(work,
                "one arm", "single arm", "unilateral", "concentration", "one leg", "single leg", "one legged");

        // 2. Extract equipment phrase (converted to trailing prepositional phrase)
        boolean isGravitonLift = containsAnyWord(work, "pull up", "pull ups", "chin up", "chin ups", "dip", "dips");
        boolean isBallSurface = containsAnyWord(work, "on stability ball", "on exercise ball", "over exercise ball", "on bosu ball");
        Extraction equipExt = extractEquipment(work, unilateralCue, isGravitonLift, isBallSurface, pt);
        work = equipExt.remaining();
        String equipmentPhrase = equipExt.extracted();

        // 3. Extract core movement head noun (contextualized by bodyPart & targetMuscle)
        HeadExtraction headExt = extractHeadMovement(work, bodyPart, targetMuscle, pt);
        work = headExt.remaining();
        String head = headExt.head();
        boolean feminine = headExt.feminine();

        // 4. Extract semantic modifiers in clean grammatical slots
        // Extract multi-word grips/stances BEFORE angles so "reverse grip" -> "pegada supinada" (never "Invertida Pegada")
        List<String> angles = new ArrayList<>();
        List<String> lateralities = new ArrayList<>();
        List<String> positions = new ArrayList<>();
        List<String> grips = new ArrayList<>();

        work = extractGripsAndStances(work, grips, bodyPart, pt);
        work = extractAnglesAndVariations(work, angles, feminine, pt);
        work = extractLaterality(work, lateralities, feminine, pt);
        work = extractPositions(work, positions, feminine, pt);

        // 5. Translate any remaining descriptive words cleanly (zero English leaks)
        String residual = translateResidualTokens(work, pt ? RESIDUAL_PT : RESIDUAL_ES, head);

        // If no head was found, promote first residual phrase to head cleanly
        if (head.isBlank()) {
            if (!residual.isBlank()) {
                head = residual;
                residual = "";
            } else if (!angles.isEmpty()) {
                head = angles.remove(0);
            } else {
                head = pt ? "Exercício" : "Ejercicio";
            }
        }

        // Adjust Leg Curl / Leg Extension naturally in PT-BR
        if (pt && head.equals("flexão de pernas")) {
            if (positions.remove("deitada") || positions.remove("deitado")) {
                head = "mesa flexora";
                feminine = true;
            } else if (positions.remove("sentada") || positions.remove("sentado")) {
                head = "cadeira flexora";
                feminine = true;
            }
        }
        if (pt && head.equals("puxada") && angles.remove("lateral") && ("back".equals(bodyPart) || "lats".equals(targetMuscle))) {
            head = "puxada frontal";
        }

        // 6. Assemble in natural Romance-language order:
        // [Head] [Angles/Variations] [Laterality] [Positions] [Grips] [Residual] [Equipment] [(Attachments)]
        List<String> parts = new ArrayList<>();
        parts.add(head);
        parts.addAll(angles);
        parts.addAll(lateralities);
        parts.addAll(positions);
        parts.addAll(grips);
        if (!residual.isBlank()) {
            parts.add(residual);
        }
        if (!equipmentPhrase.isBlank()) {
            // Avoid redundant equipment phrase when head already names it
            String combinedSoFar = String.join(" ", parts).toLowerCase(Locale.ROOT);
            if (!isEquipmentRedundant(combinedSoFar, equipmentPhrase)) {
                parts.add(equipmentPhrase);
            }
        }

        String composed = deduplicateAndJoin(parts);
        composed = appendAttachments(composed, attachments);
        return formatNaturalTitleCase(composed);
    }

    private static String appendAttachments(String base, List<String> attachments) {
        if (attachments.isEmpty()) {
            return base;
        }
        String lowerBase = base.toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder(base);
        Set<String> seen = new LinkedHashSet<>();
        for (String att : attachments) {
            String attLower = att.toLowerCase(Locale.ROOT);
            if (seen.add(attLower) && !lowerBase.contains(attLower)) {
                sb.append(" (").append(formatNaturalTitleCase(att, false)).append(')');
            }
        }
        return sb.toString();
    }

    private static boolean isEquipmentRedundant(String lowerBase, String equipPhrase) {
        String eqLower = equipPhrase.toLowerCase(Locale.ROOT);
        if (lowerBase.contains(eqLower)) {
            return true;
        }
        if ((eqLower.contains("polia") || eqLower.contains("polea")) && (lowerBase.contains("polia") || lowerBase.contains("polea") || lowerBase.contains("pulley"))) {
            return true;
        }
        if ((eqLower.contains("máquina") || eqLower.contains("máquina articulada")) && lowerBase.contains("máquina")) {
            return true;
        }
        if (eqLower.contains("roda abdominal") && lowerBase.contains("roda")) {
            return true;
        }
        if (eqLower.contains("bola suíça") && lowerBase.contains("bola suíça")) {
            return true;
        }
        if (eqLower.contains("balón suizo") && lowerBase.contains("balón suizo")) {
            return true;
        }
        if (eqLower.contains("bosu") && lowerBase.contains("bosu")) {
            return true;
        }
        if ((eqLower.contains("aparelho") || eqLower.contains("sled")) && lowerBase.contains("leg press")) {
            return true;
        }
        if (eqLower.contains("prensa guiada") && lowerBase.contains("prensa")) {
            return true;
        }
        if (eqLower.contains("peso corporal") && (lowerBase.contains("barra fixa") || lowerBase.contains("flexão de braços") || lowerBase.contains("flexiones de brazos") || lowerBase.contains("dominada") || lowerBase.contains("prancha") || lowerBase.contains("plancha") || lowerBase.contains("burpee"))) {
            return true;
        }
        return false;
    }

    // -------------------------------------------------------------------------
    // 2. Equipment Extraction
    // -------------------------------------------------------------------------
    private record Extraction(String extracted, String remaining) {
    }

    private static Extraction extractEquipment(String text, boolean unilateral, boolean isGravitonLift, boolean isBallSurface, boolean pt) {
        // Special compound terms that shouldn't lose their word as equipment
        if (text.contains("sledge hammer")) {
            return new Extraction("", text);
        }

        List<String[]> rules = pt ? List.of(
                new String[]{"olympic barbell", "com barra olímpica"},
                new String[]{"ez barbell", "com barra W"},
                new String[]{"ez bar", "com barra W"},
                new String[]{"sz bar", "com barra W"},
                new String[]{"trap bar", "com barra hexagonal"},
                new String[]{"barbell", "com barra"},
                new String[]{"dumbbells", unilateral ? "com halter" : "com halteres"},
                new String[]{"dumbbell", unilateral ? "com halter" : "com halteres"},
                new String[]{"smith machine", "no Smith"},
                new String[]{"smith", "no Smith"},
                new String[]{"leverage machine", "na máquina"},
                new String[]{"lever", "na máquina"},
                new String[]{"sled machine", "na máquina"},
                new String[]{"sled", "na máquina"},
                new String[]{"cable", "na polia"},
                new String[]{"pulley", "na polia"},
                new String[]{"kettlebell", "com kettlebell"},
                new String[]{"resistance band", "com faixa elástica"},
                new String[]{"band", "com elástico"},
                new String[]{"medicine ball", "com bola medicinal"},
                new String[]{"wheel roller", "na roda abdominal"},
                new String[]{"ab wheel", "na roda abdominal"},
                new String[]{"foam roller", "no rolo"},
                new String[]{"roller", "no rolo"},
                new String[]{"body weight", "com peso corporal"},
                new String[]{"bodyweight", "com peso corporal"},
                new String[]{"weighted", "com peso"},
                new String[]{"self assisted", "assistida"},
                new String[]{"assisted", isGravitonLift ? "no Gráviton" : "assistido"},
                new String[]{"suspended", "em suspensão"},
                new String[]{"landmine", "no Landmine"}
        ) : List.of(
                new String[]{"olympic barbell", "con barra olímpica"},
                new String[]{"ez barbell", "con barra Z"},
                new String[]{"ez bar", "con barra Z"},
                new String[]{"sz bar", "con barra Z"},
                new String[]{"trap bar", "con barra hexagonal"},
                new String[]{"barbell", "con barra"},
                new String[]{"dumbbells", unilateral ? "con mancuerna" : "con mancuernas"},
                new String[]{"dumbbell", unilateral ? "con mancuerna" : "con mancuernas"},
                new String[]{"smith machine", "en multipower"},
                new String[]{"smith", "en multipower"},
                new String[]{"leverage machine", "en máquina"},
                new String[]{"lever", "en máquina"},
                new String[]{"sled machine", "en prensa guiada"},
                new String[]{"sled", "en prensa guiada"},
                new String[]{"cable", "en polea"},
                new String[]{"pulley", "en polea"},
                new String[]{"kettlebell", "con pesa rusa"},
                new String[]{"resistance band", "con banda de resistencia"},
                new String[]{"band", "con banda elástica"},
                new String[]{"medicine ball", "con balón medicinal"},
                new String[]{"wheel roller", "en rueda abdominal"},
                new String[]{"ab wheel", "en rueda abdominal"},
                new String[]{"foam roller", "con rodillo"},
                new String[]{"roller", "con rodillo"},
                new String[]{"body weight", "con peso corporal"},
                new String[]{"bodyweight", "con peso corporal"},
                new String[]{"weighted", "con lastre"},
                new String[]{"self assisted", "asistida"},
                new String[]{"assisted", isGravitonLift ? "en máquina asistida" : "asistido"},
                new String[]{"suspended", "en suspensión"},
                new String[]{"landmine", "en barra landmine"}
        );

        String remaining = text;
        List<String> found = new ArrayList<>();
        for (String[] rule : rules) {
            String token = rule[0];
            if (containsPhrase(remaining, token)) {
                remaining = removePhrase(remaining, token);
                if (found.isEmpty()) {
                    found.add(rule[1]);
                }
            }
        }
        // Only treat stability/bosu ball as primary equipment if no free-weight/cable was found
        if (found.isEmpty() && !isBallSurface) {
            String[][] ballRules = pt ? new String[][]{
                    {"stability ball", "na bola suíça"},
                    {"exercise ball", "na bola suíça"},
                    {"bosu ball", "no BOSU"}
            } : new String[][]{
                    {"stability ball", "en balón suizo"},
                    {"exercise ball", "en balón suizo"},
                    {"bosu ball", "en BOSU"}
            };
            for (String[] rule : ballRules) {
                if (containsPhrase(remaining, rule[0])) {
                    remaining = removePhrase(remaining, rule[0]);
                    found.add(rule[1]);
                    break;
                }
            }
        }
        return new Extraction(found.isEmpty() ? "" : found.get(0), remaining);
    }

    // -------------------------------------------------------------------------
    // 3. Core Movement Head Noun Extraction (Contextualized by bodyPart & target)
    // -------------------------------------------------------------------------
    private record HeadExtraction(String head, boolean feminine, String remaining) {
    }

    private record HeadRule(String pattern, String pt, String es, boolean ptFem, boolean esFem) {
    }

    private static final List<HeadRule> HEAD_RULES = List.of(
            // Multi-word idiomatic movements first (longest match wins)
            new HeadRule("world's greatest stretch", "alongamento completo de mobilidade", "estiramiento completo de movilidad", false, false),
            new HeadRule("worlds greatest stretch", "alongamento completo de mobilidade", "estiramiento completo de movilidad", false, false),
            new HeadRule("upward facing dog", "postura da cobra alta", "postura del perro mirando arriba", true, true),
            new HeadRule("skin the cat", "rotação completa na barra", "rotación completa en barra", true, true),
            new HeadRule("turkish get up", "levantamento turco", "levantamiento turco", false, false),
            new HeadRule("sledge hammer", "marretada funcional", "golpe con mazo", true, false),
            new HeadRule("bulgarian split squat", "agachamento búlgaro", "sentadilla búlgara", false, true),
            new HeadRule("romanian deadlift", "stiff (terra romeno)", "peso muerto rumano", false, false),
            new HeadRule("stiff leg deadlift", "stiff", "peso muerto piernas rígidas", false, false),
            new HeadRule("straight leg deadlift", "stiff", "peso muerto piernas rígidas", false, false),
            new HeadRule("sumo deadlift", "levantamento terra sumô", "peso muerto sumo", false, false),
            new HeadRule("deadlift", "levantamento terra", "peso muerto", false, false),
            new HeadRule("leg extension", "cadeira extensora", "extensión de cuádriceps", true, true),
            new HeadRule("hamstring curl", "flexão de posteriores", "curl femoral", true, false),
            new HeadRule("leg curl", "flexão de pernas", "curl femoral", true, false),
            new HeadRule("hip thrust", "elevação pélvica", "empuje de cadera", true, false),
            new HeadRule("glute bridge", "ponte de glúteo", "puente de glúteos", true, false),
            new HeadRule("glute kickback", "extensão de quadril coice", "patada de glúteo", true, true),
            new HeadRule("hip abduction", "abdução de quadril", "abducción de cadera", true, true),
            new HeadRule("hip adduction", "adução de quadril", "aducción de cadera", true, true),
            new HeadRule("step up split squat", "subida no banco (step-up)", "subida al cajón (step-up)", true, true),
            new HeadRule("step up lunge", "subida no banco com avanço", "subida al cajón con zancada", true, true),
            new HeadRule("step up", "subida no banco (step-up)", "subida al cajón", true, true),
            new HeadRule("step ups", "subida no banco (step-up)", "subida al cajón", true, true),
            new HeadRule("donkey calf raise", "panturrilha burrinho", "elevación de talones burro", true, true),
            new HeadRule("calf press", "panturrilha no leg press", "prensa de pantorrillas", true, true),
            new HeadRule("calf raise", "panturrilha", "elevación de talones", true, true),
            new HeadRule("leg wide press", "leg press pés afastados", "prensa de piernas pies abiertos", false, true),
            new HeadRule("leg press", "leg press", "prensa de piernas", false, true),
            new HeadRule("front squat", "agachamento frontal", "sentadilla frontal", false, true),
            new HeadRule("hack squat", "agachamento hack", "sentadilla hack", false, true),
            new HeadRule("goblet squat", "agachamento goblet", "sentadilla copa", false, true),
            new HeadRule("sissy squat", "agachamento sissy", "sentadilla sissy", false, true),
            new HeadRule("pistol squat", "agachamento pistola", "sentadilla pistola", false, true),
            new HeadRule("cossack squat", "agachamento cossaco", "sentadilla cosaca", false, true),
            new HeadRule("zercher squat", "agachamento Zercher", "sentadilla Zercher", false, true),
            new HeadRule("jefferson squat", "agachamento Jefferson", "sentadilla Jefferson", false, true),
            new HeadRule("frankenstein squat", "agachamento frontal braços estendidos", "sentadilla frontal brazos extendidos", false, true),
            new HeadRule("overhead squat", "agachamento overhead", "sentadilla sobre la cabeza", false, true),
            new HeadRule("split squat", "afundo", "sentadilla dividida", false, true),
            new HeadRule("box squat", "agachamento na caixa", "sentadilla en cajón", false, true),
            new HeadRule("full squat", "agachamento livre", "sentadilla profunda", false, true),
            new HeadRule("squats", "agachamento", "sentadilla", false, true),
            new HeadRule("squat", "agachamento", "sentadilla", false, true),
            new HeadRule("squad", "agachamento", "sentadilla", false, true),
            new HeadRule("lunge", "avanço", "zancada", false, true),

            // Pressing family (before generic "press")
            new HeadRule("guillotine bench press", "supino guilhotina", "press guillotina", false, false),
            new HeadRule("bench press", "supino", "press de banca", false, false),
            new HeadRule("chest press", "supino", "press de pecho", false, false),
            new HeadRule("floor press", "supino no solo", "press en el suelo", false, false),
            new HeadRule("svend press", "supino isométrico Svend", "press Svend", false, false),
            new HeadRule("tate press", "extensão de tríceps Tate", "press Tate", true, false),
            new HeadRule("jm press", "supino fechado JM", "press JM", false, false),
            new HeadRule("pallof press", "Pallof Press", "press Pallof", false, false),
            new HeadRule("arnold press", "desenvolvimento Arnold", "press Arnold", false, false),
            new HeadRule("military press", "desenvolvimento militar", "press militar", false, false),
            new HeadRule("bradford press", "desenvolvimento Bradford", "press Bradford", false, false),
            new HeadRule("cuban press", "desenvolvimento cubano", "press cubano", false, false),
            new HeadRule("shoulder press", "desenvolvimento", "press de hombros", false, false),
            new HeadRule("overhead press", "desenvolvimento", "press militar", false, false),
            new HeadRule("push press", "desenvolvimento com impulso", "press con impulso", false, false),
            new HeadRule("skull press", "tríceps testa", "press francés", false, false),
            new HeadRule("skull crusher", "tríceps testa", "press francés", false, false),
            new HeadRule("skullcrusher", "tríceps testa", "press francés", false, false),
            new HeadRule("press sit up", "abdominal com desenvolvimento", "abdominal con press", false, false),

            // Pulls, Rows, Flyes
            new HeadRule("rear delt fly", "crucifixo invertido", "pájaros posteriores", false, false),
            new HeadRule("rear delt raise", "elevação posterior de ombros", "elevación posterior de hombros", true, true),
            new HeadRule("reverse fly", "crucifixo invertido", "pájaros posteriores", false, false),
            new HeadRule("flyes", "crucifixo", "aperturas", false, true),
            new HeadRule("fly", "crucifixo", "aperturas", false, true),
            new HeadRule("crossovers", "crucifixo cruzado", "cruces", false, false),
            new HeadRule("crossover", "crucifixo cruzado", "cruce", false, false),
            new HeadRule("lat pulldown", "puxada frontal", "jalón al pecho", true, false),
            new HeadRule("lateral pulldown", "puxada frontal", "jalón frontal", true, false),
            new HeadRule("pulldown", "puxada", "jalón", true, false),
            new HeadRule("muscle up", "subida na barra (muscle-up)", "muscle-up en barra", true, false),
            new HeadRule("pull ups", "barra fixa pronada", "dominadas pronas", true, true),
            new HeadRule("pull up", "barra fixa pronada", "dominada prona", true, true),
            new HeadRule("chin ups", "barra fixa supinada", "dominadas supinas", true, true),
            new HeadRule("chin up", "barra fixa supinada", "dominada supina", true, true),
            new HeadRule("face pull", "face pull", "face pull", false, false),
            new HeadRule("pullover", "pullover", "pullover", false, false),
            new HeadRule("upright row", "remada alta", "remo al mentón", true, false),
            new HeadRule("pendlay row", "remada Pendlay", "remo Pendlay", true, false),
            new HeadRule("renegade row", "remada renegada", "remo renegado", true, false),
            new HeadRule("inverted row", "remada invertida", "remo invertido", true, false),
            new HeadRule("t bar row", "remada cavalinho", "remo en barra T", true, false),
            new HeadRule("bent over row", "remada curvada", "remo inclinado", true, false),
            new HeadRule("row", "remada", "remo", true, false),

            // Raises & Shrugs
            new HeadRule("lateral raise", "elevação lateral", "elevación lateral", true, true),
            new HeadRule("front raise", "elevação frontal", "elevación frontal", true, true),
            new HeadRule("leg raise", "elevação de pernas", "elevación de piernas", true, true),
            new HeadRule("knee raise", "elevação de joelhos", "elevación de rodillas", true, true),
            new HeadRule("raises", "elevação", "elevación", true, true),
            new HeadRule("raise", "elevação", "elevación", true, true),
            new HeadRule("shrug", "encolhimento de ombros", "encogimiento de hombros", false, false),

            // Arms: Curls & Triceps
            new HeadRule("concentration curl", "rosca concentrada", "curl concentrado", true, false),
            new HeadRule("preacher curl", "rosca Scott", "curl predicador", true, false),
            new HeadRule("peacher curl", "rosca Scott", "curl predicador", true, false),
            new HeadRule("hammer curl", "rosca martelo", "curl martillo", true, false),
            new HeadRule("zottman curl", "rosca Zottman", "curl Zottman", true, false),
            new HeadRule("spider curl", "rosca aranha", "curl araña", true, false),
            new HeadRule("drag curl", "rosca arrastada", "curl arrastre", true, false),
            new HeadRule("wrist curl", "rosca de punho", "curl de muñeca", true, false),
            new HeadRule("finger curls", "flexão de dedos", "flexión de dedos", true, true),
            new HeadRule("finger curl", "flexão de dedos", "flexión de dedos", true, true),
            new HeadRule("reverse curl", "rosca inversa", "curl inverso", true, false),
            new HeadRule("biceps curl", "rosca bíceps", "curl de bíceps", true, false),
            new HeadRule("bicep curl", "rosca bíceps", "curl de bíceps", true, false),
            new HeadRule("curls", "rosca", "curl", true, false),
            new HeadRule("curl", "rosca", "curl", true, false),
            new HeadRule("triceps pushdown", "tríceps pulley", "extensión de tríceps en polea", false, true),
            new HeadRule("tricep pushdown", "tríceps pulley", "extensión de tríceps en polea", false, true),
            new HeadRule("pushdown", "tríceps pulley", "extensión de tríceps en polea", false, true),
            new HeadRule("triceps extension", "extensão de tríceps", "extensión de tríceps", true, true),
            new HeadRule("tricep extension", "extensão de tríceps", "extensión de tríceps", true, true),
            new HeadRule("triceps kickback", "tríceps coice", "patada de tríceps", false, true),
            new HeadRule("tricep kickback", "tríceps coice", "patada de tríceps", false, true),
            new HeadRule("three bench dips", "tríceps banco (pés elevados)", "fondos entre bancos", false, false),
            new HeadRule("bench dips", "tríceps banco", "fondos en banco", false, false),
            new HeadRule("bench dip", "tríceps banco", "fondos en banco", false, false),
            new HeadRule("chest dip", "paralelas (peitoral)", "fondos en paralelas para pecho", true, false),
            new HeadRule("triceps dip", "paralelas (tríceps)", "fondos en paralelas para tríceps", true, false),
            new HeadRule("tricep dip", "paralelas (tríceps)", "fondos en paralelas para tríceps", true, false),
            new HeadRule("dips", "paralelas", "fondos en paralelas", true, false),
            new HeadRule("dip", "paralelas", "fondos en paralelas", true, false),

            // Push-ups, Core, Lumbar
            new HeadRule("push ups", "flexão de braços", "flexiones de brazos", true, true),
            new HeadRule("push up", "flexão de braços", "flexiones de brazos", true, true),
            new HeadRule("sit ups", "abdominal completo", "abdominal completo", false, false),
            new HeadRule("sit up", "abdominal completo", "abdominal completo", false, false),
            new HeadRule("v up", "abdominal canivete", "abdominal en V", false, false),
            new HeadRule("otis up", "abdominal com elevação de carga", "abdominal con elevación de carga", false, false),
            new HeadRule("crunches", "abdominal", "abdominal", false, false),
            new HeadRule("crunch", "abdominal", "abdominal", false, false),
            new HeadRule("side plank", "prancha lateral", "plancha lateral", true, true),
            new HeadRule("plank", "prancha", "plancha", true, true),
            new HeadRule("russian twist", "rotação russa", "giro ruso", true, false),
            new HeadRule("dead bug", "estabilização de core (dead bug)", "estabilidad de core (dead bug)", true, true),
            new HeadRule("rollerout", "extensão abdominal na roda", "extensión con rueda abdominal", true, true),
            new HeadRule("rollout", "extensão abdominal", "extensión abdominal", true, true),
            new HeadRule("hyperextension", "hiperextensão lombar", "hiperextensión lumbar", true, true),
            new HeadRule("back extension", "extensão lombar", "extensión lumbar", true, true),
            new HeadRule("good morning", "bom dia", "buenos días", false, false),
            new HeadRule("flutter kicks", "tesoura vertical abdominal", "tijeras verticales", true, true),
            new HeadRule("scissor kicks", "tesoura horizontal abdominal", "tijeras horizontales", true, true),
            new HeadRule("windshield wipers", "limpador de para-brisa abdominal", "limpiaparabrisas abdominal", false, false),
            new HeadRule("jackknife", "abdominal canivete", "abdominal navaja", false, false),
            new HeadRule("cocoons", "abdominal casulo", "abdominal capullo", false, false),

            // Olympic, Conditioning, Mobility, Misc
            new HeadRule("clean and jerk", "arremesso olímpico", "envión olímpico", false, false),
            new HeadRule("clean and press", "arremesso com desenvolvimento", "cargada y press", false, false),
            new HeadRule("thruster", "agachamento com desenvolvimento", "sentadilla con press", false, true),
            new HeadRule("mountain climber", "escalador", "escalador", false, false),
            new HeadRule("jumping jack", "polichinelo", "saltos de tijera", false, false),
            new HeadRule("jump rope", "pular corda", "salto a la cuerda", false, false),
            new HeadRule("box jump", "salto na caixa", "salto al cajón", false, false),
            new HeadRule("high knees", "corrida com joelhos altos", "carrera con rodillas altas", true, true),
            new HeadRule("farmers walk", "caminhada do fazendeiro", "paseo del granjero", true, false),
            new HeadRule("farmer walk", "caminhada do fazendeiro", "paseo del granjero", true, false),
            new HeadRule("bear crawl", "caminhada do urso", "caminata del oso", true, true),
            new HeadRule("crab walk", "caminhada do caranguejo", "caminata del cangrejo", true, true),
            new HeadRule("battling ropes", "corda naval", "cuerda de batalla", true, true),
            new HeadRule("wind sprints", "tiros de velocidade", "sprints de velocidad", false, false),
            new HeadRule("pelvic tilt", "inclinação pélvica", "inclinación pélvica", true, true),
            new HeadRule("side bend", "inclinação lateral de tronco", "inclinación lateral de tronco", true, true),
            new HeadRule("chest squeeze", "contração de peitoral", "contracción de pecho", true, true),
            new HeadRule("squeeze", "contração", "contracción", true, true),
            new HeadRule("stretch", "alongamento", "estiramiento", false, false),
            new HeadRule("abduction", "abdução", "abducción", true, true),
            new HeadRule("adduction", "adução", "aducción", true, true),
            new HeadRule("clean", "arremesso", "cargada", false, true),
            new HeadRule("snatch", "arranco", "arrancada", false, true),
            new HeadRule("jerk", "impulso", "envión", false, false),
            new HeadRule("swing", "balanço", "balanceo", false, false),
            new HeadRule("burpee", "burpee", "burpee", false, false),
            new HeadRule("bridge", "ponte", "puente", true, false),
            new HeadRule("thrusts", "elevação pélvica", "empuje de cadera", true, false),
            new HeadRule("thrust", "elevação pélvica", "empuje de cadera", true, false),
            new HeadRule("twists", "rotação de tronco", "rotación de tronco", true, true),
            new HeadRule("twist", "rotação de tronco", "rotación de tronco", true, true),
            new HeadRule("rotation", "rotação", "rotación", true, true),
            new HeadRule("jumps", "salto", "salto", false, false),
            new HeadRule("jump", "salto", "salto", false, false),
            new HeadRule("sprints", "tiro de corrida", "sprint", false, false),
            new HeadRule("sprint", "tiro de corrida", "sprint", false, false),
            new HeadRule("runners", "corrida", "carrera", true, true),
            new HeadRule("run", "corrida", "carrera", true, true),
            new HeadRule("walking", "caminhada", "caminata", true, true),
            new HeadRule("walk", "caminhada", "caminata", true, true),
            new HeadRule("carry", "caminhada com carga", "acarreo", true, false),
            new HeadRule("slam", "arremesso ao solo", "lanzamiento al suelo", false, false),
            new HeadRule("throw", "arremesso", "lanzamiento", false, false)
    );

    private static HeadExtraction extractHeadMovement(String text, String bodyPart, String targetMuscle, boolean pt) {
        // Contextual "press" / "presses" handled cleanly by bodyPart/targetMuscle (NEVER "pressão"!)
        for (HeadRule rule : HEAD_RULES) {
            if (containsPhrase(text, rule.pattern())) {
                String rem = removePhrase(text, rule.pattern());
                return new HeadExtraction(
                        pt ? rule.pt() : rule.es(),
                        pt ? rule.ptFem() : rule.esFem(),
                        rem
                );
            }
        }

        // Contextual single-word heads
        if (containsPhrase(text, "presses") || containsPhrase(text, "press")) {
            String rem = removePhrase(removePhrase(text, "presses"), "press");
            if ("chest".equals(bodyPart) || "pectorals".equals(targetMuscle)) {
                return new HeadExtraction(pt ? "supino" : "press de pecho", false, rem);
            }
            if ("shoulders".equals(bodyPart) || "delts".equals(targetMuscle)) {
                return new HeadExtraction(pt ? "desenvolvimento" : "press de hombros", false, rem);
            }
            if ("upper legs".equals(bodyPart) || "quads".equals(targetMuscle) || "glutes".equals(targetMuscle)) {
                return new HeadExtraction(pt ? "leg press" : "prensa de piernas", !pt, rem);
            }
            if ("lower legs".equals(bodyPart) || "calves".equals(targetMuscle)) {
                return new HeadExtraction(pt ? "panturrilha no leg press" : "prensa de pantorrillas", true, rem);
            }
            if ("upper arms".equals(bodyPart) || "triceps".equals(targetMuscle)) {
                return new HeadExtraction(pt ? "supino para tríceps" : "press de tríceps", false, rem);
            }
            if ("waist".equals(bodyPart) || "abs".equals(targetMuscle)) {
                return new HeadExtraction(pt ? "abdominal com desenvolvimento" : "abdominal con press", false, rem);
            }
            return new HeadExtraction(pt ? "desenvolvimento" : "press", false, rem);
        }

        if (containsPhrase(text, "kickbacks") || containsPhrase(text, "kickback")) {
            String rem = removePhrase(removePhrase(text, "kickbacks"), "kickback");
            if ("upper arms".equals(bodyPart) || "triceps".equals(targetMuscle)) {
                return new HeadExtraction(pt ? "tríceps coice" : "patada de tríceps", !pt, rem);
            }
            return new HeadExtraction(pt ? "extensão de quadril coice" : "patada de glúteo", true, rem);
        }

        if (containsPhrase(text, "extension")) {
            String rem = removePhrase(text, "extension");
            if ("triceps".equals(targetMuscle) || "upper arms".equals(bodyPart)) {
                return new HeadExtraction(pt ? "extensão de tríceps" : "extensión de tríceps", true, rem);
            }
            if ("quads".equals(targetMuscle)) {
                return new HeadExtraction(pt ? "extensão de pernas" : "extensión de piernas", true, rem);
            }
            if ("back".equals(bodyPart) || "spine".equals(targetMuscle)) {
                return new HeadExtraction(pt ? "extensão lombar" : "extensión lumbar", true, rem);
            }
            if ("neck".equals(bodyPart)) {
                return new HeadExtraction(pt ? "extensão cervical" : "extensión cervical", true, rem);
            }
            if ("lower arms".equals(bodyPart) || "forearms".equals(targetMuscle)) {
                return new HeadExtraction(pt ? "extensão de punho" : "extensión de muñeca", true, rem);
            }
            return new HeadExtraction(pt ? "extensão" : "extensión", true, rem);
        }

        if (containsPhrase(text, "flexion")) {
            String rem = removePhrase(text, "flexion");
            if ("neck".equals(bodyPart)) {
                return new HeadExtraction(pt ? "flexão cervical" : "flexión cervical", true, rem);
            }
            if ("lower arms".equals(bodyPart) || "forearms".equals(targetMuscle)) {
                return new HeadExtraction(pt ? "flexão de punho" : "flexión de muñeca", true, rem);
            }
            return new HeadExtraction(pt ? "flexão" : "flexión", true, rem);
        }

        if (containsPhrase(text, "pull")) {
            return new HeadExtraction(pt ? "puxada" : "tirón", pt, removePhrase(text, "pull"));
        }
        if (containsPhrase(text, "push")) {
            return new HeadExtraction(pt ? "empurrão" : "empuje", false, removePhrase(text, "push"));
        }
        if (containsPhrase(text, "lift") || containsPhrase(text, "lifting")) {
            String rem = removePhrase(removePhrase(text, "lifting"), "lift");
            return new HeadExtraction(pt ? "elevação" : "elevación", true, rem);
        }
        if (containsPhrase(text, "bends") || containsPhrase(text, "bend")) {
            String rem = removePhrase(removePhrase(text, "bends"), "bend");
            return new HeadExtraction(pt ? "inclinação" : "inclinación", true, rem);
        }
        if (containsPhrase(text, "kicks") || containsPhrase(text, "kick")) {
            String rem = removePhrase(removePhrase(text, "kicks"), "kick");
            return new HeadExtraction(pt ? "chute" : "patada", !pt, rem);
        }

        return new HeadExtraction("", false, text);
    }

    // -------------------------------------------------------------------------
    // 4. Modifiers: Angles, Laterality, Positions, Grips
    // -------------------------------------------------------------------------
    private static String extractAnglesAndVariations(String text, List<String> out, boolean fem, boolean pt) {
        String[][] rules = pt ? new String[][]{
                {"behind the neck", "atrás da nuca"},
                {"behind neck", "atrás da nuca"},
                {"behind back", "atrás das costas"},
                {"overhead", "acima da cabeça"},
                {"incline", fem ? "inclinada" : "inclinado"},
                {"decline", fem ? "declinada" : "declinado"},
                {"flat", fem ? "reta" : "reto"},
                {"inverted", fem ? "invertida" : "invertido"},
                {"reversed", fem ? "invertida" : "invertido"},
                {"reverse", fem ? "invertida" : "invertido"},
                {"revers", fem ? "invertida" : "invertido"},
                {"inverse", fem ? "inversa" : "inverso"},
                {"front", "frontal"},
                {"rear", "posterior"},
                {"lateral", "lateral"},
                {"side", "lateral"},
                {"diagonal", "diagonal"},
                {"cross body", fem ? "cruzada" : "cruzado"},
                {"across", fem ? "cruzada" : "cruzado"},
                {"cross", fem ? "cruzada" : "cruzado"},
                {"straight arm", "braços estendidos"},
                {"straight leg", "pernas estendidas"},
                {"stiff leg", "pernas estendidas"},
                {"straight", fem ? "reta" : "reto"},
                {"high", fem ? "alta" : "alto"},
                {"low", fem ? "baixa" : "baixo"},
                {"deep", fem ? "profunda" : "profundo"},
                {"plyo", fem ? "pliométrica" : "pliométrico"},
                {"isometric", fem ? "isométrica" : "isométrico"},
                {"negative", fem ? "negativa" : "negativo"},
                {"twisting", "com rotação"},
                {"twisted", "com rotação"},
                {"sumo", "sumô"},
                {"goblet", "goblet"},
                {"bulgarian", fem ? "búlgara" : "búlgaro"},
                {"romanian", fem ? "romena" : "romeno"},
                {"archer", "arqueiro"},
                {"diamond", "diamante"},
                {"hindu", "hindu"},
                {"korean", fem ? "coreana" : "coreano"},
                {"arnold", "Arnold"},
                {"military", "militar"},
                {"scott", "Scott"},
                {"preacher", "Scott"},
                {"peacher", "Scott"},
                {"concentration", fem ? "concentrada" : "concentrado"},
                {"spider", "aranha"},
                {"45 degrees", "45°"},
                {"45°", "45°"}
        } : new String[][]{
                {"behind the neck", "tras nuca"},
                {"behind neck", "tras nuca"},
                {"behind back", "detrás de la espalda"},
                {"overhead", "sobre la cabeza"},
                {"incline", fem ? "inclinada" : "inclinado"},
                {"decline", fem ? "declinada" : "declinado"},
                {"flat", fem ? "plana" : "plano"},
                {"inverted", fem ? "invertida" : "invertido"},
                {"reversed", fem ? "invertida" : "invertido"},
                {"reverse", fem ? "invertida" : "invertido"},
                {"revers", fem ? "invertida" : "invertido"},
                {"inverse", fem ? "inversa" : "inverso"},
                {"front", "frontal"},
                {"rear", "posterior"},
                {"lateral", "lateral"},
                {"side", "lateral"},
                {"diagonal", "diagonal"},
                {"cross body", fem ? "cruzada" : "cruzado"},
                {"across", fem ? "cruzada" : "cruzado"},
                {"cross", fem ? "cruzada" : "cruzado"},
                {"straight arm", "brazos extendidos"},
                {"straight leg", "piernas rectas"},
                {"stiff leg", "piernas rígidas"},
                {"straight", fem ? "recta" : "recto"},
                {"high", fem ? "alta" : "alto"},
                {"low", fem ? "baja" : "bajo"},
                {"deep", fem ? "profunda" : "profundo"},
                {"plyo", fem ? "pliométrica" : "pliométrico"},
                {"isometric", fem ? "isométrica" : "isométrico"},
                {"negative", fem ? "negativa" : "negativo"},
                {"twisting", "con giro"},
                {"twisted", "con giro"},
                {"sumo", "sumo"},
                {"goblet", "copa"},
                {"bulgarian", fem ? "búlgara" : "búlgaro"},
                {"romanian", fem ? "rumana" : "rumano"},
                {"archer", "arquero"},
                {"diamond", "diamante"},
                {"hindu", "hindú"},
                {"korean", fem ? "coreana" : "coreano"},
                {"arnold", "Arnold"},
                {"military", "militar"},
                {"scott", "predicador"},
                {"preacher", "predicador"},
                {"peacher", "predicador"},
                {"concentration", fem ? "concentrada" : "concentrado"},
                {"spider", "araña"},
                {"45 degrees", "45°"},
                {"45°", "45°"}
        };

        String rem = text;
        for (String[] rule : rules) {
            if (containsPhrase(rem, rule[0])) {
                rem = removePhrase(rem, rule[0]);
                addUnique(out, rule[1]);
            }
        }
        return rem;
    }

    private static String extractLaterality(String text, List<String> out, boolean fem, boolean pt) {
        String[][] rules = pt ? new String[][]{
                {"alternating", fem ? "alternada" : "alternado"},
                {"alternate", fem ? "alternada" : "alternado"},
                {"single arm", "unilateral"},
                {"one arm", "unilateral"},
                {"single hand", "unilateral"},
                {"one hand", "unilateral"},
                {"single leg", "unilateral"},
                {"one leg", "unilateral"},
                {"one legged", "unilateral"},
                {"unilateral", "unilateral"},
                {"contralateral", "contralateral"},
                {"two arm", "bilateral"},
                {"two leg", "bilateral"},
                {"double", fem ? "dupla" : "duplo"},
                {"single", "unilateral"},
                {"one", "unilateral"}
        } : new String[][]{
                {"alternating", fem ? "alterna" : "alterno"},
                {"alternate", fem ? "alterna" : "alterno"},
                {"single arm", "unilateral"},
                {"one arm", "unilateral"},
                {"single hand", "unilateral"},
                {"one hand", "unilateral"},
                {"single leg", "unilateral"},
                {"one leg", "unilateral"},
                {"one legged", "unilateral"},
                {"unilateral", "unilateral"},
                {"contralateral", "contralateral"},
                {"two arm", "bilateral"},
                {"two leg", "bilateral"},
                {"double", "doble"},
                {"single", "unilateral"},
                {"one", "unilateral"}
        };

        String rem = text;
        for (String[] rule : rules) {
            if (containsPhrase(rem, rule[0])) {
                rem = removePhrase(rem, rule[0]);
                addUnique(out, rule[1]);
            }
        }
        return rem;
    }

    private static String extractPositions(String text, List<String> out, boolean fem, boolean pt) {
        String[][] rules = pt ? new String[][]{
                {"standing up straight", "em pé"},
                {"standing", "em pé"},
                {"seated", fem ? "sentada" : "sentado"},
                {"sitted", fem ? "sentada" : "sentado"},
                {"lying", fem ? "deitada" : "deitado"},
                {"reclining", fem ? "reclinada" : "reclinado"},
                {"kneeling", fem ? "ajoelhada" : "ajoelhado"},
                {"on knees", fem ? "ajoelhada" : "ajoelhado"},
                {"bent over", fem ? "curvada" : "curvado"},
                {"chest supported", "com apoio no peito"},
                {"prone", "deitado (peito apoiado)"},
                {"supine", "deitado"},
                {"on stability ball", "na bola suíça"},
                {"on exercise ball", "na bola suíça"},
                {"over exercise ball", "na bola suíça"},
                {"on bosu ball", "no BOSU"},
                {"hanging", fem ? "suspensa" : "suspenso"},
                {"hang", fem ? "suspensa" : "suspenso"},
                {"on floor", "no solo"},
                {"floor", "no solo"},
                {"ground", "no solo"},
                {"between benches", "entre bancos"},
                {"on bench", "no banco"},
                {"against wall", "na parede"},
                {"all fours", "em quatro apoios"},
                {"hands and knees", "em quatro apoios"},
                {"on box", "na caixa"},
                {"on chair", "na cadeira"}
        } : new String[][]{
                {"standing up straight", "de pie"},
                {"standing", "de pie"},
                {"seated", fem ? "sentada" : "sentado"},
                {"sitted", fem ? "sentada" : "sentado"},
                {"lying", fem ? "tumbada" : "tumbado"},
                {"reclining", fem ? "reclinada" : "reclinado"},
                {"kneeling", "de rodillas"},
                {"on knees", "de rodillas"},
                {"bent over", fem ? "inclinada" : "inclinado"},
                {"chest supported", "con apoyo de pecho"},
                {"prone", "boca abajo"},
                {"supine", "boca arriba"},
                {"hanging", fem ? "colgada" : "colgado"},
                {"hang", fem ? "colgada" : "colgado"},
                {"on floor", "en el suelo"},
                {"floor", "en el suelo"},
                {"ground", "en el suelo"},
                {"between benches", "entre bancos"},
                {"on bench", "en banco"},
                {"against wall", "en la pared"},
                {"all fours", "en cuatro apoyos"},
                {"hands and knees", "en cuatro apoyos"},
                {"on box", "en cajón"},
                {"on chair", "en silla"}
        };

        String rem = text;
        for (String[] rule : rules) {
            if (containsPhrase(rem, rule[0])) {
                rem = removePhrase(rem, rule[0]);
                addUnique(out, rule[1]);
            }
        }
        return rem;
    }

    private static String extractGripsAndStances(String text, List<String> out, String bodyPart, boolean pt) {
        boolean legs = "upper legs".equals(bodyPart) || "lower legs".equals(bodyPart);
        String[][] rules = pt ? new String[][]{
                {"hammer", "pegada martelo"},
                {"shoulder grip", "pegada na largura dos ombros"},
                {"shoulder width grip", "pegada na largura dos ombros"},
                {"clean grip", "pegada clean"},
                {"close grip", "pegada fechada"},
                {"wide grip", "pegada aberta"},
                {"narrow grip", "pegada estreita"},
                {"reverse grip", "pegada invertida"},
                {"underhand grip", "pegada supinada"},
                {"underhand", "pegada supinada"},
                {"supinated", "pegada supinada"},
                {"overhand grip", "pegada pronada"},
                {"overhand", "pegada pronada"},
                {"pronated", "pegada pronada"},
                {"neutral grip", "pegada neutra"},
                {"parallel grip", "pegada neutra"},
                {"mixed grip", "pegada mista"},
                {"palms up", "pegada supinada"},
                {"palms down", "pegada pronada"},
                {"palms in", "pegada neutra"},
                {"wide stance", "base aberta"},
                {"narrow stance", "base estreita"},
                {"close stance", "base fechada"},
                {"wide", legs ? "base aberta" : "pegada aberta"},
                {"close", legs ? "base fechada" : "pegada fechada"},
                {"narrow", legs ? "base estreita" : "pegada estreita"}
        } : new String[][]{
                {"hammer", "agarre martillo"},
                {"shoulder grip", "agarre ancho de hombros"},
                {"shoulder width grip", "agarre ancho de hombros"},
                {"clean grip", "agarre clean"},
                {"close grip", "agarre cerrado"},
                {"wide grip", "agarre abierto"},
                {"narrow grip", "agarre estrecho"},
                {"reverse grip", "agarre invertido"},
                {"underhand grip", "agarre supino"},
                {"underhand", "agarre supino"},
                {"supinated", "agarre supino"},
                {"overhand grip", "agarre prono"},
                {"overhand", "agarre prono"},
                {"pronated", "agarre prono"},
                {"neutral grip", "agarre neutro"},
                {"parallel grip", "agarre neutro"},
                {"mixed grip", "agarre mixto"},
                {"palms up", "palmas arriba"},
                {"palms down", "palmas abajo"},
                {"palms in", "agarre neutro"},
                {"wide stance", "piernas abiertas"},
                {"narrow stance", "piernas juntas"},
                {"close stance", "piernas cerradas"},
                {"wide", legs ? "piernas abiertas" : "agarre abierto"},
                {"close", legs ? "piernas cerradas" : "agarre cerrado"},
                {"narrow", legs ? "piernas juntas" : "agarre estrecho"}
        };

        String rem = text;
        for (String[] rule : rules) {
            if (containsPhrase(rem, rule[0])) {
                rem = removePhrase(rem, rule[0]);
                addUnique(out, rule[1]);
            }
        }
        return rem;
    }

    private static String translateParen(String inner, boolean pt) {
        Map<String, String> exactMap = pt ? PAREN_PT : PAREN_ES;
        String exact = exactMap.get(inner);
        if (exact != null) {
            return exact;
        }
        String cleaned = inner.replace("-", " ").replaceAll("\\s+", " ").trim();
        exact = exactMap.get(cleaned);
        if (exact != null) {
            return exact;
        }
        return translateResidualTokens(cleaned, pt ? RESIDUAL_PT : RESIDUAL_ES, "");
    }

    private static String translateResidualTokens(String raw, Map<String, String> vocab, String existingHead) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String text = raw.trim().replaceAll("\\s+", " ");
        String lowerHead = existingHead == null ? "" : existingHead.toLowerCase(Locale.ROOT);

        // Drop standalone filler words that are meaningless once equipment/head is extracted
        String[] tokens = text.split(" ");
        List<String> out = new ArrayList<>();
        int i = 0;
        while (i < tokens.length) {
            // Try 3-word and 2-word lookups first
            String matched = null;
            int advance = 1;
            if (i + 2 < tokens.length) {
                String tri = tokens[i] + " " + tokens[i + 1] + " " + tokens[i + 2];
                if (vocab.containsKey(tri)) {
                    matched = vocab.get(tri);
                    advance = 3;
                }
            }
            if (matched == null && i + 1 < tokens.length) {
                String bi = tokens[i] + " " + tokens[i + 1];
                if (vocab.containsKey(bi)) {
                    matched = vocab.get(bi);
                    advance = 2;
                }
            }
            if (matched == null) {
                String tok = tokens[i];
                if (vocab.containsKey(tok)) {
                    matched = vocab.get(tok);
                } else {
                    // Strip trailing 's' singular fallback
                    if (tok.endsWith("s") && tok.length() > 3 && vocab.containsKey(tok.substring(0, tok.length() - 1))) {
                        matched = vocab.get(tok.substring(0, tok.length() - 1));
                    } else if (tok.matches("\\d+°?")) {
                        matched = tok;
                    } else {
                        matched = "";
                    }
                }
            }
            if (matched != null && !matched.isBlank()) {
                String mLower = matched.toLowerCase(Locale.ROOT);
                if (!lowerHead.contains(mLower)) {
                    out.add(matched);
                }
            }
            i += advance;
        }
        // Remove dangling trailing prepositions
        while (!out.isEmpty() && LOWERCASE_PREPOSITIONS.contains(out.get(out.size() - 1).toLowerCase(Locale.ROOT))) {
            out.remove(out.size() - 1);
        }
        while (!out.isEmpty() && LOWERCASE_PREPOSITIONS.contains(out.get(0).toLowerCase(Locale.ROOT)) && !out.get(0).equals("com") && !out.get(0).equals("con") && !out.get(0).equals("no") && !out.get(0).equals("na") && !out.get(0).equals("en") && !out.get(0).equals("em") && !out.get(0).equals("para")) {
            out.remove(0);
        }
        return String.join(" ", out);
    }

    private static String deduplicateAndJoin(List<String> rawParts) {
        List<String> kept = new ArrayList<>();
        StringBuilder running = new StringBuilder();
        for (String part : rawParts) {
            if (part == null || part.isBlank()) {
                continue;
            }
            String p = part.trim().replaceAll("\\s+", " ");
            String pLower = p.toLowerCase(Locale.ROOT);
            String runningLower = running.toString().toLowerCase(Locale.ROOT);

            // Skip exact phrase already present in composed name
            if (containsPhrase(runningLower, pLower)) {
                continue;
            }
            kept.add(p);
            if (!running.isEmpty()) {
                running.append(' ');
            }
            running.append(p);
        }

        // Also collapse immediately repeated single words and awkward double prepositions
        String joined = String.join(" ", kept).replaceAll("\\s+", " ").trim();
        joined = sanitizePrepositions(joined);
        String[] words = joined.split(" ");
        List<String> cleanWords = new ArrayList<>(words.length);
        for (String w : words) {
            if (!cleanWords.isEmpty() && cleanWords.get(cleanWords.size() - 1).equalsIgnoreCase(w)) {
                continue;
            }
            cleanWords.add(w);
        }
        return String.join(" ", cleanWords);
    }

    private static String sanitizePrepositions(String input) {
        String s = input;
        String prev;
        do {
            prev = s;
            // Portuguese double-preposition cleanup
            s = s.replaceAll("(?i)\\bno na\\b", "na");
            s = s.replaceAll("(?i)\\bna no\\b", "no");
            s = s.replaceAll("(?i)\\bno nos\\b", "nos");
            s = s.replaceAll("(?i)\\bna nas\\b", "nas");
            s = s.replaceAll("(?i)\\bem no\\b", "no");
            s = s.replaceAll("(?i)\\bem na\\b", "na");
            s = s.replaceAll("(?i)\\bem nos\\b", "nos");
            s = s.replaceAll("(?i)\\bem nas\\b", "nas");
            s = s.replaceAll("(?i)\\bcom para\\b", "para");
            s = s.replaceAll("(?i)\\bcom no\\b", "no");
            // Portuguese gender & idiomatic syntax polish
            s = s.replaceAll("(?i)\\bno esteira\\b", "na esteira");
            s = s.replaceAll("(?i)\\bno barras paralelas\\b", "nas barras paralelas");
            s = s.replaceAll("(?i)\\bna banco\\b", "no banco");
            s = s.replaceAll("(?i)\\bna barra com barra\\b", "com barra");
            s = s.replaceAll("(?i)\\bflexionado joelhos\\b", "com joelhos flexionados");
            s = s.replaceAll("(?i)\\bflexionado joelho\\b", "com joelho flexionado");
            s = s.replaceAll("(?i)\\bflexionado braços\\b", "com braços flexionados");
            s = s.replaceAll("(?i)\\bflexionado braço\\b", "com braços flexionados");
            s = s.replaceAll("(?i)\\bombro externo\\b", "externa de ombro");
            s = s.replaceAll("(?i)\\bduplo pegador\\b", "com pegador duplo");
            s = s.replaceAll("(?i)\\bfixo costas\\b", "com tronco fixo");
            s = s.replaceAll("(?i)\\breto costas\\b", "com coluna neutra");
            s = s.replaceAll("(?i)\\bcom na\\b", "na");
            s = s.replaceAll("(?i)\\bcom em\\b", "em");
            s = s.replaceAll("(?i)\\bde no\\b", "no");
            s = s.replaceAll("(?i)\\bde na\\b", "na");
            s = s.replaceAll("(?i)\\bde com\\b", "com");
            s = s.replaceAll("(?i)\\bpara no\\b", "no");
            s = s.replaceAll("(?i)\\bpara na\\b", "na");
            s = s.replaceAll("(?i)\\bcom com\\b", "com");
            s = s.replaceAll("(?i)\\bno no\\b", "no");
            s = s.replaceAll("(?i)\\bna na\\b", "na");
            s = s.replaceAll("(?i)\\bde de\\b", "de");
            s = s.replaceAll("(?i)\\bem em\\b", "em");
            // Spanish double-preposition cleanup
            s = s.replaceAll("(?i)\\bcon para\\b", "para");
            s = s.replaceAll("(?i)\\bcon en\\b", "en");
            s = s.replaceAll("(?i)\\bcon con\\b", "con");
            s = s.replaceAll("(?i)\\bde en\\b", "en");
            s = s.replaceAll("(?i)\\bde con\\b", "con");
            s = s.replaceAll("(?i)\\ben en\\b", "en");
            s = s.replaceAll("(?i)\\bpara en\\b", "en");
            // Fix any inverted modifier orderings if ever composed dynamically
            s = s.replaceAll("(?i)\\binvertida pegada\\b", "pegada invertida");
            s = s.replaceAll("(?i)\\binvertido pegada\\b", "pegada invertida");
            s = s.replaceAll("(?i)\\bombro pegada\\b", "pegada na largura dos ombros");
            s = s.replaceAll("(?i)\\bunilateral mão\\b", "unilateral");
            s = s.replaceAll("\\s+", " ").trim();
        } while (!s.equals(prev));
        return s;
    }

    private static String formatNaturalTitleCase(String text) {
        return formatNaturalTitleCase(text, true);
    }

    private static String formatNaturalTitleCase(String text, boolean capitalizeFirstWordAlways) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String[] words = text.trim().replaceAll("\\s+", " ").split(" ");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            String w = words[i];
            sb.append(formatToken(w, capitalizeFirstWordAlways && i == 0));
        }
        return sb.toString()
                .replace("( ", "(")
                .replace(" )", ")")
                .trim();
    }

    private static String formatToken(String token, boolean isFirst) {
        if (token.isEmpty()) {
            return token;
        }
        if (token.startsWith("(") && token.length() > 1) {
            return "(" + formatToken(token.substring(1), false);
        }
        if (token.endsWith(")") && token.length() > 1) {
            return formatToken(token.substring(0, token.length() - 1), isFirst) + ")";
        }
        if (token.contains("-")) {
            String[] segs = token.split("-", -1);
            StringBuilder joined = new StringBuilder();
            for (int i = 0; i < segs.length; i++) {
                if (i > 0) {
                    joined.append('-');
                }
                joined.append(formatToken(segs[i], isFirst && i == 0));
            }
            return joined.toString();
        }
        String upper = token.toUpperCase(Locale.ROOT);
        if (UPPERCASE_TOKENS.contains(upper)) {
            return upper;
        }
        String lower = token.toLowerCase(Locale.ROOT);
        if (!isFirst && LOWERCASE_PREPOSITIONS.contains(lower)) {
            return lower;
        }
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    private static boolean containsPhrase(String text, String phrase) {
        if (text.isEmpty() || phrase.isEmpty()) {
            return false;
        }
        Pattern p = Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(phrase) + "(?![\\p{L}\\p{N}])",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        return p.matcher(text).find();
    }

    private static String removePhrase(String text, String phrase) {
        Pattern p = Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(phrase) + "(?![\\p{L}\\p{N}])",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        return p.matcher(text).replaceAll(" ").replaceAll("\\s+", " ").trim();
    }

    private static boolean containsAnyWord(String text, String... phrases) {
        for (String p : phrases) {
            if (containsPhrase(text, p)) {
                return true;
            }
        }
        return false;
    }

    private static void addUnique(List<String> list, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        for (String existing : list) {
            if (existing.equalsIgnoreCase(value)) {
                return;
            }
        }
        list.add(value);
    }

    private static String normalizeKey(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace("в°", "°").replace("Â°", "°").trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private static String normalizeMeta(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
    }

    // -------------------------------------------------------------------------
    // Curated Exact-Match Dictionary (~150+ Top Gym Staples in PT-BR & ES)
    // -------------------------------------------------------------------------
    private static Map<String, String> buildExactNamesPt() {
        Map<String, String> m = new LinkedHashMap<>();
        // User-reported specific cases & hybrid exercises
        m.put("alternate lateral pulldown", "Puxada Frontal Alternada");
        m.put("dumbbell decline hammer press", "Supino Declinado Pegada Martelo com Halteres");
        m.put("cable standing row (v-bar)", "Remada em Pé na Polia (Barra V)");
        m.put("dumbbell biceps curl squat", "Agachamento com Rosca Bíceps com Halteres");
        m.put("dumbbell lunge with bicep curl", "Avanço com Rosca Bíceps com Halteres");
        m.put("dumbbell bicep curl lunge with bowling motion", "Avanço com Rosca Bíceps e Rotação com Halteres");
        m.put("dumbbell forward lunge triceps extension", "Avanço com Tríceps Francês com Halteres");
        m.put("dumbbell step up single leg balance with bicep curl", "Subida no Banco com Rosca Bíceps com Halteres");
        m.put("cable squatting curl", "Rosca Bíceps Agachado na Polia");
        m.put("l-pull-up", "Barra Fixa em L");
        m.put("l pull up", "Barra Fixa em L");
        m.put("shoulder grip pull-up", "Barra Fixa Pegada na Largura dos Ombros");
        m.put("pull up (neutral grip)", "Barra Fixa (Pegada Neutra)");
        m.put("smith front squat (clean grip)", "Agachamento Frontal no Smith (Pegada Clean)");
        m.put("medicine ball chest push single response", "Arremesso de Peito com Bola Medicinal");
        m.put("medicine ball chest push multiple response", "Arremesso de Peito Contínuo com Bola Medicinal");
        m.put("medicine ball chest push with run release", "Arremesso de Peito com Corrida (Bola Medicinal)");
        m.put("medicine ball chest push from 3 point stance", "Arremesso de Peito em 3 Apoios (Bola Medicinal)");
        m.put("assisted hanging knee raise with throw down", "Elevação de Joelhos Suspensa com Impulso");
        m.put("assisted lying leg raise with throw down", "Elevação de Pernas Deitado com Impulso");
        m.put("assisted lying leg raise with lateral throw down", "Elevação de Pernas Deitado com Impulso Lateral");

        // Popular Brazilian gym fixes for awkward / duplicate / nonsensical names
        m.put("ski step", "Passada Lateral Esqui");
        m.put("squat to overhead reach", "Agachamento com Braços Acima");
        m.put("squat to overhead reach with twist", "Agachamento com Giro e Braços Acima");
        m.put("posterior step to overhead reach", "Passada Atrás com Braços Acima");
        m.put("barbell squat jump step rear lunge", "Afundo Reverso com Salto na Barra");
        m.put("dumbbell step-up split squat", "Subida no Banco com Halteres (Step-Up)");
        m.put("dumbbell step-up lunge", "Subida no Banco com Avanço (Halteres)");
        m.put("dumbbell single leg deadlift with stepbox support", "Terra Unilateral com Apoio (Halter)");
        m.put("box jump down with one leg stabilization", "Queda da Caixa com Aterrissagem Unilateral");
        m.put("roller seated shoulder flexor depresor retractor", "Liberação de Ombro e Peitoral no Rolo");
        m.put("roller seated single leg shoulder flexor depresor retractor", "Liberação de Ombro no Rolo (Unilateral)");
        m.put("lever lying two-one leg curl", "Mesa Flexora (2 Sobe / 1 Desce)");
        m.put("lever gripless shrug", "Encolhimento na Máquina");
        m.put("lever seated crunch", "Abdominal na Máquina");
        m.put("lever seated crunch (chest pad)", "Abdominal na Máquina (Apoio no Peito)");
        m.put("lever chest press", "Supino na Máquina");
        m.put("lever incline chest press", "Supino Inclinado na Máquina");
        m.put("lever decline chest press", "Supino Declinado na Máquina");
        m.put("lever shoulder press", "Desenvolvimento na Máquina");
        m.put("lever seated row", "Remada Sentada na Máquina");
        m.put("lever high row", "Remada Alta na Máquina");
        m.put("lever front pulldown", "Puxada Frontal na Máquina");
        m.put("lever t-bar reverse grip row", "Remada Cavalinho Pegada Supinada");
        m.put("lever donkey calf raise", "Panturrilha Burrinho na Máquina");
        m.put("weighted donkey calf raise", "Panturrilha Burrinho com Peso");
        m.put("exercise ball back extension with knees off ground", "Extensão Lombar Suspensa na Bola Suíça");
        m.put("exercise ball back extension with rotation", "Extensão Lombar com Rotação na Bola Suíça");
        m.put("back extension on exercise ball", "Extensão Lombar na Bola Suíça");
        m.put("sled closer hack squat", "Agachamento Hack Base Fechada na Máquina");
        m.put("exercise ball one leg prone lower body rotation", "Rotação de Quadril Unilateral na Bola Suíça");
        m.put("exercise ball lower back stretch (pyramid)", "Alongamento Lombar na Bola Suíça");
        m.put("intermediate hip flexor and quad stretch", "Alongamento de Flexor de Quadril e Quadríceps");
        m.put("assisted prone lying quads stretch", "Alongamento de Quadríceps Deitado");
        m.put("assisted prone rectus femoris stretch", "Alongamento de Reto Femoral Deitado");
        m.put("assisted prone hamstring", "Flexão de Posteriores Assistida");
        m.put("assisted lying glutes stretch", "Alongamento de Glúteos Deitado");
        m.put("assisted lying gluteus and piriformis stretch", "Alongamento de Glúteo e Piriforme");
        m.put("assisted side lying adductor stretch", "Alongamento de Adutores Deitado");
        m.put("assisted lying calves stretch", "Alongamento de Panturrilha Deitado");
        m.put("assisted standing triceps extension (with towel)", "Tríceps Francês em Pé com Toalha");
        m.put("self assisted inverse leg curl", "Flexão Nórdica Assistida");
        m.put("self assisted inverse leg curl (on floor)", "Flexão Nórdica Assistida no Solo");
        m.put("cable one arm straight back high row (kneeling)", "Remada Alta Unilateral na Polia (Ajoelhado)");
        m.put("cable reverse-grip straight back seated high row", "Remada Alta Sentada Pegada Supinada na Polia");
        m.put("cable low seated row", "Remada Baixa na Polia");
        m.put("cable straight back seated row", "Remada Baixa Coluna Neutra na Polia");
        m.put("cable seated row", "Remada Sentada na Polia");
        m.put("cable standing twist row (v-bar)", "Remada em Pé com Giro na Polia (Barra V)");
        m.put("world greatest stretch", "Maior Alongamento do Mundo");
        m.put("runners stretch", "Alongamento de Corredor");
        m.put("calf stretch with hands against wall", "Alongamento de Panturrilha na Parede");
        m.put("calf push stretch with hands against wall", "Empurrão de Panturrilha na Parede");
        m.put("side push neck stretch", "Alongamento Lateral de Pescoço com Apoio");
        m.put("neck side stretch", "Alongamento Lateral de Pescoço");
        m.put("pelvic tilt", "Inclinação Pélvica no Solo");
        m.put("pelvic tilt into bridge", "Inclinação Pélvica para Ponte de Glúteo");
        m.put("side bridge hip abduction", "Prancha Lateral com Abdução de Quadril");
        m.put("side hip abduction", "Abdução de Quadril Deitado");
        m.put("jackknife sit-up", "Abdominal Canivete");
        m.put("sit-up", "Abdominal Completo");
        m.put("jack burpee", "Burpee com Polichinelo");
        m.put("scissor jumps", "Salto Tesoura");
        m.put("jack jump", "Polichinelo com Salto");
        m.put("run", "Corrida");
        m.put("run (equipment)", "Corrida na Esteira");
        m.put("push to run", "Arrancada de Corrida");
        m.put("barbell pullover to press", "Pullover com Supino na Barra");
        m.put("barbell front chest squat", "Agachamento Frontal Cruzado com Barra");
        m.put("smith full squat", "Agachamento Profundo no Smith");
        m.put("smith squat", "Agachamento no Smith");
        m.put("smith bench press", "Supino Reto no Smith");
        m.put("smith incline bench press", "Supino Inclinado no Smith");
        m.put("smith decline bench press", "Supino Declinado no Smith");
        m.put("smith seated shoulder press", "Desenvolvimento Sentado no Smith");
        m.put("smith low bar squat", "Agachamento Barra Baixa no Smith");
        m.put("dumbbell incline y-raise", "Elevação em Y no Banco Inclinado (Halteres)");
        m.put("dumbbell zottman preacher curl", "Rosca Scott Zottman com Halteres");
        m.put("dumbbell standing zottman preacher curl", "Rosca Scott Zottman em Pé com Halteres");
        m.put("dumbbell preacher curl over exercise ball", "Rosca Scott na Bola Suíça (Halteres)");
        m.put("dumbbell decline twist fly", "Crucifixo Declinado com Giro (Halteres)");
        m.put("dumbbell rotation reverse fly", "Crucifixo Invertido com Rotação (Halteres)");
        m.put("dumbbell close-grip press", "Supino Fechado com Halteres");
        m.put("dumbbell close grip press", "Supino Fechado com Halteres (Tríceps)");
        m.put("dumbbell straight leg deadlift", "Stiff Pernas Estendidas com Halteres");
        m.put("band straight leg deadlift", "Stiff Pernas Estendidas no Elástico");
        m.put("weighted lunge with swing", "Avanço com Balanço de Carga");
        m.put("weighted stretch lunge", "Avanço Profundo com Peso");
        m.put("weighted kneeling step with swing", "Ajoelhado com Elevação de Peso");
        m.put("band one arm single leg split squat", "Afundo Unilateral com Elástico (1 Braço)");
        m.put("band single leg split squat", "Afundo com Elástico");
        m.put("barbell split squat", "Afundo com Barra");
        m.put("dumbbell split squat", "Afundo com Halteres");
        m.put("dumbbell one leg fly on exercise ball", "Crucifixo Unilateral (1 Perna) na Bola Suíça");
        m.put("dumbbell one arm fly on exercise ball", "Crucifixo Unilateral (1 Braço) na Bola Suíça");
        m.put("dumbbell incline fly on exercise ball", "Crucifixo Inclinado na Bola Suíça (Halteres)");
        m.put("dumbbell incline one arm fly on exercise ball", "Crucifixo Inclinado Unilateral na Bola Suíça");
        m.put("dumbbell incline press on exercise ball", "Supino Inclinado na Bola Suíça (Halteres)");
        m.put("dumbbell incline one arm press on exercise ball", "Supino Inclinado Unilateral na Bola Suíça");
        m.put("dumbbell incline one arm hammer press on exercise ball", "Supino Inclinado Martelo Unilateral na Bola Suíça");
        m.put("dumbbell hammer curl on exercise ball", "Rosca Martelo na Bola Suíça (Halteres)");
        m.put("dumbbell seated alternate hammer curl on exercise ball", "Rosca Martelo Alternada na Bola Suíça");
        m.put("cable one arm incline press on exercise ball", "Supino Inclinado Unilateral na Polia (Bola Suíça)");
        m.put("cable press on exercise ball", "Supino na Polia (Bola Suíça)");
        m.put("cable overhead curl on exercise ball", "Rosca Acima da Cabeça na Polia (Bola Suíça)");
        m.put("dumbbell one arm incline chest press", "Supino Inclinado Unilateral com Halter (Peito)");
        m.put("dumbbell incline biceps curl", "Rosca Inclinada no Banco (Halteres)");
        m.put("assisted pull-up", "Barra Fixa no Gráviton");
        m.put("weighted pull-up", "Barra Fixa Pronada com Peso");
        m.put("weighted muscle up (on bar)", "Muscle-Up na Barra com Peso");
        m.put("weighted muscle up", "Muscle-Up com Peso");
        m.put("weighted bench dip", "Tríceps Banco com Peso");
        m.put("bench dip", "Tríceps Banco");
        m.put("triceps dip", "Paralelas (Tríceps)");
        m.put("chest dip", "Paralelas (Peitoral)");
        m.put("assisted chest dip (kneeling)", "Paralelas no Gráviton (Peitoral)");
        m.put("assisted triceps dip (kneeling)", "Paralelas no Gráviton (Tríceps)");
        m.put("assisted wide-grip chest dip (kneeling)", "Paralelas Pegada Aberta no Gráviton");
        m.put("assisted parallel close grip pull-up", "Barra Fixa Pegada Neutra no Gráviton");
        m.put("dead bug", "Dead Bug (Core e Lombar)");

        // Audited catalog corrections (popular Brazilian gym & calisthenics names)
        m.put("barbell jump squat", "Agachamento com Salto com Barra");
        m.put("jump squat", "Agachamento com Salto");
        m.put("bodyweight drop jump squat", "Agachamento com Salto em Queda");
        m.put("kneeling jump squat", "Agachamento com Salto Ajoelhado com Barra");
        m.put("barbell high bar squat", "Agachamento Livre Barra Alta");
        m.put("barbell low bar squat", "Agachamento Livre Barra Baixa");
        m.put("smith low bar squat", "Agachamento Barra Baixa no Smith");
        m.put("barbell front chest squat", "Agachamento Frontal Cruzado com Barra");
        m.put("barbell speed squat", "Agachamento Explosivo com Barra");
        m.put("weighted cossack squats", "Agachamento Cossaco com Carga");
        m.put("squat jerk", "Arremesso Olímpico em Agachamento");
        m.put("band squat row", "Agachamento com Remada no Elástico");
        m.put("walking lunge", "Passada (Avanço Caminhando)");
        m.put("lunge with jump", "Avanço com Salto (Pliométrico)");
        m.put("lunge with twist", "Avanço com Rotação de Tronco");
        m.put("walking on incline treadmill", "Caminhada Inclinada na Esteira");
        m.put("l-sit on floor", "Isometria em L no Solo (L-Sit)");
        m.put("inverted row bent knees", "Remada Invertida com Joelhos Flexionados");
        m.put("biceps pull-up", "Barra Fixa Supinada (Foco em Bíceps)");
        m.put("raise single arm push-up", "Flexão de Braços com Elevação Unilateral");
        m.put("outside leg kick push-up", "Flexão de Braços com Abertura Lateral de Perna");
        m.put("push-up inside leg kick", "Flexão de Braços com Chute Cruzado de Perna");
        m.put("pike-to-cobra push-up", "Flexão em V para Cobra (Ombros e Peito)");
        m.put("pike push-up", "Flexão em V para Ombros (Pike)");
        m.put("push-up to side plank", "Flexão de Braços com Prancha Lateral");
        m.put("weighted drop push up", "Flexão de Braços Pliométrica com Carga");
        m.put("curl-up", "Abdominal Supra no Solo");
        m.put("body-up", "Extensão de Tríceps na Prancha");
        m.put("kettlebell bent press", "Desenvolvimento Inclinado Unilateral com Kettlebell");
        m.put("rocky pull-up pulldown", "Barra Fixa Alternada Frente e Nuca");
        m.put("arm slingers hanging bent knee legs", "Elevação de Joelhos Suspenso com Alças");
        m.put("cable standing shoulder external rotation", "Rotação Externa de Ombro em Pé na Polia");
        m.put("dumbbell upright shoulder external rotation", "Rotação Externa de Ombro em Pé com Halteres");
        m.put("barbell bent arm pullover", "Pullover com Braços Flexionados na Barra");
        m.put("ez bar lying bent arms pullover", "Pullover Deitado com Braços Flexionados na Barra W");
        m.put("barbell decline bent arm pullover", "Pullover Declinado com Braços Flexionados na Barra");
        m.put("twin handle parallel grip lat pulldown", "Puxada Frontal Pegada Neutra com Pegador Duplo");
        m.put("wide-grip chest dip on high parallel bars", "Paralelas Pegada Aberta (Peitoral)");
        m.put("weighted triceps dip on high parallel bars", "Paralelas com Peso (Tríceps)");
        m.put("push-up (wall)", "Flexão de Braços na Parede");
        m.put("bodyweight squat", "Agachamento Livre com Peso Corporal");
        m.put("air squat", "Agachamento Livre com Peso Corporal");
        m.put("single leg glute bridge", "Ponte de Glúteo Unilateral");
        m.put("scapular pull-up", "Barra Fixa Escapular");
        m.put("full planche push-up", "Flexão de Braços em Prancha Avançada");
        m.put("band straight back stiff leg deadlift", "Stiff com Coluna Neutra no Elástico");
        m.put("band fixed back close grip pulldown", "Puxada Pegada Fechada com Tronco Fixo no Elástico");
        m.put("band fixed back underhand pulldown", "Puxada Pegada Supinada com Tronco Fixo no Elástico");

        // Chest
        m.put("barbell bench press", "Supino Reto com Barra");
        m.put("barbell incline bench press", "Supino Inclinado com Barra");
        m.put("barbell decline bench press", "Supino Declinado com Barra");
        m.put("barbell close-grip bench press", "Supino Fechado com Barra");
        m.put("barbell wide-grip bench press", "Supino Pegada Aberta com Barra");
        m.put("barbell floor press", "Supino no Solo com Barra");
        m.put("barbell guillotine bench press", "Supino Guilhotina com Barra");
        m.put("dumbbell bench press", "Supino Reto com Halteres");
        m.put("dumbbell incline bench press", "Supino Inclinado com Halteres");
        m.put("dumbbell decline bench press", "Supino Declinado com Halteres");
        m.put("dumbbell hammer press", "Supino Pegada Martelo com Halteres");
        m.put("dumbbell incline hammer press", "Supino Inclinado Pegada Martelo com Halteres");
        m.put("dumbbell floor press", "Supino no Solo com Halteres");
        m.put("dumbbell fly", "Crucifixo Reto com Halteres");
        m.put("dumbbell incline fly", "Crucifixo Inclinado com Halteres");
        m.put("dumbbell decline fly", "Crucifixo Declinado com Halteres");
        m.put("dumbbell pullover", "Pullover com Halter");
        m.put("cable standing fly", "Crucifixo em Pé na Polia");
        m.put("cable incline fly", "Crucifixo Inclinado na Polia");
        m.put("cable low fly", "Crucifixo Baixo na Polia");
        m.put("cable middle fly", "Crucifixo Médio na Polia");
        m.put("cable standing up straight crossovers", "Crucifixo Cruzado em Pé na Polia");
        m.put("lever chest press", "Supino na Máquina");
        m.put("lever incline chest press", "Supino Inclinado na Máquina");
        m.put("lever decline chest press", "Supino Declinado na Máquina");
        m.put("lever seated fly", "Peck Deck (Crucifixo na Máquina)");
        m.put("smith bench press", "Supino Reto no Smith");
        m.put("smith incline bench press", "Supino Inclinado no Smith");
        m.put("smith decline bench press", "Supino Declinado no Smith");
        m.put("push-up", "Flexão de Braços");
        m.put("incline push-up", "Flexão de Braços Inclinada");
        m.put("decline push-up", "Flexão de Braços Declinada");
        m.put("diamond push-up", "Flexão de Braços Diamante");
        m.put("wide hand push up", "Flexão de Braços Pegada Aberta");
        m.put("close-grip push-up", "Flexão de Braços Fechada");
        m.put("chest dip", "Paralelas (Peitoral)");

        // Back
        m.put("pull-up", "Barra Fixa Pronada");
        m.put("pull up", "Barra Fixa Pronada");
        m.put("wide grip pull-up", "Barra Fixa Pegada Aberta");
        m.put("chin-up", "Barra Fixa Supinada");
        m.put("chin up", "Barra Fixa Supinada");
        m.put("close-grip chin-up", "Barra Fixa Supinada Fechada");
        m.put("assisted pull-up", "Barra Fixa no Gráviton");
        m.put("weighted pull-up", "Barra Fixa Pronada com Peso");
        m.put("cable lat pulldown", "Puxada Frontal na Polia");
        m.put("cable pulldown", "Puxada Frontal na Polia");
        m.put("cable wide-grip lat pulldown", "Puxada Frontal Pegada Aberta na Polia");
        m.put("cable close-grip front lat pulldown", "Puxada Frontal Pegada Fechada na Polia");
        m.put("cable underhand pulldown", "Puxada Supinada na Polia");
        m.put("cable straight arm pulldown", "Pulldown com Braços Estendidos na Polia");
        m.put("cable straight back seated row", "Remada Baixa Coluna Neutra na Polia");
        m.put("cable seated row", "Remada Baixa na Polia");
        m.put("cable seated wide-grip row", "Remada Sentada Pegada Aberta na Polia");
        m.put("cable one arm seated row", "Remada Sentada Unilateral na Polia");
        m.put("cable face pull", "Face Pull na Polia");
        m.put("barbell bent over row", "Remada Curvada com Barra");
        m.put("barbell reverse grip bent over row", "Remada Curvada Pegada Supinada com Barra");
        m.put("barbell pendlay row", "Remada Pendlay com Barra");
        m.put("barbell incline row", "Remada no Banco Inclinado com Barra");
        m.put("dumbbell bent over row", "Remada Curvada com Halteres");
        m.put("dumbbell one arm bent-over row", "Remada Unilateral Serrote com Halter");
        m.put("dumbbell incline row", "Remada Apoiada no Banco Inclinado com Halteres");
        m.put("lever t bar row", "Remada Cavalinho na Máquina");
        m.put("lever seated row", "Remada Sentada na Máquina");
        m.put("lever high row", "Remada Alta na Máquina");
        m.put("lever front pulldown", "Puxada Frontal na Máquina");
        m.put("inverted row", "Remada Invertida");
        m.put("barbell deadlift", "Levantamento Terra com Barra");
        m.put("barbell sumo deadlift", "Levantamento Terra Sumô com Barra");
        m.put("barbell shrug", "Encolhimento de Ombros com Barra");
        m.put("dumbbell shrug", "Encolhimento de Ombros com Halteres");
        m.put("hyperextension", "Extensão Lombar");
        m.put("back extension", "Extensão Lombar");

        // Legs & Glutes
        m.put("barbell full squat", "Agachamento Livre com Barra");
        m.put("barbell squat", "Agachamento Livre com Barra");
        m.put("barbell back squat", "Agachamento Livre com Barra");
        m.put("barbell front squat", "Agachamento Frontal com Barra");
        m.put("barbell hack squat", "Agachamento Hack com Barra");
        m.put("barbell box squat", "Agachamento na Caixa com Barra");
        m.put("barbell sumo squat", "Agachamento Sumô com Barra");
        m.put("barbell zercher squat", "Agachamento Zercher com Barra");
        m.put("barbell split squat", "Afundo com Barra");
        m.put("barbell lunge", "Avanço com Barra");
        m.put("barbell romanian deadlift", "Stiff (Terra Romeno) com Barra");
        m.put("barbell stiff leg deadlift", "Stiff com Barra");
        m.put("barbell straight leg deadlift", "Stiff Pernas Estendidas com Barra");
        m.put("barbell good morning", "Bom Dia com Barra");
        m.put("barbell hip thrust", "Elevação Pélvica com Barra");
        m.put("barbell glute bridge", "Ponte de Glúteo com Barra");
        m.put("sled 45 degrees leg press", "Leg Press 45°");
        m.put("sled 45° leg press", "Leg Press 45°");
        m.put("sled hack squat", "Agachamento Hack na Máquina");
        m.put("smith squat", "Agachamento no Smith");
        m.put("smith full squat", "Agachamento Profundo no Smith");
        m.put("dumbbell squat", "Agachamento com Halteres");
        m.put("dumbbell goblet squat", "Agachamento Goblet com Halter");
        m.put("goblet squat", "Agachamento Goblet com Halter");
        m.put("kettlebell goblet squat", "Agachamento Goblet com Kettlebell");
        m.put("dumbbell bulgarian split squat", "Agachamento Búlgaro com Halteres");
        m.put("dumbbell split squat", "Afundo com Halteres");
        m.put("dumbbell lunge", "Avanço com Halteres");
        m.put("dumbbell walking lunge", "Passada (Avanço Caminhando) com Halteres");
        m.put("dumbbell reverse lunge", "Avanço Reverso com Halteres");
        m.put("dumbbell step-up", "Subida no Banco com Halteres");
        m.put("dumbbell romanian deadlift", "Stiff (Terra Romeno) com Halteres");
        m.put("dumbbell stiff leg deadlift", "Stiff com Halteres");
        m.put("lever leg extension", "Cadeira Extensora");
        m.put("lever lying leg curl", "Mesa Flexora");
        m.put("lever seated leg curl", "Cadeira Flexora");
        m.put("lever standing leg curl", "Flexora em Pé na Máquina");
        m.put("lever seated hip abduction", "Cadeira Abdutora");
        m.put("lever seated hip adduction", "Cadeira Adutora");
        m.put("glute bridge", "Ponte de Glúteo");
        m.put("hip thrust", "Elevação Pélvica");
        m.put("cable glute kickback", "Extensão de Quadril Coice na Polia");
        m.put("lever standing calf raise", "Elevação de Panturrilha em Pé na Máquina");
        m.put("lever seated calf raise", "Elevação de Panturrilha Sentado na Máquina");
        m.put("sled 45 degrees calf press", "Panturrilha no Leg Press 45°");
        m.put("barbell standing calf raise", "Elevação de Panturrilha em Pé com Barra");
        m.put("dumbbell standing calf raise", "Elevação de Panturrilha em Pé com Halteres");

        // Shoulders
        m.put("barbell standing overhead press", "Desenvolvimento Militar com Barra");
        m.put("barbell seated overhead press", "Desenvolvimento Sentado com Barra");
        m.put("barbell military press", "Desenvolvimento Militar com Barra");
        m.put("barbell push press", "Desenvolvimento com Impulso com Barra");
        m.put("barbell upright row", "Remada Alta com Barra");
        m.put("barbell front raise", "Elevação Frontal com Barra");
        m.put("dumbbell seated shoulder press", "Desenvolvimento Sentado com Halteres");
        m.put("dumbbell shoulder press", "Desenvolvimento com Halteres");
        m.put("dumbbell standing shoulder press", "Desenvolvimento em Pé com Halteres");
        m.put("dumbbell one arm shoulder press", "Desenvolvimento Unilateral com Halter");
        m.put("dumbbell arnold press", "Desenvolvimento Arnold com Halteres");
        m.put("dumbbell lateral raise", "Elevação Lateral com Halteres");
        m.put("dumbbell seated lateral raise", "Elevação Lateral Sentado com Halteres");
        m.put("dumbbell front raise", "Elevação Frontal com Halteres");
        m.put("dumbbell rear delt fly", "Crucifixo Invertido com Halteres");
        m.put("dumbbell bent over lateral raise", "Crucifixo Invertido Curvado com Halteres");
        m.put("cable lateral raise", "Elevação Lateral na Polia");
        m.put("cable one arm lateral raise", "Elevação Lateral Unilateral na Polia");
        m.put("cable front raise", "Elevação Frontal na Polia");
        m.put("cable rear delt fly", "Crucifixo Invertido na Polia");
        m.put("lever shoulder press", "Desenvolvimento na Máquina");
        m.put("lever lateral raise", "Elevação Lateral na Máquina");
        m.put("lever seated reverse fly", "Crucifixo Invertido na Máquina");
        m.put("smith seated shoulder press", "Desenvolvimento Sentado no Smith");

        // Biceps, Triceps & Forearms
        m.put("barbell curl", "Rosca Direta com Barra");
        m.put("barbell standing curl", "Rosca Direta em Pé com Barra");
        m.put("barbell preacher curl", "Rosca Scott com Barra");
        m.put("barbell reverse curl", "Rosca Inversa com Barra");
        m.put("barbell drag curl", "Rosca Arrastada com Barra");
        m.put("ez barbell curl", "Rosca Direta com Barra W");
        m.put("ez barbell preacher curl", "Rosca Scott com Barra W");
        m.put("ez barbell reverse curl", "Rosca Inversa com Barra W");
        m.put("dumbbell bicep curl", "Rosca Direta com Halteres");
        m.put("dumbbell biceps curl", "Rosca Direta com Halteres");
        m.put("dumbbell alternate bicep curl", "Rosca Alternada com Halteres");
        m.put("dumbbell alternate biceps curl", "Rosca Alternada com Halteres");
        m.put("dumbbell hammer curl", "Rosca Martelo com Halteres");
        m.put("dumbbell incline curl", "Rosca Inclinada com Halteres");
        m.put("dumbbell incline biceps curl", "Rosca Inclinada no Banco (Halteres)");
        m.put("dumbbell concentration curl", "Rosca Concentrada com Halter");
        m.put("dumbbell preacher curl", "Rosca Scott com Halter");
        m.put("dumbbell zottman curl", "Rosca Zottman com Halteres");
        m.put("cable curl", "Rosca Direta na Polia");
        m.put("cable one arm curl", "Rosca Unilateral na Polia");
        m.put("cable hammer curl (with rope)", "Rosca Martelo na Polia (Corda)");
        m.put("cable preacher curl", "Rosca Scott na Polia");
        m.put("lever preacher curl", "Rosca Scott na Máquina");
        m.put("cable pushdown", "Tríceps Pulley na Polia");
        m.put("cable triceps pushdown", "Tríceps Pulley na Polia");
        m.put("cable pushdown (with rope attachment)", "Tríceps Corda na Polia");
        m.put("cable rope triceps pushdown", "Tríceps Corda na Polia");
        m.put("cable one arm tricep pushdown", "Tríceps Pulley Unilateral na Polia");
        m.put("cable overhead triceps extension", "Tríceps Francês na Polia");
        m.put("ez barbell lying triceps extension", "Tríceps Testa com Barra W");
        m.put("barbell lying triceps extension", "Tríceps Testa com Barra");
        m.put("dumbbell lying triceps extension", "Tríceps Testa com Halteres");
        m.put("dumbbell overhead triceps extension", "Tríceps Francês com Halter");
        m.put("dumbbell one arm triceps extension", "Tríceps Francês Unilateral com Halter");
        m.put("dumbbell kickback", "Tríceps Coice com Halter");
        m.put("triceps dip", "Paralelas (Tríceps)");
        m.put("bench dip", "Tríceps Banco");
        m.put("barbell wrist curl", "Rosca de Punho com Barra");
        m.put("dumbbell wrist curl", "Rosca de Punho com Halteres");

        // Core & Cardio
        m.put("plank", "Prancha Isométrica");
        m.put("side plank", "Prancha Lateral");
        m.put("crunch floor", "Abdominal no Solo");
        m.put("cable kneeling crunch", "Abdominal Ajoelhado na Polia");
        m.put("hanging leg raise", "Elevação de Pernas na Barra Fixa");
        m.put("hanging knee raise", "Elevação de Joelhos na Barra Fixa");
        m.put("russian twist", "Rotação Russa");
        m.put("dead bug", "Dead Bug (Core e Lombar)");
        m.put("ab wheel rollout", "Extensão na Roda Abdominal");
        m.put("wheel rollerout", "Extensão na Roda Abdominal");
        m.put("dumbbell side bend", "Inclinação Lateral com Halter");
        m.put("kettlebell swing", "Balanço com Kettlebell");
        m.put("burpee", "Burpee");
        m.put("mountain climber", "Escalador");
        m.put("jumping jack", "Polichinelo");
        m.put("jump rope", "Pular Corda");
        return m;
    }

    private static Map<String, String> buildExactNamesEs() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("alternate lateral pulldown", "Jalón Frontal Alterno");
        m.put("dumbbell decline hammer press", "Press Declinado Agarre Martillo con Mancuernas");
        m.put("cable standing row (v-bar)", "Remo de Pie en Polea (Barra V)");
        m.put("dumbbell biceps curl squat", "Sentadilla con Curl de Bíceps con Mancuernas");
        m.put("dumbbell lunge with bicep curl", "Zancada con Curl de Bíceps con Mancuernas");
        m.put("dumbbell bicep curl lunge with bowling motion", "Zancada con Curl de Bíceps y Rotación con Mancuernas");
        m.put("dumbbell forward lunge triceps extension", "Zancada con Extensión de Tríceps con Mancuernas");
        m.put("dumbbell step up single leg balance with bicep curl", "Subida al Cajón con Curl de Bíceps con Mancuernas");
        m.put("cable squatting curl", "Curl de Bíceps en Sentadilla en Polea");
        m.put("l-pull-up", "Dominada en L");
        m.put("l pull up", "Dominada en L");
        m.put("shoulder grip pull-up", "Dominada Agarre Ancho de Hombros");
        m.put("pull up (neutral grip)", "Dominada (Agarre Neutro)");
        m.put("smith front squat (clean grip)", "Sentadilla Frontal en Multipower (Agarre Clean)");
        m.put("medicine ball chest push single response", "Lanzamiento de Pecho con Balón Medicinal (Respuesta Única)");
        m.put("medicine ball chest push multiple response", "Lanzamiento de Pecho con Balón Medicinal (Múltiples Respuestas)");
        m.put("medicine ball chest push with run release", "Lanzamiento de Pecho con Carrera con Balón Medicinal");
        m.put("assisted hanging knee raise with throw down", "Elevación de Rodillas Colgado con Impulso Asistida");
        m.put("assisted lying leg raise with throw down", "Elevación de Piernas Tumbado con Impulso Asistida");
        m.put("assisted lying leg raise with lateral throw down", "Elevación de Piernas Tumbado con Impulso Lateral Asistida");

        m.put("barbell bench press", "Press de Banca Plano con Barra");
        m.put("barbell incline bench press", "Press de Banca Inclinado con Barra");
        m.put("barbell decline bench press", "Press de Banca Declinado con Barra");
        m.put("barbell close-grip bench press", "Press de Banca Agarre Cerrado con Barra");
        m.put("dumbbell bench press", "Press de Banca Plano con Mancuernas");
        m.put("dumbbell incline bench press", "Press de Banca Inclinado con Mancuernas");
        m.put("dumbbell decline bench press", "Press de Banca Declinado con Mancuernas");
        m.put("dumbbell fly", "Aperturas Planas con Mancuernas");
        m.put("dumbbell incline fly", "Aperturas Inclinadas con Mancuernas");
        m.put("cable standing fly", "Cruces en Polea de Pie");
        m.put("lever chest press", "Press de Pecho en Máquina Articulada");
        m.put("lever seated fly", "Aperturas en Máquina Peck Deck");
        m.put("push-up", "Flexiones de Brazos");
        m.put("chest dip", "Fondos en Paralelas para Pecho");
        m.put("pull-up", "Dominadas Pronas");
        m.put("chin-up", "Dominadas Supinas");
        m.put("cable lat pulldown", "Jalón al Pecho en Polea");
        m.put("cable pulldown", "Jalón en Polea");
        m.put("barbell bent over row", "Remo Inclinado con Barra");
        m.put("dumbbell bent over row", "Remo Inclinado con Mancuernas");
        m.put("cable seated row", "Remo Sentado en Polea Baja");
        m.put("barbell deadlift", "Peso Muerto con Barra");
        m.put("cable face pull", "Face Pull en Polea");
        m.put("barbell shrug", "Encogimientos de Hombros con Barra");
        m.put("barbell full squat", "Sentadilla Profunda con Barra");
        m.put("barbell front squat", "Sentadilla Frontal con Barra");
        m.put("barbell squat", "Sentadilla Libre con Barra");
        m.put("sled 45 degrees leg press", "Prensa de Piernas 45°");
        m.put("sled 45° leg press", "Prensa de Piernas 45°");
        m.put("dumbbell bulgarian split squat", "Sentadilla Búlgara con Mancuernas");
        m.put("lever leg extension", "Extensión de Cuádriceps en Máquina");
        m.put("barbell romanian deadlift", "Peso Muerto Rumano con Barra");
        m.put("dumbbell romanian deadlift", "Peso Muerto Rumano con Mancuernas");
        m.put("lever lying leg curl", "Curl Femoral Tumbado en Máquina");
        m.put("lever seated leg curl", "Curl Femoral Sentado en Máquina");
        m.put("barbell hip thrust", "Empuje de Cadera con Barra");
        m.put("glute bridge", "Puente de Glúteos");
        m.put("dumbbell lunge", "Zancadas con Mancuernas");
        m.put("lever standing calf raise", "Elevación de Talones de Pie en Máquina");
        m.put("lever seated calf raise", "Elevación de Talones Sentado en Máquina");
        m.put("barbell standing overhead press", "Press Militar de Pie con Barra");
        m.put("dumbbell seated shoulder press", "Press de Hombros Sentado con Mancuernas");
        m.put("dumbbell lateral raise", "Elevaciones Laterales con Mancuernas");
        m.put("cable lateral raise", "Elevaciones Laterales en Polea");
        m.put("dumbbell rear delt fly", "Pájaros Posteriores con Mancuernas");
        m.put("barbell upright row", "Remo al Mentón con Barra");
        m.put("barbell curl", "Curl de Bíceps con Barra");
        m.put("ez barbell curl", "Curl de Bíceps con Barra Z");
        m.put("dumbbell alternate bicep curl", "Curl Alterno de Bíceps con Mancuernas");
        m.put("dumbbell hammer curl", "Curl Martillo con Mancuernas");
        m.put("dumbbell incline curl", "Curl Inclinado con Mancuernas");
        m.put("dumbbell concentration curl", "Curl Concentrado con Mancuerna");
        m.put("ez barbell preacher curl", "Curl Predicador con Barra Z");
        m.put("cable pushdown", "Extensión de Tríceps en Polea");
        m.put("cable rope triceps pushdown", "Extensión de Tríceps con Cuerda en Polea");
        m.put("ez barbell lying triceps extension", "Press Francés Tumbado con Barra Z");
        m.put("dumbbell overhead triceps extension", "Extensión de Tríceps sobre la Cabeza con Mancuerna");
        m.put("triceps dip", "Fondos en Paralelas para Tríceps");
        m.put("barbell wrist curl", "Curl de Muñeca con Barra");
        m.put("barbell reverse curl", "Curl Inverso con Barra");
        m.put("plank", "Plancha Isométrica");
        m.put("cable kneeling crunch", "Abdominales de Rodillas en Polea");
        m.put("hanging leg raise", "Elevación de Piernas Colgado");
        m.put("russian twist", "Giro Ruso");
        m.put("dead bug", "Estabilidad de Core (Dead Bug)");
        m.put("ab wheel rollout", "Extensión con Rueda Abdominal");
        m.put("kettlebell swing", "Balanceo con Pesa Rusa");
        m.put("burpee", "Burpee");
        m.put("mountain climber", "Escalador");
        m.put("jumping jack", "Saltos de Tijera");
        m.put("jump rope", "Salto a la Cuerda");
        m.put("goblet squat", "Sentadilla Copa con Mancuerna");
        return m;
    }

    private static Map<String, String> buildParenMapPt() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("v-bar", "Barra V");
        m.put("v bar", "Barra V");
        m.put("with rope", "Corda");
        m.put("rope attachment", "Corda");
        m.put("with rope attachment", "Corda");
        m.put("pro lat bar", "Barra Reta");
        m.put("on stability ball", "na Bola Suíça");
        m.put("on exercise ball", "na Bola Suíça");
        m.put("bosu ball", "no BOSU");
        m.put("on bench", "no Banco");
        m.put("between benches", "entre Bancos");
        m.put("over incline bench", "no Banco Inclinado");
        m.put("on parallel bars", "nas Paralelas");
        m.put("on knees", "Ajoelhado");
        m.put("kneeling", "Ajoelhado");
        m.put("wall", "na Parede");
        m.put("with arm blaster", "com Apoio de Braço");
        m.put("with medicine ball", "com Bola Medicinal");
        m.put("with barbell", "com Barra");
        m.put("with support", "com Apoio");
        m.put("with towel", "com Toalha");
        m.put("bent knee", "Joelhos Flexionados");
        m.put("knees bent", "Joelhos Flexionados");
        m.put("neutral grip", "Pegada Neutra");
        m.put("clean grip", "Pegada Clean");
        m.put("parallel grip", "Pegada Neutra");
        m.put("narrow parallel grip", "Pegada Neutra Fechada");
        m.put("straight arm", "Braços Estendidos");
        m.put("cross body", "Cruzado");
        m.put("across face", "Cruzado");
        m.put("stirrups", "com Estribos");
        m.put("hands overhead", "Mãos Acima da Cabeça");
        m.put("full range hands behind head", "Amplitude Completa, Mãos na Nuca");
        m.put("on box", "na Caixa");
        m.put("on bar", "na Barra");
        m.put("on floor", "no Solo");
        m.put("on hip", "no Quadril");
        m.put("on knee", "sobre o Joelho");
        m.put("on a dumbbell", "sobre Halter");
        m.put("on vertical bar", "na Barra Vertical");
        m.put("on pull-up cable machine", "na Polia de Barra Fixa");
        m.put("on stability ball, arms straight", "na Bola Suíça, Braços Estendidos");
        m.put("on dip-pull-up cage", "na Estação de Barra Fixa");
        m.put("on dip pull up cage", "na Estação de Barra Fixa");
        m.put("on a staircase", "na Escada");
        m.put("bench leg", "Apoio no Banco");
        m.put("bench support", "Apoio no Banco");
        m.put("chest pad", "Apoio no Peito");
        m.put("support head", "com Apoio na Cabeça");
        m.put("leg straight", "Pernas Estendidas");
        m.put("legs up", "Pernas Elevadas");
        m.put("pistol", "Pistola");
        m.put("sz-bar", "Barra W");
        m.put("sz bar", "Barra W");
        m.put("squat style", "Estilo Agachamento");
        m.put("side", "Lateral");
        m.put("up-down", "Alternado");
        m.put("up down", "Alternado");
        m.put("pyramid", "Pirâmide");
        m.put("band under both legs", "Elástico Sob os Pés");
        m.put("tennis ball between knees", "Bola entre os Joelhos");
        m.put("tennis ball between ankles", "Bola entre os Tornozelos");
        return m;
    }

    private static Map<String, String> buildParenMapEs() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("v-bar", "Barra V");
        m.put("v bar", "Barra V");
        m.put("with rope", "Cuerda");
        m.put("rope attachment", "Cuerda");
        m.put("with rope attachment", "Cuerda");
        m.put("pro lat bar", "Barra Recta");
        m.put("on stability ball", "en Balón Suizo");
        m.put("on exercise ball", "en Balón Suizo");
        m.put("bosu ball", "en BOSU");
        m.put("on bench", "en Banco");
        m.put("between benches", "entre Bancos");
        m.put("over incline bench", "en Banco Inclinado");
        m.put("on parallel bars", "en Paralelas");
        m.put("on knees", "de Rodillas");
        m.put("kneeling", "de Rodillas");
        m.put("wall", "en Pared");
        m.put("with arm blaster", "con Soporte de Brazos");
        m.put("with medicine ball", "con Balón Medicinal");
        m.put("with barbell", "con Barra");
        m.put("with support", "con Apoyo");
        m.put("with towel", "con Toalla");
        m.put("bent knee", "Rodillas Flexionadas");
        m.put("knees bent", "Rodillas Flexionadas");
        m.put("neutral grip", "Agarre Neutro");
        m.put("clean grip", "Agarre Clean");
        m.put("parallel grip", "Agarre Neutro");
        m.put("narrow parallel grip", "Agarre Neutro Estrecho");
        m.put("straight arm", "Brazos Extendidos");
        m.put("cross body", "Cruzado");
        m.put("across face", "Cruzado");
        m.put("stirrups", "con Estribos");
        m.put("hands overhead", "Manos sobre la Cabeza");
        m.put("full range hands behind head", "Rango Completo, Manos en la Nuca");
        m.put("on box", "en Cajón");
        m.put("on bar", "en Barra");
        m.put("on floor", "en el Suelo");
        m.put("on hip", "en la Cadera");
        m.put("on knee", "sobre la Rodilla");
        m.put("on a dumbbell", "sobre Mancuerna");
        m.put("on vertical bar", "en Barra Vertical");
        m.put("on pull-up cable machine", "en Polea de Dominadas");
        m.put("on stability ball, arms straight", "en Balón Suizo, Brazos Extendidos");
        m.put("on dip-pull-up cage", "en Estación de Dominadas");
        m.put("on dip pull up cage", "en Estación de Dominadas");
        m.put("on a staircase", "en Escalera");
        m.put("bench leg", "Apoyo en Banco");
        m.put("bench support", "Apoyo en Banco");
        m.put("chest pad", "Apoyo de Pecho");
        m.put("support head", "con Apoyo en la Cabeza");
        m.put("leg straight", "Piernas Extendidas");
        m.put("legs up", "Piernas Elevadas");
        m.put("pistol", "Pistola");
        m.put("sz-bar", "Barra Z");
        m.put("sz bar", "Barra Z");
        m.put("squat style", "Estilo Sentadilla");
        m.put("side", "Lateral");
        m.put("up-down", "Alterno");
        m.put("up down", "Alterno");
        m.put("pyramid", "Pirámide");
        m.put("band under both legs", "Banda Bajo los Pies");
        m.put("tennis ball between knees", "Pelota entre las Rodillas");
        m.put("tennis ball between ankles", "Pelota entre los Tobillos");
        return m;
    }

    // Complete residual dictionary covering every rare/uncommon English token in the 1,324 catalog
    private static Map<String, String> buildResidualVocabPt() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("around the world", "círculos amplos");
        m.put("side to side", "lateral alternado");
        m.put("back and forth", "vai e vem");
        m.put("hand to hand", "mão a mão");
        m.put("range of motion", "amplitude completa");
        m.put("bottoms up", "base invertida");
        m.put("upper body", "membros superiores");
        m.put("lower body", "membros inferiores");
        m.put("rectus femoris", "reto femoral");
        m.put("pectoralis major", "peitoral maior");
        m.put("captains chair", "cadeira abdominal");
        m.put("captain's chair", "cadeira abdominal");
        m.put("spell caster", "rotação diagonal");
        m.put("arm blaster", "apoio de braço");
        m.put("throw down", "com impulso");
        m.put("single response", "resposta única");
        m.put("multiple response", "múltiplas respostas");
        m.put("run release", "com corrida");
        m.put("bowling motion", "com rotação");
        m.put("neutral", "neutro");
        m.put("clean", "clean");
        m.put("tennis ball", "bola de tênis");
        m.put("parallel bars", "barras paralelas");
        m.put("stationary bike", "bicicleta ergométrica");
        m.put("elliptical machine", "elíptico");
        m.put("stepmill machine", "simulador de escada");
        m.put("gluteus", "glúteos");
        m.put("anti gravity", "antigravidade");
        m.put("multi planar", "multiplanar");
        m.put("chest", "peitoral");
        m.put("pec", "peitoral");
        m.put("sternum", "esterno");
        m.put("back", "costas");
        m.put("lat", "dorsal");
        m.put("lats", "dorsais");
        m.put("scapular", "escapular");
        m.put("scapula", "escápula");
        m.put("spine", "coluna");
        m.put("shoulder", "ombro");
        m.put("shoulders", "ombros");
        m.put("deltoid", "deltoide");
        m.put("delt", "deltoide");
        m.put("biceps", "bíceps");
        m.put("bicep", "bíceps");
        m.put("triceps", "tríceps");
        m.put("tricep", "tríceps");
        m.put("elbow", "cotovelo");
        m.put("elbows", "cotovelos");
        m.put("wrist", "punho");
        m.put("wrists", "punhos");
        m.put("palm", "palma");
        m.put("palms", "palmas");
        m.put("hand", "mão");
        m.put("hands", "mãos");
        m.put("finger", "dedos");
        m.put("fingers", "dedos");
        m.put("arm", "braço");
        m.put("arms", "braços");
        m.put("leg", "perna");
        m.put("legs", "pernas");
        m.put("legged", "perna");
        m.put("quad", "quadríceps");
        m.put("quads", "quadríceps");
        m.put("hamstring", "posterior de coxa");
        m.put("hamstrings", "posteriores de coxa");
        m.put("ham", "posterior");
        m.put("femoral", "femoral");
        m.put("glute", "glúteo");
        m.put("glutes", "glúteos");
        m.put("butt", "glúteos");
        m.put("hip", "quadril");
        m.put("hips", "quadril");
        m.put("groin", "adutores");
        m.put("piriformis", "piriforme");
        m.put("knee", "joelho");
        m.put("knees", "joelhos");
        m.put("calf", "panturrilha");
        m.put("calves", "panturrilhas");
        m.put("tibialis", "tibial anterior");
        m.put("peroneals", "fibulares");
        m.put("ankle", "tornozelo");
        m.put("ankles", "tornozelos");
        m.put("heel", "calcanhar");
        m.put("heels", "calcanhares");
        m.put("toe", "ponta dos pés");
        m.put("toes", "ponta dos pés");
        m.put("feet", "pés");
        m.put("foot", "pé");
        m.put("abdominal", "abdominal");
        m.put("ab", "abdominal");
        m.put("abs", "abdômen");
        m.put("oblique", "oblíquo");
        m.put("obliques", "oblíquos");
        m.put("neck", "pescoço");
        m.put("head", "cabeça");
        m.put("face", "facial");
        m.put("body", "corporal");
        m.put("muscle", "muscular");
        m.put("pelvic", "pélvico");
        m.put("core", "core");
        m.put("bench", "no banco");
        m.put("benches", "bancos");
        m.put("wall", "na parede");
        m.put("chair", "na cadeira");
        m.put("box", "na caixa");
        m.put("stepbox", "no degrau");
        m.put("platform", "na plataforma");
        m.put("board", "na prancha");
        m.put("rack", "no suporte");
        m.put("cage", "na gaiola");
        m.put("ball", "com bola");
        m.put("bosu", "no BOSU");
        m.put("wheel", "com roda");
        m.put("towel", "com toalha");
        m.put("tire", "com pneu");
        m.put("bike", "bicicleta");
        m.put("bicycle", "bicicleta");
        m.put("treadmill", "esteira");
        m.put("elliptical", "elíptico");
        m.put("stepmill", "escada");
        m.put("ergometer", "ergômetro");
        m.put("skierg", "ergômetro de esqui");
        m.put("skier", "esquiador");
        m.put("ski", "esqui");
        m.put("ring", "nas argolas");
        m.put("rings", "nas argolas");
        m.put("strap", "com alça");
        m.put("straps", "com alças");
        m.put("stirrups", "com estribos");
        m.put("handle", "pegador");
        m.put("attachment", "");
        m.put("pad", "com apoio");
        m.put("gripper", "mola de pegada");
        m.put("bar", "na barra");
        m.put("bars", "nas barras");
        m.put("rope", "com corda");
        m.put("ropes", "com cordas");
        m.put("machine", "na máquina");
        m.put("cambered", "barra curvada");
        m.put("ez", "barra W");
        m.put("sz", "barra W");
        m.put("staircase", "na escada");
        m.put("air", "no ar");
        m.put("yoga", "ioga");
        m.put("pilates", "pilates");
        m.put("kipping", "com impulso");
        m.put("hyper", "hiperextensão");
        m.put("vertical", "vertical");
        m.put("horizontal", "horizontal");
        m.put("upright", "vertical");
        m.put("angled", "angulado");
        m.put("angle", "ângulo");
        m.put("two", "bilateral");
        m.put("both", "ambos");
        m.put("twin", "duplo");
        m.put("three", "três");
        m.put("multiple", "múltiplo");
        m.put("grip", "pegada");
        m.put("gripless", "sem pegada");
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
        m.put("full", "completo");
        m.put("half", "meio");
        m.put("quarter", "parcial");
        m.put("semi", "semi");
        m.put("short", "curto");
        m.put("big", "amplo");
        m.put("lower", "inferior");
        m.put("upper", "superior");
        m.put("middle", "médio");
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
        m.put("apart", "afastado");
        m.put("against", "contra");
        m.put("through", "através");
        m.put("around", "em volta");
        m.put("over", "sobre");
        m.put("off", "fora");
        m.put("out", "para fora");
        m.put("up", "para cima");
        m.put("ups", "elevações");
        m.put("down", "para baixo");
        m.put("left", "esquerdo");
        m.put("right", "direito");
        m.put("stiff", "pernas estendidas");
        m.put("split", "afundo");
        m.put("elevated", "elevado");
        m.put("outstretched", "estendido");
        m.put("extended", "estendido");
        m.put("raised", "elevado");
        m.put("clasped", "entrelaçadas");
        m.put("astride", "afastado");
        m.put("facing", "voltado");
        m.put("bent", "flexionado");
        m.put("drop", "queda");
        m.put("pin", "com pino");
        m.put("plus", "plus");
        m.put("point", "apoios");
        m.put("degrees", "graus");
        m.put("figure", "figura");
        m.put("reps", "repetições");
        m.put("can", "latinha");
        m.put("breeding", "abertura");
        m.put("supper", "superior");
        m.put("keens", "joelhos");
        m.put("depresor", "depressor");
        m.put("retractor", "retrator");
        m.put("march", "marcha");
        m.put("hops", "saltitos");
        m.put("step", "degrau");
        m.put("catch", "recepção");
        m.put("pass", "passe");
        m.put("drag", "arrastado");
        m.put("crawl", "deslocamento");
        m.put("climb", "escalada");
        m.put("climber", "escalador");
        m.put("swimmer", "nado");
        m.put("skater", "patinador");
        m.put("boxing", "boxe");
        m.put("hook", "gancho");
        m.put("judo", "judô");
        m.put("tilt", "inclinação");
        m.put("lean", "inclinação");
        m.put("reach", "alcance");
        m.put("touch", "toque");
        m.put("touchers", "toques");
        m.put("tap", "toque");
        m.put("hug", "abraço");
        m.put("squeeze", "contração");
        m.put("clap", "palma");
        m.put("clapping", "com palma");
        m.put("flip", "virada");
        m.put("slide", "deslizamento");
        m.put("drive", "impulso");
        m.put("fallout", "extensão suspensa");
        m.put("release", "liberação");
        m.put("abductor", "abdutor");
        m.put("adductor", "adutor");
        m.put("pronation", "pronação");
        m.put("pronate", "pronação");
        m.put("supination", "supinação");
        m.put("rocking", "balanço");
        m.put("circles", "círculos");
        m.put("circular", "circular");
        m.put("cycle", "ciclo");
        m.put("saw", "serra");
        m.put("seesaw", "gangorra");
        m.put("windmill", "moinho");
        m.put("knife", "canivete");
        m.put("wipers", "limpador abdominal");
        m.put("pike", "em V");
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
        m.put("star", "estrela");
        m.put("clock", "relógio");
        m.put("pyramid", "pirâmide");
        m.put("elevator", "elevador");
        m.put("monster", "monstro");
        m.put("prisoner", "mãos na nuca");
        m.put("waiter", "garçom");
        m.put("maltese", "maltês");
        m.put("russian", "russo");
        m.put("cuban", "cubano");
        m.put("french", "francês");
        m.put("curtsey", "cruzado");
        m.put("rocky", "Rocky");
        m.put("janda", "Janda");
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
        m.put("hack", "hack");
        m.put("sissy", "sissy");
        m.put("pistol", "pistola");
        m.put("zercher", "Zercher");
        m.put("jefferson", "Jefferson");
        m.put("rotational", "rotacional");
        m.put("rotary", "rotativo");
        m.put("rotate", "rotação");
        m.put("flexor", "flexor");
        m.put("squatting", "agachando");
        m.put("sit", "sentado");
        m.put("with", "com");
        m.put("on", "no");
        m.put("to", "para");
        m.put("from", "de");
        m.put("and", "e");
        m.put("of", "de");
        m.put("in", "");
        m.put("into", "em");
        m.put("the", "");
        m.put("a", "");
        m.put("olympic", "olímpico");
        m.put("v", "V");
        m.put("t", "T");
        m.put("y", "Y");
        m.put("l", "L");
        m.put("w", "W");
        return m;
    }

    private static Map<String, String> buildResidualVocabEs() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("around the world", "círculos amplios");
        m.put("side to side", "de lado a lado");
        m.put("back and forth", "adelante y atrás");
        m.put("hand to hand", "mano a mano");
        m.put("range of motion", "rango completo");
        m.put("bottoms up", "base invertida");
        m.put("upper body", "tren superior");
        m.put("lower body", "tren inferior");
        m.put("rectus femoris", "recto femoral");
        m.put("pectoralis major", "pectoral mayor");
        m.put("captains chair", "silla romana");
        m.put("captain's chair", "silla romana");
        m.put("spell caster", "rotación diagonal");
        m.put("arm blaster", "soporte de brazos");
        m.put("throw down", "con impulso");
        m.put("single response", "respuesta única");
        m.put("multiple response", "múltiples respuestas");
        m.put("run release", "con carrera");
        m.put("bowling motion", "con rotación");
        m.put("neutral", "neutro");
        m.put("clean", "clean");
        m.put("tennis ball", "pelota de tenis");
        m.put("parallel bars", "barras paralelas");
        m.put("stationary bike", "bicicleta estática");
        m.put("elliptical machine", "elíptica");
        m.put("stepmill machine", "escaladora");
        m.put("gluteus", "glúteos");
        m.put("anti gravity", "antigravedad");
        m.put("multi planar", "multiplanar");
        m.put("chest", "pecho");
        m.put("pec", "pectoral");
        m.put("sternum", "esternón");
        m.put("back", "espalda");
        m.put("lat", "dorsal");
        m.put("lats", "dorsales");
        m.put("scapular", "escapular");
        m.put("scapula", "escápula");
        m.put("spine", "columna");
        m.put("shoulder", "hombro");
        m.put("shoulders", "hombros");
        m.put("deltoid", "deltoides");
        m.put("delt", "deltoides");
        m.put("biceps", "bíceps");
        m.put("bicep", "bíceps");
        m.put("triceps", "tríceps");
        m.put("tricep", "tríceps");
        m.put("elbow", "codo");
        m.put("elbows", "codos");
        m.put("wrist", "muñeca");
        m.put("wrists", "muñecas");
        m.put("palm", "palma");
        m.put("palms", "palmas");
        m.put("hand", "mano");
        m.put("hands", "manos");
        m.put("finger", "dedos");
        m.put("fingers", "dedos");
        m.put("arm", "brazo");
        m.put("arms", "brazos");
        m.put("leg", "pierna");
        m.put("legs", "piernas");
        m.put("legged", "pierna");
        m.put("quad", "cuádriceps");
        m.put("quads", "cuádriceps");
        m.put("hamstring", "isquiotibiales");
        m.put("hamstrings", "isquiotibiales");
        m.put("ham", "femoral");
        m.put("femoral", "femoral");
        m.put("glute", "glúteo");
        m.put("glutes", "glúteos");
        m.put("butt", "glúteos");
        m.put("hip", "cadera");
        m.put("hips", "cadera");
        m.put("groin", "aductores");
        m.put("piriformis", "piriforme");
        m.put("knee", "rodilla");
        m.put("knees", "rodillas");
        m.put("calf", "pantorrilla");
        m.put("calves", "pantorrillas");
        m.put("tibialis", "tibial anterior");
        m.put("peroneals", "peroneos");
        m.put("ankle", "tobillo");
        m.put("ankles", "tobillos");
        m.put("heel", "talón");
        m.put("heels", "talones");
        m.put("toe", "punta de los pies");
        m.put("toes", "punta de los pies");
        m.put("feet", "pies");
        m.put("foot", "pie");
        m.put("abdominal", "abdominal");
        m.put("ab", "abdominal");
        m.put("abs", "abdomen");
        m.put("oblique", "oblicuo");
        m.put("obliques", "oblicuos");
        m.put("neck", "cuello");
        m.put("head", "cabeza");
        m.put("face", "facial");
        m.put("body", "corporal");
        m.put("muscle", "muscular");
        m.put("pelvic", "pélvico");
        m.put("core", "core");
        m.put("bench", "en banco");
        m.put("benches", "bancos");
        m.put("wall", "en pared");
        m.put("chair", "en silla");
        m.put("box", "en cajón");
        m.put("stepbox", "en escalón");
        m.put("platform", "en plataforma");
        m.put("board", "en tabla");
        m.put("rack", "en soporte");
        m.put("cage", "en jaula");
        m.put("ball", "con balón");
        m.put("bosu", "en BOSU");
        m.put("wheel", "con rueda");
        m.put("towel", "con toalla");
        m.put("tire", "con neumático");
        m.put("bike", "bicicleta");
        m.put("bicycle", "bicicleta");
        m.put("treadmill", "cinta");
        m.put("elliptical", "elíptica");
        m.put("stepmill", "escaladora");
        m.put("ergometer", "ergómetro");
        m.put("skierg", "ergómetro de esquí");
        m.put("skier", "esquiador");
        m.put("ski", "esquí");
        m.put("ring", "en anillas");
        m.put("rings", "en anillas");
        m.put("strap", "con correa");
        m.put("straps", "con correas");
        m.put("stirrups", "con estribos");
        m.put("handle", "agarre");
        m.put("attachment", "");
        m.put("pad", "con apoyo");
        m.put("gripper", "pinza de agarre");
        m.put("bar", "en barra");
        m.put("bars", "en barras");
        m.put("rope", "con cuerda");
        m.put("ropes", "con cuerdas");
        m.put("machine", "en máquina");
        m.put("cambered", "barra curvada");
        m.put("ez", "barra Z");
        m.put("sz", "barra Z");
        m.put("staircase", "en escalera");
        m.put("air", "en el aire");
        m.put("yoga", "yoga");
        m.put("pilates", "pilates");
        m.put("kipping", "con impulso");
        m.put("hyper", "hiperextensión");
        m.put("vertical", "vertical");
        m.put("horizontal", "horizontal");
        m.put("upright", "vertical");
        m.put("angled", "angulado");
        m.put("angle", "ángulo");
        m.put("two", "bilateral");
        m.put("both", "ambos");
        m.put("twin", "doble");
        m.put("three", "tres");
        m.put("multiple", "múltiple");
        m.put("grip", "agarre");
        m.put("gripless", "sin agarre");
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
        m.put("full", "completo");
        m.put("half", "medio");
        m.put("quarter", "parcial");
        m.put("semi", "semi");
        m.put("short", "corto");
        m.put("big", "amplio");
        m.put("lower", "inferior");
        m.put("upper", "superior");
        m.put("middle", "medio");
        m.put("inner", "interno");
        m.put("inside", "interno");
        m.put("outer", "externo");
        m.put("outside", "externo");
        m.put("internal", "interno");
        m.put("external", "externo");
        m.put("forward", "hacia adelante");
        m.put("backward", "hacia atrás");
        m.put("behind", "detrás");
        m.put("above", "encima");
        m.put("under", "debajo");
        m.put("between", "entre");
        m.put("apart", "separado");
        m.put("against", "contra");
        m.put("through", "a través");
        m.put("around", "alrededor");
        m.put("over", "sobre");
        m.put("off", "fuera");
        m.put("out", "hacia afuera");
        m.put("up", "arriba");
        m.put("ups", "elevaciones");
        m.put("down", "abajo");
        m.put("left", "izquierdo");
        m.put("right", "derecho");
        m.put("stiff", "piernas rígidas");
        m.put("split", "dividido");
        m.put("elevated", "elevado");
        m.put("outstretched", "extendido");
        m.put("extended", "extendido");
        m.put("raised", "elevado");
        m.put("clasped", "entrelazadas");
        m.put("astride", "separado");
        m.put("facing", "mirando");
        m.put("bent", "flexionado");
        m.put("drop", "caída");
        m.put("pin", "con pasador");
        m.put("plus", "plus");
        m.put("point", "apoyos");
        m.put("degrees", "grados");
        m.put("figure", "figura");
        m.put("reps", "repeticiones");
        m.put("can", "lata");
        m.put("breeding", "apertura");
        m.put("supper", "superior");
        m.put("keens", "rodillas");
        m.put("depresor", "depresor");
        m.put("retractor", "retractor");
        m.put("march", "marcha");
        m.put("hops", "saltitos");
        m.put("step", "escalón");
        m.put("catch", "recepción");
        m.put("pass", "pase");
        m.put("drag", "arrastre");
        m.put("crawl", "desplazamiento");
        m.put("climb", "escalada");
        m.put("climber", "escalador");
        m.put("swimmer", "nado");
        m.put("skater", "patinador");
        m.put("boxing", "boxeo");
        m.put("hook", "gancho");
        m.put("judo", "judo");
        m.put("tilt", "inclinación");
        m.put("lean", "inclinación");
        m.put("reach", "alcance");
        m.put("touch", "toque");
        m.put("touchers", "toques");
        m.put("tap", "toque");
        m.put("hug", "abrazo");
        m.put("squeeze", "compresión");
        m.put("clap", "palmada");
        m.put("clapping", "con palmada");
        m.put("flip", "giro");
        m.put("slide", "deslizamiento");
        m.put("drive", "impulso");
        m.put("fallout", "extensión suspendida");
        m.put("release", "liberación");
        m.put("abductor", "abductor");
        m.put("adductor", "aductor");
        m.put("pronation", "pronación");
        m.put("pronate", "pronación");
        m.put("supination", "supinación");
        m.put("rocking", "balanceo");
        m.put("circles", "círculos");
        m.put("circular", "circular");
        m.put("cycle", "ciclo");
        m.put("saw", "sierra");
        m.put("seesaw", "balancín");
        m.put("windmill", "molino");
        m.put("knife", "navaja");
        m.put("wipers", "limpiaparabrisas");
        m.put("pike", "en V");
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
        m.put("star", "estrella");
        m.put("clock", "reloj");
        m.put("pyramid", "pirámide");
        m.put("elevator", "elevador");
        m.put("monster", "monstruo");
        m.put("prisoner", "manos en la nuca");
        m.put("waiter", "camarero");
        m.put("maltese", "maltés");
        m.put("russian", "ruso");
        m.put("cuban", "cubano");
        m.put("french", "francés");
        m.put("curtsey", "cruzado");
        m.put("rocky", "Rocky");
        m.put("janda", "Janda");
        m.put("gironda", "Gironda");
        m.put("thibaudeau", "Thibaudeau");
        m.put("london", "Londres");
        m.put("hyght", "Hyght");
        m.put("stalder", "Stalder");
        m.put("kayak", "kayak");
        m.put("bowling", "bolos");
        m.put("pirate", "pirata");
        m.put("slingers", "honda");
        m.put("potty", "profundo");
        m.put("blaster", "intenso");
        m.put("crusher", "francés");
        m.put("skull", "francés");
        m.put("iron", "hierro");
        m.put("hack", "hack");
        m.put("sissy", "sissy");
        m.put("pistol", "pistola");
        m.put("zercher", "Zercher");
        m.put("jefferson", "Jefferson");
        m.put("rotational", "rotacional");
        m.put("rotary", "rotativo");
        m.put("rotate", "rotación");
        m.put("flexor", "flexor");
        m.put("squatting", "en sentadilla");
        m.put("sit", "sentado");
        m.put("with", "con");
        m.put("on", "en");
        m.put("to", "para");
        m.put("from", "de");
        m.put("and", "y");
        m.put("of", "de");
        m.put("in", "");
        m.put("into", "en");
        m.put("the", "");
        m.put("a", "");
        m.put("olympic", "olímpico");
        m.put("v", "V");
        m.put("t", "T");
        m.put("y", "Y");
        m.put("l", "L");
        m.put("w", "W");
        return m;
    }
}
