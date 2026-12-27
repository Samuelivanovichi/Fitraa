import type {
  AccentColor,
  ActivityLevel,
  EquipmentAccess,
  FitnessLevel,
  RecoveryCapacity,
  Sex,
  SoundProfile,
  SplitType,
  StressLevel,
  ThemeMode,
  ThemePreset,
  TrainingGoal,
  TrainingTechnique,
  WeightUnit,
} from "./types";

// Cores de destaque verificadas (100% fiéis aos previews das bolinhas)
export const ACCENT_HEX: Record<AccentColor, { hex: string; label: string; onAccent: string }> = {
  CRIMSON: { hex: "#E11D2E", label: "Carmesim", onAccent: "#FFFFFF" },
  ORANGE: { hex: "#F97316", label: "Laranja", onAccent: "#FFFFFF" },
  GOLD: { hex: "#EAB308", label: "Ouro", onAccent: "#09090B" },
  EMERALD: { hex: "#10B981", label: "Esmeralda", onAccent: "#052E16" },
  SAGE: { hex: "#84CC16", label: "Lima", onAccent: "#0A1405" },
  TEAL: { hex: "#14B8A6", label: "Turquesa", onAccent: "#042F2E" },
  BLUE: { hex: "#3B82F6", label: "Azul", onAccent: "#FFFFFF" },
  PURPLE: { hex: "#8B5CF6", label: "Roxo", onAccent: "#FFFFFF" },
  ROSE: { hex: "#F43F5E", label: "Rosa", onAccent: "#FFFFFF" },
  SLATE: { hex: "#94A3B8", label: "Aço", onAccent: "#0F172A" },
  WHITE: { hex: "#F4F4F5", label: "Branco", onAccent: "#09090B" },
};

export const ACCENT_LIST: AccentColor[] = [
  "CRIMSON",
  "ORANGE",
  "GOLD",
  "EMERALD",
  "SAGE",
  "TEAL",
  "BLUE",
  "PURPLE",
  "ROSE",
  "SLATE",
  "WHITE",
];

export interface ThemePalette {
  mode: ThemeMode;
  canvas: string;
  surface: string;
  surfaceAlt: string;
  card: string;
  border: string;
  ink: string;
  inkSecondary: string;
  inkMuted: string;
  accent: string;
  accentSoft: string;
  onAccent: string;
  success: string;
  warning: string;
  danger: string;
}

export function buildThemePalette(
  mode: ThemeMode,
  accentColor: AccentColor,
  preset: ThemePreset = "DEFAULT"
): ThemePalette {
  const accentEntry = ACCENT_HEX[accentColor] ?? ACCENT_HEX.CRIMSON;
  const accent =
    mode === "LIGHT" && accentColor === "WHITE" ? "#18181B" : accentEntry.hex;
  const onAccent =
    mode === "LIGHT" && accentColor === "WHITE"
      ? "#FFFFFF"
      : accentEntry.onAccent;

  const presetDarkCanvas: Partial<Record<ThemePreset, [string, string, string, string]>> = {
    DEFAULT: ["#08080A", "#111114", "#18181C", "#232329"],
    DESERT_ALCHEMY: ["#0C0E0A", "#141811", "#1D2418", "#2E3826"],
    TIME_LABYRINTH: ["#080B0E", "#10161D", "#19232E", "#2C3B4B"],
    REACTOR_ZONE: ["#0B0E0D", "#131917", "#1C2622", "#32423C"],
    SCARLET_DOMAIN: ["#080811", "#111121", "#1A1A33", "#2A2A4F"],
    PHANTOM_VIOLET: ["#0C0713", "#150E22", "#201633", "#372654"],
    STEEL_AURA: ["#070D15", "#0E1826", "#16263B", "#253B59"],
    STELLAR_GOLD: ["#0F0A17", "#191226", "#251B38", "#3C2959"],
    URBAN_WEB: ["#070B16", "#0F1629", "#182340", "#263763"],
    NOCTURNE_VELVET: ["#090507", "#150C11", "#22141C", "#38202A"],
    GILDED_ROSE: ["#080D1E", "#101936", "#192752", "#293C73"],
    IMPERIAL_SALON: ["#080E1C", "#101B33", "#18284A", "#24365C"],
    EMERALD_REALM: ["#06100B", "#0C1D15", "#132B20", "#21402F"],
    DEEP_ABYSS: ["#040D16", "#091A2B", "#0F2942", "#1B3B5A"],
  };

  if (mode === "LIGHT") {
    return {
      mode,
      canvas: "#F5F5F7",
      surface: "#FFFFFF",
      surfaceAlt: "#ECEEF2",
      card: "#FFFFFF",
      border: "#E2E4E9",
      ink: "#09090B",
      inkSecondary: "#3F3F46",
      inkMuted: "#71717A",
      accent,
      accentSoft: `${accent}1A`,
      onAccent,
      success: "#16A34A",
      warning: "#D97706",
      danger: "#DC2626",
    };
  }

  const [canvas, surface, surfaceAlt, border] =
    presetDarkCanvas[preset] ?? presetDarkCanvas.DEFAULT!;

  return {
    mode: "DARK",
    canvas,
    surface,
    surfaceAlt,
    card: surface,
    border,
    ink: "#FAFAFA",
    inkSecondary: "#B4B4BE",
    inkMuted: "#737380",
    accent,
    accentSoft: `${accent}22`,
    onAccent,
    success: "#22C55E",
    warning: "#F59E0B",
    danger: "#EF4444",
  };
}

