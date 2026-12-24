import type {
  AccentColor,
  EquipmentAccess,
  FitnessLevel,
  Sex,
  SplitType,
  ThemeMode,
  TrainingGoal,
  TrainingTechnique,
  WeightUnit,
} from "./types";

// Verified exact hex accents (100% consistent with preview swatches)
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
  SLATE: { hex: "#94A3B8", label: "Aco", onAccent: "#0F172A" },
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
  accentColor: AccentColor
): ThemePalette {
  const accentEntry = ACCENT_HEX[accentColor] ?? ACCENT_HEX.CRIMSON;
  const accent =
    mode === "LIGHT" && accentColor === "WHITE" ? "#18181B" : accentEntry.hex;
  const onAccent =
    mode === "LIGHT" && accentColor === "WHITE"
      ? "#FFFFFF"
      : accentEntry.onAccent;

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

  return {
    mode: "DARK",
    canvas: "#08080A",
    surface: "#111114",
    surfaceAlt: "#18181C",
    card: "#141418",
    border: "#232329",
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

export const INJURY_OPTIONS: { value: string; label: string }[] = [
  { value: "lombar", label: "Lombar / Coluna" },
  { value: "hernia_disco", label: "Hernia de Disco / Ciatico" },
  { value: "ombro", label: "Ombros / Manguito" },
  { value: "joelho", label: "Joelhos / Ligamentos" },
  { value: "condromalacia", label: "Condromalacia Patelar" },
  { value: "punho_cotovelo", label: "Punho / Cotovelo" },
  { value: "quadril", label: "Quadril / Pubalgia" },
  { value: "pescoco", label: "Cervical / Pescoco" },
  { value: "tornozelo", label: "Tornozelo / Pe" },
  { value: "peitoral", label: "Peitoral / Esterno" },
];

export const PRIORITY_MUSCLE_OPTIONS: { value: string; label: string }[] = [
  { value: "chest", label: "Peitoral" },
  { value: "back", label: "Costas / Dorsais" },
  { value: "quads", label: "Quadriceps" },
  { value: "hamstrings_glutes", label: "Posteriores e Gluteos" },
  { value: "shoulders", label: "Ombros" },
  { value: "biceps", label: "Biceps" },
  { value: "triceps", label: "Triceps" },
  { value: "forearms", label: "Antebracos" },
  { value: "calves", label: "Panturrilhas" },
  { value: "abs", label: "Abdomen / Core" },
];

export const GOAL_OPTIONS: { value: TrainingGoal; label: string }[] = [
  { value: "HYPERTROPHY", label: "Hipertrofia" },
  { value: "STRENGTH", label: "Forca maxima" },
  { value: "FAT_LOSS", label: "Definicao" },
  { value: "BODY_RECOMPOSITION", label: "Recomposicao" },
  { value: "ENDURANCE", label: "Resistencia" },
  { value: "GENERAL_HEALTH", label: "Saude geral" },
  { value: "ATHLETIC_PERFORMANCE", label: "Performance" },
];

export const EQUIPMENT_OPTIONS: { value: EquipmentAccess; label: string }[] = [
  { value: "FULL_GYM", label: "Academia completa" },
  { value: "HOME_DUMBBELLS", label: "Casa com halteres" },
  { value: "HOME_BARBELL", label: "Home Gym com barra" },
  { value: "CALISTHENICS", label: "Calistenia / Peso corporal" },
  { value: "MINIMAL_BANDS", label: "Elasticos / Minimo" },
];

export const LEVEL_OPTIONS: { value: FitnessLevel; label: string }[] = [
  { value: "BEGINNER", label: "Iniciante" },
  { value: "INTERMEDIATE", label: "Intermediario" },
  { value: "ADVANCED", label: "Avancado" },
];

export const SEX_OPTIONS: { value: Sex; label: string }[] = [
  { value: "MALE", label: "Masculino" },
  { value: "FEMALE", label: "Feminino" },
  { value: "OTHER", label: "Outro" },
  { value: "PREFER_NOT_TO_SAY", label: "Nao informar" },
];

const WEEKDAYS_SHORT: Record<number, string> = {
  1: "Seg",
  2: "Ter",
  3: "Qua",
  4: "Qui",
  5: "Sex",
  6: "Sab",
  7: "Dom",
};

const MONTHS_PT: Record<number, string> = {
  1: "Janeiro",
  2: "Fevereiro",
  3: "Marco",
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
  SPECIALIZATION: "Especializacao",
  CUSTOM: "Personalizada",
};

const TECHNIQUE_SHORT: Partial<Record<TrainingTechnique, string>> = {
  STRAIGHT_SETS: "Retas",
  ASCENDING_PYRAMID: "Piramide +",
  REVERSE_PYRAMID: "Piramide Rev.",
  WAVE_LOADING: "Wave",
  GVT: "GVT 10x10",
  FST_7: "FST-7",
  CLUSTER_SET: "Cluster",
  REST_PAUSE: "Rest-Pause",
  MYO_REPS: "Myo-Reps",
  EMOM: "EMOM",
  AMRAP: "AMRAP",
  EDT: "EDT",
  DROP_SET: "Drop Set",
  STRIP_SET: "Strip Set",
  MECHANICAL_DROP_SET: "Drop Mecanico",
  LENGTHENED_PARTIALS: "Parciais",
  METHOD_21: "Metodo 21",
  BI_SET: "Bi-Set",
  SUPER_SET: "Super-Set",
  TRI_SET: "Tri-Set",
  GIANT_SET: "Giant Set",
  PRE_EXHAUSTION: "Pre-Exaustao",
  POST_EXHAUSTION: "Pos-Exaustao",
  TEMPO_TRAINING: "Cadencia",
  PAUSED_REPS: "Pausadas",
  ECCENTRICS: "Excentricas",
  PEAK_CONTRACTION: "Pico",
  BFR: "BFR",
};

const BODY_PART_PT: Record<string, string> = {
  back: "Costas",
  cardio: "Cardio",
  chest: "Peitoral",
  "lower arms": "Antebracos",
  "lower legs": "Panturrilhas",
  neck: "Pescoco",
  shoulders: "Ombros",
  "upper arms": "Bracos",
  "upper legs": "Pernas",
  waist: "Abdomen",
};

const TARGET_MUSCLE_PT: Record<string, string> = {
  abductors: "Abdutores",
  abs: "Abdomen",
  adductors: "Adutores",
  biceps: "Biceps",
  calves: "Panturrilhas",
  "cardiovascular system": "Cardio",
  delts: "Deltoides",
  forearms: "Antebracos",
  glutes: "Gluteos",
  hamstrings: "Posteriores",
  lats: "Dorsal",
  pectorals: "Peitoral",
  quads: "Quadriceps",
  spine: "Lombar",
  traps: "Trapezio",
  triceps: "Triceps",
  "upper back": "Costas superiores",
};

const EQUIPMENT_PT: Record<string, string> = {
  assisted: "Maquina assistida",
  band: "Elastico",
  barbell: "Barra",
  "body weight": "Peso corporal",
  cable: "Polia",
  dumbbell: "Halteres",
  "ez barbell": "Barra W",
  kettlebell: "Kettlebell",
  "leverage machine": "Maquina articulada",
  "olympic barbell": "Barra olimpica",
  "resistance band": "Elastico",
  "sled machine": "Maquina guiada",
  "smith machine": "Smith",
  weighted: "Carga adicional",
};

export function formatWeekdayShort(dow: number): string {
  return WEEKDAYS_SHORT[dow] ?? String(dow);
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
  return BODY_PART_PT[v.trim().toLowerCase()] ?? v;
}

export function formatTargetMuscle(v: string | null | undefined): string {
  if (!v) return "";
  return TARGET_MUSCLE_PT[v.trim().toLowerCase()] ?? v;
}

export function formatEquipment(v: string | null | undefined): string {
  if (!v) return "";
  return EQUIPMENT_PT[v.trim().toLowerCase()] ?? v;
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

export function formatDateHeader(iso: string): string {
  const [y, m, d] = iso.split("-").map(Number);
  if (!y || !m || !d) return iso;
  const dt = new Date(y, m - 1, d);
  const weekday = ["Domingo", "Segunda", "Terca", "Quarta", "Quinta", "Sexta", "Sabado"][dt.getDay()];
  return `${weekday}, ${String(d).padStart(2, "0")} de ${MONTHS_PT[m] ?? m}`;
}

// World-record safe plate calculator (cap 550 kg total — safely above 501kg deadlift WR, prevents crashes)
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

// Calibrated set duration estimate accounting for 4-digit cadence (e.g. 3-1-1-0) + transition buffer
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
