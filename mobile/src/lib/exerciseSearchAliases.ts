/**
 * Offline PT-BR popular, conventional, and regional exercise alias helper.
 * Mirrors ExerciseSearchAliasEngine.java so searching works with zero accents,
 * zero hyphens/punctuation, singular/plural variations, and Brazilian gym nicknames
 * (e.g. "triceps frances", "serrote", "voador", "puxador", "burrinho", "canivete")
 * immediately in local SQLite (~4ms) even before backend re-sync.
 */

const PT_STOP_WORDS = new Set([
  "de",
  "da",
  "do",
  "das",
  "dos",
  "na",
  "no",
  "nas",
  "nos",
  "em",
  "com",
  "para",
  "por",
  "a",
  "o",
  "as",
  "os",
  "e",
]);

const CANONICAL_STEMS: Record<string, string> = {
  halteres: "halter",
  ombros: "ombro",
  pernas: "perna",
  bracos: "braco",
  antebracos: "antebraco",
  gluteos: "gluteo",
  panturrilhas: "panturrilha",
  abdominais: "abdominal",
  flexoes: "flexao",
  elevacoes: "elevacao",
  extensoes: "extensao",
  puxadas: "puxada",
  remadas: "remada",
  roscas: "rosca",
  agachamentos: "agachamento",
  supinos: "supino",
  crucifixos: "crucifixo",
  paralelas: "paralela",
  elasticos: "elastico",
  maquinas: "maquina",
  aparelhos: "aparelho",
  cabos: "cabo",
  polias: "polia",
  barras: "barra",
  anilhas: "anilha",
  bancos: "banco",
  francesa: "frances",
  invertido: "inverso",
  invertida: "inverso",
  inversa: "inverso",
  sentado: "sentada",
  deitado: "deitada",
  inclinado: "inclinada",
  declinado: "declinada",
  fechada: "fechado",
  aberta: "aberto",
  curvado: "curvada",
  articulado: "articulada",
  concentrado: "concentrada",
  alternado: "alternada",
  tricep: "triceps",
  bicep: "biceps",
  quadricep: "quadriceps",
  flyes: "fly",
  pushups: "pushup",
  pullups: "pullup",
  chinups: "chinup",
  pulldowns: "pulldown",
  pushdowns: "pushdown",
  lunges: "lunge",
  squats: "squat",
  curls: "curl",
  rows: "row",
  crunches: "crunch",
  dips: "dip",
  shrugs: "shrug",
  planks: "plank",
  raises: "raise",
};

export function normalizeExerciseSearch(raw: string): string {
  if (!raw) return "";
  return raw
    .toLowerCase()
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .replace(/[^a-z0-9]+/g, " ")
    .trim();
}

export function canonicalizeToken(token: string): string {
  return CANONICAL_STEMS[token] ?? token;
}

export function tokenizeExerciseQuery(raw: string): string[] {
  const norm = normalizeExerciseSearch(raw);
  if (!norm) return [];
  const parts = norm.split(" ").filter(Boolean);
  const filtered = parts
    .filter((p) => !PT_STOP_WORDS.has(p))
    .map(canonicalizeToken);
  return filtered.length > 0 ? filtered : parts.map(canonicalizeToken);
}

function hasAny(haystack: string, needles: string[]): boolean {
  return needles.some((n) => haystack.includes(n));
}

