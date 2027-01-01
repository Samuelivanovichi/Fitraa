// Exact TypeScript contracts matching com.fitraa.web.*, com.fitraa.application.*, and com.fitraa.domain.*

export type FitnessLevel = "BEGINNER" | "INTERMEDIATE" | "ADVANCED";

export type Sex = "MALE" | "FEMALE" | "OTHER" | "PREFER_NOT_TO_SAY";

export type WeightUnit = "KG" | "LB";

export type AccentColor =
  | "CRIMSON"
  | "WHITE"
  | "ORANGE"
  | "PURPLE"
  | "EMERALD"
  | "BLUE"
  | "GOLD"
  | "TEAL"
  | "ROSE"
  | "SLATE"
  | "SAGE";

export type ThemeMode = "DARK" | "LIGHT";

export type ThemePreset =
  | "DEFAULT"
  | "IMPERIAL_SALON"
  | "EMERALD_REALM"
  | "DEEP_ABYSS"
  | "DESERT_ALCHEMY"
  | "TIME_LABYRINTH"
  | "REACTOR_ZONE"
  | "SCARLET_DOMAIN"
  | "PHANTOM_VIOLET"
  | "STEEL_AURA"
  | "STELLAR_GOLD"
  | "URBAN_WEB"
  | "NOCTURNE_VELVET"
  | "GILDED_ROSE";

export type SoundProfile =
  | "TACTICAL_BEEP"
  | "BOXING_BELL"
  | "CLEAN_DIGITAL"
  | "DEEP_PULSE"
  | "SOFT_CHIME"
  | "GYM_WHISTLE"
  | "CYBER_SYNTH"
  | "ZEN_GONG";

export type SplitType =
  | "FULL_BODY"
  | "AB"
  | "UPPER_LOWER"
  | "ABC"
  | "THREE_DAYS"
  | "ABCD"
  | "ABCDE"
  | "FIVE_DAYS"
  | "PUSH_PULL_LEGS"
  | "PPLUL"
  | "ARNOLD_SPLIT"
  | "TORSO_LIMBS"
  | "ANTERIOR_POSTERIOR"
  | "HLM"
  | "SPECIALIZATION"
  | "CUSTOM";

export type SetMode =
  | "STANDARD"
  | "CLUSTER"
  | "REST_PAUSE"
  | "DROPSET"
  | "EMOM"
  | "AMRAP"
  | "CUSTOM";

export type TrainingTechnique =
  | "STRAIGHT_SETS"
  | "ASCENDING_PYRAMID"
  | "REVERSE_PYRAMID"
  | "WAVE_LOADING"
  | "GVT"
  | "FST_7"
  | "CLUSTER_SET"
  | "REST_PAUSE"
  | "MYO_REPS"
  | "EMOM"
  | "AMRAP"
  | "EDT"
  | "DROP_SET"
  | "STRIP_SET"
  | "MECHANICAL_DROP_SET"
  | "LENGTHENED_PARTIALS"
  | "METHOD_21"
  | "BI_SET"
  | "SUPER_SET"
  | "TRI_SET"
  | "GIANT_SET"
  | "PRE_EXHAUSTION"
  | "POST_EXHAUSTION"
  | "TEMPO_TRAINING"
  | "PAUSED_REPS"
  | "ECCENTRICS"
  | "PEAK_CONTRACTION"
  | "BFR";

export type TechniqueCategory =
  | "BASE_PROGRESSION"
  | "DENSITY_INTRA_SET"
  | "SET_EXTENSION"
  | "EXERCISE_GROUPING"
  | "TEMPO_ISOMETRY";

export type TimeEfficiency = "LOW" | "MEDIUM" | "HIGH";

export type ExerciseTypeCategory =
  | "COMPOUND_FREE"
  | "COMPOUND_MACHINE"
  | "ISOLATION"
  | "BODYWEIGHT"
  | "CARDIO";

export type TrainingGoal =
  | "HYPERTROPHY"
  | "STRENGTH"
  | "FAT_LOSS"
  | "BODY_RECOMPOSITION"
  | "ENDURANCE"
  | "GENERAL_HEALTH"
  | "ATHLETIC_PERFORMANCE";

export type EquipmentAccess =
  | "FULL_GYM"
  | "HOME_DUMBBELLS"
  | "HOME_BARBELL"
  | "CALISTHENICS"
  | "MINIMAL_BANDS";

export type StressLevel = "LOW" | "MODERATE" | "HIGH";

export type RecoveryCapacity = "LOW" | "MODERATE" | "HIGH";

export type ActivityLevel =
  | "SEDENTARY"
  | "LIGHT"
  | "MODERATE"
  | "ACTIVE"
  | "VERY_ACTIVE";

export type QuestionnaireMode = "SHORT" | "LONG";

export type TrainingLogStatus = "PLANNED" | "COMPLETED" | "SKIPPED" | "REST";

export type WorkoutItemRole = "MAIN" | "WARMUP" | "MOBILITY";

export type SportFocusMode =
  | "NONE"
  | "COMPLEMENT_HYPERTROPHY"
  | "PERFORMANCE_EXPLOSION"
  | "INJURY_PREVENTION"
  | "IN_SEASON_MAINTENANCE";