export const THEME_PRESET_META: {
  key: ThemePreset;
  label: string;
  accent: AccentColor;
  dots: [string, string, string];
}[] = [
  { key: "DEFAULT", label: "Padrão", accent: "CRIMSON", dots: ["#08080A", "#232329", "#E11D2E"] },
  { key: "SCARLET_DOMAIN", label: "Domínio Escarlate", accent: "CRIMSON", dots: ["#080811", "#2A2A4F", "#E11D2E"] },
  { key: "PHANTOM_VIOLET", label: "Violeta Fantasma", accent: "PURPLE", dots: ["#0C0713", "#372654", "#8B5CF6"] },
  { key: "STEEL_AURA", label: "Aura de Aço", accent: "BLUE", dots: ["#070D15", "#253B59", "#3B82F6"] },
  { key: "EMERALD_REALM", label: "Reino Esmeralda", accent: "EMERALD", dots: ["#06100B", "#21402F", "#10B981"] },
  { key: "DEEP_ABYSS", label: "Abismo Profundo", accent: "TEAL", dots: ["#040D16", "#1B3B5A", "#14B8A6"] },
  { key: "DESERT_ALCHEMY", label: "Alquimia do Deserto", accent: "GOLD", dots: ["#0C0E0A", "#2E3826", "#EAB308"] },
  { key: "STELLAR_GOLD", label: "Ouro Estelar", accent: "GOLD", dots: ["#0F0A17", "#3C2959", "#EAB308"] },
  { key: "NOCTURNE_VELVET", label: "Veludo Noturno", accent: "ROSE", dots: ["#090507", "#38202A", "#F43F5E"] },
  { key: "REACTOR_ZONE", label: "Zona Reator", accent: "SAGE", dots: ["#0B0E0D", "#32423C", "#84CC16"] },
  { key: "URBAN_WEB", label: "Urbano", accent: "CRIMSON", dots: ["#070B16", "#263763", "#E11D2E"] },
  { key: "TIME_LABYRINTH", label: "Labirinto", accent: "GOLD", dots: ["#080B0E", "#2C3B4B", "#EAB308"] },
  { key: "GILDED_ROSE", label: "Rosa Dourada", accent: "ROSE", dots: ["#080D1E", "#293C73", "#F43F5E"] },
  { key: "IMPERIAL_SALON", label: "Salão Imperial", accent: "BLUE", dots: ["#080E1C", "#24365C", "#3B82F6"] },
];

