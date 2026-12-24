import type { AppLanguage } from "../i18n/types";
import { apiRequest, refreshSessionToken, setAccessToken } from "./client";
import type {
  AnnualCalendarView,
  AthleteIntelligenceReport,
  AuthResponse,
  CoachAnswer,
  CompleteWorkoutRequest,
  CreateSplitRequest,
  CreateSupportTicketRequest,
  CustomDailyWorkoutPreviewView,
  DailyWorkoutView,
  DuplicateSplitRequest,
  ExerciseDetail,
  ExerciseFiltersResponse,
  ExercisePageResponse,
  ExerciseProgressDetailResponse,
  ExerciseSearchParams,
  FriendProfileView,
  FriendRequestView,
  GoogleLoginRequest,
  HomeSwapPreview,
  ImportSharedWorkoutRequest,
  JointInviteView,
  JointWorkoutMode,
  LoadRiskAssessment,
  LocalAiAppliedPlanView,
  LocalAiApplyRequest,
  LocalAiPlanPreviewView,
  LocalAiPreviewRequest,
  LoginRequest,
  ProgressOverviewResponse,
  QuestionnaireMode,
  QuestionnaireQuestion,
  ReactionEmoji,
  RecordSetLogRequest,
  RegisterRequest,
  ReorderItemsRequest,
  SecurityAuditEventView,
  SetTechniqueProfile,
  SharedWorkoutDetailView,
  SharedWorkoutSummaryView,
  SkipWorkoutRequest,
  SocialOverviewView,
  SplitDayView,
  SplitProfile,
  SupplementPlanView,
  SupportTicketView,
  SystemicCoachOverview,
  UpdateProfileRequest,
  UpdateSplitRequest,
  UpsertDayRequest,
  UserProfile,
  UserSearchResultView,
  WorkoutItemRequest,
  WorkoutItemView,
  WorkoutPostType,
  WorkoutPostView,
  WorkoutSetLogView,
  WorkoutSplitDetailView,
  WorkoutSplitSummaryView,
} from "./types";

export const authApi = {
  async login(payload: LoginRequest): Promise<AuthResponse> {
    const session = await apiRequest<AuthResponse>("/api/v1/auth/login", {
      method: "POST",
      body: payload,
      auth: false,
      retryOnUnauthorized: false,
    });
    setAccessToken(session.accessToken);
    return session;
  },

  async register(payload: RegisterRequest): Promise<AuthResponse> {
    const session = await apiRequest<AuthResponse>("/api/v1/auth/register", {
      method: "POST",
      body: payload,
      auth: false,
      retryOnUnauthorized: false,
    });
    setAccessToken(session.accessToken);
    return session;
  },

  async loginWithGoogle(payload: GoogleLoginRequest): Promise<AuthResponse> {
    const session = await apiRequest<AuthResponse>("/api/v1/auth/google", {
      method: "POST",
      body: payload,
      auth: false,
      retryOnUnauthorized: false,
    });
    setAccessToken(session.accessToken);
    return session;
  },

  async refresh(): Promise<AuthResponse | null> {
    return refreshSessionToken();
  },

  async logout(): Promise<void> {
    try {
      await apiRequest<void>("/api/v1/auth/logout", {
        method: "POST",
        auth: true,
        retryOnUnauthorized: false,
      });
    } finally {
      setAccessToken(null);
    }
  },

  async logoutAll(): Promise<void> {
    try {
      await apiRequest<void>("/api/v1/auth/logout-all", {
        method: "POST",
        auth: true,
        retryOnUnauthorized: false,
      });
    } finally {
      setAccessToken(null);
    }
  },

  forgotPassword(email: string): Promise<{ message: string }> {
    return apiRequest<{ message: string }>("/api/v1/auth/forgot-password", {
      method: "POST",
      body: { email },
      auth: false,
      retryOnUnauthorized: false,
    });
  },

  resetPassword(payload: {
    token: string;
    newPassword: string;
  }): Promise<{ message: string }> {
    return apiRequest<{ message: string }>("/api/v1/auth/reset-password", {
      method: "POST",
      body: payload,
      auth: false,
      retryOnUnauthorized: false,
    });
  },

  changePassword(payload: {
    currentPassword: string;
    newPassword: string;
  }): Promise<{ message: string }> {
    return apiRequest<{ message: string }>("/api/v1/auth/change-password", {
      method: "POST",
      body: payload,
    });
  },
};