export type TrainingSessionMode =
  | "STANDARD"
  | "HOME_CALISTHENICS"
  | "CUSTOM_AI_DAY";

// --- RFC 7807 ProblemDetail ---

export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
  timestamp?: string;
  errors?: Record<string, string>;
  retryAfterSeconds?: number;
}

// --- Auth & User Profile (Ficha Técnica Científica) ---

export interface UserProfile {
  id: string;
  email: string;
  fullName: string;
  weightKg: number | null;
  heightCm: number | null;
  age: number | null;
  sex: Sex | null;
  fitnessLevel: FitnessLevel | null;
  sessionDurationMinutes: number | null;
  weightUnit: WeightUnit;
  soundEnabled: boolean;
  soundProfile: SoundProfile;
  accentColor: AccentColor;
  themeMode: ThemeMode;
  themePreset: ThemePreset;
  avatarUrl: string | null;
  language: "pt-BR" | "en" | "es";
  onboardingCompleted: boolean;
  primaryGoal: TrainingGoal | null;
  trainingExperienceMonths: number | null;
  daysPerWeekAvailable: number | null;
  equipmentAccess: EquipmentAccess | null;
  sleepHoursAvg: number | null;
  stressLevel: StressLevel | null;
  recoveryCapacity: RecoveryCapacity | null;
  bodyFatPercentage: number | null;
  activityLevel: ActivityLevel | null;
  injuriesLimitations: string[];
  priorityMuscleGroups: string[];
  missingGymEquipment?: string[];
  homeEquipment?: string[];
  practicedSports?: string[];
  sportFocus?: SportFocusMode | string | null;
  preferredSplitType: SplitType | null;
  lgpdConsentAcceptedAt?: string | null;
  lgpdConsentVersion?: string | null;
  healthDataConsentAcceptedAt?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface SecurityAuditEventView {
  id: string;
  eventType: string;
  outcome: string;
  maskedIp: string | null;
  userAgentSummary: string | null;
  createdAt: string;
}

export interface SupplementItemView {
  code: string;
  name: string;
  priority: string;
  evidenceGrade: string;
  dosage: string;
  timing: string;
  benefit: string;
  productCategory?: string;
  searchKeywords?: string[];
  recommendedFormat?: string;
  relevanceScore?: number;
}

export interface SupplementPlanView {
  dailyProteinGrams: number;
  proteinGramsPerKg: number;
  dailyWaterLiters: number;
  athleteProfileTag?: string;
  detectedSignals?: string[];
  items: SupplementItemView[];
  physiologyNotes: string[];
  disclaimer: string;
}

export type UserProfileResponse = UserProfile;

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: UserProfile;
  refreshToken?: string | null;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  email: string;
  password: string;
  fullName: string;
  lgpdConsentAccepted?: boolean;
  healthDataConsentAccepted?: boolean;
}

export interface UpdateProfileRequest {
  fullName?: string | null;
  weightKg?: number | null;
  heightCm?: number | null;
  age?: number | null;
  sex?: Sex | null;
  fitnessLevel?: FitnessLevel | null;
  sessionDurationMinutes?: number | null;
  weightUnit?: WeightUnit | null;
  soundEnabled?: boolean | null;
  soundProfile?: SoundProfile | null;
  accentColor?: AccentColor | null;
  themeMode?: ThemeMode | null;
  themePreset?: ThemePreset | null;
  language?: "pt-BR" | "en" | "es" | null;
  onboardingCompleted?: boolean | null;
  primaryGoal?: TrainingGoal | null;
  trainingExperienceMonths?: number | null;
  daysPerWeekAvailable?: number | null;
  equipmentAccess?: EquipmentAccess | null;
  sleepHoursAvg?: number | null;
  stressLevel?: StressLevel | null;
  recoveryCapacity?: RecoveryCapacity | null;
  bodyFatPercentage?: number | null;
  activityLevel?: ActivityLevel | null;
  injuriesLimitations?: string[] | null;
  priorityMuscleGroups?: string[] | null;
  missingGymEquipment?: string[] | null;
  homeEquipment?: string[] | null;
  practicedSports?: string[] | null;
  sportFocus?: SportFocusMode | string | null;
  preferredSplitType?: SplitType | null;
}

// --- Scientific Catalogs ---

export interface SetTechniqueProfile {
  code: TrainingTechnique;
  namePt: string;
  category: TechniqueCategory;
  howItWorksPt: string;
  purposePt: string;
  minLevel: FitnessLevel;
  fatigueCost: number;
  timeEfficiency: TimeEfficiency;
  allowedExerciseTypes: ExerciseTypeCategory[];
  timerMode: SetMode;
  defaultSets: number;
  defaultReps: string;
  defaultRestSeconds: number;
  defaultIntraRestSeconds: number | null;
  defaultClustersPerSet: number | null;
  defaultWorkSeconds: number | null;
  defaultCadence: string | null;
}

export interface SplitProfile {
  code: SplitType;
  namePt: string;
  frequencyLabel: string;
  typicalDistribution: string;
  recommendedFor: string;
  prosAndNotes: string;
  minDays: number;
  maxDays: number;
}