export const SOUND_PROFILE_OPTIONS: { key: SoundProfile; label: string }[] = [
  { key: "TACTICAL_BEEP", label: "Bipe Tático" },
  { key: "BOXING_BELL", label: "Sino de Boxe" },
  { key: "CLEAN_DIGITAL", label: "Digital Limpo" },
  { key: "DEEP_PULSE", label: "Pulso Grave" },
  { key: "SOFT_CHIME", label: "Toque Suave" },
  { key: "GYM_WHISTLE", label: "Apito de Academia" },
  { key: "CYBER_SYNTH", label: "Synth" },
  { key: "ZEN_GONG", label: "Gongo Zen" },
];

export const STRESS_OPTIONS: { value: StressLevel; label: string }[] = [
  { value: "LOW", label: "Baixo" },
  { value: "MODERATE", label: "Moderado" },
  { value: "HIGH", label: "Alto" },
];

export const RECOVERY_OPTIONS: { value: RecoveryCapacity; label: string }[] = [
  { value: "LOW", label: "Baixa" },
  { value: "MODERATE", label: "Moderada" },
  { value: "HIGH", label: "Alta" },
];

export const ACTIVITY_OPTIONS: { value: ActivityLevel; label: string }[] = [
  { value: "SEDENTARY", label: "Sedentário" },
  { value: "LIGHT", label: "Leve" },
  { value: "MODERATE", label: "Moderado" },
  { value: "ACTIVE", label: "Ativo" },
  { value: "VERY_ACTIVE", label: "Muito ativo" },
];

export const PRIMARY_SPLIT_TYPES: SplitType[] = [
  "FULL_BODY",
  "AB",
  "UPPER_LOWER",
  "ABC",
  "PUSH_PULL_LEGS",
  "ABCD",
  "ABCDE",
  "PPLUL",
  "ARNOLD_SPLIT",
  "TORSO_LIMBS",
  "CUSTOM",
];

export const COMMON_TECHNIQUES: TrainingTechnique[] = [
  "STRAIGHT_SETS",
  "ASCENDING_PYRAMID",
  "REVERSE_PYRAMID",
  "CLUSTER_SET",
  "REST_PAUSE",
  "MYO_REPS",
  "DROP_SET",
  "SUPER_SET",
  "BI_SET",
  "TEMPO_TRAINING",
  "PAUSED_REPS",
  "EMOM",
  "AMRAP",
  "FST_7",
  "GVT",
];

export function calculateBmi(
  weightKg: number | null | undefined,
  heightCm: number | null | undefined
): { value: number; category: string } | null {
  if (!weightKg || !heightCm || weightKg <= 0 || heightCm <= 0) return null;
  const hm = heightCm / 100;
  const val = weightKg / (hm * hm);
  let category = "Peso adequado";
  if (val < 18.5) category = "Abaixo do peso";
  else if (val >= 30) category = "Obesidade";
  else if (val >= 25) category = "Sobrepeso";
  return { value: Math.round(val * 10) / 10, category };
}

