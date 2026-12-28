package com.fitraa.domain.exercise;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Smart PT-BR + EN exercise search & regional/popular Brazilian gym alias engine.
 *
 * <p>Ensures users can search using accents or without accents, with or without hyphens/punctuation,
 * singular or plural, and using popular, conventional, or regional Brazilian names
 * (e.g. "triceps frances", "triceps testa", "serrote", "voador", "peck deck", "puxador",
 * "pulley frente", "burrinho", "canivete", "apoio", "stiff", "rdl", "cadeirinha").
 * One exercise naturally maps to every alias that matches its movement pattern, anatomy, and equipment.
 */
public final class ExerciseSearchAliasEngine {

    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");
    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]+");

    private static final Set<String> PT_STOP_WORDS = Set.of(
            "de", "da", "do", "das", "dos", "na", "no", "nas", "nos",
            "em", "com", "para", "por", "a", "o", "as", "os", "e"
    );

    private static final Map<String, String> CANONICAL_STEMS = Map.ofEntries(
            Map.entry("halteres", "halter"),
            Map.entry("ombros", "ombro"),
            Map.entry("pernas", "perna"),
            Map.entry("bracos", "braco"),
            Map.entry("antebracos", "antebraco"),
            Map.entry("gluteos", "gluteo"),
            Map.entry("panturrilhas", "panturrilha"),
            Map.entry("abdominais", "abdominal"),
            Map.entry("flexoes", "flexao"),
            Map.entry("elevacoes", "elevacao"),
            Map.entry("extensoes", "extensao"),
            Map.entry("puxadas", "puxada"),
            Map.entry("remadas", "remada"),
            Map.entry("roscas", "rosca"),
            Map.entry("agachamentos", "agachamento"),
            Map.entry("supinos", "supino"),
            Map.entry("crucifixos", "crucifixo"),
            Map.entry("paralelas", "paralela"),
            Map.entry("elasticos", "elastico"),
            Map.entry("maquinas", "maquina"),
            Map.entry("aparelhos", "aparelho"),
            Map.entry("cabos", "cabo"),
            Map.entry("polias", "polia"),
            Map.entry("barras", "barra"),
            Map.entry("anilhas", "anilha"),
            Map.entry("bancos", "banco"),
            Map.entry("francesa", "frances"),
            Map.entry("invertido", "inverso"),
            Map.entry("invertida", "inverso"),
            Map.entry("inversa", "inverso"),
            Map.entry("sentado", "sentada"),
            Map.entry("deitado", "deitada"),
            Map.entry("inclinado", "inclinada"),
            Map.entry("declinado", "declinada"),
            Map.entry("fechada", "fechado"),
            Map.entry("aberta", "aberto"),
            Map.entry("curvado", "curvada"),
            Map.entry("articulado", "articulada"),
            Map.entry("concentrado", "concentrada"),
            Map.entry("alternado", "alternada"),
            Map.entry("tricep", "triceps"),
            Map.entry("bicep", "biceps"),
            Map.entry("quadricep", "quadriceps"),
            Map.entry("flyes", "fly"),
            Map.entry("pushups", "pushup"),
            Map.entry("pullups", "pullup"),
            Map.entry("chinups", "chinup"),
            Map.entry("pulldowns", "pulldown"),
            Map.entry("pushdowns", "pushdown"),
            Map.entry("lunges", "lunge"),
            Map.entry("squats", "squat"),
            Map.entry("curls", "curl"),
            Map.entry("rows", "row"),
            Map.entry("crunches", "crunch"),
            Map.entry("dips", "dip"),
            Map.entry("shrugs", "shrug"),
            Map.entry("planks", "plank"),
            Map.entry("raises", "raise")
    );

    private ExerciseSearchAliasEngine() {
    }

    /**
     * Strips accents, lowercases, replaces hyphens/punctuation with spaces, and collapses whitespace.
     */
    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String decomposed = Normalizer.normalize(raw.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        String noAccents = COMBINING_MARKS.matcher(decomposed).replaceAll("");
        return NON_ALNUM.matcher(noAccents).replaceAll(" ").trim();
    }

    /**
     * Canonicalizes a single normalized token (plural -> singular / gendered -> canonical).
     */
    public static String canonicalizeToken(String token) {
        if (token == null || token.isEmpty()) {
            return "";
        }
        return CANONICAL_STEMS.getOrDefault(token, token);
    }

    /**
     * Tokenizes a user search query ignoring accents, hyphens, punctuation, and filler prepositions.
     */
    public static List<String> tokenizeQuery(String rawQuery) {
        String norm = normalize(rawQuery);
        if (norm.isEmpty()) {
            return List.of();
        }
        String[] parts = norm.split(" ");
        List<String> filtered = new ArrayList<>(parts.length);
        for (String p : parts) {
            if (p.isEmpty()) continue;
            if (PT_STOP_WORDS.contains(p)) continue;
            filtered.add(canonicalizeToken(p));
        }
        if (filtered.isEmpty()) {
            for (String p : parts) {
                if (!p.isEmpty()) {
                    filtered.add(canonicalizeToken(p));
                }
            }
        }
        return filtered;
    }

    /**
     * Builds the space-separated PT-BR popular, conventional, and regional aliases for an exercise.
     */
    public static String buildAliases(
            String namePt,
            String nameEn,
            String bodyPart,
            String targetMuscle,
            String equipment
    ) {
        String en = normalize(nameEn);
        String pt = normalize(namePt);
        String bp = normalize(bodyPart);
        String tm = normalize(targetMuscle);
        String eq = normalize(equipment);
        String combined = en + " " + pt;

        Set<String> aliases = new LinkedHashSet<>();

        // ==================== TRÍCEPS ====================
        boolean isTriceps = tm.contains("tricep") || combined.contains("tricep");
        if (isTriceps) {
            add(aliases, "triceps", "braco", "tchauzinho", "parte de tras do braco");
            if (containsAny(en, "overhead", "french", "behind head", "seated triceps extension",
                    "standing triceps extension", "seated tricep extension", "standing tricep extension")
                    || (en.contains("tricep") && en.contains("extension") && !en.contains("lying") && !en.contains("decline") && !en.contains("incline") && !en.contains("kickback"))) {
                add(aliases, "triceps frances", "frances", "francesa", "triceps francesa",
                        "extensao acima da cabeca", "triceps nuca", "triceps acima da cabeca", "rosca francesa");
            }
            if (containsAny(en, "lying tricep", "lying triceps", "skull", "nose breaker", "decline triceps extension", "incline triceps extension")
                    || pt.contains("testa")) {
                add(aliases, "triceps testa", "testa", "quebra cranio", "skullcrusher", "skull crusher",
                        "extensao deitada", "triceps deitado");
            }
            if (containsAny(en, "pushdown", "pressdown")
                    || (eq.contains("cable") && en.contains("tricep") && !en.contains("overhead") && !en.contains("lying") && !en.contains("kickback"))) {
                add(aliases, "triceps polia", "triceps pulley", "triceps cabo", "triceps corda",
                        "triceps barra", "triceps puxador", "pulley triceps", "extensao na polia", "pushdown");
            }
            if (en.contains("rope") && isTriceps) {
                add(aliases, "triceps corda", "corda polia");
            }
            if (en.contains("kickback")) {
                add(aliases, "triceps coice", "coice", "coice triceps", "patada", "kickback");
            }
            if (en.contains("dip")) {
                add(aliases, "mergulho", "paralela", "paralelas", "triceps banco", "banco", "fundo", "barras paralelas");
            }
            if (en.contains("close grip") && en.contains("bench")) {
                add(aliases, "supino fechado", "supino pegada fechada", "supino triceps");
            }
            if (en.contains("diamond") || (en.contains("close") && en.contains("push up"))) {
                add(aliases, "flexao diamante", "apoio diamante", "flexao fechada", "flexao triangulo", "flexao triceps");
            }
            if (en.contains("jm press")) {
                add(aliases, "jm press", "supino testa");
            }
        }

        // ==================== BÍCEPS E ANTEBRAÇO ====================
        boolean isBiceps = tm.contains("bicep") || combined.contains("bicep");
        if (isBiceps) {
            add(aliases, "biceps", "braco", "rosca", "muque");
            if (en.contains("hammer")) {
                add(aliases, "rosca martelo", "martelo", "pegada neutra", "biceps martelo", "braquiorradial");
            }
            if (en.contains("preacher")) {
                add(aliases, "rosca scott", "banco scott", "scott", "rosca pregador", "pregador", "biceps scott");
            }
            if (en.contains("concentration")) {
                add(aliases, "rosca concentrada", "concentrada", "biceps concentrado");
            }
            if (en.contains("spider")) {
                add(aliases, "rosca spider", "rosca aranha", "aranha");
            }
            if (en.contains("zottman")) {
                add(aliases, "rosca zottman", "zottman");
            }
            if (en.contains("incline") && en.contains("curl")) {
                add(aliases, "rosca inclinada", "rosca banco inclinado", "biceps inclinado");
            }
            if (en.contains("reverse") && en.contains("curl")) {
                add(aliases, "rosca inversa", "rosca invertida", "pegada pronada", "antebraco");
            }
            if (en.contains("drag curl")) {
                add(aliases, "rosca arrastada", "drag curl");
            }
            if (en.contains("curl") && !en.contains("hammer") && !en.contains("preacher")
                    && !en.contains("concentration") && !en.contains("reverse") && !en.contains("wrist")) {
                add(aliases, "rosca direta", "rosca biceps");
                if (eq.contains("dumbbell")) {
                    add(aliases, "rosca alternada", "rosca com halter", "rosca halteres");
                }
                if (eq.contains("barbell") || eq.contains("ez barbell")) {
                    add(aliases, "rosca barra", "rosca barra reta", "rosca barra w");
                }
                if (eq.contains("cable")) {
                    add(aliases, "rosca polia", "rosca cabo", "rosca baixa", "biceps na polia");
                }
            }
            if (en.contains("21")) {
                add(aliases, "rosca 21", "metodo 21");
            }
        }
        if (tm.contains("forearm") || bp.contains("lower arms") || en.contains("wrist")) {
            add(aliases, "antebraco", "punho", "pegada", "grip");
            if (en.contains("wrist curl") || en.contains("wrist roller")) {
                add(aliases, "rosca punho", "flexao de punho", "extensao de punho", "rolo de punho");
            }
            if (en.contains("reverse") && en.contains("curl")) {
                add(aliases, "rosca inversa", "rosca invertida");
            }
        }

        // ==================== PEITORAL ====================
        boolean isChest = bp.equals("chest") || tm.contains("pectoral");
        if (isChest) {
            add(aliases, "peito", "peitoral");
            if (en.contains("bench press")) {
                add(aliases, "supino");
                if (en.contains("incline")) {
                    add(aliases, "supino inclinado", "peito superior", "supino superior");
                } else if (en.contains("decline")) {
                    add(aliases, "supino declinado", "peito inferior", "supino inferior");
                } else {
                    add(aliases, "supino reto", "supino horizontal");
                }
                if (en.contains("close grip")) {
                    add(aliases, "supino fechado", "pegada fechada");
                }
            }
            if (en.contains("chest press")) {
                add(aliases, "supino maquina", "supino articulado", "supino sentado", "chest press", "supino reto");
                if (en.contains("incline")) add(aliases, "supino inclinado");
                if (en.contains("decline")) add(aliases, "supino declinado");
            }
            if (en.contains("pec deck") || en.contains("butterfly")
                    || ((eq.contains("leverage") || eq.contains("machine")) && containsAny(en, "fly", "flye", "pec"))) {
                add(aliases, "voador", "peck deck", "pec deck", "peckdeck", "borboleta",
                        "crucifixo maquina", "crucifixo sentado", "fly maquina");
            }
            if (containsAny(en, "fly", "flye", "cross over", "crossover")) {
                add(aliases, "crucifixo", "abertura", "abertura peitoral", "fly");
                if (eq.contains("cable")) {
                    add(aliases, "crossover", "cross over", "cross", "polia cruzada", "crucifixo polia", "crucifixo cabo");
                }
            }
            if (en.contains("push up") || en.contains("pushup")) {
                add(aliases, "flexao", "flexao de braco", "apoio", "apoio de frente",
                        "marinheiro", "pushup", "push up", "calistenia peito");
            }
            if (en.contains("pullover") || en.contains("pull over")) {
                add(aliases, "pullover", "pull over", "pulover");
            }
            if (en.contains("dip")) {
                add(aliases, "mergulho", "paralela", "paralelas", "fundo", "mergulho peito");
            }
            if (en.contains("svend")) {
                add(aliases, "svend press", "supino anilha", "press de anilha");
            }
        }

        // ==================== COSTAS, TRAPÉZIO E LOMBAR ====================
        boolean isBack = bp.equals("back") || tm.contains("lat") || tm.contains("upper back") || tm.contains("trap") || tm.contains("spine");
        if (isBack) {
            add(aliases, "costas", "dorsal", "dorsais");
            if (containsAny(en, "lat pulldown", "front pulldown", "pulldown", "pull down")
                    && !en.contains("straight arm") && !en.contains("pushdown")) {
                add(aliases, "puxada alta", "puxada frontal", "puxada frente", "puxador",
                        "pulley", "pulley frente", "pulley costas", "puxada aberta", "puxada fechada",
                        "puxada triangulo", "puxada supinada", "lat pulldown", "pulldown");
            }
            if (en.contains("straight arm") || (en.contains("pullover") && isBack)) {
                add(aliases, "pulldown", "pull down", "puxada braco reto", "pullover na polia", "pullover polia", "puxada corda");
            }
            if (containsAny(en, "pull up", "pullup", "chin up", "chinup")) {
                add(aliases, "barra fixa", "barra", "pullup", "chinup", "puxada na barra", "calistenia costas");
                if (en.contains("chin")) {
                    add(aliases, "barra supinada", "barra fechada", "chin up");
                } else {
                    add(aliases, "barra pronada", "barra aberta", "pull up");
                }
            }
            if (en.contains("seated row") || (en.contains("low row") && eq.contains("cable"))) {
                add(aliases, "remada baixa", "remada sentada", "remada triangulo",
                        "remada fechada", "remada polia", "remada maquina", "remada articulada");
            }
            if (en.contains("bent over row") || en.contains("barbell row")) {
                add(aliases, "remada curvada", "remada inclinada", "remada barra", "remada livre");
            }
            if (containsAny(en, "one arm", "single arm") && en.contains("row")) {
                add(aliases, "remada serrote", "serrote", "remada unilateral", "remada banco", "remada halter");
            }
            if (containsAny(en, "t bar", "tbar")) {
                add(aliases, "remada cavalinho", "cavalinho", "barra t", "remada t");
            }
            if (en.contains("inverted row") || en.contains("australian")) {
                add(aliases, "remada australiana", "remada invertida", "remada barra baixa", "australiana");
            }
            if (en.contains("deadlift") && !en.contains("romanian") && !en.contains("stiff")) {
                add(aliases, "levantamento terra", "terra", "deadlift", "terra tradicional", "terra convencional");
                if (en.contains("sumo")) add(aliases, "terra sumo", "sumo");
                if (en.contains("trap bar")) add(aliases, "barra hexagonal", "hex bar");
            }
            if (en.contains("rack pull")) {
                add(aliases, "meio terra", "rack pull", "terra parcial");
            }
            if (en.contains("shrug") || tm.contains("trap")) {
                add(aliases, "encolhimento", "encolhimento de ombros", "trapezio", "encolhimento trapezio");
            }
            if (containsAny(en, "hyperextension", "back extension")) {
                add(aliases, "hiperextensao", "banco romano", "extensao lombar", "lombar", "extensao de tronco");
            }
            if (en.contains("superman")) {
                add(aliases, "superman", "super homem", "lombar solo");
            }
        }

        // ==================== OMBROS ====================
        boolean isShoulders = bp.equals("shoulders") || tm.contains("delt");
        if (isShoulders) {
            add(aliases, "ombro", "ombros", "deltoide", "deltoides");
            if (containsAny(en, "shoulder press", "overhead press", "military press", "arnold press")) {
                add(aliases, "desenvolvimento", "desenvolvimento militar", "militar",
                        "desenvolvimento ombro", "press militar", "press ombro");
                if (en.contains("arnold")) {
                    add(aliases, "desenvolvimento arnold", "arnold", "press arnold");
                }
            }
            if (en.contains("lateral raise")) {
                add(aliases, "elevacao lateral", "abducao de ombro", "ombro lateral", "lateral ombro");
            }
            if (en.contains("front raise")) {
                add(aliases, "elevacao frontal", "ombro anterior", "frontal ombro");
            }
            if (containsAny(en, "reverse fly", "rear delt", "rear fly")) {
                add(aliases, "crucifixo inverso", "crucifixo invertido", "voador inverso",
                        "voador invertido", "peck deck inverso", "posterior de ombro", "deltoide posterior");
            }
            if (en.contains("upright row")) {
                add(aliases, "remada alta", "puxada alta ombro", "trapezio");
            }
            if (en.contains("face pull")) {
                add(aliases, "face pull", "facepull", "puxada rosto", "puxada na testa",
                        "posterior de ombro", "manguito");
            }
            if (containsAny(en, "external rotation", "internal rotation", "rotator")) {
                add(aliases, "rotacao externa", "rotacao interna", "manguito", "manguito rotador", "aquecimento ombro");
            }
        }

        // ==================== PERNAS E GLÚTEOS ====================
        boolean isLegs = bp.equals("upper legs") || containsAny(tm, "quad", "hamstring", "glute", "adductor", "abductor");
        if (isLegs) {
            add(aliases, "perna", "pernas", "coxa", "inferiores");
            if (tm.contains("quad")) add(aliases, "quadriceps", "anterior de coxa", "frente da coxa");
            if (tm.contains("hamstring")) add(aliases, "posterior", "posterior de coxa", "isquiotibiais", "atras da coxa");
            if (tm.contains("glute")) add(aliases, "gluteo", "gluteos", "bumbum");
            if (tm.contains("adductor")) add(aliases, "adutor", "adutores", "interno de coxa", "parte interna da coxa", "cadeira adutora");
            if (tm.contains("abductor")) add(aliases, "abdutor", "abdutores", "gluteo medio", "cadeira abdutora");

            if (en.contains("squat")) {
                add(aliases, "agachamento", "agachar");
                if (en.contains("hack")) add(aliases, "agachamento hack", "hack", "hack machine", "maquina hack");
                if (en.contains("bulgarian") || en.contains("split squat")) {
                    add(aliases, "agachamento bulgaro", "bulgaro", "afundo bulgaro", "agachamento unilateral");
                }
                if (en.contains("goblet")) add(aliases, "agachamento goblet", "goblet", "calice", "taca");
                if (en.contains("front squat")) add(aliases, "agachamento frontal", "frontal");
                if (en.contains("sumo")) add(aliases, "agachamento sumo", "sumo", "agachamento aberto");
                if (en.contains("sissy")) add(aliases, "agachamento sissy", "sissy");
                if (en.contains("pistol") || en.contains("single leg squat")) add(aliases, "agachamento pistola", "pistol");
                if (eq.contains("smith")) add(aliases, "agachamento smith", "agachamento guiado", "barra guiada");
                if (eq.contains("barbell") && !en.contains("front") && !en.contains("hack") && !en.contains("split")) {
                    add(aliases, "agachamento livre", "agachamento barra", "agachamento tradicional");
                }
            }
            if (en.contains("wall sit")) {
                add(aliases, "cadeirinha", "cadeira isometrica", "agachamento na parede");
            }
            if (en.contains("leg press")) {
                add(aliases, "leg press", "legpress", "leg 45", "leg horizontal", "leg", "prensa de pernas");
            }
            if (en.contains("leg extension")) {
                add(aliases, "cadeira extensora", "extensora", "extensao de joelhos", "extensao de pernas", "maquina extensora");
            }
            if (en.contains("lying leg curl")) {
                add(aliases, "mesa flexora", "flexora deitada", "flexora deitado", "flexora", "posterior deitado");
            }
            if (en.contains("seated leg curl")) {
                add(aliases, "cadeira flexora", "flexora sentada", "flexora sentado", "flexora", "posterior sentado");
            }
            if (containsAny(en, "standing leg curl", "kneeling leg curl", "leg curl")) {
                add(aliases, "flexora", "flexora em pe", "flexora unilateral", "flexora vertical", "flexao de joelho");
            }
            if (containsAny(en, "romanian deadlift", "stiff", "straight leg deadlift")) {
                add(aliases, "stiff", "rdl", "levantamento terra romeno", "terra romeno", "romeno", "posterior de coxa");
            }
            if (en.contains("hip thrust")) {
                add(aliases, "elevacao pelvica", "hip thrust", "hipthrust", "elevacao de quadril", "gluteo barra", "banco gluteo");
            }
            if (en.contains("glute bridge") || en.contains("hip bridge")) {
                add(aliases, "ponte", "ponte de gluteo", "elevacao pelvica solo", "elevacao de quadril");
            }
            if (en.contains("lunge")) {
                add(aliases, "afundo", "passada", "avanco", "lunge", "passada andando", "recuo");
            }
            if (en.contains("step up") || en.contains("stepup")) {
                add(aliases, "step up", "stepup", "subida no banco", "subida na caixa", "degrau");
            }
            if (containsAny(en, "hip abduction", "abductor")) {
                add(aliases, "cadeira abdutora", "abdutora", "abducao de quadril");
            }
            if (containsAny(en, "hip adduction", "adductor")) {
                add(aliases, "cadeira adutora", "adutora", "aducao de quadril");
            }
            if (containsAny(en, "kickback", "donkey kick", "glute kick", "hip extension")) {
                add(aliases, "coice gluteo", "gluteo na polia", "gluteo polia", "gluteo cabo",
                        "gluteo 4 apoios", "quatro apoios", "coice na polia", "caneleira", "coice");
            }
            if (en.contains("good morning")) {
                add(aliases, "bom dia", "good morning", "goodmorning");
            }
            if (en.contains("nordic")) {
                add(aliases, "flexao nordica", "nordico", "nordica");
            }
        }

        // ==================== PANTURRILHAS ====================
        if (bp.equals("lower legs") || tm.contains("calves") || en.contains("calf")) {
            add(aliases, "panturrilha", "panturrilhas", "gemeos", "batata da perna", "elevacao de calcanhar");
            if (en.contains("seated")) add(aliases, "panturrilha sentada", "panturrilha sentado", "gemeos sentado", "soleo");
            if (en.contains("standing")) add(aliases, "panturrilha em pe", "gemeos em pe", "gastrocnemio");
            if (en.contains("donkey")) add(aliases, "panturrilha burrinho", "burrinho", "gemeos burrinho");
            if (en.contains("leg press") || eq.contains("sled")) add(aliases, "panturrilha leg press", "panturrilha no leg");
        }

        // ==================== ABDÔMEN E CORE ====================
        if (bp.equals("waist") || tm.contains("abs")) {
            add(aliases, "abdomen", "abdominal", "barriga", "core", "tanquinho");
            if (en.contains("side plank")) {
                add(aliases, "prancha lateral", "obliquo", "obliquos");
            } else if (en.contains("plank")) {
                add(aliases, "prancha", "prancha isometrica", "prancha abdominal");
            }
            if (containsAny(en, "crunch", "sit up", "situp")) {
                add(aliases, "abdominal supra", "abdominal reto", "abdominal tradicional", "crunch", "supra");
            }
            if (containsAny(en, "leg raise", "knee raise", "reverse crunch")) {
                add(aliases, "abdominal infra", "infra", "elevacao de pernas", "abdomen inferior");
            }
            if (en.contains("bicycle") || en.contains("cross body")) {
                add(aliases, "abdominal bicicleta", "bicicleta", "abdominal cruzado", "obliquo");
            }
            if (en.contains("russian twist")) {
                add(aliases, "torcao russa", "abdominal russo", "giro russo", "obliquo");
            }
            if (containsAny(en, "wheel", "rollout", "rollerout")) {
                add(aliases, "roda abdominal", "rodinha", "ab wheel", "abwheel", "rolo abdominal");
            }
            if (en.contains("dead bug")) {
                add(aliases, "dead bug", "deadbug", "inseto morto", "estabilizacao lombar");
            }
            if (en.contains("mountain climber")) {
                add(aliases, "escalador", "alpinista", "corrida no solo", "mountain climber");
            }
            if (en.contains("wood chop") || en.contains("woodchop")) {
                add(aliases, "lenhador", "corte na polia", "obliquo polia");
            }
            if (en.contains("pallof")) {
                add(aliases, "pallof press", "pallof", "anti rotacao");
            }
            if (containsAny(en, "v up", "vup", "jackknife")) {
                add(aliases, "abdominal canivete", "canivete", "abdominal remador", "remador");
            }
        }

        // ==================== CARDIO E FUNCIONAL ====================
        if (bp.equals("cardio") || tm.contains("cardiovascular")) {
            add(aliases, "cardio", "aerobico", "condicionamento", "queima calorica");
            if (en.contains("jumping jack")) add(aliases, "polichinelo");
            if (en.contains("burpee")) add(aliases, "burpee", "burpi");
            if (en.contains("jump rope") || en.contains("skipping")) add(aliases, "pular corda", "corda");
            if (containsAny(en, "run", "sprint", "jog")) add(aliases, "corrida", "esteira", "correr", "trote");
            if (containsAny(en, "bike", "cycling", "cycle")) add(aliases, "bicicleta", "bike", "ergometrica", "spinning");
            if (en.contains("elliptical")) add(aliases, "eliptico", "transport");
            if (en.contains("stepmill") || en.contains("stair")) add(aliases, "escada", "simulador de escada");
        }
        if (en.contains("kettlebell") && en.contains("swing")) {
            add(aliases, "balanco kettlebell", "swing", "kettlebell swing");
        }
        if (en.contains("box jump")) {
            add(aliases, "salto na caixa", "box jump", "boxjump", "pliometria");
        }

        // ==================== SINÔNIMOS DE EQUIPAMENTOS ====================
        if (eq.equals("barbell") || eq.equals("olympic barbell")) {
            add(aliases, "barra", "barra livre", "barra olimpica");
        } else if (eq.equals("ez barbell")) {
            add(aliases, "barra w", "barra ez", "barra z", "barra");
        } else if (eq.equals("dumbbell")) {
            add(aliases, "halter", "halteres", "peso livre");
        } else if (eq.equals("cable")) {
            add(aliases, "polia", "cabo", "pulley", "cross");
        } else if (eq.equals("leverage machine") || eq.equals("sled machine")) {
            add(aliases, "maquina", "aparelho", "articulada", "articulado");
        } else if (eq.equals("smith machine")) {
            add(aliases, "smith", "barra guiada", "guiado", "maquina");
        } else if (eq.equals("body weight")) {
            add(aliases, "peso corporal", "peso do corpo", "calistenia", "casa", "sem aparelho", "livre");
        } else if (eq.equals("band") || eq.equals("resistance band")) {
            add(aliases, "elastico", "faixa elastica", "miniband", "superband", "borracha", "casa");
        } else if (eq.equals("kettlebell")) {
            add(aliases, "kettlebell", "ketlebell", "peso russo");
        } else if (eq.equals("stability ball")) {
            add(aliases, "bola suica", "bola pilates", "fitball");
        } else if (eq.equals("medicine ball")) {
            add(aliases, "bola medicinal", "medicine ball");
        } else if (eq.equals("wheel roller")) {
            add(aliases, "rodinha", "roda abdominal", "ab wheel");
        } else if (eq.equals("assisted")) {
            add(aliases, "graviton", "assistido", "maquina assistida");
        }

        // Add canonicalized forms of every alias token so singular/plural/gender always matches
        Set<String> expanded = new LinkedHashSet<>();
        for (String phrase : aliases) {
            String clean = normalize(phrase);
            if (!clean.isEmpty()) {
                expanded.add(clean);
                String[] words = clean.split(" ");
                for (String w : words) {
                    String canon = canonicalizeToken(w);
                    if (!canon.isEmpty() && !canon.equals(w)) {
                        expanded.add(canon);
                    }
                }
            }
        }
        return String.join(" ", expanded);
    }

    /**
     * Builds the full searchable normalized document (namePt + nameEn + metadata + popular/regional aliases + canonical tokens).
     */
    public static String buildSearchDocument(
            String namePt,
            String nameEn,
            String bodyPart,
            String targetMuscle,
            String equipment
    ) {
        String base = normalize(
                safe(namePt) + " " + safe(nameEn) + " " + safe(targetMuscle) + " " + safe(bodyPart) + " " + safe(equipment)
        );
        String aliases = buildAliases(namePt, nameEn, bodyPart, targetMuscle, equipment);
        StringBuilder sb = new StringBuilder(base.length() + aliases.length() + 64);
        sb.append(base);
        if (!aliases.isEmpty()) {
            sb.append(' ').append(aliases);
        }
        // Add canonical stems for all tokens in base namePt/nameEn
        for (String w : base.split(" ")) {
            String canon = canonicalizeToken(w);
            if (!canon.isEmpty() && !canon.equals(w)) {
                sb.append(' ').append(canon);
            }
        }
        // Add collapsed space-free version of namePt & nameEn for hyphen/compound queries (e.g. "pullover", "legpress")
        String compactPt = normalize(namePt).replace(" ", "");
        String compactEn = normalize(nameEn).replace(" ", "");
        if (!compactPt.isEmpty()) sb.append(' ').append(compactPt);
        if (!compactEn.isEmpty()) sb.append(' ').append(compactEn);
        return sb.toString();
    }

    /**
     * Computes a relevance score (> 0 when all tokens match; 0 when no match).
     * Higher scores rank exact & popular-name matches at the very top of search results.
     */
    public static int scoreMatch(
            String searchDocument,
            String normalizedNamePt,
            List<String> queryTokens,
            String fullNormalizedQuery
    ) {
        if (queryTokens == null || queryTokens.isEmpty()) {
            return 1;
        }
        String paddedDoc = " " + searchDocument + " ";
        int score = 0;

        for (String tk : queryTokens) {
            if (tk.isEmpty()) continue;
            if (paddedDoc.contains(" " + tk + " ")) {
                score += 35;
            } else if (searchDocument.contains(tk)) {
                score += 18;
            } else {
                // Allow collapsed compound query token like "tricepsfrances"
                return 0;
            }
        }

        if (fullNormalizedQuery != null && !fullNormalizedQuery.isEmpty()) {
            if (normalizedNamePt.equals(fullNormalizedQuery)) {
                score += 150;
            } else if (normalizedNamePt.startsWith(fullNormalizedQuery)) {
                score += 100;
            } else if (normalizedNamePt.contains(fullNormalizedQuery)) {
                score += 75;
            } else if (paddedDoc.contains(" " + fullNormalizedQuery + " ")) {
                score += 65;
            } else if (searchDocument.contains(fullNormalizedQuery)) {
                score += 40;
            }
        }
        return score;
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) return true;
        }
        return false;
    }

    private static void add(Set<String> target, String... items) {
        for (String item : items) {
            if (item != null && !item.isBlank()) {
                target.add(item);
            }
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