export const profileApi = {
  getMe(): Promise<UserProfile> {
    return apiRequest<UserProfile>("/api/v1/me");
  },

  updateMe(payload: UpdateProfileRequest): Promise<UserProfile> {
    return apiRequest<UserProfile>("/api/v1/me", {
      method: "PUT",
      body: payload,
    });
  },

  uploadAvatar(file: File): Promise<UserProfile> {
    const formData = new FormData();
    formData.append("file", file);
    return apiRequest<UserProfile>("/api/v1/me/avatar", {
      method: "POST",
      body: formData,
    });
  },

  deleteAvatar(): Promise<UserProfile> {
    return apiRequest<UserProfile>("/api/v1/me/avatar", {
      method: "DELETE",
    });
  },

  exportData(): Promise<Record<string, unknown>> {
    return apiRequest<Record<string, unknown>>("/api/v1/me/export");
  },

  updatePrivacyConsent(payload: {
    lgpdConsentAccepted: boolean;
    healthDataConsentAccepted: boolean;
  }): Promise<UserProfile> {
    return apiRequest<UserProfile>("/api/v1/me/privacy/consent", {
      method: "PUT",
      body: payload,
    });
  },

  getSecurityEvents(): Promise<SecurityAuditEventView[]> {
    return apiRequest<SecurityAuditEventView[]>("/api/v1/me/security-events");
  },

  async deleteAccount(currentPassword: string): Promise<{ message: string }> {
    try {
      return await apiRequest<{ message: string }>("/api/v1/me", {
        method: "DELETE",
        body: { currentPassword },
      });
    } finally {
      setAccessToken(null);
    }
  },
};

export const catalogApi = {
  getTechniques(lang?: AppLanguage): Promise<SetTechniqueProfile[]> {
    return apiRequest<SetTechniqueProfile[]>("/api/v1/catalog/techniques", {
      query: lang ? { lang } : undefined,
    });
  },

  getSplits(lang?: AppLanguage): Promise<SplitProfile[]> {
    return apiRequest<SplitProfile[]>("/api/v1/catalog/splits", {
      query: lang ? { lang } : undefined,
    });
  },
};

export const exercisesApi = {
  search(params: ExerciseSearchParams = {}): Promise<ExercisePageResponse> {
    return apiRequest<ExercisePageResponse>("/api/v1/exercises", {
      query: {
        name: params.name,
        bodyPart: params.bodyPart,
        targetMuscle: params.targetMuscle,
        equipment: params.equipment,
        page: params.page ?? 0,
        size: params.size ?? 20,
      },
    });
  },

  getById(id: string): Promise<ExerciseDetail> {
    return apiRequest<ExerciseDetail>(`/api/v1/exercises/${id}`);
  },

  getFilters(): Promise<ExerciseFiltersResponse> {
    return apiRequest<ExerciseFiltersResponse>("/api/v1/exercises/filters");
  },
};