export function decodeCadence(
  cadence: string | null | undefined,
  exerciseNameHint?: string | null
): string | null {
  if (!cadence) return null;
  const parts = cadence.trim().split("-").map((p) => p.trim()).filter(Boolean);
  if (parts.length < 3) return cadence.trim() || null;
  const [ecc, bot, con, top] = parts;
  const n = (exerciseNameHint || "").toLowerCase();

  let eccLabel = "RETORNO";
  let conLabel = "FORÇA";

  if (n.includes("abduct") || n.includes("abdut")) {
    eccLabel = "FECHAR";
    conLabel = "ABRIR";
  } else if (
    n.includes("adduct") ||
    n.includes("adut") ||
    n.includes("fly") ||
    n.includes("peck") ||
    n.includes("pec deck") ||
    n.includes("voador") ||
    n.includes("crucifixo") ||
    n.includes("crossover")
  ) {
    eccLabel = "ABRIR";
    conLabel = "FECHAR";
  } else if (
    n.includes("leg curl") ||
    n.includes("flexora")
  ) {
    eccLabel = "ESTENDER";
    conLabel = "FLEXIONAR";
  } else if (
    n.includes("leg extension") ||
    n.includes("extensora")
  ) {
    eccLabel = "VOLTAR";
    conLabel = "ESTENDER";
  } else if (
    n.includes("pulldown") ||
    n.includes("puxada") ||
    n.includes("row") ||
    n.includes("remada") ||
    n.includes("pull-up") ||
    n.includes("chin-up") ||
    n.includes("barra fixa")
  ) {
    eccLabel = "ALONGAR";
    conLabel = "PUXAR";
  } else if (n.includes("leg press")) {
    eccLabel = "RECOLHER";
    conLabel = "EMPURRAR";
  } else if (n.includes("rotation") || n.includes("rotação") || n.includes("rotacao")) {
    eccLabel = "RETORNO";
    conLabel = "GIRO";
  } else if (
    n.includes("squat") ||
    n.includes("agach") ||
    n.includes("bench") ||
    n.includes("supino") ||
    n.includes("press") ||
    n.includes("desenvolvimento") ||
    n.includes("curl") ||
    n.includes("rosca") ||
    n.includes("calf") ||
    n.includes("panturrilha") ||
    n.includes("raise") ||
    n.includes("elevação") ||
    n.includes("elevacao") ||
    n.includes("dip") ||
    n.includes("mergulho") ||
    n.includes("push-up") ||
    n.includes("flexão") ||
    n.includes("flexao")
  ) {
    eccLabel = "DESCIDA";
    conLabel = "SUBIDA";
  }

  const chunks = [`${eccLabel} ${ecc}s`];
  if (bot && bot !== "0") chunks.push(`PAUSA ${bot}s`);
  chunks.push(`${conLabel} ${con.toUpperCase() === "X" ? "EXPLOSIVA" : `${con}s`}`);
  if (top && top !== "0") chunks.push(`SEGURA ${top}s`);
  return chunks.join(" · ");
}

export const INJURY_OPTIONS: { value: string; label: string }[] = [
  { value: "tornozelo_entorse", label: "Entorse / Instabilidade de Tornozelo" },
  { value: "tornozelo_aquiles_fascite", label: "Tendinite de Aquiles / Fascite / Canelite" },
  { value: "joelho_condromalacia", label: "Condromalácia Patelar / Dor Anterior" },
  { value: "joelho_ligamento_menisco", label: "Pós-LCA / Menisco / Tendinite Patelar" },
  { value: "lombar_hernia", label: "Hérnia de Disco / Protusão / Ciático" },
  { value: "lombar_lombalgia", label: "Lombalgia / Fadiga Lombar" },
  { value: "ombro_manguito_impacto", label: "Manguito Rotador / Impacto / Bursite" },
  { value: "ombro_instabilidade_labrum", label: "Instabilidade / Luxação / Labrum" },
  { value: "cotovelo_epicondilite", label: "Epicondilite (Cotovelo)" },
  { value: "punho_tendinite_carpo", label: "Tendinite de Punho / Túnel do Carpo" },
  { value: "quadril_impacto_pubalgia", label: "Impacto de Quadril / Pubalgia / Bursite" },
  { value: "cervical_pescoco", label: "Cervicalgia / Protusão Cervical" },
  { value: "peitoral_esterno", label: "Peitoral / Esterno / Costela" },
];

export const MAX_PRIORITY_MUSCLES = 3;

export const PRIORITY_MUSCLE_OPTIONS: { value: string; label: string }[] = [
  { value: "chest", label: "Peitoral" },
  { value: "back", label: "Costas / Dorsais" },
  { value: "traps", label: "Trapézio" },
  { value: "shoulders", label: "Ombros" },
  { value: "biceps", label: "Bíceps" },
  { value: "triceps", label: "Tríceps" },
  { value: "forearms", label: "Antebraços" },
  { value: "quads", label: "Quadríceps" },
  { value: "hamstrings", label: "Posteriores de coxa" },
  { value: "glutes", label: "Glúteos" },
  { value: "adductors_abductors", label: "Adutores e Abdutores" },
  { value: "calves", label: "Panturrilhas" },
  { value: "abs", label: "Abdômen / Core" },
  { value: "lower_back", label: "Lombar" },
];

