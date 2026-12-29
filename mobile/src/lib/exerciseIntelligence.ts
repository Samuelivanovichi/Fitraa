import type {
  ExerciseSnapshot,
  ExerciseSummary,
  SportFocusMode,
  WorkoutItemRole,
  WorkoutItemView,
} from "./types";

export interface BrazilSportProfile {
  code: string;
  name: string;
  shortName: string;
  category: string;
  categoryLabel: string;
  summary: string;
  physicalDemands: string[];
  manualBuilderTip: string;
  protectiveMuscles: string[];
  keywords: string[];
}

export const SPORT_FOCUS_OPTIONS: {
  value: SportFocusMode;
  label: string;
  description: string;
}[] = [
  {
    value: "PERFORMANCE_EXPLOSION",
    label: "Evoluir performance e explosão",
    description:
      "Prioriza saltar mais, correr mais rápido, força relativa, potência e mobilidade específica.",
  },
  {
    value: "INJURY_PREVENTION",
    label: "Blindar o corpo contra lesões",
    description:
      "Reforça manguito, posteriores, adutores, tornozelo/tibial e mobilidade real do seu esporte.",
  },
  {
    value: "COMPLEMENT_HYPERTROPHY",
    label: "Ganhar massa sem atrapalhar o esporte",
    description:
      "Hipertrofia equilibrada usando exercícios que também melhoram seu rendimento esportivo.",
  },
  {
    value: "IN_SEASON_MAINTENANCE",
    label: "Época de jogos / campeonatos",
    description:
      "Mantém força e explosão com menos fadiga nas pernas para você chegar inteiro nas partidas.",
  },
  {
    value: "NONE",
    label: "Apenas registrar esporte na ficha",
    description: "Mantém foco padrão da academia, usando o esporte apenas como referência.",
  },
];