export const splitsApi = {
  list(): Promise<WorkoutSplitSummaryView[]> {
    return apiRequest<WorkoutSplitSummaryView[]>("/api/v1/splits");
  },

  getById(splitId: string): Promise<WorkoutSplitDetailView> {
    return apiRequest<WorkoutSplitDetailView>(`/api/v1/splits/${splitId}`);
  },

  create(payload: CreateSplitRequest): Promise<WorkoutSplitDetailView> {
    return apiRequest<WorkoutSplitDetailView>("/api/v1/splits", {
      method: "POST",
      body: payload,
    });
  },

  update(
    splitId: string,
    payload: UpdateSplitRequest
  ): Promise<WorkoutSplitDetailView> {
    return apiRequest<WorkoutSplitDetailView>(`/api/v1/splits/${splitId}`, {
      method: "PUT",
      body: payload,
    });
  },

  activate(splitId: string): Promise<WorkoutSplitDetailView> {
    return apiRequest<WorkoutSplitDetailView>(
      `/api/v1/splits/${splitId}/activate`,
      {
        method: "POST",
      }
    );
  },

  duplicate(
    splitId: string,
    payload?: DuplicateSplitRequest
  ): Promise<WorkoutSplitDetailView> {
    return apiRequest<WorkoutSplitDetailView>(
      `/api/v1/splits/${splitId}/duplicate`,
      {
        method: "POST",
        body: payload,
      }
    );
  },

  delete(splitId: string): Promise<void> {
    return apiRequest<void>(`/api/v1/splits/${splitId}`, {
      method: "DELETE",
    });
  },

  upsertDay(
    splitId: string,
    dayOfWeek: number,
    payload: UpsertDayRequest
  ): Promise<SplitDayView> {
    return apiRequest<SplitDayView>(
      `/api/v1/splits/${splitId}/days/${dayOfWeek}`,
      {
        method: "PUT",
        body: payload,
      }
    );
  },

  addItem(
    splitId: string,
    dayId: string,
    payload: WorkoutItemRequest
  ): Promise<WorkoutItemView> {
    return apiRequest<WorkoutItemView>(
      `/api/v1/splits/${splitId}/days/${dayId}/items`,
      {
        method: "POST",
        body: payload,
      }
    );
  },

  updateItem(
    splitId: string,
    dayId: string,
    itemId: string,
    payload: WorkoutItemRequest
  ): Promise<WorkoutItemView> {
    return apiRequest<WorkoutItemView>(
      `/api/v1/splits/${splitId}/days/${dayId}/items/${itemId}`,
      {
        method: "PUT",
        body: payload,
      }
    );
  },

  deleteItem(splitId: string, dayId: string, itemId: string): Promise<void> {
    return apiRequest<void>(
      `/api/v1/splits/${splitId}/days/${dayId}/items/${itemId}`,
      {
        method: "DELETE",
      }
    );
  },

  reorderItems(
    splitId: string,
    dayId: string,
    payload: ReorderItemsRequest
  ): Promise<WorkoutItemView[]> {
    return apiRequest<WorkoutItemView[]>(
      `/api/v1/splits/${splitId}/days/${dayId}/items/reorder`,
      {
        method: "PUT",
        body: payload,
      }
    );
  },
};

export const calendarApi = {
  getYear(year: number): Promise<AnnualCalendarView> {
    return apiRequest<AnnualCalendarView>("/api/v1/calendar", {
      query: { year },
    });
  },

  generate(year: number, splitId?: string | null): Promise<AnnualCalendarView> {
    return apiRequest<AnnualCalendarView>("/api/v1/calendar/generate", {
      method: "POST",
      query: {
        year,
        splitId: splitId || undefined,
      },
    });
  },
};

export const workoutsApi = {
  getToday(): Promise<DailyWorkoutView> {
    return apiRequest<DailyWorkoutView>("/api/v1/workouts/today");
  },

  getByDate(date: string): Promise<DailyWorkoutView> {
    return apiRequest<DailyWorkoutView>("/api/v1/workouts/by-date", {
      query: { date },
    });
  },

  recordSetLog(
    logId: string,
    payload: RecordSetLogRequest
  ): Promise<WorkoutSetLogView> {
    return apiRequest<WorkoutSetLogView>(
      `/api/v1/workouts/logs/${logId}/sets`,
      {
        method: "POST",
        body: payload,
      }
    );
  },

  deleteSetLog(logId: string, setLogId: string): Promise<void> {
    return apiRequest<void>(
      `/api/v1/workouts/logs/${logId}/sets/${setLogId}`,
      {
        method: "DELETE",
      }
    );
  },

  complete(
    logId: string,
    payload?: CompleteWorkoutRequest
  ): Promise<DailyWorkoutView> {
    return apiRequest<DailyWorkoutView>(
      `/api/v1/workouts/logs/${logId}/complete`,
      {
        method: "POST",
        body: payload,
      }
    );
  },

  skip(
    logId: string,
    payload?: SkipWorkoutRequest
  ): Promise<DailyWorkoutView> {
    return apiRequest<DailyWorkoutView>(`/api/v1/workouts/logs/${logId}/skip`, {
      method: "POST",
      body: payload,
    });
  },

  previewHomeMode(logId: string): Promise<HomeSwapPreview> {
    return apiRequest<HomeSwapPreview>(
      `/api/v1/workouts/logs/${logId}/home-mode/preview`
    );
  },

  activateHomeMode(logId: string): Promise<DailyWorkoutView> {
    return apiRequest<DailyWorkoutView>(
      `/api/v1/workouts/logs/${logId}/home-mode/activate`,
      { method: "POST" }
    );
  },

  revertHomeMode(logId: string): Promise<DailyWorkoutView> {
    return apiRequest<DailyWorkoutView>(
      `/api/v1/workouts/logs/${logId}/home-mode/revert`,
      { method: "POST" }
    );
  },

  previewCustomDaily(
    date: string,
    homeOnly = false
  ): Promise<CustomDailyWorkoutPreviewView> {
    return apiRequest<CustomDailyWorkoutPreviewView>(
      "/api/v1/workouts/by-date/custom-ai/preview",
      { query: { date, homeOnly } }
    );
  },

  createCustomDaily(
    date: string,
    homeOnly = false
  ): Promise<DailyWorkoutView> {
    return apiRequest<DailyWorkoutView>(
      "/api/v1/workouts/by-date/custom-ai/create",
      { method: "POST", query: { date, homeOnly } }
    );
  },

  applyExistingDay(
    date: string,
    splitDayId: string
  ): Promise<DailyWorkoutView> {
    return apiRequest<DailyWorkoutView>(
      "/api/v1/workouts/by-date/apply-existing-day",
      { method: "POST", query: { date, splitDayId } }
    );
  },
};

