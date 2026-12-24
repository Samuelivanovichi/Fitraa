import type {
  ActivityLevel,
  EquipmentAccess,
  FitnessLevel,
  RecoveryCapacity,
  SetMode,
  Sex,
  SplitType,
  StressLevel,
  TechniqueCategory,
  TimeEfficiency,
  TrainingGoal,
  TrainingLogStatus,
  TrainingTechnique,
  WeightUnit,
} from "./api/types";
import { type AppLanguage, LANGUAGE_META } from "./i18n/types";

type LocalizedRecord<K extends string | number> = Record<
  AppLanguage,
  Record<K, string>
>;

// --- Exercise Localized Field Pickers (ZERO Language Mixing) ---

export interface LocalizableExerciseFields {
  namePt?: string | null;
  nameEn?: string | null;
  nameEs?: string | null;
  explanationPt?: string | null;
  explanationEn?: string | null;
  explanationEs?: string | null;
  purposePt?: string | null;
  purposeEn?: string | null;
  purposeEs?: string | null;
  instructionsPt?: string[] | null;
  instructionsEn?: string[] | null;
  instructionsEs?: string[] | null;
}

function firstNonEmpty(...values: (string | null | undefined)[]): string {
  for (const v of values) {
    if (v && v.trim()) return v.trim();
  }
  return "";
}

function firstNonEmptyList(
  ...lists: (string[] | null | undefined)[]
): string[] {
  for (const list of lists) {
    if (list && list.length > 0) return list;
  }
  return [];
}

export function pickExerciseName(
  ex: LocalizableExerciseFields | null | undefined,
  lang: AppLanguage = "pt-BR"
): string {
  if (!ex) {
    return lang === "en"
      ? "Exercise"
      : lang === "es"
        ? "Ejercicio"
        : "Exercício";
  }
  if (lang === "en") return firstNonEmpty(ex.nameEn, ex.namePt, ex.nameEs);
  if (lang === "es") return firstNonEmpty(ex.nameEs, ex.namePt, ex.nameEn);
  return firstNonEmpty(ex.namePt, ex.nameEn, ex.nameEs);
}

export function pickExerciseExplanation(
  ex: LocalizableExerciseFields | null | undefined,
  lang: AppLanguage = "pt-BR"
): string {
  if (!ex) return "";
  if (lang === "en") {
    return firstNonEmpty(ex.explanationEn, ex.explanationPt, ex.explanationEs);
  }
  if (lang === "es") {
    return firstNonEmpty(ex.explanationEs, ex.explanationPt, ex.explanationEn);
  }
  return firstNonEmpty(ex.explanationPt, ex.explanationEn, ex.explanationEs);
}

export function pickExercisePurpose(
  ex: LocalizableExerciseFields | null | undefined,
  lang: AppLanguage = "pt-BR"
): string {
  if (!ex) return "";
  if (lang === "en") {
    return firstNonEmpty(ex.purposeEn, ex.purposePt, ex.purposeEs);
  }
  if (lang === "es") {
    return firstNonEmpty(ex.purposeEs, ex.purposePt, ex.purposeEn);
  }
  return firstNonEmpty(ex.purposePt, ex.purposeEn, ex.purposeEs);
}

export function pickExerciseInstructions(
  ex: LocalizableExerciseFields | null | undefined,
  lang: AppLanguage = "pt-BR"
): string[] {
  if (!ex) return [];
  if (lang === "en") {
    return firstNonEmptyList(
      ex.instructionsEn,
      ex.instructionsPt,
      ex.instructionsEs
    );
  }
  if (lang === "es") {
    return firstNonEmptyList(
      ex.instructionsEs,
      ex.instructionsPt,
      ex.instructionsEn
    );
  }
  return firstNonEmptyList(
    ex.instructionsPt,
    ex.instructionsEn,
    ex.instructionsEs
  );
}

// --- Weekdays & Months ---

const WEEKDAY_SHORT_I18N: LocalizedRecord<number> = {
  "pt-BR": {
    1: "Seg",
    2: "Ter",
    3: "Qua",
    4: "Qui",
    5: "Sex",
    6: "Sáb",
    7: "Dom",
  },
  en: {
    1: "Mon",
    2: "Tue",
    3: "Wed",
    4: "Thu",
    5: "Fri",
    6: "Sat",
    7: "Sun",
  },
  es: {
    1: "Lun",
    2: "Mar",
    3: "Mié",
    4: "Jue",
    5: "Vie",
    6: "Sáb",
    7: "Dom",
  },
};

const WEEKDAY_LONG_I18N: LocalizedRecord<number> = {
  "pt-BR": {
    1: "Segunda-feira",
    2: "Terça-feira",
    3: "Quarta-feira",
    4: "Quinta-feira",
    5: "Sexta-feira",
    6: "Sábado",
    7: "Domingo",
  },
  en: {
    1: "Monday",
    2: "Tuesday",
    3: "Wednesday",
    4: "Thursday",
    5: "Friday",
    6: "Saturday",
    7: "Sunday",
  },
  es: {
    1: "Lunes",
    2: "Martes",
    3: "Miércoles",
    4: "Jueves",
    5: "Viernes",
    6: "Sábado",
    7: "Domingo",
  },
};

const MONTH_NAMES_I18N: LocalizedRecord<number> = {
  "pt-BR": {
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
  },
  en: {
    1: "January",
    2: "February",
    3: "March",
    4: "April",
    5: "May",
    6: "June",
    7: "July",
    8: "August",
    9: "September",
    10: "October",
    11: "November",
    12: "December",
  },
  es: {
    1: "Enero",
    2: "Febrero",
    3: "Marzo",
    4: "Abril",
    5: "Mayo",
    6: "Junio",
    7: "Julio",
    8: "Agosto",
    9: "Septiembre",
    10: "Octubre",
    11: "Noviembre",
    12: "Diciembre",
  },
};

const MONTH_SHORT_I18N: LocalizedRecord<number> = {
  "pt-BR": {
    1: "Jan",
    2: "Fev",
    3: "Mar",
    4: "Abr",
    5: "Mai",
    6: "Jun",
    7: "Jul",
    8: "Ago",
    9: "Set",
    10: "Out",
    11: "Nov",
    12: "Dez",
  },
  en: {
    1: "Jan",
    2: "Feb",
    3: "Mar",
    4: "Apr",
    5: "May",
    6: "Jun",
    7: "Jul",
    8: "Aug",
    9: "Sep",
    10: "Oct",
    11: "Nov",
    12: "Dec",
  },
  es: {
    1: "Ene",
    2: "Feb",
    3: "Mar",
    4: "Abr",
    5: "May",
    6: "Jun",
    7: "Jul",
    8: "Ago",
    9: "Sep",
    10: "Oct",
    11: "Nov",
    12: "Dic",
  },
};