export const BRAZIL_SPORTS_CATALOG: BrazilSportProfile[] = [
  {
    code: "FUTEBOL",
    name: "Futebol de Campo",
    shortName: "Futebol",
    category: "CAMPO",
    categoryLabel: "Campo e Quadra",
    summary:
      "Arrancadas de 10–30m, potência de chute, cortes rápidos e proteção de posterior, LCA e virilha.",
    physicalDemands: [
      "Arrancada e sprint repetido",
      "Potência de chute",
      "Cortes e desaceleração",
      "Prevenção de posterior, LCA e pubalgia",
    ],
    manualBuilderTip:
      "Para Futebol: inclua posteriores (stiff/flexora), unilateral (búlgaro/afundo), adutores (Copenhagen) e mobilidade de quadril.",
    protectiveMuscles: ["hamstrings", "adductors", "glutes", "calves"],
    keywords: [
      "romanian deadlift",
      "nordic",
      "leg curl",
      "bulgarian",
      "split squat",
      "lunge",
      "hip thrust",
      "step-up",
      "copenhagen",
      "adduction",
      "abduction",
      "calf",
      "pallof",
      "plank",
      "jump squat",
      "hamstring",
      "90/90",
    ],
  },
  {
    code: "FUTSAL",
    name: "Futsal / Society",
    shortName: "Futsal",
    category: "QUADRA",
    categoryLabel: "Campo e Quadra",
    summary:
      "Quadra dura, explosão curta em 5–15m, freadas bruscas, tornozelos firmes e adutores protegidos.",
    physicalDemands: [
      "Explosão curta (5–15m)",
      "Freadas bruscas em piso duro",
      "Estabilidade de tornozelo e joelho",
      "Proteção contra pubalgia e canelite",
    ],
    manualBuilderTip:
      "Para Futsal: foque em tornozelo/tibial, adutores (Copenhagen), unilateral de perna e controle excêntrico.",
    protectiveMuscles: ["calves", "adductors", "hamstrings", "glutes"],
    keywords: [
      "bulgarian",
      "split squat",
      "lunge",
      "lateral",
      "copenhagen",
      "tibialis",
      "calf",
      "romanian deadlift",
      "leg curl",
      "hip thrust",
      "abduction",
      "pallof",
      "cossack",
      "ankle",
    ],
  },
  {
    code: "VOLEI",
    name: "Vôlei / Vôlei de Praia",
    shortName: "Vôlei",
    category: "QUADRA",
    categoryLabel: "Campo e Quadra",
    summary:
      "Salto vertical explosivo, aterrissagem segura, potência de cortada/saque e saúde dos ombros.",
    physicalDemands: [
      "Salto vertical (impulsão máxima)",
      "Aterrissagem protegendo joelhos",
      "Potência de cortada e saque",
      "Estabilidade de manguito e tornozelo",
    ],
    manualBuilderTip:
      "Para Vôlei: junte exercícios para saltar mais (agachamento, búlgaro, panturrilha), manguito/ombro e mobilidade de tornozelo.",
    protectiveMuscles: ["calves", "glutes", "delts", "upper back"],
    keywords: [
      "squat",
      "trap bar",
      "bulgarian",
      "jump",
      "hip thrust",
      "calf",
      "tibialis",
      "external rotation",
      "face pull",
      "pullover",
      "lat pulldown",
      "medicine ball",
      "scapular",
      "open book",
      "ankle",
    ],
  },
  {
    code: "BASQUETE",
    name: "Basquete",
    shortName: "Basquete",
    category: "QUADRA",
    categoryLabel: "Campo e Quadra",
    summary:
      "Impulsão vertical repetida, defesa lateral, força de contato no garrafão e proteção de tornozelo/LCA.",
    physicalDemands: [
      "Salto vertical repetido",
      "Deslocamento lateral defensivo",
      "Força de contato e core firme",
      "Proteção de tornozelo e joelho",
    ],
    manualBuilderTip:
      "Para Basquete: combine força de perna/salto (agachamento, búlgaro, panturrilha), tibial/tornozelo e core firme.",
    protectiveMuscles: ["calves", "glutes", "hamstrings", "abs"],
    keywords: [
      "squat",
      "trap bar",
      "bulgarian",
      "split squat",
      "jump",
      "hip thrust",
      "calf",
      "tibialis",
      "romanian deadlift",
      "bench press",
      "row",
      "pallof",
      "cossack",
      "ankle",
    ],
  },
  {
    code: "CORRIDA",
    name: "Corrida de Rua / Atletismo",
    shortName: "Corrida",
    category: "RESISTENCIA",
    categoryLabel: "Resistência e Outdoor",
    summary:
      "Economia de corrida, rigidez elástica de panturrilha/sóleo, estabilidade unilateral e prevenção de canelite.",
    physicalDemands: [
      "Economia e eficiência de passada",
      "Panturrilha/sóleo e tibial fortes",
      "Estabilidade de quadril (anti-valgo)",
      "Prevenção de canelite e joelho de corredor",
    ],
    manualBuilderTip:
      "Para Corrida: capriche em unilateral (búlgaro, step-up, RDL unilateral), panturrilha sentada/em pé, glúteo médio e tibial.",
    protectiveMuscles: ["calves", "glutes", "hamstrings", "abs"],
    keywords: [
      "single leg",
      "bulgarian",
      "step-up",
      "split squat",
      "romanian deadlift",
      "hip thrust",
      "glute bridge",
      "calf",
      "tibialis",
      "abduction",
      "dead bug",
      "plank",
      "ankle",
      "hip flexor",
    ],
  },
  {
    code: "LUTAS_JIU_JITSU",
    name: "Jiu-Jitsu / Artes Marciais",
    shortName: "Lutas / JJ",
    category: "COMBATE",
    categoryLabel: "Lutas e Combate",
    summary:
      "Pegada forte, puxada explosiva, potência de quadril/ponte, giro de tronco e mobilidade de quadril.",
    physicalDemands: [
      "Força de pegada e antebraço",
      "Tração isométrica e explosiva",
      "Potência de quadril (ponte e quedas)",
      "Rotação de tronco e mobilidade de quadril",
    ],
    manualBuilderTip:
      "Para Lutas/Jiu-Jitsu: priorize barra fixa/remadas, pegada/antebraço, elevação pélvica/terra, core rotacional e mobilidade 90/90.",
    protectiveMuscles: ["forearms", "upper back", "abs", "glutes"],
    keywords: [
      "pull-up",
      "chin-up",
      "row",
      "deadlift",
      "hip thrust",
      "glute bridge",
      "farmer",
      "carry",
      "wrist",
      "hammer curl",
      "swing",
      "turkish",
      "push-up",
      "pallof",
      "russian twist",
      "woodchop",
      "90/90",
      "frog",
    ],
  },
  {
    code: "NATACAO",
    name: "Natação",
    shortName: "Natação",
    category: "RESISTENCIA",
    categoryLabel: "Resistência e Outdoor",
    summary:
      "Potência de puxada dorsal/tríceps, blindagem de 'ombro de nadador', core streamline e saída explosiva.",
    physicalDemands: [
      "Puxada potente (dorsal e tríceps)",
      "Manguito rotador e escápula firme",
      "Core rígido (streamline)",
      "Impulsão de saída e virada",
    ],
    manualBuilderTip:
      "Para Natação: inclua puxadas/pullover, rotação externa de ombro, wall slide escapular, core anti-extensão e força de perna.",
    protectiveMuscles: ["delts", "upper back", "abs", "lats"],
    keywords: [
      "lat pulldown",
      "pull-up",
      "straight arm pulldown",
      "pullover",
      "row",
      "face pull",
      "external rotation",
      "triceps",
      "plank",
      "dead bug",
      "scapular",
      "pass through",
      "open book",
      "squat",
    ],
  },
  {
    code: "CICLISMO",
    name: "Ciclismo / Mountain Bike",
    shortName: "Ciclismo",
    category: "RESISTENCIA",
    categoryLabel: "Resistência e Outdoor",
    summary:
      "Potência sustentada de quadríceps/glúteos, resistência lombar e abertura de quadril e torácica.",
    physicalDemands: [
      "Potência sustentada na pedalada",
      "Resistência lombar e core",
      "Abertura de psoas e coluna torácica",
      "Força unilateral e equilíbrio (MTB)",
    ],
    manualBuilderTip:
      "Para Ciclismo: foque em força unilateral de perna (búlgaro, leg press, step-up), remadas para postura e mobilidade de psoas/torácica.",
    protectiveMuscles: ["abs", "upper back", "hamstrings", "glutes"],
    keywords: [
      "squat",
      "leg press",
      "bulgarian",
      "split squat",
      "step-up",
      "romanian deadlift",
      "hip thrust",
      "row",
      "face pull",
      "plank",
      "bird dog",
      "hip flexor",
      "open book",
      "cat cow",
    ],
  },
  {
    code: "TENIS_BEACH_TENNIS",
    name: "Tênis / Beach Tennis / Padel",
    shortName: "Tênis / BT",
    category: "RAQUETE",
    categoryLabel: "Esportes de Raquete",
    summary:
      "Potência rotacional de saque e golpes, agilidade lateral, proteção de cotovelo/punho e manguito.",
    physicalDemands: [
      "Potência rotacional (saque/golpes)",
      "Agilidade lateral e freadas rápidas",
      "Prevenção de cotovelo de tenista e ombro",
      "Tornozelo firme na areia/quadra",
    ],
    manualBuilderTip:
      "Para Tênis/Beach Tennis: inclua core rotacional (woodchop/pallof), manguito/deltoide posterior, antebraço/punho e afundos laterais.",
    protectiveMuscles: ["forearms", "delts", "upper back", "calves"],
    keywords: [
      "external rotation",
      "face pull",
      "woodchop",
      "pallof",
      "russian twist",
      "medicine ball",
      "lateral",
      "split squat",
      "wrist",
      "reverse curl",
      "calf",
      "tibialis",
      "open book",
      "cossack",
    ],
  },
  {
    code: "HANDEBOL",
    name: "Handebol",
    shortName: "Handebol",
    category: "QUADRA",
    categoryLabel: "Campo e Quadra",
    summary:
      "Salto unilateral em passada, arremesso explosivo com ombro protegido, força de duelo e prevenção de LCA.",
    physicalDemands: [
      "Salto unilateral em passada",
      "Potência de arremesso e proteção de ombro",
      "Força física de contato e duelo",
      "Cortes rápidos e proteção de LCA",
    ],
    manualBuilderTip:
      "Para Handebol: combine unilateral de perna (búlgaro/step-up), proteção de ombro/manguito, core rotacional e posteriores.",
    protectiveMuscles: ["delts", "hamstrings", "glutes", "upper back"],
    keywords: [
      "bulgarian",
      "split squat",
      "step-up",
      "squat",
      "romanian deadlift",
      "leg curl",
      "bench press",
      "external rotation",
      "face pull",
      "pullover",
      "woodchop",
      "pallof",
      "medicine ball",
      "copenhagen",
      "scapular",
    ],
  },
  {
    code: "FUTEVOLEI_AREIA",
    name: "Futevôlei / Esportes de Areia",
    shortName: "Futevôlei",
    category: "AREIA",
    categoryLabel: "Areia e Outdoor",
    summary:
      "Impulsão potente na areia fofa, mobilidade extrema de quadril/posterior para chutes altos e tornozelo estável.",
    physicalDemands: [
      "Impulsão concêntrica na areia",
      "Mobilidade ampla de quadril e posterior",
      "Estabilidade de tornozelo em piso fofo",
      "Core explosivo para ataque e defesa",
    ],
    manualBuilderTip:
      "Para Futevôlei/Areia: invista em panturrilha/tibial, glúteo e quadríceps + mobilidade de quadril (90/90/Sapo) e posteriores.",
    protectiveMuscles: ["calves", "hamstrings", "adductors", "glutes"],
    keywords: [
      "squat",
      "bulgarian",
      "split squat",
      "hip thrust",
      "romanian deadlift",
      "calf",
      "tibialis",
      "copenhagen",
      "jump",
      "hanging leg raise",
      "90/90",
      "frog",
      "hamstring",
      "ankle",
    ],
  },
  {
    code: "SKATE_SURFE",
    name: "Skate / Surfe",
    shortName: "Skate / Surfe",
    category: "PRANCHA",
    categoryLabel: "Prancha e Equilíbrio",
    summary:
      "Resistência de remada e pop-up explosivo (surfe), absorção de impacto e equilíbrio unilateral (skate).",
    physicalDemands: [
      "Pop-up explosivo e remada dorsal",
      "Absorção de impacto nas aterrissagens",
      "Equilíbrio proprioceptivo unilateral",
      "Mobilidade de tornozelo, quadril e torácica",
    ],
    manualBuilderTip:
      "Para Skate/Surfe: una dorsais/flexão explosiva (remada e pop-up), força unilateral de perna, tornozelo/tibial e mobilidade torácica.",
    protectiveMuscles: ["calves", "delts", "abs", "glutes"],
    keywords: [
      "push-up",
      "plyo",
      "pull-up",
      "lat pulldown",
      "row",
      "bulgarian",
      "single leg",
      "squat",
      "bosu",
      "calf",
      "tibialis",
      "plank",
      "russian twist",
      "bird dog",
      "external rotation",
      "open book",
      "ankle",
    ],
  },
];