// --- Questionnaire ---

export interface QuestionnaireOption {
  value: string;
  label: string;
  hint: string;
}

export interface QuestionnaireQuestion {
  id: string;
  order: number;
  category: string;
  prompt: string;
  options: QuestionnaireOption[];
  multiSelect?: boolean;
  maxSelections?: number;
  scientificBasis?: string | null;
  exclusiveOptionValue?: string | null;
}

export interface EquipmentItemView {
  code: string;
  category: string;
  categoryLabel: string;
  name: string;
  description: string;
  iconKey: string;
}

export interface EquipmentCatalogView {
  gymEquipment: EquipmentItemView[];
  homeEquipment: EquipmentItemView[];
}

export interface InjuryProtocolView {
  code: string;
  area: string;
  region: string;
  regionLabel: string;
  name: string;
  shortDescription: string;
  clinicalMechanism: string;
  avoidSummary: string;
  rehabFocusSummary: string;
  protectiveMuscles: string[];
  prescribedTempo: string;
  painRule: string;
  lowerBodyRelevant: boolean;
  upperBodyRelevant: boolean;
}

// --- Exercises ---

export interface ExerciseSummary {
  id: string;
  externalId: string;
  nameEn: string;
  namePt: string;
  nameEs?: string | null;
  bodyPart: string;
  targetMuscle: string;
  secondaryMuscles: string[];
  equipment: string;
  explanationPt: string;
  explanationEn?: string | null;
  explanationEs?: string | null;
  purposePt: string;
  purposeEn?: string | null;
  purposeEs?: string | null;
  mediaUrl: string | null;
}