export function formatWeekdayShort(
  dow: number,
  lang: AppLanguage = "pt-BR"
): string {
  return WEEKDAY_SHORT_I18N[lang][dow] ?? String(dow);
}

export function formatWeekdayLong(
  dow: number,
  lang: AppLanguage = "pt-BR"
): string {
  return WEEKDAY_LONG_I18N[lang][dow] ?? String(dow);
}

export function formatMonthName(
  month: number,
  lang: AppLanguage = "pt-BR"
): string {
  return MONTH_NAMES_I18N[lang][month] ?? String(month);
}

export function formatMonthShort(
  month: number,
  lang: AppLanguage = "pt-BR"
): string {
  return MONTH_SHORT_I18N[lang][month] ?? String(month);
}

// --- Set Modes, Splits, Techniques ---

const SET_MODE_LABELS_I18N: LocalizedRecord<SetMode> = {
  "pt-BR": {
    STANDARD: "Tradicional",
    CLUSTER: "Cluster",
    REST_PAUSE: "Rest-Pause",
    DROPSET: "Dropset",
    EMOM: "EMOM",
    AMRAP: "AMRAP",
    CUSTOM: "Personalizado",
  },
  en: {
    STANDARD: "Standard",
    CLUSTER: "Cluster",
    REST_PAUSE: "Rest-Pause",
    DROPSET: "Dropset",
    EMOM: "EMOM",
    AMRAP: "AMRAP",
    CUSTOM: "Custom",
  },
  es: {
    STANDARD: "Tradicional",
    CLUSTER: "Cluster",
    REST_PAUSE: "Rest-Pause",
    DROPSET: "Dropset",
    EMOM: "EMOM",
    AMRAP: "AMRAP",
    CUSTOM: "Personalizado",
  },
};

export function formatSetMode(
  mode: SetMode,
  lang: AppLanguage = "pt-BR"
): string {
  return SET_MODE_LABELS_I18N[lang][mode] ?? mode;
}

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
  "ANTERIOR_POSTERIOR",
  "HLM",
  "SPECIALIZATION",
  "CUSTOM",
];

const SPLIT_TYPE_LABELS_I18N: LocalizedRecord<SplitType> = {
  "pt-BR": {
    FULL_BODY: "Full Body (Corpo Inteiro)",
    AB: "AB Clássico",
    UPPER_LOWER: "Upper / Lower",
    ABC: "ABC Tradicional",
    THREE_DAYS: "3 Dias (ABC)",
    ABCD: "ABCD (4 Dias)",
    ABCDE: "ABCDE (5 Dias)",
    FIVE_DAYS: "5 Dias (ABCDE)",
    PUSH_PULL_LEGS: "Push / Pull / Legs (PPL)",
    PPLUL: "PPL + Upper / Lower",
    ARNOLD_SPLIT: "Arnold Split",
    TORSO_LIMBS: "Torso / Limbs",
    ANTERIOR_POSTERIOR: "Anterior / Posterior",
    HLM: "HLM (Pesado / Leve / Médio)",
    SPECIALIZATION: "Especialização",
    CUSTOM: "Personalizada",
  },
  en: {
    FULL_BODY: "Full Body",
    AB: "Classic AB",
    UPPER_LOWER: "Upper / Lower",
    ABC: "Classic ABC",
    THREE_DAYS: "3 Days (ABC)",
    ABCD: "ABCD (4 Days)",
    ABCDE: "ABCDE (5 Days)",
    FIVE_DAYS: "5 Days (ABCDE)",
    PUSH_PULL_LEGS: "Push / Pull / Legs (PPL)",
    PPLUL: "PPL + Upper / Lower",
    ARNOLD_SPLIT: "Arnold Split",
    TORSO_LIMBS: "Torso / Limbs",
    ANTERIOR_POSTERIOR: "Anterior / Posterior",
    HLM: "HLM (Heavy / Light / Medium)",
    SPECIALIZATION: "Specialization",
    CUSTOM: "Custom",
  },
  es: {
    FULL_BODY: "Full Body (Cuerpo Completo)",
    AB: "AB Clásico",
    UPPER_LOWER: "Torso / Pierna",
    ABC: "ABC Tradicional",
    THREE_DAYS: "3 Días (ABC)",
    ABCD: "ABCD (4 Días)",
    ABCDE: "ABCDE (5 Días)",
    FIVE_DAYS: "5 Días (ABCDE)",
    PUSH_PULL_LEGS: "Empuje / Tirón / Pierna (PPL)",
    PPLUL: "PPL + Torso / Pierna",
    ARNOLD_SPLIT: "Arnold Split",
    TORSO_LIMBS: "Torso / Extremidades",
    ANTERIOR_POSTERIOR: "Anterior / Posterior",
    HLM: "HLM (Pesado / Ligero / Medio)",
    SPECIALIZATION: "Especialización",
    CUSTOM: "Personalizada",
  },
};

export function formatSplitType(
  value: SplitType | null | undefined,
  lang: AppLanguage = "pt-BR"
): string {
  if (!value) return "";
  return SPLIT_TYPE_LABELS_I18N[lang][value] ?? value;
}