export const SPORTS_BY_CODE: Record<string, BrazilSportProfile> = Object.fromEntries(
  BRAZIL_SPORTS_CATALOG.map((s) => [s.code, s])
);

export function summarizeSportsShort(codes?: string[] | null): string {
  if (!codes || codes.length === 0) return "Nenhum esporte selecionado";
  const names = codes
    .map((c) => SPORTS_BY_CODE[c.toUpperCase()]?.shortName)
    .filter(Boolean) as string[];
  if (names.length === 0) return "Nenhum esporte selecionado";
  return names.join(" · ");
}

export function formatSportFocusLabel(focus?: string | null): string {
  const found = SPORT_FOCUS_OPTIONS.find((o) => o.value === focus);
  return found ? found.label : "Foco padrão";
}

// ============================================================================
// Granular Layperson-Friendly Muscle Filters (replaces vague "Braços"/"Pernas")
// ============================================================================

export type GranularMuscleFilterKey =
  | ""
  | "MY_SPORT"
  | "MOBILITY"
  | "WARMUP"
  | "CHEST"
  | "BACK"
  | "TRAPS"
  | "SHOULDERS"
  | "BICEPS"
  | "TRICEPS"
  | "FOREARMS"
  | "QUADS"
  | "HAMSTRINGS"
  | "GLUTES"
  | "ADDUCTORS_ABDUCTORS"
  | "CALVES"
  | "ABS_CORE"
  | "CARDIO";