export const aiLocalApi = {
  getQuestionnaire(
    mode: QuestionnaireMode,
    lang?: AppLanguage
  ): Promise<QuestionnaireQuestion[]> {
    return apiRequest<QuestionnaireQuestion[]>("/api/v1/ai-local/questionnaire", {
      query: { mode, lang },
    });
  },

  preview(payload: LocalAiPreviewRequest): Promise<LocalAiPlanPreviewView> {
    return apiRequest<LocalAiPlanPreviewView>("/api/v1/ai-local/preview", {
      method: "POST",
      body: payload,
    });
  },

  apply(payload: LocalAiApplyRequest): Promise<LocalAiAppliedPlanView> {
    return apiRequest<LocalAiAppliedPlanView>("/api/v1/ai-local/apply", {
      method: "POST",
      body: payload,
    });
  },

  getIntelligence(lang?: AppLanguage): Promise<AthleteIntelligenceReport> {
    return apiRequest<AthleteIntelligenceReport>("/api/v1/ai-local/intelligence", {
      query: lang ? { lang } : undefined,
    });
  },

  askCoach(question: string, lang?: AppLanguage): Promise<CoachAnswer> {
    return apiRequest<CoachAnswer>("/api/v1/ai-local/ask", {
      method: "POST",
      body: { question, language: lang },
    });
  },

  applySwap(
    workoutItemId: string,
    newExerciseId: string
  ): Promise<WorkoutSplitDetailView> {
    return apiRequest<WorkoutSplitDetailView>("/api/v1/ai-local/apply-swap", {
      method: "POST",
      body: { workoutItemId, newExerciseId },
    });
  },

  evolveRoutine(lang?: AppLanguage): Promise<LocalAiAppliedPlanView> {
    return apiRequest<LocalAiAppliedPlanView>("/api/v1/ai-local/evolve-routine", {
      method: "POST",
      query: lang ? { lang } : undefined,
    });
  },

  getSupplements(lang?: AppLanguage): Promise<SupplementPlanView> {
    return apiRequest<SupplementPlanView>("/api/v1/ai-local/supplements", {
      query: lang ? { lang } : undefined,
    });
  },
};

export const sharesApi = {
  create(splitId: string): Promise<SharedWorkoutDetailView> {
    return apiRequest<SharedWorkoutDetailView>(
      `/api/v1/splits/${splitId}/share`,
      {
        method: "POST",
      }
    );
  },

  getByCode(code: string): Promise<SharedWorkoutDetailView> {
    return apiRequest<SharedWorkoutDetailView>(
      `/api/v1/shares/${encodeURIComponent(code.trim().toUpperCase())}`,
      {
        auth: false,
        retryOnUnauthorized: false,
      }
    );
  },

  importByCode(
    code: string,
    payload?: ImportSharedWorkoutRequest
  ): Promise<WorkoutSplitDetailView> {
    return apiRequest<WorkoutSplitDetailView>(
      `/api/v1/shares/${encodeURIComponent(code.trim().toUpperCase())}/import`,
      {
        method: "POST",
        body: payload ?? {},
      }
    );
  },

  listMine(): Promise<SharedWorkoutSummaryView[]> {
    return apiRequest<SharedWorkoutSummaryView[]>("/api/v1/shares/mine");
  },

  delete(shareId: string): Promise<void> {
    return apiRequest<void>(`/api/v1/shares/${shareId}`, {
      method: "DELETE",
    });
  },
};