const TRAINING_TECHNIQUE_LABELS_I18N: LocalizedRecord<TrainingTechnique> = {
  "pt-BR": {
    STRAIGHT_SETS: "Séries Retas (Straight Sets)",
    ASCENDING_PYRAMID: "Pirâmide Crescente",
    REVERSE_PYRAMID: "Pirâmide Reversa (RPT)",
    WAVE_LOADING: "Wave Loading (Ondas)",
    GVT: "GVT (10×10)",
    FST_7: "FST-7",
    CLUSTER_SET: "Cluster Set",
    REST_PAUSE: "Rest-Pause",
    MYO_REPS: "Myo-Reps",
    EMOM: "EMOM",
    AMRAP: "AMRAP",
    EDT: "EDT (Densidade Escalada)",
    DROP_SET: "Drop Set",
    STRIP_SET: "Strip Set",
    MECHANICAL_DROP_SET: "Drop Set Mecânico",
    LENGTHENED_PARTIALS: "Parciais Alongadas",
    METHOD_21: "Método 21",
    BI_SET: "Bi-Set",
    SUPER_SET: "Super-Set",
    TRI_SET: "Tri-Set",
    GIANT_SET: "Giant Set (Série Gigante)",
    PRE_EXHAUSTION: "Pré-Exaustão",
    POST_EXHAUSTION: "Pós-Exaustão",
    TEMPO_TRAINING: "Treino de Cadência (Tempo)",
    PAUSED_REPS: "Repetições Pausadas",
    ECCENTRICS: "Excêntricas Lentas",
    PEAK_CONTRACTION: "Pico de Contração",
    BFR: "Restrição de Fluxo (BFR)",
  },
  en: {
    STRAIGHT_SETS: "Straight Sets",
    ASCENDING_PYRAMID: "Ascending Pyramid",
    REVERSE_PYRAMID: "Reverse Pyramid (RPT)",
    WAVE_LOADING: "Wave Loading",
    GVT: "GVT (10×10)",
    FST_7: "FST-7",
    CLUSTER_SET: "Cluster Set",
    REST_PAUSE: "Rest-Pause",
    MYO_REPS: "Myo-Reps",
    EMOM: "EMOM",
    AMRAP: "AMRAP",
    EDT: "EDT (Escalating Density)",
    DROP_SET: "Drop Set",
    STRIP_SET: "Strip Set",
    MECHANICAL_DROP_SET: "Mechanical Drop Set",
    LENGTHENED_PARTIALS: "Lengthened Partials",
    METHOD_21: "21s Method",
    BI_SET: "Bi-Set",
    SUPER_SET: "Superset",
    TRI_SET: "Tri-Set",
    GIANT_SET: "Giant Set",
    PRE_EXHAUSTION: "Pre-Exhaustion",
    POST_EXHAUSTION: "Post-Exhaustion",
    TEMPO_TRAINING: "Tempo Training",
    PAUSED_REPS: "Paused Reps",
    ECCENTRICS: "Slow Eccentrics",
    PEAK_CONTRACTION: "Peak Contraction",
    BFR: "Blood Flow Restriction (BFR)",
  },
  es: {
    STRAIGHT_SETS: "Series Rectas",
    ASCENDING_PYRAMID: "Pirámide Ascendente",
    REVERSE_PYRAMID: "Pirámide Inversa (RPT)",
    WAVE_LOADING: "Carga en Ondas (Wave)",
    GVT: "GVT (10×10)",
    FST_7: "FST-7",
    CLUSTER_SET: "Cluster Set",
    REST_PAUSE: "Rest-Pause",
    MYO_REPS: "Myo-Reps",
    EMOM: "EMOM",
    AMRAP: "AMRAP",
    EDT: "EDT (Densidad Escalada)",
    DROP_SET: "Drop Set",
    STRIP_SET: "Strip Set",
    MECHANICAL_DROP_SET: "Drop Set Mecánico",
    LENGTHENED_PARTIALS: "Parciales en Estiramiento",
    METHOD_21: "Método 21",
    BI_SET: "Bi-Serie",
    SUPER_SET: "Súper-Serie",
    TRI_SET: "Tri-Serie",
    GIANT_SET: "Serie Gigante",
    PRE_EXHAUSTION: "Pre-Agotamiento",
    POST_EXHAUSTION: "Post-Agotamiento",
    TEMPO_TRAINING: "Entreno de Cadencia",
    PAUSED_REPS: "Repeticiones con Pausa",
    ECCENTRICS: "Excéntricas Lentas",
    PEAK_CONTRACTION: "Pico de Contracción",
    BFR: "Restricción de Flujo (BFR)",
  },
};

const TRAINING_TECHNIQUE_SHORT_I18N: LocalizedRecord<TrainingTechnique> = {
  "pt-BR": {
    STRAIGHT_SETS: "Retas",
    ASCENDING_PYRAMID: "Pirâmide +",
    REVERSE_PYRAMID: "Pirâmide Rev.",
    WAVE_LOADING: "Wave Loading",
    GVT: "GVT 10×10",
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
    LENGTHENED_PARTIALS: "Parciais Along.",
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
    PEAK_CONTRACTION: "Pico Contração",
    BFR: "BFR",
  },
  en: {
    STRAIGHT_SETS: "Straight",
    ASCENDING_PYRAMID: "Pyramid +",
    REVERSE_PYRAMID: "Rev. Pyramid",
    WAVE_LOADING: "Wave",
    GVT: "GVT 10×10",
    FST_7: "FST-7",
    CLUSTER_SET: "Cluster",
    REST_PAUSE: "Rest-Pause",
    MYO_REPS: "Myo-Reps",
    EMOM: "EMOM",
    AMRAP: "AMRAP",
    EDT: "EDT",
    DROP_SET: "Drop Set",
    STRIP_SET: "Strip Set",
    MECHANICAL_DROP_SET: "Mech. Drop",
    LENGTHENED_PARTIALS: "Partials",
    METHOD_21: "21s",
    BI_SET: "Bi-Set",
    SUPER_SET: "Superset",
    TRI_SET: "Tri-Set",
    GIANT_SET: "Giant Set",
    PRE_EXHAUSTION: "Pre-Exhaust",
    POST_EXHAUSTION: "Post-Exhaust",
    TEMPO_TRAINING: "Tempo",
    PAUSED_REPS: "Paused",
    ECCENTRICS: "Eccentrics",
    PEAK_CONTRACTION: "Peak Squeeze",
    BFR: "BFR",
  },
  es: {
    STRAIGHT_SETS: "Rectas",
    ASCENDING_PYRAMID: "Pirámide +",
    REVERSE_PYRAMID: "Pirámide Inv.",
    WAVE_LOADING: "Ondas",
    GVT: "GVT 10×10",
    FST_7: "FST-7",
    CLUSTER_SET: "Cluster",
    REST_PAUSE: "Rest-Pause",
    MYO_REPS: "Myo-Reps",
    EMOM: "EMOM",
    AMRAP: "AMRAP",
    EDT: "EDT",
    DROP_SET: "Drop Set",
    STRIP_SET: "Strip Set",
    MECHANICAL_DROP_SET: "Drop Mecánico",
    LENGTHENED_PARTIALS: "Parciales",
    METHOD_21: "Método 21",
    BI_SET: "Bi-Serie",
    SUPER_SET: "Súper-Serie",
    TRI_SET: "Tri-Serie",
    GIANT_SET: "Gigante",
    PRE_EXHAUSTION: "Pre-Agot.",
    POST_EXHAUSTION: "Post-Agot.",
    TEMPO_TRAINING: "Cadencia",
    PAUSED_REPS: "Pausadas",
    ECCENTRICS: "Excéntricas",
    PEAK_CONTRACTION: "Pico Contr.",
    BFR: "BFR",
  },
};

export function formatTechnique(
  value: TrainingTechnique | null | undefined,
  lang: AppLanguage = "pt-BR"
): string {
  if (!value) return "";
  return TRAINING_TECHNIQUE_LABELS_I18N[lang][value] ?? value;
}

export function formatTechniqueShort(
  value: TrainingTechnique | null | undefined,
  lang: AppLanguage = "pt-BR"
): string {
  if (!value) return "";
  return TRAINING_TECHNIQUE_SHORT_I18N[lang][value] ?? value;
}