export const GRANULAR_MUSCLE_FILTERS: {
  key: GranularMuscleFilterKey;
  label: string;
}[] = [
  { key: "", label: "Todos" },
  { key: "MOBILITY", label: "Mobilidade" },
  { key: "WARMUP", label: "Aquecimento" },
  { key: "CHEST", label: "Peito" },
  { key: "BACK", label: "Costas / Dorsais" },
  { key: "TRAPS", label: "Trapézio" },
  { key: "SHOULDERS", label: "Ombros" },
  { key: "BICEPS", label: "Bíceps" },
  { key: "TRICEPS", label: "Tríceps" },
  { key: "FOREARMS", label: "Antebraço" },
  { key: "QUADS", label: "Quadríceps" },
  { key: "HAMSTRINGS", label: "Posterior" },
  { key: "GLUTES", label: "Glúteos" },
  { key: "ADDUCTORS_ABDUCTORS", label: "Adutores / Abd." },
  { key: "CALVES", label: "Panturrilha" },
  { key: "ABS_CORE", label: "Abdômen / Core" },
  { key: "CARDIO", label: "Cardio / Atleta" },
];

export type ExerciseRoleTone =
  | "mobility"
  | "athlete"
  | "stability"
  | "strength"
  | "hypertrophy"
  | "cardio";

export interface ExerciseVisualSpec {
  granularGroupKey: GranularMuscleFilterKey;
  granularGroupLabel: string;
  roleBadgeLabel: string;
  roleTone: ExerciseRoleTone;
  isRealMobility: boolean;
  isWarmupFriendly: boolean;
  athleteSpecific: boolean;
  benefitHints: string[];
  sportCodes: string[];
}

export type ExerciseLike = Pick<
  ExerciseSummary | ExerciseSnapshot,
  "nameEn" | "namePt" | "bodyPart" | "targetMuscle" | "equipment"
> & { externalId?: string | null };

const EMPTY_SPEC: ExerciseVisualSpec = {
  granularGroupKey: "",
  granularGroupLabel: "Geral",
  roleBadgeLabel: "Hipertrofia",
  roleTone: "hypertrophy",
  isRealMobility: false,
  isWarmupFriendly: false,
  athleteSpecific: false,
  benefitHints: [],
  sportCodes: [],
};

const SPEC_CACHE_LIMIT = 2400;
const specCache = new Map<string, ExerciseVisualSpec>();