export interface ExerciseDetail {
  id: string;
  externalId: string;
  nameEn: string;
  namePt: string;
  nameEs?: string | null;
  bodyPart: string;
  targetMuscle: string;
  secondaryMuscles: string[];
  equipment: string;
  instructionsPt: string[];
  instructionsEn?: string[] | null;
  instructionsEs?: string[] | null;
  explanationPt: string;
  explanationEn?: string | null;
  explanationEs?: string | null;
  purposePt: string;
  purposeEn?: string | null;
  purposeEs?: string | null;
  mediaUrl: string | null;
  mediaContentType: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface ExercisePageResponse {
  content: ExerciseSummary[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
  hasPrevious: boolean;
}

export interface ExerciseSearchParams {
  name?: string;
  bodyPart?: string;
  targetMuscle?: string;
  equipment?: string;
  page?: number;
  size?: number;
}

export interface ExerciseFiltersResponse {
  bodyParts: string[];
  targetMuscles: string[];
  equipments: string[];
}

// --- Routines / Splits ---

export interface ExerciseSnapshot {
  id: string;
  externalId: string;
  nameEn: string;
  namePt: string;
  nameEs?: string | null;
  bodyPart: string;
  targetMuscle: string;
  secondaryMuscles: string[];
  equipment: string;
  instructionsPt: string[];
  instructionsEn?: string[] | null;
  instructionsEs?: string[] | null;
  explanationPt: string;
  explanationEn?: string | null;
  explanationEs?: string | null;
  purposePt: string;
  purposeEn?: string | null;
  purposeEs?: string | null;
  mediaUrl: string | null;
}

export interface WorkoutItemView {
  id: string;
  splitDayId: string;
  exerciseId: string;
  orderIndex: number;
  setMode: SetMode;
  trainingTechnique: TrainingTechnique;
  itemRole?: WorkoutItemRole;
  cadence: string | null;
  supersetGroup: string | null;
  setsCount: number;
  repsTarget: string;
  workSeconds: number | null;
  restSeconds: number;
  intraRestSeconds: number | null;
  clustersPerSet: number | null;
  targetWeight: number | null;
  notes: string | null;
  exercise: ExerciseSnapshot | null;
}

export interface SplitDayView {
  id: string;
  dayOfWeek: number;
  name: string;
  restDay: boolean;
  notes: string | null;
  items: WorkoutItemView[];
}

export interface WorkoutSplitSummaryView {
  id: string;
  name: string;
  description: string | null;
  splitType: SplitType;
  daysPerWeek: number;
  active: boolean;
  generatedByLocalAi: boolean;
  trainingDaysCount: number;
  restDaysCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface WorkoutSplitDetailView {
  id: string;
  name: string;
  description: string | null;
  splitType: SplitType;
  daysPerWeek: number;
  active: boolean;
  generatedByLocalAi: boolean;
  aiRationale: string | null;
  createdAt: string;
  updatedAt: string;
  days: SplitDayView[];
}

export interface WorkoutItemRequest {
  exerciseId: string;
  setMode: SetMode;
  trainingTechnique?: TrainingTechnique | null;
  itemRole?: WorkoutItemRole | null;
  cadence?: string | null;
  supersetGroup?: string | null;
  setsCount: number;
  repsTarget: string;
  workSeconds?: number | null;
  restSeconds: number;
  intraRestSeconds?: number | null;
  clustersPerSet?: number | null;
  targetWeight?: number | null;
  notes?: string | null;
}

export interface SplitDayRequest {
  dayOfWeek: number;
  name: string;
  restDay: boolean;
  notes?: string | null;
  items?: WorkoutItemRequest[] | null;
}

export interface CreateSplitRequest {
  name: string;
  description?: string | null;
  splitType: SplitType;
  daysPerWeek: number;
  activate: boolean;
  days?: SplitDayRequest[] | null;
}

export interface UpdateSplitRequest {
  name: string;
  description?: string | null;
  splitType: SplitType;
  daysPerWeek: number;
  days?: SplitDayRequest[] | null;
}

export interface UpsertDayRequest {
  name: string;
  restDay: boolean;
  notes?: string | null;
}

export interface ReorderItemsRequest {
  itemIds: string[];
}

export interface DuplicateSplitRequest {
  name?: string | null;
}

// --- Annual Calendar ---

export interface CalendarDayView {
  date: string; // YYYY-MM-DD
  dayOfWeek: number; // 1..7
  logId: string | null;
  status: TrainingLogStatus | null;
  workoutSplitId: string | null;
  splitDayId: string | null;
  splitDayName: string | null;
  completedAt: string | null;
  durationSeconds: number | null;
  holiday?: boolean;
  holidayName?: string | null;
  gymTypicallyClosed?: boolean;
  rescheduled?: boolean;
  rescheduledNote?: string | null;
  sessionMode?: TrainingSessionMode;
}

export interface CalendarMonthView {
  month: number; // 1..12
  plannedCount: number;
  completedCount: number;
  skippedCount: number;
  restCount: number;
  days: CalendarDayView[];
}

export interface AnnualCalendarView {
  year: number;
  activeSplitId: string | null;
  activeSplitName: string | null;
  totalPlanned: number;
  totalCompleted: number;
  totalSkipped: number;
  totalRest: number;
  months: CalendarMonthView[];
}

// --- Daily Workouts & Set Logs ---

export interface WorkoutSetLogView {
  id: string;
  trainingLogId: string;
  workoutItemId: string | null;
  exerciseId: string;
  setNumber: number;
  setMode: SetMode;
  trainingTechnique: TrainingTechnique;
  repsCompleted: number | null;
  weightUsed: number | null;
  workSecondsActual: number | null;
  restSecondsActual: number | null;
  intraRestSecondsActual: number | null;
  clustersCompleted: number | null;
  completedToEnd: boolean;
  rpe: number | null;
  completedAt: string;
  notes: string | null;
  instantFeedback?: InstantSetFeedback | null;
}

export interface WorkoutItemLogSummaryView {
  workoutItemId: string | null;
  exerciseId: string;
  exerciseNamePt: string;
  exerciseNameEn: string;
  exerciseNameEs: string;
  loggedSetsCount: number;
  maxWeightUsed: number | null;
  totalRepsDone: number;
  totalVolume: number;
}

export interface DailyWorkoutView {
  logId: string | null;
  date: string; // YYYY-MM-DD
  dayOfWeek: number;
  status: TrainingLogStatus;
  workoutSplitId: string | null;
  splitName: string | null;
  splitDayId: string | null;
  splitDayName: string | null;
  restDay: boolean;
  startedAt: string | null;
  completedAt: string | null;
  durationSeconds: number | null;
  durationMinutes?: number | null;
  currentStreakDays?: number;
  streakAtRisk?: boolean;
  notes: string | null;
  sessionMode?: TrainingSessionMode;
  holiday?: boolean;
  holidayName?: string | null;
  rescheduled?: boolean;
  rescheduledNote?: string | null;
  completedExercisesCount?: number;
  minExercisesToComplete?: number;
  canCompleteWorkout?: boolean;
  totalVolumeLifted?: number;
  items: WorkoutItemView[];
  completedSets: WorkoutSetLogView[];
  itemSummaries?: WorkoutItemLogSummaryView[];
  coachSummary?: SystemicCoachOverview | null;
  coachRecommendations?: ExerciseCoachRecommendation[];
}

export interface SwappedExercisePreview {
  originalExerciseId: string;
  originalExerciseName: string;
  homeExerciseId: string;
  homeExerciseName: string;
  targetMuscle: string;
  setsCount: number;
  repsTarget: string;
  restSeconds: number;
  cadence: string;
  swapReason: string;
}

export interface HomeSwapPreview {
  title: string;
  whyItExists: string;
  howItWorks: string;
  swaps: SwappedExercisePreview[];
}

export interface CustomDailyWorkoutPreviewView {
  date: string;
  title: string;
  focusSummary: string;
  aiRationale: string;
  targetMuscleGroups: string[];
  protectedMuscleGroups: string[];
  homeOnly: boolean;
  estimatedMinutes: number;
  items: WorkoutItemView[];
}

export type MesocyclePhase =
  | "CALIBRATION"
  | "ACCUMULATION"
  | "OVERREACHING"
  | "DELOAD_NEEDED"
  | "EVOLUTION_READY";

export type VolumeZone = "UNDER_MEV" | "OPTIMAL_MAV" | "NEAR_MRV" | "OVER_MRV";

export interface MuscleVolumeStatus {
  muscleKey: string;
  muscleLabel: string;
  avgWeeklySets: number;
  mev: number;
  mav: number;
  mrv: number;
  zone: VolumeZone;
  weeklyWorkoutsCount?: number;
}

export interface ExerciseSwapSuggestion {
  splitDayId: string;
  splitDayName: string;
  workoutItemId: string;
  currentExerciseId: string;
  currentExerciseName: string;
  suggestedExerciseId: string;
  suggestedExerciseName: string;
  reasonCode: string;
  reasonText: string;
}

export interface RoutineAssistanceAlert {
  code: string;
  severity: string;
  title: string;
  detail: string;
  actionHint: string;
}

export interface AthleteIntelligenceReport {
  mesocyclePhase: MesocyclePhase;
  phaseLabel: string;
  weeksOnCurrentRoutine: number;
  adherencePctLast28Days: number;
  avgSessionsPerWeek: number;
  plannedDaysPerWeek: number;
  routineEvolutionRecommended: boolean;
  evolutionHeadline: string;
  evolutionSummary: string;
  muscleVolumes: MuscleVolumeStatus[];
  swapSuggestions: ExerciseSwapSuggestion[];
  assistanceAlerts: RoutineAssistanceAlert[];
}

export interface CoachAnswer {
  topic: string;
  headline: string;
  answer: string;
  actionableSteps: string[];
}

export interface RecordSetLogRequest {
  workoutItemId?: string | null;
  exerciseId: string;
  setNumber: number;
  setMode?: SetMode | null;
  trainingTechnique?: TrainingTechnique | null;
  repsCompleted?: number | null;
  weightUsed?: number | null;
  workSecondsActual?: number | null;
  restSecondsActual?: number | null;
  intraRestSecondsActual?: number | null;
  clustersCompleted?: number | null;
  completedToEnd?: boolean | null;
  rpe?: number | null;
  notes?: string | null;
}

export interface CompleteWorkoutRequest {
  durationSeconds?: number | null;
  notes?: string | null;
}

export interface SkipWorkoutRequest {
  notes?: string | null;
}

// --- Local AI Workout Generator ---

export interface LocalAiPreviewRequest {
  weightKg: number;
  heightCm: number;
  age: number;
  sex: Sex;
  fitnessLevel: FitnessLevel;
  sessionDurationMinutes: number;
  daysPerWeek?: number | null;
  allowAdvancedSetModes?: boolean | null;
  primaryGoal?: TrainingGoal | null;
  trainingExperienceMonths?: number | null;
  equipmentAccess?: EquipmentAccess | null;
  sleepHoursAvg?: number | null;
  stressLevel?: StressLevel | null;
  recoveryCapacity?: RecoveryCapacity | null;
  activityLevel?: ActivityLevel | null;
  injuriesLimitations?: string[] | null;
  priorityMuscleGroups?: string[] | null;
  missingGymEquipment?: string[] | null;
  homeEquipment?: string[] | null;
  practicedSports?: string[] | null;
  sportFocus?: SportFocusMode | string | null;
  preferredSplitType?: SplitType | null;
  questionnaireMode?: QuestionnaireMode | null;
  questionnaireAnswers?: Record<string, string> | null;
  language?: "pt-BR" | "en" | "es" | null;
}

export interface LocalAiPreviewItemView {
  exerciseId: string;
  orderIndex: number;
  setMode: SetMode;
  trainingTechnique: TrainingTechnique;
  itemRole?: WorkoutItemRole;
  cadence: string | null;
  supersetGroup: string | null;
  setsCount: number;
  repsTarget: string;
  workSeconds: number | null;
  restSeconds: number;
  intraRestSeconds: number | null;
  clustersPerSet: number | null;
  targetWeight: number | null;
  notes: string | null;
  exercise: ExerciseSnapshot | null;
}

export interface LocalAiPreviewDayView {
  dayOfWeek: number;
  name: string;
  restDay: boolean;
  notes: string | null;
  estimatedMinutes: number;
  items: LocalAiPreviewItemView[];
}

export interface LocalAiPlanPreviewView {
  name: string;
  description: string | null;
  splitType: SplitType;
  daysPerWeek: number;
  estimatedSessionMinutes: number;
  bmi: number | null;
  rationale: string;
  days: LocalAiPreviewDayView[];
}

export interface LocalAiApplyRequest {
  weightKg: number;
  heightCm: number;
  age: number;
  sex: Sex;
  fitnessLevel: FitnessLevel;
  sessionDurationMinutes: number;
  daysPerWeek?: number | null;
  allowAdvancedSetModes?: boolean | null;
  primaryGoal?: TrainingGoal | null;
  trainingExperienceMonths?: number | null;
  equipmentAccess?: EquipmentAccess | null;
  sleepHoursAvg?: number | null;
  stressLevel?: StressLevel | null;
  recoveryCapacity?: RecoveryCapacity | null;
  activityLevel?: ActivityLevel | null;
  injuriesLimitations?: string[] | null;
  priorityMuscleGroups?: string[] | null;
  missingGymEquipment?: string[] | null;
  homeEquipment?: string[] | null;
  practicedSports?: string[] | null;
  sportFocus?: SportFocusMode | string | null;
  preferredSplitType?: SplitType | null;
  questionnaireMode?: QuestionnaireMode | null;
  questionnaireAnswers?: Record<string, string> | null;
  language?: "pt-BR" | "en" | "es" | null;
  name?: string | null;
  description?: string | null;
  splitType?: SplitType | null;
  rationale?: string | null;
  days?: SplitDayRequest[] | null;
  calendarYear?: number | null;
  syncProfile?: boolean | null;
}

export interface LocalAiAppliedPlanView {
  split: WorkoutSplitDetailView;
  calendar: AnnualCalendarView;
}

// --- Athlete Progression / Telemetry ---

export interface MonthlyWorkoutCountView {
  month: number;
  completedCount: number;
}

export interface MonthlyConsistencyView {
  month: number;
  planned: number;
  completed: number;
  skipped: number;
  rest: number;
  adherencePercent: number;
}

export interface DailyConsistencyView {
  date: string;
  dayOfMonth: number;
  dayOfWeek: number;
  status: "COMPLETED" | "SKIPPED" | "REST" | "PLANNED" | "NONE" | string;
  workoutLabel: string | null;
  setsCompleted: number;
  exercisesExecuted?: number;
  trainingDay?: boolean;
  durationMinutes: number | null;
}

export interface TrackedExerciseSummaryView {
  exerciseId: string;
  namePt: string;
  bodyPart: string;
  targetMuscle: string;
  equipment: string;
  mediaUrl: string | null;
  sessionsCount: number;
  totalSets: number;
  lastWeight: number | null;
  bestWeight: number | null;
  bestEstimated1Rm: number | null;
  lastReps: number | null;
  lastCompletedToEnd: boolean;
  completionToEndRatePct: number | null;
  weightProgressionPct: number | null;
  lastPerformedAt: string | null;
}

export interface ProgressOverviewResponse {
  totalWorkoutsCompleted: number;
  totalSetsCompleted: number;
  totalRepsCompleted: number;
  totalVolumeLifted: number;
  completionToEndRatePct: number | null;
  currentStreakDays: number;
  longestStreakDays: number;
  workoutsThisMonth: number;
  workoutsThisYear: number;
  selectedYear: number;
  selectedMonth: number;
  monthlyWorkouts: MonthlyWorkoutCountView[];
  monthlyConsistency: MonthlyConsistencyView[];
  dailyConsistency: DailyConsistencyView[];
  topProgressedExercises: TrackedExerciseSummaryView[];
  trackedExercises: TrackedExerciseSummaryView[];
}

export interface ExerciseSetHistoryEntryView {
  setLogId: string;
  trainingLogId: string;
  date: string;
  setNumber: number;
  setMode: SetMode;
  trainingTechnique: TrainingTechnique;
  weightUsed: number | null;
  repsCompleted: number | null;
  completedToEnd: boolean;
  rpe: number | null;
  estimated1Rm: number | null;
  volume: number | null;
  workSecondsActual: number | null;
  restSecondsActual: number | null;
  completedAt: string;
  notes: string | null;
}

export interface ExerciseSessionTrendPointView {
  date: string;
  maxWeight: number | null;
  bestEstimated1Rm: number | null;
  totalVolume: number | null;
  totalReps: number;
  allCompletedToEnd: boolean;
}

export type LoadRiskLevel = "SAFE" | "CAUTION" | "HIGH_RISK";

export interface LoadSafetyProfile {
  recommendedMaxWeight: number;
  safeProgressionCeiling: number;
  cautionThresholdWeight: number;
  highRiskThresholdWeight: number;
  exerciseRole: string;
  unit: string;
}

export interface LoadRiskAssessment {
  riskLevel: LoadRiskLevel;
  candidateWeight: number;
  recommendedMaxWeight: number;
  safeProgressionCeiling: number;
  cautionThresholdWeight: number;
  highRiskThresholdWeight: number;
  exerciseRole: string;
  unit: string;
}

export interface EvaluateLoadRequest {
  weight: number;
}

export type CoachAction =
  | "INCREASE_LOAD"
  | "REDUCE_LOAD_TOO_HEAVY"
  | "DELOAD_FATIGUE"
  | "RAMP_UP_RETURN"
  | "PLATEAU_BREAK"
  | "ACCUMULATE_REPS"
  | "CALIBRATE_INITIAL";

export type CoachSeverity = "POSITIVE" | "INFO" | "WARNING" | "ALERT";

export type SystemicReadiness =
  | "OPTIMAL"
  | "PROGRESSING"
  | "WATCH_FATIGUE"
  | "DELOAD_RECOMMENDED"
  | "BUILDING_BASELINE";

export type InstantFeedbackType =
  | "NEW_PR"
  | "REDUCE_LOAD_NOW"
  | "EXTEND_REST_OR_BACKOFF"
  | "READY_TO_PROGRESS"
  | "WATCH_FORM_OR_REDUCE"
  | "ON_TARGET";

export interface ExerciseCoachRecommendation {
  exerciseId: string;
  exerciseName: string;
  action: CoachAction;
  severity: CoachSeverity;
  currentWorkingWeight: number | null;
  recommendedWeight: number | null;
  deltaWeight: number | null;
  unit: string;
  targetRepRange: string;
  recentAvgReps: number | null;
  recentAvgRpe: number | null;
  sessionsAnalyzed: number;
  consecutiveCeilingSessions: number;
  daysSinceLastSession: number;
  badgeText: string;
  headline: string;
  rationale: string;
  nextStep: string;
}

export interface InstantSetFeedback {
  type: InstantFeedbackType;
  severity: CoachSeverity;
  suggestedNextWeight: number | null;
  unit: string;
  title: string;
  message: string;
}

export interface SystemicCoachOverview {
  readiness: SystemicReadiness;
  severity: CoachSeverity;
  consecutiveHardWeeks: number;
  sessionsLast28Days: number;
  recentCompletionToEndPct: number | null;
  recentAvgRpe: number | null;
  exercisesReadyToProgressCount: number;
  exercisesToReduceLoadCount: number;
  exercisesDeloadCount: number;
  exercisesPlateauedCount: number;
  headline: string;
  advice: string;
  recommendations: ExerciseCoachRecommendation[];
}

export interface ExerciseProgressDetailResponse {
  exerciseId: string;
  namePt: string;
  bodyPart: string;
  targetMuscle: string;
  equipment: string;
  mediaUrl: string | null;
  sessionsCount: number;
  totalSets: number;
  personalRecordWeight: number | null;
  bestEstimated1Rm: number | null;
  lastWeight: number | null;
  lastReps: number | null;
  lastCompletedToEnd: boolean;
  completionToEndRatePct: number | null;
  weightProgressionDelta: number | null;
  weightProgressionPct: number | null;
  loadSafety: LoadSafetyProfile | null;
  coachRecommendation?: ExerciseCoachRecommendation | null;
  history: ExerciseSetHistoryEntryView[];
  sessionTrend: ExerciseSessionTrendPointView[];
}

// --- Workout Sharing ---

export interface SharedItemView {
  exerciseId: string;
  orderIndex: number;
  setMode: SetMode;
  trainingTechnique: TrainingTechnique;
  cadence: string | null;
  supersetGroup: string | null;
  setsCount: number;
  repsTarget: string;
  workSeconds: number | null;
  restSeconds: number;
  intraRestSeconds: number | null;
  clustersPerSet: number | null;
  targetWeight: number | null;
  notes: string | null;
  exercise: ExerciseSnapshot | null;
}

export interface SharedDayView {
  dayOfWeek: number;
  name: string;
  restDay: boolean;
  notes: string | null;
  items: SharedItemView[];
}

export interface SharedWorkoutDetailView {
  id: string;
  shareCode: string;
  creatorDisplayName: string;
  splitName: string;
  description: string | null;
  splitType: SplitType;
  daysPerWeek: number;
  importCount: number;
  createdAt: string;
  days: SharedDayView[];
}

export interface SharedWorkoutSummaryView {
  id: string;
  shareCode: string;
  sourceSplitId: string | null;
  creatorDisplayName: string;
  splitName: string;
  splitType: SplitType;
  daysPerWeek: number;
  importCount: number;
  active: boolean;
  createdAt: string;
}

export interface ImportSharedWorkoutRequest {
  customName?: string | null;
  activate?: boolean | null;
  calendarYear?: number | null;
}

// --- Google Auth & Support ---

export interface GoogleLoginRequest {
  idToken: string;
  lgpdConsentAccepted?: boolean;
  healthDataConsentAccepted?: boolean;
}

export interface SupportTicketView {
  id: string;
  protocol: string;
  category: string;
  subject: string;
  message: string;
  status: "OPEN" | "REPLIED" | "CLOSED";
  supportEmail: string;
  createdAt: string;
}

export interface CreateSupportTicketRequest {
  category: string;
  subject: string;
  message: string;
}

// --- Friends & Social Ecosystem ---

export type JointWorkoutMode = "SENDER_WORKOUT" | "RECEIVER_WORKOUT" | "HYBRID";
export type JointWorkoutStatus = "PENDING" | "ACCEPTED" | "DECLINED" | "COMPLETED";
export type WorkoutPostType = "STORY" | "FEED";
export type ReactionEmoji =
  | "FIRE"
  | "MUSCLE"
  | "ROCKET"
  | "TROPHY"
  | "SHOCK"
  | "CROWN"
  | "CLAP"
  | "HEART";
export type ReportReasonCategory =
  | "SEXUAL_CONTENT"
  | "VIOLENCE_AGGRESSION"
  | "HARASSMENT_HATE"
  | "OBSCENE_TEXT"
  | "SPAM_SCAM"
  | "OTHER";

export interface FriendSummaryView {
  friendshipId: string;
  userId: string;
  fullName: string;
  friendCode: string;
  avatarUrl: string | null;
  streakDays: number;
  sharedStreakDays: number;
  trainedToday: boolean;
  lastTrainedDate: string | null;
}

export interface FriendRequestView {
  friendshipId: string;
  userId: string;
  fullName: string;
  avatarUrl: string | null;
  incoming: boolean;
  createdAt: string;
}

export interface UserSearchResultView {
  userId: string;
  fullName: string;
  friendCode: string;
  avatarUrl: string | null;
  relationshipStatus: "NONE" | "PENDING_SENT" | "PENDING_RECEIVED" | "FRIENDS";
  friendshipId: string | null;
}

export interface FriendTopExerciseView {
  exerciseId: string;
  exerciseName: string;
  targetMuscle: string;
  bestWeightKg: number;
  repsAtBest: number;
  estimated1RmKg: number;
}

export interface FriendProfileView {
  userId: string;
  fullName: string;
  friendCode: string;
  avatarUrl: string | null;
  memberSince: string;
  fitnessLevel: string | null;
  primaryGoal: string | null;
  activeSplitName: string | null;
  activeSplitType: string | null;
  daysPerWeek: number | null;
  streakDays: number;
  longestStreakDays: number;
  sharedStreakDays: number;
  trainedToday: boolean;
  lastTrainedDate: string | null;
  totalWorkoutsCompleted: number;
  completedWorkouts28d: number;
  totalVolume28dKg: number;
  totalSets28d: number;
  topExercises: FriendTopExerciseView[];
  recentPosts: WorkoutPostView[];
}

export interface JointInviteView {
  id: string;
  senderId: string;
  senderName: string;
  senderAvatarUrl: string | null;
  receiverId: string;
  receiverName: string;
  receiverAvatarUrl: string | null;
  scheduledDate: string;
  mode: JointWorkoutMode;
  status: JointWorkoutStatus;
  workoutTitle: string | null;
  note: string | null;
  incoming: boolean;
  createdAt: string;
}

export interface WorkoutPostView {
  id: string;
  userId: string;
  authorName: string;
  authorAvatarUrl: string | null;
  postType: WorkoutPostType;
  mediaUrl: string;
  caption: string | null;
  workoutTitle: string | null;
  streakDays: number;
  isMine: boolean;
  myReaction: ReactionEmoji | null;
  reactionCounts: Partial<Record<ReactionEmoji, number>>;
  commentCount?: number;
  expiresAt: string | null;
  createdAt: string;
}

export interface PostCommentView {
  id: string;
  postId: string;
  userId: string;
  authorName: string;
  authorAvatarUrl: string | null;
  content: string;
  isMine: boolean;
  createdAt: string;
}

export interface ModerationTicketView {
  id: string;
  protocol: string;
  reasonCategory: ReportReasonCategory | string;
  status: string;
  hiddenForReporter: boolean;
  createdAt: string;
}

export interface LeaderboardEntryView {
  rank: number;
  userId: string;
  fullName: string;
  avatarUrl: string | null;
  isMe: boolean;
  totalVolumeKg: number;
  completedWorkouts28d: number;
  completedSets28d: number;
  streakDays: number;
  sharedStreakDays: number;
  bestLoadKg: number;
}

export interface ExerciseDuelParticipantView {
  userId: string;
  fullName: string;
  avatarUrl: string | null;
  isMe: boolean;
  bestWeightKg: number;
  repsAtBest: number;
  estimated1RmKg: number;
}

export interface ExerciseDuelView {
  exerciseId: string;
  exerciseName: string;
  targetMuscle: string;
  participants: ExerciseDuelParticipantView[];
}

export interface SocialOverviewView {
  myFriendCode: string;
  myStreakDays: number;
  myTrainedToday: boolean;
  friends: FriendSummaryView[];
  incomingRequests: FriendRequestView[];
  outgoingRequests: FriendRequestView[];
  jointInvites: JointInviteView[];
  stories: WorkoutPostView[];
  feedPosts: WorkoutPostView[];
  leaderboard: LeaderboardEntryView[];
  exerciseDuels: ExerciseDuelView[];
}

export interface CompactDailyLogSync {
  logId: string | null;
  date: string;
  dayOfWeek: number;
  status: TrainingLogStatus;
  workoutSplitId: string | null;
  splitName: string | null;
  splitDayId: string | null;
  splitDayName: string;
  restDay: boolean;
  startedAt: string | null;
  completedAt: string | null;
  durationSeconds: number | null;
  durationMinutes: number | null;
  notes: string | null;
  sessionMode: TrainingSessionMode;
  holiday: boolean;
  holidayName: string | null;
  rescheduled: boolean;
  rescheduledNote: string | null;
  customItems: WorkoutItemView[];
  completedSets: WorkoutSetLogView[];
}

export interface MobileBootstrapSyncView {
  syncedAt: string;
  today: string;
  windowStart: string;
  windowEnd: string;
  currentStreakDays: number;
  streakAtRisk: boolean;
  splits: WorkoutSplitSummaryView[];
  splitDetails: WorkoutSplitDetailView[];
  calendar: AnnualCalendarView;
  dailyLogs: CompactDailyLogSync[];
  coachSummary: SystemicCoachOverview | null;
  coachRecommendations: ExerciseCoachRecommendation[];
  progressOverview?: ProgressOverviewResponse | null;
}