export const ALL_TRAINING_TECHNIQUES: TrainingTechnique[] = Object.keys(
  TRAINING_TECHNIQUE_LABELS_I18N["pt-BR"]
) as TrainingTechnique[];

export const TECHNIQUE_CATEGORY_ORDER: TechniqueCategory[] = [
  "BASE_PROGRESSION",
  "DENSITY_INTRA_SET",
  "SET_EXTENSION",
  "EXERCISE_GROUPING",
  "TEMPO_ISOMETRY",
];

const TECHNIQUE_CATEGORY_I18N: LocalizedRecord<TechniqueCategory> = {
  "pt-BR": {
    BASE_PROGRESSION: "A. Base e Progressão",
    DENSITY_INTRA_SET: "B. Densidade e Intra-Série",
    SET_EXTENSION: "C. Extensão de Série",
    EXERCISE_GROUPING: "D. Agrupamento",
    TEMPO_ISOMETRY: "E. Cadência e Isometria",
  },
  en: {
    BASE_PROGRESSION: "A. Base & Progression",
    DENSITY_INTRA_SET: "B. Density & Intra-Set",
    SET_EXTENSION: "C. Set Extension",
    EXERCISE_GROUPING: "D. Exercise Grouping",
    TEMPO_ISOMETRY: "E. Tempo & Isometrics",
  },
  es: {
    BASE_PROGRESSION: "A. Base y Progresión",
    DENSITY_INTRA_SET: "B. Densidad e Intra-Serie",
    SET_EXTENSION: "C. Extensión de Serie",
    EXERCISE_GROUPING: "D. Agrupación",
    TEMPO_ISOMETRY: "E. Cadencia e Isometría",
  },
};

export function formatTechniqueCategory(
  cat: TechniqueCategory,
  lang: AppLanguage = "pt-BR"
): string {
  return TECHNIQUE_CATEGORY_I18N[lang][cat] ?? cat;
}

const TIME_EFFICIENCY_I18N: LocalizedRecord<TimeEfficiency> = {
  "pt-BR": {
    LOW: "Baixa eficiência",
    MEDIUM: "Eficiência média",
    HIGH: "Alta eficiência",
  },
  en: {
    LOW: "Low efficiency",
    MEDIUM: "Medium efficiency",
    HIGH: "High efficiency",
  },
  es: {
    LOW: "Baja eficiencia",
    MEDIUM: "Eficiencia media",
    HIGH: "Alta eficiencia",
  },
};

export function formatTimeEfficiency(
  val: TimeEfficiency,
  lang: AppLanguage = "pt-BR"
): string {
  return TIME_EFFICIENCY_I18N[lang][val] ?? val;
}

// --- Goals, Equipment Access, Biometrics & Status ---

const GOAL_LABELS_I18N: LocalizedRecord<TrainingGoal> = {
  "pt-BR": {
    HYPERTROPHY: "Hipertrofia muscular",
    STRENGTH: "Força máxima",
    FAT_LOSS: "Definição / Perda de gordura",
    BODY_RECOMPOSITION: "Recomposição corporal",
    ENDURANCE: "Resistência muscular",
    GENERAL_HEALTH: "Saúde e condicionamento",
    ATHLETIC_PERFORMANCE: "Performance atlética",
  },
  en: {
    HYPERTROPHY: "Muscle Hypertrophy",
    STRENGTH: "Maximal Strength",
    FAT_LOSS: "Fat Loss / Cutting",
    BODY_RECOMPOSITION: "Body Recomposition",
    ENDURANCE: "Muscular Endurance",
    GENERAL_HEALTH: "Health & Fitness",
    ATHLETIC_PERFORMANCE: "Athletic Performance",
  },
  es: {
    HYPERTROPHY: "Hipertrofia muscular",
    STRENGTH: "Fuerza máxima",
    FAT_LOSS: "Definición / Pérdida de grasa",
    BODY_RECOMPOSITION: "Recomposición corporal",
    ENDURANCE: "Resistencia muscular",
    GENERAL_HEALTH: "Salud y acondicionamiento",
    ATHLETIC_PERFORMANCE: "Rendimiento atlético",
  },
};

const GOAL_DESCRIPTIONS_I18N: LocalizedRecord<TrainingGoal> = {
  "pt-BR": {
    HYPERTROPHY: "Volume otimizado em 6–15 repetições com tensão mecânica progressiva.",
    STRENGTH: "Cargas elevadas, baixas repetições e descanso estendido para SNC.",
    FAT_LOSS: "Preservação de massa magra com alta densidade metabólica.",
    BODY_RECOMPOSITION: "Equilíbrio entre ganho muscular e controle de gordura.",
    ENDURANCE: "Tolerância à fadiga, maior volume por série e intervalos curtos.",
    GENERAL_HEALTH: "Força funcional, longevidade articular e constância semanal.",
    ATHLETIC_PERFORMANCE: "Potência, estabilidade e padrões multiarticulares.",
  },
  en: {
    HYPERTROPHY: "Optimized 6–15 repetition volume with progressive mechanical tension.",
    STRENGTH: "Heavy loads, low repetitions, and extended CNS recovery rest periods.",
    FAT_LOSS: "Lean mass preservation with high metabolic training density.",
    BODY_RECOMPOSITION: "Balanced muscle growth alongside body-fat control.",
    ENDURANCE: "Fatigue tolerance, higher repetitions per set, and short rests.",
    GENERAL_HEALTH: "Functional strength, joint longevity, and weekly consistency.",
    ATHLETIC_PERFORMANCE: "Power output, stability, and compound athleticism.",
  },
  es: {
    HYPERTROPHY: "Volumen óptimo de 6–15 repeticiones con tensión mecánica progresiva.",
    STRENGTH: "Cargas altas, bajas repeticiones y descansos largos para el SNC.",
    FAT_LOSS: "Preservación de masa magra con alta densidad metabólica.",
    BODY_RECOMPOSITION: "Equilibrio entre ganancia muscular y control de grasa.",
    ENDURANCE: "Tolerancia a la fatiga, más volumen por serie y pausas cortas.",
    GENERAL_HEALTH: "Fuerza funcional, longevidad articular y constancia semanal.",
    ATHLETIC_PERFORMANCE: "Potencia, estabilidad y patrones multiarticulares.",
  },
};

export function formatGoal(
  value: TrainingGoal | null | undefined,
  lang: AppLanguage = "pt-BR"
): string {
  if (!value) return "";
  return GOAL_LABELS_I18N[lang][value] ?? value;
}

export function formatGoalDescription(
  value: TrainingGoal,
  lang: AppLanguage = "pt-BR"
): string {
  return GOAL_DESCRIPTIONS_I18N[lang][value] ?? "";
}