export function classifyExerciseSpec(ex?: ExerciseLike | null): ExerciseVisualSpec {
  if (!ex) {
    return EMPTY_SPEC;
  }

  const cacheKey = `${ex.externalId || ""}|${ex.nameEn || ""}|${ex.targetMuscle || ""}|${ex.equipment || ""}`;
  const cached = specCache.get(cacheKey);
  if (cached) {
    return cached;
  }

  const extId = (ex.externalId || "").toLowerCase();
  const nameEn = (ex.nameEn || "").toLowerCase();
  const namePt = (ex.namePt || "").toLowerCase();
  const bp = (ex.bodyPart || "").toLowerCase();
  const target = (ex.targetMuscle || "").toLowerCase();
  const eq = (ex.equipment || "").toLowerCase();
  const text = `${nameEn} ${namePt}`;

  const isRealMobility =
    extId.startsWith("mob-") ||
    nameEn.includes("stretch") ||
    nameEn.includes("mobility") ||
    nameEn.includes("open book") ||
    nameEn.includes("cat cow") ||
    nameEn.includes("pass through") ||
    nameEn.includes("wall slide") ||
    nameEn.includes("cossack") ||
    nameEn.includes("pigeon") ||
    nameEn.includes("frog") ||
    nameEn.includes("circles") ||
    nameEn.includes("leg swings") ||
    nameEn.includes("deep squat pry") ||
    namePt.includes("mobilidade") ||
    namePt.includes("alongamento");

  const isStabilityPrehab =
    nameEn.includes("external rotation") ||
    nameEn.includes("internal rotation") ||
    nameEn.includes("face pull") ||
    nameEn.includes("scapula") ||
    nameEn.includes("dead bug") ||
    nameEn.includes("bird dog") ||
    nameEn.includes("pallof") ||
    nameEn.includes("copenhagen") ||
    nameEn.includes("tibialis") ||
    nameEn.includes("glute bridge") ||
    nameEn.includes("plank") ||
    nameEn.includes("bosu") ||
    nameEn.includes("stability ball");

  const athleteSpecific =
    nameEn.includes("jump") ||
    nameEn.includes("hop") ||
    nameEn.includes("bound") ||
    nameEn.includes("plyo") ||
    nameEn.includes("snatch") ||
    nameEn.includes("clean") ||
    nameEn.includes("jerk") ||
    nameEn.includes("swing") ||
    nameEn.includes("throw") ||
    nameEn.includes("slam") ||
    nameEn.includes("sprint") ||
    nameEn.includes("skater") ||
    nameEn.includes("turkish") ||
    nameEn.includes("copenhagen") ||
    nameEn.includes("tibialis") ||
    nameEn.includes("woodchop") ||
    nameEn.includes("farmer") ||
    nameEn.includes("carry");

  const isWarmupFriendly =
    isRealMobility ||
    isStabilityPrehab ||
    eq === "band" ||
    eq === "resistance band" ||
    eq === "roller" ||
    (eq === "body weight" &&
      (nameEn.includes("bridge") ||
        nameEn.includes("plank") ||
        nameEn.includes("bird dog") ||
        nameEn.includes("dead bug") ||
        nameEn.includes("push-up")));

  const isCardio =
    bp === "cardio" ||
    target === "cardiovascular system" ||
    nameEn.includes("sprint") ||
    nameEn.includes("jump rope") ||
    nameEn.includes("burpee") ||
    nameEn.includes("mountain climber") ||
    nameEn.includes("high knee") ||
    nameEn.includes("bike") ||
    nameEn.includes("elliptical");

  const isCompound =
    nameEn.includes("squat") ||
    nameEn.includes("deadlift") ||
    nameEn.includes("bench press") ||
    nameEn.includes("overhead press") ||
    nameEn.includes("shoulder press") ||
    nameEn.includes("leg press") ||
    nameEn.includes("row") ||
    nameEn.includes("pulldown") ||
    nameEn.includes("pull-up") ||
    nameEn.includes("chin-up") ||
    nameEn.includes("dip") ||
    nameEn.includes("lunge") ||
    nameEn.includes("hip thrust");

  const isUnilateral =
    nameEn.includes("single leg") ||
    nameEn.includes("single-leg") ||
    nameEn.includes("one leg") ||
    nameEn.includes("bulgarian") ||
    nameEn.includes("split squat") ||
    nameEn.includes("lunge") ||
    nameEn.includes("step-up") ||
    nameEn.includes("unilateral");

  // 1. Granular layperson muscle group
  let granularGroupKey: GranularMuscleFilterKey = "";
  let granularGroupLabel = "Geral";

  if (isRealMobility) {
    granularGroupKey = "MOBILITY";
    granularGroupLabel = "Mobilidade";
  } else if (isCardio) {
    granularGroupKey = "CARDIO";
    granularGroupLabel = "Cardio / Atleta";
  } else if (target === "pectorals" || bp === "chest") {
    granularGroupKey = "CHEST";
    granularGroupLabel = "Peito";
  } else if (target === "biceps") {
    granularGroupKey = "BICEPS";
    granularGroupLabel = "Bíceps";
  } else if (target === "triceps") {
    granularGroupKey = "TRICEPS";
    granularGroupLabel = "Tríceps";
  } else if (target === "forearms" || bp === "lower arms") {
    granularGroupKey = "FOREARMS";
    granularGroupLabel = "Antebraço";
  } else if (target === "delts" || bp === "shoulders") {
    granularGroupKey = "SHOULDERS";
    granularGroupLabel = "Ombros";
  } else if (target === "traps" || target === "levator scapulae" || bp === "neck") {
    granularGroupKey = "TRAPS";
    granularGroupLabel = "Trapézio";
  } else if (target === "lats" || target === "upper back" || (bp === "back" && target !== "spine")) {
    granularGroupKey = "BACK";
    granularGroupLabel = "Costas / Dorsais";
  } else if (target === "adductors" || target === "abductors") {
    granularGroupKey = "ADDUCTORS_ABDUCTORS";
    granularGroupLabel = "Adutores / Abd.";
  } else if (target === "calves" || bp === "lower legs") {
    granularGroupKey = "CALVES";
    granularGroupLabel = "Panturrilha";
  } else if (
    target === "hamstrings" ||
    nameEn.includes("romanian deadlift") ||
    nameEn.includes("stiff") ||
    nameEn.includes("leg curl") ||
    nameEn.includes("nordic") ||
    nameEn.includes("good morning")
  ) {
    granularGroupKey = "HAMSTRINGS";
    granularGroupLabel = "Posterior";
  } else if (
    target === "quads" ||
    ((target === "glutes" || bp === "upper legs") &&
      (nameEn.includes("squat") ||
        nameEn.includes("leg press") ||
        nameEn.includes("leg extension") ||
        nameEn.includes("hack") ||
        nameEn.includes("lunge")))
  ) {
    granularGroupKey = "QUADS";
    granularGroupLabel = "Quadríceps";
  } else if (target === "glutes") {
    granularGroupKey = "GLUTES";
    granularGroupLabel = "Glúteos";
  } else if (
    target === "abs" ||
    target === "serratus anterior" ||
    target === "spine" ||
    bp === "waist"
  ) {
    granularGroupKey = "ABS_CORE";
    granularGroupLabel = "Abdômen / Core";
  }

  // 2. Role badge
  let roleBadgeLabel = "Hipertrofia";
  let roleTone: ExerciseRoleTone = "hypertrophy";
  if (isRealMobility) {
    roleBadgeLabel = "Mobilidade";
    roleTone = "mobility";
  } else if (athleteSpecific) {
    roleBadgeLabel = "Atleta · Explosão";
    roleTone = "athlete";
  } else if (isStabilityPrehab) {
    roleBadgeLabel = "Estabilidade";
    roleTone = "stability";
  } else if (isCardio) {
    roleBadgeLabel = "Cardio";
    roleTone = "cardio";
  } else if (
    isCompound &&
    (eq.includes("barbell") || eq === "trap bar" || nameEn.includes("pull-up") || nameEn.includes("dip"))
  ) {
    roleBadgeLabel = "Força";
    roleTone = "strength";
  }

  // 3. Plain-language benefit hints (max 3)
  const hints: string[] = [];
  const pushHint = (h: string) => {
    if (!hints.includes(h) && hints.length < 3) hints.push(h);
  };

  if (isRealMobility) {
    pushHint("Mobilidade real");
    if (text.includes("ankle") || text.includes("tornozelo") || text.includes("calf")) {
      pushHint("Ajuda a agachar e saltar");
    } else if (
      text.includes("hip") ||
      text.includes("quadril") ||
      text.includes("adductor") ||
      text.includes("cossack") ||
      text.includes("frog") ||
      text.includes("pigeon")
    ) {
      pushHint("Destrava quadril e cortes");
    } else if (
      text.includes("thoracic") ||
      text.includes("shoulder") ||
      text.includes("scapular") ||
      text.includes("ombro")
    ) {
      pushHint("Protege ombros e postura");
    } else if (text.includes("wrist") || text.includes("punho")) {
      pushHint("Prepara punhos e pegada");
    } else {
      pushHint("Solta articulações");
    }
  } else {
    if (
      nameEn.includes("jump") ||
      nameEn.includes("box") ||
      nameEn.includes("trap bar") ||
      nameEn.includes("bulgarian") ||
      nameEn.includes("squat") ||
      nameEn.includes("hip thrust") ||
      nameEn.includes("clean") ||
      nameEn.includes("snatch") ||
      target === "calves"
    ) {
      pushHint("Bom para saltar mais");
    }
    if (
      (isUnilateral && bp.includes("leg")) ||
      target === "hamstrings" ||
      target === "calves" ||
      nameEn.includes("tibialis") ||
      nameEn.includes("romanian") ||
      nameEn.includes("nordic") ||
      nameEn.includes("sprint") ||
      nameEn.includes("step-up") ||
      nameEn.includes("abduction")
    ) {
      pushHint("Bom para correr mais");
    }
    if (athleteSpecific) {
      pushHint("Bom para explosão");
    }
    if (
      (nameEn.includes("lateral") && bp.includes("leg")) ||
      nameEn.includes("skater") ||
      nameEn.includes("cossack") ||
      nameEn.includes("copenhagen") ||
      target === "adductors" ||
      target === "abductors"
    ) {
      pushHint("Bom para agilidade e cortes");
    }
    if (
      nameEn.includes("woodchop") ||
      nameEn.includes("pallof") ||
      nameEn.includes("medicine ball") ||
      nameEn.includes("russian twist") ||
      nameEn.includes("pullover") ||
      nameEn.includes("landmine")
    ) {
      pushHint("Potência de golpe e giro");
    }
    if (isStabilityPrehab) {
      pushHint("Protege articulações");
    }
    if (
      target === "forearms" ||
      nameEn.includes("farmer") ||
      nameEn.includes("carry") ||
      nameEn.includes("pull-up") ||
      nameEn.includes("chin-up") ||
      nameEn.includes("hammer curl")
    ) {
      pushHint("Bom para pegada e lutas");
    }
    if (
      nameEn.includes("face pull") ||
      nameEn.includes("rear delt") ||
      nameEn.includes("reverse fly") ||
      nameEn.includes("bird dog") ||
      nameEn.includes("dead bug") ||
      nameEn.includes("plank") ||
      target === "upper back"
    ) {
      pushHint("Melhora postura e lombar");
    }
    if (isCompound && !isCardio) {
      pushHint("Bom para força");
    }
    if (isCardio) {
      pushHint("Bom para fôlego");
    }
    if (hints.length === 0) {
      pushHint("Bom para massa muscular");
    }
  }

  // 4. Matching sports (up to 4)
  const sportCodes: string[] = [];
  for (const sp of BRAZIL_SPORTS_CATALOG) {
    let hit = false;
    for (const kw of sp.keywords) {
      if (text.includes(kw)) {
        hit = true;
        break;
      }
    }
    if (hit) {
      sportCodes.push(sp.code);
      if (sportCodes.length >= 4) break;
    }
  }

  const result: ExerciseVisualSpec = {
    granularGroupKey,
    granularGroupLabel,
    roleBadgeLabel,
    roleTone,
    isRealMobility,
    isWarmupFriendly,
    athleteSpecific,
    benefitHints: hints,
    sportCodes,
  };
  if (specCache.size >= SPEC_CACHE_LIMIT) {
    specCache.clear();
  }
  specCache.set(cacheKey, result);
  return result;
}