export const GOAL_OPTIONS: { value: TrainingGoal; label: string }[] = [
  { value: "HYPERTROPHY", label: "Hipertrofia" },
  { value: "STRENGTH", label: "Força máxima" },
  { value: "FAT_LOSS", label: "Definição" },
  { value: "BODY_RECOMPOSITION", label: "Recomposição" },
  { value: "ENDURANCE", label: "Resistência" },
  { value: "GENERAL_HEALTH", label: "Saúde geral" },
  { value: "ATHLETIC_PERFORMANCE", label: "Performance" },
];

export const EQUIPMENT_OPTIONS: { value: EquipmentAccess; label: string }[] = [
  { value: "FULL_GYM", label: "Academia completa" },
  { value: "HOME_DUMBBELLS", label: "Casa com halteres" },
  { value: "HOME_BARBELL", label: "Em casa com barra" },
  { value: "CALISTHENICS", label: "Calistenia / Peso corporal" },
  { value: "MINIMAL_BANDS", label: "Elásticos / Mínimo" },
];

export const LEVEL_OPTIONS: { value: FitnessLevel; label: string }[] = [
  { value: "BEGINNER", label: "Iniciante" },
  { value: "INTERMEDIATE", label: "Intermediário" },
  { value: "ADVANCED", label: "Avançado" },
];

export const SEX_OPTIONS: { value: Sex; label: string }[] = [
  { value: "MALE", label: "Masculino" },
  { value: "FEMALE", label: "Feminino" },
  { value: "OTHER", label: "Outro" },
  { value: "PREFER_NOT_TO_SAY", label: "Não informar" },
];

const WEEKDAYS_SHORT: Record<number, string> = {
  1: "Seg",
  2: "Ter",
  3: "Qua",
  4: "Qui",
  5: "Sex",
  6: "Sáb",
  7: "Dom",
};

const WEEKDAYS_LONG: Record<number, string> = {
  1: "Segunda-feira",
  2: "Terça-feira",
  3: "Quarta-feira",
  4: "Quinta-feira",
  5: "Sexta-feira",
  6: "Sábado",
  7: "Domingo",
};

const MONTHS_PT: Record<number, string> = {
  1: "Janeiro",
  2: "Fevereiro",
  3: "Março",
  4: "Abril",
  5: "Maio",
  6: "Junho",
  7: "Julho",
  8: "Agosto",
  9: "Setembro",
  10: "Outubro",
  11: "Novembro",
  12: "Dezembro",
};

const SPLIT_LABELS: Partial<Record<SplitType, string>> = {
  FULL_BODY: "Full Body",
  AB: "AB",
  UPPER_LOWER: "Upper / Lower",
  ABC: "ABC",
  THREE_DAYS: "3 Dias",
  ABCD: "ABCD",
  ABCDE: "ABCDE",
  FIVE_DAYS: "5 Dias",
  PUSH_PULL_LEGS: "Push / Pull / Legs",
  PPLUL: "PPL + Upper/Lower",
  ARNOLD_SPLIT: "Arnold Split",
  TORSO_LIMBS: "Torso / Limbs",
  ANTERIOR_POSTERIOR: "Anterior / Posterior",
  HLM: "HLM",
  SPECIALIZATION: "Especialização",
  CUSTOM: "Personalizada",
};