const EQUIPMENT_ACCESS_I18N: LocalizedRecord<EquipmentAccess> = {
  "pt-BR": {
    FULL_GYM: "Academia completa",
    HOME_DUMBBELLS: "Casa com halteres e banco",
    HOME_BARBELL: "Home Gym (barra, anilhas e rack)",
    CALISTHENICS: "Calistenia / Peso corporal",
    MINIMAL_BANDS: "Elásticos e equipamento mínimo",
  },
  en: {
    FULL_GYM: "Full commercial gym",
    HOME_DUMBBELLS: "Home dumbbells & bench",
    HOME_BARBELL: "Home gym (barbell, plates & rack)",
    CALISTHENICS: "Calisthenics / Bodyweight",
    MINIMAL_BANDS: "Resistance bands & minimal gear",
  },
  es: {
    FULL_GYM: "Gimnasio completo",
    HOME_DUMBBELLS: "Casa con mancuernas y banco",
    HOME_BARBELL: "Home Gym (barra, discos y rack)",
    CALISTHENICS: "Calistenia / Peso corporal",
    MINIMAL_BANDS: "Bandas elásticas y equipo mínimo",
  },
};

export function formatEquipmentAccess(
  value: EquipmentAccess | null | undefined,
  lang: AppLanguage = "pt-BR"
): string {
  if (!value) return "";
  return EQUIPMENT_ACCESS_I18N[lang][value] ?? value;
}

const STRESS_LEVEL_I18N: LocalizedRecord<StressLevel> = {
  "pt-BR": { LOW: "Baixo", MODERATE: "Moderado", HIGH: "Alto" },
  en: { LOW: "Low", MODERATE: "Moderate", HIGH: "High" },
  es: { LOW: "Bajo", MODERATE: "Moderado", HIGH: "Alto" },
};

export function formatStressLevel(
  value: StressLevel,
  lang: AppLanguage = "pt-BR"
): string {
  return STRESS_LEVEL_I18N[lang][value] ?? value;
}

const RECOVERY_CAPACITY_I18N: LocalizedRecord<RecoveryCapacity> = {
  "pt-BR": {
    LOW: "Baixa (preciso de mais descanso)",
    MODERATE: "Moderada (padrão)",
    HIGH: "Alta (recupero rápido)",
  },
  en: {
    LOW: "Low (need extra recovery)",
    MODERATE: "Moderate (standard)",
    HIGH: "High (fast recovery)",
  },
  es: {
    LOW: "Baja (necesito más descanso)",
    MODERATE: "Moderada (estándar)",
    HIGH: "Alta (recupero rápido)",
  },
};

export function formatRecoveryCapacity(
  value: RecoveryCapacity,
  lang: AppLanguage = "pt-BR"
): string {
  return RECOVERY_CAPACITY_I18N[lang][value] ?? value;
}

const ACTIVITY_LEVEL_I18N: LocalizedRecord<ActivityLevel> = {
  "pt-BR": {
    SEDENTARY: "Sedentário (escritório)",
    LIGHT: "Leve (caminhadas eventuais)",
    MODERATE: "Moderado (em pé / ativo no dia)",
    ACTIVE: "Ativo (trabalho físico ou esportes)",
    VERY_ACTIVE: "Muito ativo (atleta / alta rotina física)",
  },
  en: {
    SEDENTARY: "Sedentary (desk job)",
    LIGHT: "Light (occasional walking)",
    MODERATE: "Moderate (on feet / active day)",
    ACTIVE: "Active (physical job or sports)",
    VERY_ACTIVE: "Very active (athlete / high daily demand)",
  },
  es: {
    SEDENTARY: "Sedentario (oficina)",
    LIGHT: "Ligero (caminatas ocasionales)",
    MODERATE: "Moderado (de pie / activo)",
    ACTIVE: "Activo (trabajo físico o deportes)",
    VERY_ACTIVE: "Muy activo (atleta / alta demanda física)",
  },
};

export function formatActivityLevel(
  value: ActivityLevel,
  lang: AppLanguage = "pt-BR"
): string {
  return ACTIVITY_LEVEL_I18N[lang][value] ?? value;
}

const FITNESS_LEVEL_I18N: LocalizedRecord<FitnessLevel> = {
  "pt-BR": {
    BEGINNER: "Iniciante",
    INTERMEDIATE: "Intermediário",
    ADVANCED: "Avançado",
  },
  en: {
    BEGINNER: "Beginner",
    INTERMEDIATE: "Intermediate",
    ADVANCED: "Advanced",
  },
  es: {
    BEGINNER: "Principiante",
    INTERMEDIATE: "Intermedio",
    ADVANCED: "Avanzado",
  },
};

export function formatFitnessLevel(
  value: FitnessLevel | null | undefined,
  lang: AppLanguage = "pt-BR"
): string {
  if (!value) return "";
  return FITNESS_LEVEL_I18N[lang][value] ?? value;
}

const SEX_LABELS_I18N: LocalizedRecord<Sex> = {
  "pt-BR": {
    MALE: "Masculino",
    FEMALE: "Feminino",
    OTHER: "Outro",
    PREFER_NOT_TO_SAY: "Prefiro não informar",
  },
  en: {
    MALE: "Male",
    FEMALE: "Female",
    OTHER: "Other",
    PREFER_NOT_TO_SAY: "Prefer not to say",
  },
  es: {
    MALE: "Masculino",
    FEMALE: "Femenino",
    OTHER: "Otro",
    PREFER_NOT_TO_SAY: "Prefiero no informar",
  },
};

export function formatSex(value: Sex, lang: AppLanguage = "pt-BR"): string {
  return SEX_LABELS_I18N[lang][value] ?? value;
}

const STATUS_LABELS_I18N: LocalizedRecord<TrainingLogStatus> = {
  "pt-BR": {
    PLANNED: "Planejado",
    COMPLETED: "Concluído",
    SKIPPED: "Pulado",
    REST: "Descanso",
  },
  en: {
    PLANNED: "Planned",
    COMPLETED: "Completed",
    SKIPPED: "Skipped",
    REST: "Rest",
  },
  es: {
    PLANNED: "Planeado",
    COMPLETED: "Completado",
    SKIPPED: "Saltado",
    REST: "Descanso",
  },
};

export function formatStatus(
  status: TrainingLogStatus,
  lang: AppLanguage = "pt-BR"
): string {
  return STATUS_LABELS_I18N[lang][status] ?? status;
}

export const WEIGHT_UNIT_LABELS: Record<WeightUnit, string> = {
  KG: "kg",
  LB: "lb",
};

// --- Injuries & Priority Muscles ---

const INJURY_VALUES = [
  "lombar",
  "hernia_disco",
  "ombro",
  "joelho",
  "condromalacia",
  "punho_cotovelo",
  "quadril",
  "pescoco",
  "tornozelo",
  "peitoral",
] as const;