export function matchesGranularFilter(
  ex: ExerciseLike,
  filterKey: GranularMuscleFilterKey,
  userSports?: string[] | null
): boolean {
  if (!filterKey) return true;
  const spec = classifyExerciseSpec(ex);
  if (filterKey === "MY_SPORT") {
    const sportsSet = new Set((userSports ?? []).map((s) => s.toUpperCase()));
    if (sportsSet.size === 0) return true;
    return spec.sportCodes.some((c) => sportsSet.has(c));
  }
  if (filterKey === "MOBILITY") return spec.isRealMobility;
  if (filterKey === "WARMUP") return spec.isWarmupFriendly;
  if (filterKey === "CARDIO") return spec.granularGroupKey === "CARDIO" || spec.athleteSpecific;
  // Let squats/lunges/glute-target legs show in BOTH Quads and Glutes when appropriate
  if (filterKey === "GLUTES") {
    const t = (ex.targetMuscle || "").toLowerCase();
    return spec.granularGroupKey === "GLUTES" || t === "glutes";
  }
  if (filterKey === "QUADS") {
    const t = (ex.targetMuscle || "").toLowerCase();
    return spec.granularGroupKey === "QUADS" || t === "quads";
  }
  return spec.granularGroupKey === filterKey;
}

export function resolveItemRoleClient(item?: {
  itemRole?: WorkoutItemRole | null;
  notes?: string | null;
} | null): WorkoutItemRole {
  if (!item) return "MAIN";
  if (item.itemRole === "MOBILITY" || item.itemRole === "WARMUP" || item.itemRole === "MAIN") {
    return item.itemRole;
  }
  const notesLow = (item.notes || "").toLowerCase();
  if (
    notesLow.startsWith("aquecimento fisioterap") ||
    notesLow.startsWith("mobilidade") ||
    notesLow.includes("proteger a articulação") ||
    notesLow.includes("perfil articular") ||
    (notesLow.startsWith("aquecimento") && notesLow.includes("mobilidade"))
  ) {
    return "MOBILITY";
  }
  if (notesLow.startsWith("aquecimento")) {
    return "WARMUP";
  }
  return "MAIN";
}