export const progressApi = {
  getOverview(params?: {
    year?: number;
    month?: number;
  }): Promise<ProgressOverviewResponse> {
    return apiRequest<ProgressOverviewResponse>("/api/v1/progress/overview", {
      query: params
        ? {
            year: params.year,
            month: params.month,
          }
        : undefined,
    });
  },

  getCoach(lang?: AppLanguage): Promise<SystemicCoachOverview> {
    return apiRequest<SystemicCoachOverview>("/api/v1/progress/coach", {
      query: lang ? { lang } : undefined,
    });
  },

  getExerciseProgress(
    exerciseId: string
  ): Promise<ExerciseProgressDetailResponse> {
    return apiRequest<ExerciseProgressDetailResponse>(
      `/api/v1/progress/exercises/${exerciseId}`
    );
  },

  evaluateExerciseLoad(
    exerciseId: string,
    weight: number
  ): Promise<LoadRiskAssessment> {
    return apiRequest<LoadRiskAssessment>(
      `/api/v1/progress/exercises/${exerciseId}/evaluate-load`,
      {
        method: "POST",
        body: { weight },
      }
    );
  },
};

export const supportApi = {
  createTicket(payload: CreateSupportTicketRequest): Promise<SupportTicketView> {
    return apiRequest<SupportTicketView>("/api/v1/support/contact", {
      method: "POST",
      body: payload,
    });
  },

  listMyTickets(): Promise<SupportTicketView[]> {
    return apiRequest<SupportTicketView[]>("/api/v1/support/tickets");
  },
};

export const socialApi = {
  getOverview(): Promise<SocialOverviewView> {
    return apiRequest<SocialOverviewView>("/api/v1/social/overview");
  },

  searchUsers(q: string): Promise<UserSearchResultView[]> {
    return apiRequest<UserSearchResultView[]>("/api/v1/social/search", {
      query: { q },
    });
  },

  getFriendProfile(friendUserId: string): Promise<FriendProfileView> {
    return apiRequest<FriendProfileView>(
      `/api/v1/social/friends/${friendUserId}/profile`
    );
  },

  sendFriendRequest(payload: {
    targetUserId?: string;
    friendCode?: string;
  }): Promise<FriendRequestView> {
    return apiRequest<FriendRequestView>("/api/v1/social/friends/request", {
      method: "POST",
      body: payload,
    });
  },

  respondFriendRequest(friendshipId: string, accept: boolean): Promise<void> {
    return apiRequest<void>(`/api/v1/social/friends/${friendshipId}/respond`, {
      method: "POST",
      body: { accept },
    });
  },

  removeFriendship(friendshipId: string): Promise<void> {
    return apiRequest<void>(`/api/v1/social/friends/${friendshipId}`, {
      method: "DELETE",
    });
  },

  inviteJointWorkout(payload: {
    friendUserId: string;
    mode: JointWorkoutMode;
    note?: string;
  }): Promise<JointInviteView> {
    return apiRequest<JointInviteView>("/api/v1/social/joint-workouts/invite", {
      method: "POST",
      body: payload,
    });
  },

  respondJointWorkout(inviteId: string, accept: boolean): Promise<JointInviteView> {
    return apiRequest<JointInviteView>(
      `/api/v1/social/joint-workouts/${inviteId}/respond`,
      {
        method: "POST",
        body: { accept },
      }
    );
  },

  createPost(
    file: File,
    postType: WorkoutPostType,
    caption?: string
  ): Promise<WorkoutPostView> {
    const formData = new FormData();
    formData.append("file", file);
    formData.append("postType", postType);
    if (caption && caption.trim()) {
      formData.append("caption", caption.trim());
    }
    return apiRequest<WorkoutPostView>("/api/v1/social/posts", {
      method: "POST",
      body: formData,
    });
  },

  reactToPost(postId: string, emoji: ReactionEmoji): Promise<WorkoutPostView> {
    return apiRequest<WorkoutPostView>(`/api/v1/social/posts/${postId}/react`, {
      method: "POST",
      body: { emoji },
    });
  },

  deletePost(postId: string): Promise<void> {
    return apiRequest<void>(`/api/v1/social/posts/${postId}`, {
      method: "DELETE",
    });
  },
};