const INJURY_LABELS_I18N: LocalizedRecord<string> = {
  "pt-BR": {
    lombar: "Lombar / Coluna",
    hernia_disco: "Hérnia de Disco / Ciático",
    ombro: "Ombros / Manguito",
    joelho: "Joelhos / Ligamentos",
    condromalacia: "Condromalácia Patelar",
    punho_cotovelo: "Punho / Cotovelo",
    quadril: "Quadril / Pubalgia",
    pescoco: "Cervical / Pescoço",
    tornozelo: "Tornozelo / Pé",
    peitoral: "Peitoral / Esterno",
  },
  en: {
    lombar: "Lower Back / Spine",
    hernia_disco: "Disc Herniation / Sciatica",
    ombro: "Shoulders / Rotator Cuff",
    joelho: "Knees / Ligaments",
    condromalacia: "Patellar Chondromalacia",
    punho_cotovelo: "Wrist / Elbow",
    quadril: "Hips / Groin",
    pescoco: "Neck / Cervical",
    tornozelo: "Ankle / Foot",
    peitoral: "Chest / Sternum",
  },
  es: {
    lombar: "Lumbar / Columna",
    hernia_disco: "Hernia Discal / Ciática",
    ombro: "Hombros / Manguito",
    joelho: "Rodillas / Ligamentos",
    condromalacia: "Condromalacia Rotuliana",
    punho_cotovelo: "Muñeca / Codo",
    quadril: "Cadera / Pubalgia",
    pescoco: "Cuello / Cervical",
    tornozelo: "Tobillo / Pie",
    peitoral: "Pecho / Esternón",
  },
};

export function getInjuryOptions(
  lang: AppLanguage = "pt-BR"
): { value: string; label: string }[] {
  return INJURY_VALUES.map((value) => ({
    value,
    label: INJURY_LABELS_I18N[lang][value] ?? value,
  }));
}

export function formatInjuryLabel(
  value: string,
  lang: AppLanguage = "pt-BR"
): string {
  const key = value.trim().toLowerCase();
  return INJURY_LABELS_I18N[lang][key] ?? formatCatalogFallback(value);
}

const PRIORITY_MUSCLE_VALUES = [
  "chest",
  "back",
  "quads",
  "hamstrings_glutes",
  "shoulders",
  "biceps",
  "triceps",
  "forearms",
  "calves",
  "abs",
] as const;

const PRIORITY_MUSCLE_I18N: LocalizedRecord<string> = {
  "pt-BR": {
    chest: "Peitoral",
    back: "Costas / Dorsais",
    quads: "Quadríceps",
    hamstrings_glutes: "Posteriores e Glúteos",
    shoulders: "Ombros / Deltoides",
    biceps: "Bíceps",
    triceps: "Tríceps",
    forearms: "Antebraços",
    calves: "Panturrilhas",
    abs: "Abdômen / Core",
  },
  en: {
    chest: "Chest",
    back: "Back / Lats",
    quads: "Quads",
    hamstrings_glutes: "Hamstrings & Glutes",
    shoulders: "Shoulders / Delts",
    biceps: "Biceps",
    triceps: "Triceps",
    forearms: "Forearms",
    calves: "Calves",
    abs: "Abs / Core",
  },
  es: {
    chest: "Pecho",
    back: "Espalda / Dorsales",
    quads: "Cuádriceps",
    hamstrings_glutes: "Isquiotibiales y Glúteos",
    shoulders: "Hombros / Deltoides",
    biceps: "Bíceps",
    triceps: "Tríceps",
    forearms: "Antebrazos",
    calves: "Gemelos",
    abs: "Abdomen / Core",
  },
};

export function getPriorityMuscleOptions(
  lang: AppLanguage = "pt-BR"
): { value: string; label: string }[] {
  return PRIORITY_MUSCLE_VALUES.map((value) => ({
    value,
    label: PRIORITY_MUSCLE_I18N[lang][value] ?? value,
  }));
}

export function formatPriorityMuscleLabel(
  value: string,
  lang: AppLanguage = "pt-BR"
): string {
  const key = value.trim().toLowerCase();
  return PRIORITY_MUSCLE_I18N[lang][key] ?? formatCatalogFallback(value);
}

// --- ExerciseDB Body Parts, Target Muscles, Equipments (3 Languages) ---

const BODY_PART_I18N: LocalizedRecord<string> = {
  "pt-BR": {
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
  },
  en: {
    back: "Back",
    cardio: "Cardio",
    chest: "Chest",
    "lower arms": "Forearms",
    "lower legs": "Calves",
    neck: "Neck",
    shoulders: "Shoulders",
    "upper arms": "Upper Arms",
    "upper legs": "Upper Legs & Glutes",
    waist: "Abs & Core",
    general: "General",
  },
  es: {
    back: "Espalda",
    cardio: "Cardio",
    chest: "Pecho",
    "lower arms": "Antebrazos",
    "lower legs": "Gemelos",
    neck: "Cuello",
    shoulders: "Hombros",
    "upper arms": "Brazos",
    "upper legs": "Piernas y glúteos",
    waist: "Abdomen y core",
    general: "General",
  },
};