export interface ManualDayCoachingSummary {
  headline: string;
  traits: string[];
  tips: string[];
  hasWarmupOrMobility: boolean;
  needsOrderFix: boolean;
}

/**
 * Live humanized coaching tips displayed while manually creating or editing a workout day.
 */
export function analyzeManualDayCoaching(
  items: WorkoutItemView[],
  userSports?: string[] | null,
  sportFocus?: string | null
): ManualDayCoachingSummary {
  if (!items || items.length === 0) {
    const firstSport = (userSports ?? [])
      .map((c) => SPORTS_BY_CODE[c.toUpperCase()])
      .find(Boolean);
    return {
      headline: "Monte seu treino passo a passo",
      traits: [],
      tips: [
        "Comece com 1–2 exercícios de Mobilidade ou Aquecimento para lubrificar as articulações.",
        firstSport
          ? firstSport.manualBuilderTip
          : "Depois adicione 2–3 exercícios principais (compostos) e finalize com isoladores nos músculos que quer destacar.",
      ],
      hasWarmupOrMobility: false,
      needsOrderFix: false,
    };
  }

  let warmupCount = 0;
  let mobilityCount = 0;
  let mainCount = 0;
  let firstMainIdx = -1;
  let lastPrepIdx = -1;
  const traitCounts = new Map<string, number>();

  items.forEach((it, idx) => {
    const role = resolveItemRoleClient(it);
    if (role === "MOBILITY") {
      mobilityCount++;
      lastPrepIdx = idx;
    } else if (role === "WARMUP") {
      warmupCount++;
      lastPrepIdx = idx;
    } else {
      mainCount++;
      if (firstMainIdx === -1) firstMainIdx = idx;
    }

    if (it.exercise) {
      const spec = classifyExerciseSpec(it.exercise);
      for (const h of spec.benefitHints) {
        traitCounts.set(h, (traitCounts.get(h) ?? 0) + 1);
      }
    }
  });

  const hasWarmupOrMobility = warmupCount + mobilityCount > 0;
  const needsOrderFix = firstMainIdx !== -1 && lastPrepIdx > firstMainIdx;

  const topTraits = Array.from(traitCounts.entries())
    .sort((a, b) => b[1] - a[1])
    .slice(0, 3)
    .map(([label]) => label);

  const tips: string[] = [];

  if (!hasWarmupOrMobility) {
    tips.push(
      "Sem aquecimento ou mobilidade ainda: adicione 1 exercício leve no início para preparar as articulações."
    );
  } else if (needsOrderFix) {
    tips.push(
      "Segure e arraste seus exercícios de Mobilidade/Aquecimento para o topo da lista."
    );
  }

  if (mainCount > 8) {
    tips.push(
      `${mainCount} exercícios principais em um único dia podem gerar fadiga excessiva — entre 4 e 7 costuma render mais.`
    );
  }

  const matchedUserSports = (userSports ?? [])
    .map((c) => SPORTS_BY_CODE[c.toUpperCase()])
    .filter(Boolean) as BrazilSportProfile[];

  if (matchedUserSports.length > 0) {
    const sp = matchedUserSports[0];
    const sportMatchedItems = items.filter(
      (it) => it.exercise && classifyExerciseSpec(it.exercise).sportCodes.includes(sp.code)
    ).length;
    if (sportMatchedItems === 0) {
      tips.push(sp.manualBuilderTip);
    } else {
      const focusHint =
        sportFocus === "PERFORMANCE_EXPLOSION"
          ? " · ótimo para explosão"
          : sportFocus === "INJURY_PREVENTION"
            ? " · bom reforço preventivo"
            : "";
      tips.push(
        `${sportMatchedItems} exercício(s) deste dia ajudam diretamente no seu ${sp.shortName}${focusHint}.`
      );
    }
  } else if (tips.length === 0) {
    tips.push(
      "Boa estrutura! Coloque os exercícios mais pesados primeiro e os isoladores no final."
    );
  }

  const headline =
    mainCount > 0 && hasWarmupOrMobility
      ? `Dia equilibrado (${warmupCount + mobilityCount} preparo · ${mainCount} principais)`
      : mainCount > 0
        ? `${mainCount} exercício(s) principal(is) neste dia`
        : `${warmupCount + mobilityCount} exercício(s) de preparo e mobilidade`;

  return {
    headline,
    traits: topTraits,
    tips: tips.slice(0, 2),
    hasWarmupOrMobility,
    needsOrderFix,
  };
}