export function buildLocalExerciseSearchDocument(ex: {
  namePt: string;
  nameEn: string;
  bodyPart: string;
  targetMuscle: string;
  equipment: string;
  searchAliases?: string | null;
}): string {
  const pt = normalizeExerciseSearch(ex.namePt);
  const en = normalizeExerciseSearch(ex.nameEn);
  const bp = normalizeExerciseSearch(ex.bodyPart);
  const tm = normalizeExerciseSearch(ex.targetMuscle);
  const eq = normalizeExerciseSearch(ex.equipment);
  const combined = `${en} ${pt}`;

  const extra = new Set<string>();
  const add = (...items: string[]) => {
    for (const it of items) {
      const n = normalizeExerciseSearch(it);
      if (n) extra.add(n);
    }
  };

  if (ex.searchAliases) add(ex.searchAliases);

  const isTriceps = tm.includes("tricep") || combined.includes("tricep");
  if (isTriceps) {
    add("triceps", "braco", "tchauzinho");
    if (
      hasAny(en, [
        "overhead",
        "french",
        "behind head",
        "seated triceps extension",
        "standing triceps extension",
        "seated tricep extension",
        "standing tricep extension",
      ]) ||
      (en.includes("tricep") &&
        en.includes("extension") &&
        !en.includes("lying") &&
        !en.includes("decline") &&
        !en.includes("incline") &&
        !en.includes("kickback"))
    ) {
      add(
        "triceps frances",
        "frances",
        "francesa",
        "extensao acima da cabeca",
        "triceps nuca",
        "rosca francesa"
      );
    }
    if (
      hasAny(en, [
        "lying tricep",
        "lying triceps",
        "skull",
        "nose breaker",
        "decline triceps extension",
        "incline triceps extension",
      ]) ||
      pt.includes("testa")
    ) {
      add("triceps testa", "testa", "quebra cranio", "skullcrusher", "extensao deitada");
    }
    if (
      hasAny(en, ["pushdown", "pressdown"]) ||
      (eq.includes("cable") &&
        en.includes("tricep") &&
        !en.includes("overhead") &&
        !en.includes("lying") &&
        !en.includes("kickback"))
    ) {
      add(
        "triceps polia",
        "triceps pulley",
        "triceps cabo",
        "triceps corda",
        "triceps barra",
        "triceps puxador",
        "pulley triceps"
      );
    }
    if (en.includes("kickback")) add("triceps coice", "coice", "patada", "kickback");
    if (en.includes("dip")) add("mergulho", "paralela", "triceps banco", "banco", "fundo");
    if (en.includes("close grip") && en.includes("bench")) add("supino fechado");
    if (en.includes("diamond")) add("flexao diamante", "apoio diamante", "flexao fechada");
  }

  const isBiceps = tm.includes("bicep") || combined.includes("bicep");
  if (isBiceps) {
    add("biceps", "braco", "rosca", "muque");
    if (en.includes("hammer")) add("rosca martelo", "martelo", "pegada neutra");
    if (en.includes("preacher")) add("rosca scott", "banco scott", "scott", "pregador");
    if (en.includes("concentration")) add("rosca concentrada", "concentrada");
    if (en.includes("spider")) add("rosca spider", "rosca aranha", "aranha");
    if (en.includes("zottman")) add("rosca zottman", "zottman");
    if (en.includes("incline") && en.includes("curl")) add("rosca inclinada");
    if (en.includes("reverse") && en.includes("curl")) add("rosca inversa", "rosca invertida", "antebraco");
    if (
      en.includes("curl") &&
      !en.includes("hammer") &&
      !en.includes("preacher") &&
      !en.includes("concentration") &&
      !en.includes("reverse")
    ) {
      add("rosca direta");
      if (eq.includes("dumbbell")) add("rosca alternada", "rosca halter");
      if (eq.includes("barbell")) add("rosca barra", "rosca barra w");
      if (eq.includes("cable")) add("rosca polia", "rosca cabo");
    }
  }
  if (tm.includes("forearm") || bp.includes("lower arms") || en.includes("wrist")) {
    add("antebraco", "punho", "rosca punho", "grip");
  }

  const isChest = bp === "chest" || tm.includes("pectoral");
  if (isChest) {
    add("peito", "peitoral");
    if (en.includes("bench press")) {
      add("supino");
      if (en.includes("incline")) add("supino inclinado");
      else if (en.includes("decline")) add("supino declinado");
      else add("supino reto");
    }
    if (en.includes("chest press")) add("supino maquina", "supino articulado", "supino sentado", "supino reto");
    if (
      en.includes("pec deck") ||
      en.includes("butterfly") ||
      ((eq.includes("leverage") || eq.includes("machine")) && hasAny(en, ["fly", "flye", "pec"]))
    ) {
      add("voador", "peck deck", "pec deck", "peckdeck", "borboleta", "crucifixo maquina");
    }
    if (hasAny(en, ["fly", "flye", "cross over", "crossover"])) {
      add("crucifixo", "abertura", "fly");
      if (eq.includes("cable")) add("crossover", "cross over", "cross", "polia cruzada", "crucifixo polia");
    }
    if (en.includes("push up") || en.includes("pushup")) {
      add("flexao", "flexao de braco", "apoio", "marinheiro", "pushup");
    }
    if (en.includes("pullover") || en.includes("pull over")) add("pullover", "pull over", "pulover");
    if (en.includes("dip")) add("mergulho", "paralela", "fundo");
  }

  const isBack = bp === "back" || tm.includes("lat") || tm.includes("upper back") || tm.includes("trap");
  if (isBack) {
    add("costas", "dorsal");
    if (hasAny(en, ["lat pulldown", "front pulldown", "pulldown", "pull down"]) && !en.includes("straight arm")) {
      add("puxada alta", "puxada frontal", "puxada frente", "puxador", "pulley", "pulley frente", "pulley costas");
    }
    if (en.includes("straight arm")) add("pulldown", "pull down", "puxada braco reto", "pullover polia");
    if (hasAny(en, ["pull up", "pullup", "chin up", "chinup"])) add("barra fixa", "barra", "pullup", "chinup");
    if (en.includes("seated row")) add("remada baixa", "remada sentada", "remada triangulo", "remada polia", "remada maquina");
    if (en.includes("bent over row") || en.includes("barbell row")) add("remada curvada", "remada barra");
    if (hasAny(en, ["one arm", "single arm"]) && en.includes("row")) add("remada serrote", "serrote", "remada unilateral");
    if (hasAny(en, ["t bar", "tbar"])) add("remada cavalinho", "cavalinho", "barra t");
    if (en.includes("inverted row")) add("remada australiana", "remada invertida");
    if (en.includes("deadlift") && !en.includes("romanian") && !en.includes("stiff")) {
      add("levantamento terra", "terra", "deadlift");
    }
    if (en.includes("shrug") || tm.includes("trap")) add("encolhimento", "trapezio");
    if (hasAny(en, ["hyperextension", "back extension"])) add("hiperextensao", "banco romano", "lombar");
  }

  if (bp === "shoulders" || tm.includes("delt")) {
    add("ombro", "deltoide");
    if (hasAny(en, ["shoulder press", "overhead press", "military press", "arnold press"])) {
      add("desenvolvimento", "desenvolvimento militar", "militar");
      if (en.includes("arnold")) add("desenvolvimento arnold", "arnold");
    }
    if (en.includes("lateral raise")) add("elevacao lateral", "ombro lateral");
    if (en.includes("front raise")) add("elevacao frontal");
    if (hasAny(en, ["reverse fly", "rear delt", "rear fly"])) {
      add("crucifixo inverso", "voador inverso", "posterior de ombro");
    }
    if (en.includes("upright row")) add("remada alta", "trapezio");
    if (en.includes("face pull")) add("face pull", "facepull", "puxada rosto", "manguito");
    if (hasAny(en, ["external rotation", "internal rotation"])) add("rotacao externa", "rotacao interna", "manguito");
  }

  if (bp === "upper legs" || hasAny(tm, ["quad", "hamstring", "glute", "adductor", "abductor"])) {
    add("perna", "coxa");
    if (tm.includes("quad")) add("quadriceps");
    if (tm.includes("hamstring")) add("posterior", "posterior de coxa", "isquiotibiais");
    if (tm.includes("glute")) add("gluteo", "bumbum");
    if (tm.includes("adductor")) add("adutor", "interno de coxa", "cadeira adutora");
    if (tm.includes("abductor")) add("abdutor", "gluteo medio", "cadeira abdutora");
    if (en.includes("squat")) {
      add("agachamento");
      if (en.includes("hack")) add("agachamento hack", "hack", "hack machine");
      if (en.includes("bulgarian") || en.includes("split squat")) add("agachamento bulgaro", "bulgaro");
      if (en.includes("goblet")) add("agachamento goblet", "goblet", "calice");
      if (en.includes("sumo")) add("agachamento sumo", "sumo");
      if (en.includes("sissy")) add("agachamento sissy", "sissy");
      if (eq.includes("smith")) add("agachamento smith", "barra guiada");
    }
    if (en.includes("wall sit")) add("cadeirinha", "cadeira isometrica");
    if (en.includes("leg press")) add("leg press", "legpress", "leg 45", "leg");
    if (en.includes("leg extension")) add("cadeira extensora", "extensora");
    if (en.includes("lying leg curl")) add("mesa flexora", "flexora deitada", "flexora");
    if (en.includes("seated leg curl")) add("cadeira flexora", "flexora sentada", "flexora");
    if (en.includes("leg curl")) add("flexora", "flexora em pe");
    if (hasAny(en, ["romanian deadlift", "stiff", "straight leg deadlift"])) {
      add("stiff", "rdl", "terra romeno", "romeno", "posterior");
    }
    if (en.includes("hip thrust")) add("elevacao pelvica", "hip thrust", "hipthrust");
    if (en.includes("glute bridge")) add("ponte", "ponte de gluteo", "elevacao pelvica");
    if (en.includes("lunge")) add("afundo", "passada", "avanco", "lunge");
    if (en.includes("step up") || en.includes("stepup")) add("step up", "stepup", "subida no banco");
    if (hasAny(en, ["kickback", "donkey kick"])) add("coice gluteo", "gluteo polia", "quatro apoios", "4 apoios", "caneleira");
    if (en.includes("good morning")) add("bom dia", "good morning");
    if (en.includes("nordic")) add("flexao nordica", "nordico", "nordica");
  }

  if (bp === "lower legs" || tm.includes("calves") || en.includes("calf")) {
    add("panturrilha", "gemeos", "batata da perna");
    if (en.includes("seated")) add("panturrilha sentada", "soleo");
    if (en.includes("standing")) add("panturrilha em pe");
    if (en.includes("donkey")) add("panturrilha burrinho", "burrinho");
  }

  if (bp === "waist" || tm.includes("abs")) {
    add("abdomen", "abdominal", "barriga", "core");
    if (en.includes("side plank")) add("prancha lateral", "obliquo");
    else if (en.includes("plank")) add("prancha", "prancha isometrica");
    if (hasAny(en, ["crunch", "sit up"])) add("abdominal supra", "supra", "crunch");
    if (hasAny(en, ["leg raise", "knee raise", "reverse crunch"])) add("abdominal infra", "infra", "elevacao de pernas");
    if (en.includes("bicycle")) add("abdominal bicicleta", "bicicleta");
    if (en.includes("russian twist")) add("torcao russa", "abdominal russo");
    if (hasAny(en, ["wheel", "rollout", "rollerout"])) add("roda abdominal", "rodinha", "ab wheel", "abwheel");
    if (en.includes("dead bug")) add("dead bug", "inseto morto");
    if (en.includes("mountain climber")) add("escalador", "alpinista");
    if (en.includes("wood chop") || en.includes("woodchop")) add("lenhador");
    if (en.includes("pallof")) add("pallof press", "pallof");
    if (hasAny(en, ["v up", "vup", "jackknife"])) add("abdominal canivete", "canivete", "remador");
  }

  if (bp === "cardio" || tm.includes("cardiovascular")) {
    add("cardio", "aerobico");
    if (en.includes("jumping jack")) add("polichinelo");
    if (en.includes("burpee")) add("burpee", "burpi");
    if (en.includes("jump rope")) add("pular corda", "corda");
    if (hasAny(en, ["run", "sprint", "jog"])) add("corrida", "esteira");
    if (hasAny(en, ["bike", "cycling"])) add("bicicleta", "bike", "spinning");
    if (en.includes("elliptical")) add("eliptico");
    if (en.includes("stepmill") || en.includes("stair")) add("escada");
  }

  // Equipment PT-BR aliases
  if (eq === "barbell" || eq === "olympic barbell") add("barra", "barra livre");
  else if (eq === "ez barbell") add("barra w", "barra ez", "barra");
  else if (eq === "dumbbell") add("halter", "halteres");
  else if (eq === "cable") add("polia", "cabo", "pulley", "cross");
  else if (eq === "leverage machine" || eq === "sled machine") add("maquina", "aparelho", "articulada");
  else if (eq === "smith machine") add("smith", "barra guiada");
  else if (eq === "body weight") add("peso corporal", "calistenia", "casa", "sem aparelho");
  else if (eq === "band" || eq === "resistance band") add("elastico", "faixa elastica", "miniband", "casa");
  else if (eq === "kettlebell") add("kettlebell", "ketlebell");
  else if (eq === "assisted") add("graviton", "assistido");

  const baseTokens = `${pt} ${en} ${tm} ${bp} ${eq} ${Array.from(extra).join(" ")}`
    .split(" ")
    .filter(Boolean);

  const canonTokens = new Set<string>(baseTokens);
  for (const tk of baseTokens) {
    const c = canonicalizeToken(tk);
    if (c) canonTokens.add(c);
  }
  const compactPt = pt.replace(/\s+/g, "");
  const compactEn = en.replace(/\s+/g, "");
  if (compactPt) canonTokens.add(compactPt);
  if (compactEn) canonTokens.add(compactEn);

  return `${pt} ${en} ${Array.from(extra).join(" ")} ${Array.from(canonTokens).join(" ")}`.trim();
}