const TARGET_MUSCLE_I18N: LocalizedRecord<string> = {
  "pt-BR": {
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
    "inner thighs": "Parte interna das coxas",
    "lateral deltoids": "Deltoide lateral",
    "latissimus dorsi": "Grande dorsal",
    "lower abs": "Abdômen inferior",
    "lower back": "Lombar",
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
  },
  en: {
    abductors: "Hip Abductors",
    abs: "Abs",
    adductors: "Adductors",
    biceps: "Biceps",
    calves: "Calves",
    "cardiovascular system": "Cardiovascular System",
    delts: "Deltoids",
    forearms: "Forearms",
    glutes: "Glutes",
    hamstrings: "Hamstrings",
    lats: "Lats",
    "levator scapulae": "Levator Scapulae",
    pectorals: "Pectorals",
    quads: "Quadriceps",
    "serratus anterior": "Serratus Anterior",
    spine: "Spinal Erectors",
    traps: "Traps",
    triceps: "Triceps",
    "upper back": "Upper Back",
    abdominals: "Abdominals",
    "ankle stabilizers": "Ankle Stabilizers",
    ankles: "Ankles",
    "anterior deltoids": "Anterior Deltoids",
    back: "Back",
    brachialis: "Brachialis",
    chest: "Chest",
    core: "Core",
    deltoids: "Deltoids",
    feet: "Feet",
    gastrocnemius: "Gastrocnemius",
    "grip muscles": "Grip Muscles",
    groin: "Groin & Adductors",
    hands: "Hands",
    "hip flexors": "Hip Flexors",
    "inner thighs": "Inner Thighs",
    "lateral deltoids": "Lateral Deltoids",
    "latissimus dorsi": "Latissimus Dorsi",
    "lower abs": "Lower Abs",
    "lower back": "Lower Back",
    obliques: "Obliques",
    quadriceps: "Quadriceps",
    "rear deltoids": "Rear Deltoids",
    rhomboids: "Rhomboids",
    "rotator cuff": "Rotator Cuff",
    shins: "Tibialis Anterior",
    shoulders: "Shoulders",
    soleus: "Soleus",
    sternocleidomastoid: "Sternocleidomastoid",
    trapezius: "Trapezius",
    "upper chest": "Upper Chest",
    "wrist extensors": "Wrist Extensors",
    "wrist flexors": "Wrist Flexors",
    wrists: "Wrists",
    "full body": "Full Body",
  },
  es: {
    abductors: "Abductores de cadera",
    abs: "Recto abdominal",
    adductors: "Aductores",
    biceps: "Bíceps braquial",
    calves: "Gemelos",
    "cardiovascular system": "Sistema cardiovascular",
    delts: "Deltoides",
    forearms: "Antebrazos",
    glutes: "Glúteos",
    hamstrings: "Isquiotibiales",
    lats: "Dorsal ancho",
    "levator scapulae": "Elevador de la escápula",
    pectorals: "Pectoral mayor",
    quads: "Cuádriceps",
    "serratus anterior": "Serrato anterior",
    spine: "Erectores espinales",
    traps: "Trapecio",
    triceps: "Tríceps braquial",
    "upper back": "Espalda alta",
    abdominals: "Abdominales",
    "ankle stabilizers": "Estabilizadores del tobillo",
    ankles: "Tobillos",
    "anterior deltoids": "Deltoides anterior",
    back: "Espalda",
    brachialis: "Braquial",
    chest: "Pecho",
    core: "Core",
    deltoids: "Deltoides",
    feet: "Pies",
    gastrocnemius: "Gastrocnemio",
    "grip muscles": "Músculos de agarre",
    groin: "Ingle y aductores",
    hands: "Manos",
    "hip flexors": "Flexores de cadera",
    "inner thighs": "Cara interna del muslo",
    "lateral deltoids": "Deltoides lateral",
    "latissimus dorsi": "Dorsal ancho",
    "lower abs": "Abdomen inferior",
    "lower back": "Lumbar",
    obliques: "Oblicuos",
    quadriceps: "Cuádriceps",
    "rear deltoids": "Deltoides posterior",
    rhomboids: "Romboides",
    "rotator cuff": "Manguito rotador",
    shins: "Tibial anterior",
    shoulders: "Hombros",
    soleus: "Sóleo",
    sternocleidomastoid: "Esternocleidomastoideo",
    trapezius: "Trapecio",
    "upper chest": "Pectoral superior",
    "wrist extensors": "Extensores de muñeca",
    "wrist flexors": "Flexores de muñeca",
    wrists: "Muñecas",
    "full body": "Cuerpo completo",
  },
};

const EQUIPMENT_I18N: LocalizedRecord<string> = {
  "pt-BR": {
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
  },
  en: {
    assisted: "Assisted Machine",
    band: "Band",
    barbell: "Barbell",
    "body weight": "Bodyweight",
    "bosu ball": "BOSU Ball",
    cable: "Cable",
    dumbbell: "Dumbbells",
    "elliptical machine": "Elliptical",
    "ez barbell": "EZ Barbell",
    hammer: "Hammer Machine",
    kettlebell: "Kettlebell",
    "leverage machine": "Leverage Machine",
    "medicine ball": "Medicine Ball",
    "olympic barbell": "Olympic Barbell",
    "resistance band": "Resistance Band",
    roller: "Foam Roller",
    rope: "Rope",
    "skierg machine": "SkiErg",
    "sled machine": "Sled Machine",
    "smith machine": "Smith Machine",
    "stability ball": "Stability Ball",
    "stationary bike": "Stationary Bike",
    "stepmill machine": "Stepmill",
    tire: "Tire",
    "trap bar": "Trap Bar",
    "upper body ergometer": "Upper Body Ergometer",
    weighted: "Weighted",
    "wheel roller": "Ab Wheel",
  },
  es: {
    assisted: "Máquina asistida",
    band: "Banda",
    barbell: "Barra",
    "body weight": "Peso corporal",
    "bosu ball": "Media bola BOSU",
    cable: "Polea / Cable",
    dumbbell: "Mancuernas",
    "elliptical machine": "Elíptica",
    "ez barbell": "Barra Z",
    hammer: "Máquina articulada Hammer",
    kettlebell: "Kettlebell",
    "leverage machine": "Máquina de palanca",
    "medicine ball": "Balón medicinal",
    "olympic barbell": "Barra olímpica",
    "resistance band": "Banda de resistencia",
    roller: "Rodillo de espuma",
    rope: "Cuerda",
    "skierg machine": "SkiErg",
    "sled machine": "Prensa / Trineo",
    "smith machine": "Máquina Smith",
    "stability ball": "Pelota suiza",
    "stationary bike": "Bicicleta estática",
    "stepmill machine": "Escaladora",
    tire: "Neumático",
    "trap bar": "Barra hexagonal",
    "upper body ergometer": "Ergómetro superior",
    weighted: "Con lastre",
    "wheel roller": "Rueda abdominal",
  },
};

function formatCatalogFallback(value: string): string {
  const cleaned = value.trim();
  if (!cleaned) return "";
  return cleaned.charAt(0).toUpperCase() + cleaned.slice(1);
}

export function formatBodyPart(
  value: string | null | undefined,
  lang: AppLanguage = "pt-BR"
): string {
  if (!value) return "";
  const key = value.trim().toLowerCase();
  return BODY_PART_I18N[lang][key] ?? formatCatalogFallback(value);
}

export function formatTargetMuscle(
  value: string | null | undefined,
  lang: AppLanguage = "pt-BR"
): string {
  if (!value) return "";
  const key = value.trim().toLowerCase();
  return TARGET_MUSCLE_I18N[lang][key] ?? formatCatalogFallback(value);
}

export function formatEquipment(
  value: string | null | undefined,
  lang: AppLanguage = "pt-BR"
): string {
  if (!value) return "";
  const key = value.trim().toLowerCase();
  return EQUIPMENT_I18N[lang][key] ?? formatCatalogFallback(value);
}

// --- Cadence Decoder (3 Languages) ---