const TECHNIQUE_SHORT: Partial<Record<TrainingTechnique, string>> = {
  STRAIGHT_SETS: "Retas",
  ASCENDING_PYRAMID: "Pirâmide +",
  REVERSE_PYRAMID: "Pirâmide Rev.",
  WAVE_LOADING: "Wave",
  GVT: "GVT 10x10",
  FST_7: "FST-7",
  CLUSTER_SET: "Cluster Set",
  REST_PAUSE: "Rest-Pause",
  MYO_REPS: "Myo-Reps",
  EMOM: "EMOM",
  AMRAP: "AMRAP",
  EDT: "EDT",
  DROP_SET: "Drop Set",
  STRIP_SET: "Strip Set",
  MECHANICAL_DROP_SET: "Drop Mecânico",
  LENGTHENED_PARTIALS: "Parciais",
  METHOD_21: "Método 21",
  BI_SET: "Bi-Set",
  SUPER_SET: "Super-Set",
  TRI_SET: "Tri-Set",
  GIANT_SET: "Giant Set",
  PRE_EXHAUSTION: "Pré-Exaustão",
  POST_EXHAUSTION: "Pós-Exaustão",
  TEMPO_TRAINING: "Cadência",
  PAUSED_REPS: "Pausadas",
  ECCENTRICS: "Excêntricas",
  PEAK_CONTRACTION: "Pico",
  BFR: "BFR",
};

const BODY_PART_PT: Record<string, string> = {
  back: "Costas",
  cardio: "Cardio",
  chest: "Peitoral",
  "lower arms": "Antebraços",
  "lower legs": "Panturrilhas",
  neck: "Pescoço",
  shoulders: "Ombros",
  "upper arms": "Braços",
  "upper legs": "Coxas e glúteos",
  waist: "Abdômen e core",
  general: "Geral",
};

const TARGET_MUSCLE_PT: Record<string, string> = {
  abductors: "Abdutores do quadril",
  abs: "Reto abdominal",
  adductors: "Adutores da coxa",
  biceps: "Bíceps braquial",
  calves: "Panturrilhas",
  "cardiovascular system": "Sistema cardiorrespiratório",
  delts: "Deltoides",
  forearms: "Antebraços",
  glutes: "Glúteos",
  hamstrings: "Posteriores de coxa",
  lats: "Grande dorsal",
  "levator scapulae": "Levantador da escápula",
  pectorals: "Peitoral maior",
  quads: "Quadríceps",
  "serratus anterior": "Serrátil anterior",
  spine: "Eretores da espinha",
  traps: "Trapézio",
  triceps: "Tríceps braquial",
  "upper back": "Parte superior das costas",
  abdominals: "Abdominais",
  "ankle stabilizers": "Estabilizadores do tornozelo",
  ankles: "Tornozelos",
  "anterior deltoids": "Deltoide anterior",
  back: "Costas",
  brachialis: "Braquial",
  chest: "Peitoral",
  core: "Core",
  deltoids: "Deltoides",
  feet: "Pés",
  gastrocnemius: "Gastrocnêmio",
  "grip muscles": "Músculos da pegada",
  groin: "Virilha e adutores",
  hands: "Mãos",
  "hip flexors": "Flexores de quadril",
  "hip adductors": "Adutores do quadril",
  "hip abductors": "Abdutores do quadril",
  "inner thighs": "Parte interna das coxas",
  "lateral deltoids": "Deltoide lateral",
  "latissimus dorsi": "Grande dorsal",
  "lower abs": "Abdômen inferior",
  "lower back": "Lombar",
  "middle back": "Meio das costas",
  neck: "Pescoço",
  obliques: "Oblíquos",
  quadriceps: "Quadríceps",
  "rear deltoids": "Deltoide posterior",
  rhomboids: "Romboides",
  "rotator cuff": "Manguito rotador",
  shins: "Tibial anterior",
  shoulders: "Ombros",
  soleus: "Sóleo",
  sternocleidomastoid: "Esternocleidomastoideo",
  trapezius: "Trapézio",
  "upper chest": "Peitoral superior",
  "wrist extensors": "Extensores de punho",
  "wrist flexors": "Flexores de punho",
  wrists: "Punhos",
  "full body": "Corpo inteiro",
};