export function decodeCadence(
  cadence: string | null | undefined,
  lang: AppLanguage = "pt-BR"
): string | null {
  if (!cadence) return null;
  const parts = cadence
    .trim()
    .split("-")
    .map((p) => p.trim())
    .filter(Boolean);
  if (parts.length < 3) return cadence.trim() || null;
  const [ecc, bot, con, top] = parts;

  if (lang === "en") {
    const chunks = [`LOWER ${ecc}s`];
    if (bot && bot !== "0") chunks.push(`PAUSE ${bot}s`);
    chunks.push(
      `LIFT ${con.toUpperCase() === "X" ? "EXPLOSIVE" : `${con}s`}`
    );
    if (top && top !== "0") chunks.push(`TOP ${top}s`);
    return chunks.join(" · ");
  }

  if (lang === "es") {
    const chunks = [`BAJADA ${ecc}s`];
    if (bot && bot !== "0") chunks.push(`PAUSA ${bot}s`);
    chunks.push(
      `SUBIDA ${con.toUpperCase() === "X" ? "EXPLOSIVA" : `${con}s`}`
    );
    if (top && top !== "0") chunks.push(`ARRIBA ${top}s`);
    return chunks.join(" · ");
  }

  const chunks = [`DESCIDA ${ecc}s`];
  if (bot && bot !== "0") chunks.push(`PAUSA ${bot}s`);
  chunks.push(
    `SUBIDA ${con.toUpperCase() === "X" ? "EXPLOSIVA" : `${con}s`}`
  );
  if (top && top !== "0") chunks.push(`TOPO ${top}s`);
  return chunks.join(" · ");
}

export const formatCadenceGuide = decodeCadence;

// --- Numbers, Volume, Time, BMI, Dates ---

export function formatSeconds(seconds: number | null | undefined): string {
  if (seconds == null || Number.isNaN(seconds)) {
    return "0s";
  }
  const s = Math.max(0, Math.round(seconds));
  if (s < 60) {
    return `${s}s`;
  }
  const mins = Math.floor(s / 60);
  const rem = s % 60;
  return rem === 0 ? `${mins}min` : `${mins}m ${rem}s`;
}

export function formatDurationVerbose(
  seconds: number | null | undefined
): string {
  if (seconds == null || Number.isNaN(seconds)) {
    return "—";
  }
  const total = Math.max(0, Math.round(seconds));
  const hours = Math.floor(total / 3600);
  const mins = Math.floor((total % 3600) / 60);
  const secs = total % 60;
  if (hours > 0) {
    return `${hours}h ${String(mins).padStart(2, "0")}min`;
  }
  if (mins > 0) {
    return `${mins}min ${String(secs).padStart(2, "0")}s`;
  }
  return `${secs}s`;
}

export function formatVolume(
  volume: number | null | undefined,
  unit: WeightUnit,
  lang: AppLanguage = "pt-BR"
): string {
  if (volume == null || !Number.isFinite(volume)) return "0";
  const label = WEIGHT_UNIT_LABELS[unit];
  if (volume >= 1000) {
    return `${(volume / 1000).toFixed(1)}t`;
  }
  const locale = LANGUAGE_META[lang].locale;
  return `${Math.round(volume).toLocaleString(locale)} ${label}`;
}

export function calculateBmi(
  weightKg: number | null | undefined,
  heightCm: number | null | undefined,
  lang: AppLanguage = "pt-BR"
): { value: number; category: string } | null {
  if (!weightKg || !heightCm || weightKg <= 0 || heightCm <= 0) {
    return null;
  }
  const heightM = heightCm / 100;
  const value = weightKg / (heightM * heightM);

  const labels =
    lang === "en"
      ? ["Underweight", "Normal", "Overweight", "Obese"]
      : lang === "es"
        ? ["Bajo peso", "Peso normal", "Sobrepeso", "Obesidad"]
        : ["Abaixo do peso", "Peso adequado", "Sobrepeso", "Obesidade"];

  let category = labels[1];
  if (value < 18.5) category = labels[0];
  else if (value < 25) category = labels[1];
  else if (value < 30) category = labels[2];
  else category = labels[3];

  return { value, category };
}

export function getTodayIsoDate(): string {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, "0");
  const d = String(now.getDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

export function shiftIsoDate(isoDate: string, deltaDays: number): string {
  const [y, m, d] = isoDate.split("-").map(Number);
  const dt = new Date(y, (m || 1) - 1, d || 1);
  dt.setDate(dt.getDate() + deltaDays);
  const ny = dt.getFullYear();
  const nm = String(dt.getMonth() + 1).padStart(2, "0");
  const nd = String(dt.getDate()).padStart(2, "0");
  return `${ny}-${nm}-${nd}`;
}

export function formatDateLong(
  isoDate: string,
  lang: AppLanguage = "pt-BR"
): string {
  const [y, m, d] = isoDate.split("-").map(Number);
  if (!y || !m || !d) return isoDate;
  const dt = new Date(y, m - 1, d);
  return new Intl.DateTimeFormat(LANGUAGE_META[lang].locale, {
    weekday: "long",
    day: "2-digit",
    month: "long",
    year: "numeric",
  }).format(dt);
}

export function formatShortDate(
  isoDate: string,
  lang: AppLanguage = "pt-BR"
): string {
  const clean = isoDate.slice(0, 10);
  const [y, m, d] = clean.split("-").map(Number);
  if (!y || !m || !d) return isoDate;
  if (lang === "en") {
    return `${String(m).padStart(2, "0")}/${String(d).padStart(2, "0")}/${y}`;
  }
  return `${String(d).padStart(2, "0")}/${String(m).padStart(2, "0")}/${y}`;
}

export function isValidIsoDate(raw: string | null | undefined): raw is string {
  if (!raw) return false;
  return /^\d{4}-\d{2}-\d{2}$/.test(raw);
}

/**
 * Extracts a FIT-XXXX-XXXX share code from either raw user input or a pasted URL.
 */
export function extractShareCode(raw: string): string | null {
  const trimmed = raw.trim();
  if (!trimmed) return null;
  const fitMatch = trimmed.match(/FIT-[A-Z0-9]{4}-[A-Z0-9]{4}/i);
  if (fitMatch) {
    return fitMatch[0].toUpperCase();
  }
  const urlMatch = trimmed.match(/\/share\/([A-Za-z0-9-]+)/i);
  if (urlMatch && urlMatch[1]) {
    return urlMatch[1].toUpperCase();
  }
  if (/^[A-Za-z0-9-]{6,32}$/.test(trimmed)) {
    return trimmed.toUpperCase();
  }
  return null;
}

/**
 * Validates that a ?next= redirect target is a safe relative internal path.
 */
export function sanitizeNextPath(raw: string | null | undefined): string | null {
  if (!raw) return null;
  const trimmed = raw.trim();
  if (!trimmed.startsWith("/") || trimmed.startsWith("//")) return null;
  if (trimmed.includes("://")) return null;
  return trimmed;
}