const EQUIPMENT_PT: Record<string, string> = {
  assisted: "Máquina assistida",
  band: "Elástico",
  barbell: "Barra",
  "body weight": "Peso corporal",
  "bosu ball": "Meia bola BOSU",
  cable: "Polia / Cabo",
  dumbbell: "Halteres",
  "elliptical machine": "Elíptico",
  "ez barbell": "Barra W",
  hammer: "Máquina articulada Hammer",
  kettlebell: "Kettlebell",
  "leverage machine": "Máquina articulada",
  "medicine ball": "Medicine ball",
  "olympic barbell": "Barra olímpica",
  "resistance band": "Faixa elástica",
  roller: "Rolo de liberação",
  rope: "Corda",
  "skierg machine": "SkiErg",
  "sled machine": "Máquina guiada / Trenó",
  "smith machine": "Máquina Smith",
  "stability ball": "Bola suíça",
  "stationary bike": "Bicicleta ergométrica",
  "stepmill machine": "Simulador de escada",
  tire: "Pneu",
  "trap bar": "Barra hexagonal",
  "upper body ergometer": "Ergômetro de superiores",
  weighted: "Carga adicional",
  "wheel roller": "Roda abdominal",
};

function formatCatalogFallback(value: string): string {
  const cleaned = value.trim();
  if (!cleaned) return "";
  return cleaned.charAt(0).toUpperCase() + cleaned.slice(1);
}

export function formatWeekdayShort(dow: number): string {
  return WEEKDAYS_SHORT[dow] ?? String(dow);
}

export function formatWeekdayLong(dow: number): string {
  return WEEKDAYS_LONG[dow] ?? String(dow);
}

export function formatMonthName(month: number): string {
  return MONTHS_PT[month] ?? String(month);
}

export function formatSplitType(type: SplitType | null | undefined): string {
  if (!type) return "";
  return SPLIT_LABELS[type] ?? type;
}

export function formatFitnessLevel(level: FitnessLevel | null | undefined): string {
  if (!level) return "";
  return LEVEL_OPTIONS.find((o) => o.value === level)?.label ?? level;
}

export function formatGoal(goal: TrainingGoal | null | undefined): string {
  if (!goal) return "";
  return GOAL_OPTIONS.find((o) => o.value === goal)?.label ?? goal;
}

export function formatTechniqueShort(t: TrainingTechnique | null | undefined): string {
  if (!t) return "Retas";
  return TECHNIQUE_SHORT[t] ?? t;
}

export function formatBodyPart(v: string | null | undefined): string {
  if (!v) return "";
  const key = v.trim().toLowerCase();
  return BODY_PART_PT[key] ?? TARGET_MUSCLE_PT[key] ?? formatCatalogFallback(v);
}

export function formatTargetMuscle(v: string | null | undefined): string {
  if (!v) return "";
  const key = v.trim().toLowerCase();
  return TARGET_MUSCLE_PT[key] ?? BODY_PART_PT[key] ?? formatCatalogFallback(v);
}

export function formatEquipment(v: string | null | undefined): string {
  if (!v) return "";
  const key = v.trim().toLowerCase();
  return EQUIPMENT_PT[key] ?? formatCatalogFallback(v);
}

export function formatHolidayTitle(name: string | null | undefined): string {
  if (!name) return "Feriado";
  const cleaned = name.replace(/^feriado\s*(br)?\s*[-–:]\s*/i, "").trim();
  return `Feriado - ${cleaned || name}`;
}

export function formatSeconds(sec: number | null | undefined): string {
  if (sec == null || Number.isNaN(sec)) return "0s";
  const s = Math.max(0, Math.round(sec));
  if (s < 60) return `${s}s`;
  const m = Math.floor(s / 60);
  const r = s % 60;
  return r === 0 ? `${m}min` : `${m}m ${r}s`;
}

export function formatVolume(vol: number | null | undefined, unit: WeightUnit = "KG"): string {
  if (vol == null || !Number.isFinite(vol)) return "0 kg";
  if (vol >= 1000) return `${(vol / 1000).toFixed(1)}t`;
  return `${Math.round(vol)} ${unit.toLowerCase()}`;
}

export function getTodayIsoDate(): string {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, "0");
  const d = String(now.getDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

export function shiftIsoDate(iso: string, deltaDays: number): string {
  const [y, m, d] = iso.split("-").map(Number);
  const dt = new Date(y, (m || 1) - 1, d || 1);
  dt.setDate(dt.getDate() + deltaDays);
  return `${dt.getFullYear()}-${String(dt.getMonth() + 1).padStart(2, "0")}-${String(dt.getDate()).padStart(2, "0")}`;
}

export function formatRelativeTime(iso: string): string {
  const diffMs = Date.now() - new Date(iso).getTime();
  const mins = Math.max(0, Math.floor(diffMs / 60000));
  if (mins < 1) return "agora";
  if (mins < 60) return `${mins} min`;
  const hours = Math.floor(mins / 60);
  if (hours < 24) return `${hours}h`;
  const days = Math.floor(hours / 24);
  return `${days}d`;
}

export function pluralize(
  count: number,
  singular: string,
  plural: string
): string {
  return `${count} ${count === 1 ? singular : plural}`;
}

export function formatDateHeader(iso: string): string {
  const [y, m, d] = iso.split("-").map(Number);
  if (!y || !m || !d) return iso;
  const dt = new Date(y, m - 1, d);
  const weekday = [
    "Domingo",
    "Segunda-feira",
    "Terça-feira",
    "Quarta-feira",
    "Quinta-feira",
    "Sexta-feira",
    "Sábado",
  ][dt.getDay()];
  return `${weekday}, ${String(d).padStart(2, "0")} de ${MONTHS_PT[m] ?? m}`;
}

// Teto seguro acima do recorde mundial de barra livre (501 kg) para impedir travamentos
export const MAX_BARBELL_TOTAL_KG = 550;

export function calculatePlatesPerSide(
  totalWeightKg: number,
  barWeightKg = 20
): { plates: { kg: number; count: number }[]; remainderKg: number; clampedTotal: number } {
  const clampedTotal = Math.min(
    MAX_BARBELL_TOTAL_KG,
    Math.max(barWeightKg, Number.isFinite(totalWeightKg) ? totalWeightKg : barWeightKg)
  );
  let perSide = (clampedTotal - barWeightKg) / 2;
  const available = [25, 20, 15, 10, 5, 2.5, 1.25];
  const plates: { kg: number; count: number }[] = [];
  for (const plate of available) {
    const count = Math.floor((perSide + 0.001) / plate);
    if (count > 0) {
      plates.push({ kg: plate, count });
      perSide -= count * plate;
    }
  }
  return {
    plates,
    remainderKg: Math.round(perSide * 100) / 100,
    clampedTotal,
  };
}

export function estimateSetDurationSeconds(
  repsTarget: string | null | undefined,
  cadence: string | null | undefined,
  explicitWorkSeconds?: number | null
): number {
  if (explicitWorkSeconds && explicitWorkSeconds > 0) {
    return Math.min(300, Math.max(10, explicitWorkSeconds));
  }
  const repStr = (repsTarget || "10").trim();
  const secMatch = repStr.match(/(\d+)\s*s/i);
  if (secMatch) return Math.min(240, Math.max(15, Number(secMatch[1])));

  const nums = repStr.match(/\d+/g)?.map(Number) ?? [10];
  const avgReps = nums.length >= 2 ? Math.round((nums[0] + nums[1]) / 2) : nums[0];

  let secPerRep = 3.6;
  if (cadence) {
    const parts = cadence.split("-").map((p) => {
      const t = p.trim().toUpperCase();
      if (t === "X") return 1;
      const n = Number(t);
      return Number.isFinite(n) ? n : 0;
    });
    const sum = parts.reduce((a, b) => a + b, 0);
    if (sum >= 2) secPerRep = sum + 0.4;
  }

  return Math.min(240, Math.max(20, Math.round(avgReps * secPerRep + 6)));
}
