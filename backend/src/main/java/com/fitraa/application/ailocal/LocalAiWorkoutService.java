package com.fitraa.application.ailocal;

import com.fitraa.application.calendar.AnnualCalendarService;
import com.fitraa.application.calendar.AnnualCalendarView;
import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.application.progress.UserProgressService;
import com.fitraa.application.routine.WorkoutItemView;
import com.fitraa.application.routine.WorkoutSplitDetailView;
import com.fitraa.application.routine.WorkoutSplitService;
import com.fitraa.application.user.UpdateUserProfileUseCase;
import com.fitraa.domain.engine.AdaptiveRoutineIntelligenceEngine;
import com.fitraa.domain.engine.AdaptiveRoutineIntelligenceEngine.AthleteIntelligenceReport;
import com.fitraa.domain.engine.AdaptiveRoutineIntelligenceEngine.CoachAnswer;
import com.fitraa.domain.engine.AdaptiveRoutineIntelligenceEngine.MuscleVolumeStatus;
import com.fitraa.domain.engine.AdaptiveRoutineIntelligenceEngine.VolumeZone;
import com.fitraa.domain.engine.BiometricProfileInput;
import com.fitraa.domain.engine.GeneratedDay;
import com.fitraa.domain.engine.GeneratedItem;
import com.fitraa.domain.engine.GeneratedWorkoutPlan;
import com.fitraa.domain.engine.LocalWorkoutEngine;
import com.fitraa.domain.engine.SupplementAdvisorEngine;
import com.fitraa.domain.engine.SupplementAdvisorEngine.SupplementPlanView;
import com.fitraa.domain.engine.SupplementAdvisorEngine.WorkoutPerformanceSignals;
import com.fitraa.domain.engine.ProgressionCoachEngine.SystemicCoachOverview;
import com.fitraa.domain.model.TrainingLogStatus;
import com.fitraa.domain.exception.BusinessRuleException;
import com.fitraa.domain.exception.ResourceNotFoundException;
import com.fitraa.domain.model.ActivityLevel;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.EquipmentAccess;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.FitnessLevel;
import com.fitraa.domain.model.QuestionnaireMode;
import com.fitraa.domain.model.RecoveryCapacity;
import com.fitraa.domain.model.Sex;
import com.fitraa.domain.model.SplitDay;
import com.fitraa.domain.model.SplitType;
import com.fitraa.domain.model.StressLevel;
import com.fitraa.domain.model.TrainingGoal;
import com.fitraa.domain.model.TrainingLog;
import com.fitraa.domain.model.User;
import com.fitraa.domain.model.WorkoutItem;
import com.fitraa.domain.model.WorkoutItemRole;
import com.fitraa.domain.model.WorkoutSetLog;
import com.fitraa.domain.model.WorkoutSplit;
import com.fitraa.domain.repository.ExerciseRepository;
import com.fitraa.domain.repository.SplitDayRepository;
import com.fitraa.domain.repository.TrainingLogRepository;
import com.fitraa.domain.repository.UserRepository;
import com.fitraa.domain.repository.WorkoutItemRepository;
import com.fitraa.domain.repository.WorkoutSetLogRepository;
import com.fitraa.domain.repository.WorkoutSplitRepository;
import com.fitraa.domain.security.OwnershipGuard;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LocalAiWorkoutService {

    private final LocalWorkoutEngine localWorkoutEngine;
    private final ExerciseRepository exerciseRepository;
    private final UserRepository userRepository;
    private final MediaStoragePort mediaStoragePort;
    private final WorkoutSplitService workoutSplitService;
    private final AnnualCalendarService annualCalendarService;
    private final UpdateUserProfileUseCase updateUserProfileUseCase;
    private final UserProgressService userProgressService;
    private final WorkoutSplitRepository workoutSplitRepository;
    private final SplitDayRepository splitDayRepository;
    private final WorkoutItemRepository workoutItemRepository;
    private final TrainingLogRepository trainingLogRepository;
    private final WorkoutSetLogRepository workoutSetLogRepository;

    public LocalAiWorkoutService(
            LocalWorkoutEngine localWorkoutEngine,
            ExerciseRepository exerciseRepository,
            UserRepository userRepository,
            MediaStoragePort mediaStoragePort,
            WorkoutSplitService workoutSplitService,
            AnnualCalendarService annualCalendarService,
            UpdateUserProfileUseCase updateUserProfileUseCase,
            UserProgressService userProgressService,
            WorkoutSplitRepository workoutSplitRepository,
            SplitDayRepository splitDayRepository,
            WorkoutItemRepository workoutItemRepository,
            TrainingLogRepository trainingLogRepository,
            WorkoutSetLogRepository workoutSetLogRepository
    ) {
        this.localWorkoutEngine = localWorkoutEngine;
        this.exerciseRepository = exerciseRepository;
        this.userRepository = userRepository;
        this.mediaStoragePort = mediaStoragePort;
        this.workoutSplitService = workoutSplitService;
        this.annualCalendarService = annualCalendarService;
        this.updateUserProfileUseCase = updateUserProfileUseCase;
        this.userProgressService = userProgressService;
        this.workoutSplitRepository = workoutSplitRepository;
        this.splitDayRepository = splitDayRepository;
        this.workoutItemRepository = workoutItemRepository;
        this.trainingLogRepository = trainingLogRepository;
        this.workoutSetLogRepository = workoutSetLogRepository;
    }

    @Transactional(readOnly = true)
    public LocalAiPlanPreviewView preview(UUID authenticatedUserId, PreviewCommand command) {
        List<Exercise> catalog = exerciseRepository.findAll();
        User savedUser = userRepository.findById(authenticatedUserId).orElse(null);

        BiometricProfileInput profile = buildProfileInput(
                savedUser,
                command.weightKg(),
                command.heightCm(),
                command.age(),
                command.sex(),
                command.fitnessLevel(),
                command.sessionDurationMinutes(),
                command.daysPerWeek(),
                command.allowAdvancedSetModes(),
                command.primaryGoal(),
                command.trainingExperienceMonths(),
                command.equipmentAccess(),
                command.sleepHoursAvg(),
                command.stressLevel(),
                command.recoveryCapacity(),
                command.activityLevel(),
                command.injuriesLimitations(),
                command.priorityMuscleGroups(),
                command.missingGymEquipment(),
                command.homeEquipment(),
                command.practicedSports(),
                command.sportFocus(),
                command.preferredSplitType(),
                command.questionnaireMode(),
                command.questionnaireAnswers()
        );

        AppLanguage language = resolveLanguage(command.language(), savedUser, command.acceptLanguage());
        Map<UUID, BigDecimal> calibratedWeights = userProgressService.computeCalibratedWeightsByExercise(authenticatedUserId);
        GeneratedWorkoutPlan plan = localWorkoutEngine.generate(profile, catalog, language, calibratedWeights);

        Map<UUID, Exercise> exercisesById = catalog.stream()
                .collect(Collectors.toMap(Exercise::getId, Function.identity()));

        List<LocalAiPlanPreviewView.PreviewDayView> dayViews = plan.days().stream()
                .map(day -> toPreviewDayView(day, exercisesById))
                .toList();

        return new LocalAiPlanPreviewView(
                plan.name(),
                plan.description(),
                plan.splitType(),
                plan.daysPerWeek(),
                plan.estimatedSessionMinutes(),
                plan.bmi(),
                plan.rationale(),
                dayViews
        );
    }

    @Transactional
    public LocalAiAppliedPlanView apply(UUID authenticatedUserId, ApplyCommand command) {
        User savedUser = userRepository.findById(authenticatedUserId).orElse(null);

        BiometricProfileInput profile = buildProfileInput(
                savedUser,
                command.weightKg(),
                command.heightCm(),
                command.age(),
                command.sex(),
                command.fitnessLevel(),
                command.sessionDurationMinutes(),
                command.daysPerWeek(),
                command.allowAdvancedSetModes(),
                command.primaryGoal(),
                command.trainingExperienceMonths(),
                command.equipmentAccess(),
                command.sleepHoursAvg(),
                command.stressLevel(),
                command.recoveryCapacity(),
                command.activityLevel(),
                command.injuriesLimitations(),
                command.priorityMuscleGroups(),
                command.missingGymEquipment(),
                command.homeEquipment(),
                command.practicedSports(),
                command.sportFocus(),
                command.preferredSplitType(),
                command.questionnaireMode(),
                command.questionnaireAnswers()
        );

        AppLanguage language = resolveLanguage(command.language(), savedUser, command.acceptLanguage());

        String resolvedName;
        String resolvedDescription;
        SplitType resolvedSplitType;
        int resolvedDaysPerWeek;
        String resolvedRationale;
        List<WorkoutSplitService.DayInput> resolvedDays;

        boolean hasCustomDays = command.days() != null && !command.days().isEmpty();
        if (hasCustomDays) {
            Set<Integer> seenDays = new HashSet<>();
            for (WorkoutSplitService.DayInput day : command.days()) {
                if (day.dayOfWeek() < 1 || day.dayOfWeek() > 7) {
                    throw new BusinessRuleException(
                            "invalid-day-of-week",
                            "Dia da semana deve estar entre 1 e 7."
                    );
                }
                if (!seenDays.add(day.dayOfWeek())) {
                    throw new BusinessRuleException(
                            "duplicate-day-of-week",
                            "Dia da semana duplicado no plano editado: " + day.dayOfWeek()
                    );
                }
            }
            int trainingDayCount = (int) command.days().stream().filter(d -> !d.restDay()).count();
            if (trainingDayCount < 1 || trainingDayCount > 7) {
                throw new BusinessRuleException(
                        "invalid-training-days",
                        "O plano editado deve conter entre 1 e 7 dias de treino."
                );
            }

            GeneratedWorkoutPlan fallback = null;
            if (isBlank(command.name()) || isBlank(command.description())
                    || command.splitType() == null || isBlank(command.rationale())) {
                Map<UUID, BigDecimal> calibratedWeights = userProgressService.computeCalibratedWeightsByExercise(authenticatedUserId);
                fallback = localWorkoutEngine.generate(profile, exerciseRepository.findAll(), language, calibratedWeights);
            }

            resolvedName = !isBlank(command.name()) ? command.name().trim() : fallback.name();
            resolvedDescription = !isBlank(command.description()) ? command.description().trim() : fallback.description();
            resolvedSplitType = command.splitType() != null ? command.splitType() : fallback.splitType();
            resolvedDaysPerWeek = trainingDayCount;
            resolvedRationale = !isBlank(command.rationale()) ? command.rationale().trim() : fallback.rationale();
            resolvedDays = command.days();
        } else {
            Map<UUID, BigDecimal> calibratedWeights = userProgressService.computeCalibratedWeightsByExercise(authenticatedUserId);
            GeneratedWorkoutPlan generated = localWorkoutEngine.generate(profile, exerciseRepository.findAll(), language, calibratedWeights);
            resolvedName = !isBlank(command.name()) ? command.name().trim() : generated.name();
            resolvedDescription = !isBlank(command.description()) ? command.description().trim() : generated.description();
            resolvedSplitType = command.splitType() != null ? command.splitType() : generated.splitType();
            resolvedDaysPerWeek = generated.daysPerWeek();
            resolvedRationale = !isBlank(command.rationale()) ? command.rationale().trim() : generated.rationale();
            resolvedDays = generated.days().stream()
                    .map(this::toDayInput)
                    .toList();
        }

        WorkoutSplitService.CreateSplitCommand createCommand = new WorkoutSplitService.CreateSplitCommand(
                resolvedName,
                resolvedDescription,
                resolvedSplitType,
                resolvedDaysPerWeek,
                true,
                true,
                resolvedRationale,
                resolvedDays
        );
        WorkoutSplitDetailView savedSplit = workoutSplitService.createSplit(authenticatedUserId, createCommand);

        int currentYear = LocalDate.now().getYear();
        int targetYear = command.calendarYear() != null ? command.calendarYear() : currentYear;
        // createSplit(activate=true) already synced currentYear in 1 fast UNNEST upsert; avoid double generation!
        AnnualCalendarView calendar = (targetYear == currentYear)
                ? annualCalendarService.getAnnualCalendar(authenticatedUserId, targetYear)
                : annualCalendarService.generateAnnualCalendar(authenticatedUserId, targetYear, savedSplit.id());

        if (command.syncProfileToUser()) {
            List<String> syncedSports = resolveSportsFromAnswersOrCommand(command.practicedSports(), command.questionnaireAnswers());
            String syncedSportFocus = resolveSportFocusFromAnswersOrCommand(command.sportFocus(), command.questionnaireAnswers());
            updateUserProfileUseCase.execute(
                    authenticatedUserId,
                    new UpdateUserProfileUseCase.UpdateUserProfileCommand(
                            null,
                            command.weightKg(),
                            command.heightCm(),
                            command.age(),
                            command.sex(),
                            command.fitnessLevel(),
                            command.sessionDurationMinutes(),
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            command.primaryGoal(),
                            command.trainingExperienceMonths(),
                            command.daysPerWeek(),
                            command.equipmentAccess(),
                            command.sleepHoursAvg(),
                            command.stressLevel(),
                            command.recoveryCapacity(),
                            null,
                            command.activityLevel(),
                            command.injuriesLimitations(),
                            command.priorityMuscleGroups(),
                            command.preferredSplitType(),
                            command.missingGymEquipment(),
                            command.homeEquipment(),
                            syncedSports,
                            syncedSportFocus
                    )
            );
        }

        return new LocalAiAppliedPlanView(savedSplit, calendar);
    }

    @Transactional(readOnly = true)
    public SupplementPlanView getSupplementRecommendations(
            UUID authenticatedUserId,
            String requestedLanguage,
            String acceptLanguage
    ) {
        User user = userRepository.findById(authenticatedUserId).orElse(null);
        AppLanguage lang = resolveLanguage(requestedLanguage, user, acceptLanguage);
        WorkoutPerformanceSignals perf = buildSupplementPerformanceSignals(authenticatedUserId);
        return SupplementAdvisorEngine.advise(user, perf, lang);
    }

    private WorkoutPerformanceSignals buildSupplementPerformanceSignals(UUID userId) {
        if (userId == null) {
            return WorkoutPerformanceSignals.empty();
        }
        LocalDate today = LocalDate.now();
        LocalDate since30 = today.minusDays(29);
        LocalDate since45 = today.minusDays(44);
        List<TrainingLog> logs45 = trainingLogRepository.findByUserIdAndDateRange(userId, since45, today);
        if (logs45 == null || logs45.isEmpty()) {
            return WorkoutPerformanceSignals.empty();
        }

        int completed30 = 0;
        int planned30 = 0;
        int durationSumMin = 0;
        int durationCount = 0;
        Map<UUID, LocalDate> logDates = new HashMap<>();
        for (TrainingLog log : logs45) {
            logDates.put(log.getId(), log.getScheduledDate());
            if (!log.getScheduledDate().isBefore(since30)) {
                if (log.getStatus() == TrainingLogStatus.COMPLETED) {
                    completed30++;
                    if (log.getDurationSeconds() != null && log.getDurationSeconds() > 0) {
                        durationSumMin += Math.max(15, log.getDurationSeconds() / 60);
                        durationCount++;
                    }
                }
                if (log.getStatus() != TrainingLogStatus.REST) {
                    planned30++;
                }
            }
        }

        List<WorkoutSetLog> allSets = workoutSetLogRepository.findAllByUserIdOrdered(userId);
        int sets30 = 0;
        double volume30 = 0.0;
        int rpeSum = 0;
        int rpeCount = 0;
        int failedCount = 0;
        int repsSum = 0;
        int repsCount = 0;

        // Compare earlier half (days 45..22 ago) vs recent half (days 21..0 ago) best e1RM per exercise to detect plateau
        LocalDate midSplit = today.minusDays(21);
        Map<UUID, Double> earlyBest1Rm = new HashMap<>();
        Map<UUID, Double> recentBest1Rm = new HashMap<>();

        for (WorkoutSetLog s : allSets) {
            LocalDate d = logDates.get(s.getTrainingLogId());
            if (d == null) continue;
            if (!d.isBefore(since30)) {
                sets30++;
                if (s.getRpe() != null && s.getRpe() > 0) {
                    rpeSum += s.getRpe();
                    rpeCount++;
                }
                if (!s.isCompletedToEnd()) {
                    failedCount++;
                }
                if (s.getRepsCompleted() != null && s.getRepsCompleted() > 0) {
                    repsSum += s.getRepsCompleted();
                    repsCount++;
                    if (s.getWeightUsed() != null && s.getWeightUsed().doubleValue() > 0) {
                        volume30 += s.getWeightUsed().doubleValue() * s.getRepsCompleted();
                    }
                }
            }
            if (s.getWeightUsed() != null && s.getWeightUsed().doubleValue() > 0
                    && s.getRepsCompleted() != null && s.getRepsCompleted() > 0) {
                double e1rm = s.getWeightUsed().doubleValue() * (1.0 + s.getRepsCompleted() / 30.0);
                if (d.isBefore(midSplit)) {
                    earlyBest1Rm.merge(s.getExerciseId(), e1rm, Math::max);
                } else {
                    recentBest1Rm.merge(s.getExerciseId(), e1rm, Math::max);
                }
            }
        }

        int comparedExercises = 0;
        int stagnantExercises = 0;
        for (Map.Entry<UUID, Double> entry : recentBest1Rm.entrySet()) {
            Double earlier = earlyBest1Rm.get(entry.getKey());
            if (earlier != null && earlier > 0) {
                comparedExercises++;
                if (entry.getValue() <= earlier * 1.01) {
                    stagnantExercises++;
                }
            }
        }

        boolean plateau = completed30 >= 8 && comparedExercises >= 3 && stagnantExercises >= Math.ceil(comparedExercises * 0.65);
        double avgRpe = rpeCount > 0 ? Math.round(((double) rpeSum / rpeCount) * 10.0) / 10.0 : 0.0;
        double failureRate = sets30 > 0 ? (double) failedCount / sets30 : 0.0;
        double avgReps = repsCount > 0 ? (double) repsSum / repsCount : 0.0;
        int avgWeeklySets = (int) Math.round(sets30 / 4.28);
        double avgWeeklyVol = Math.round((volume30 / 4.28) * 10.0) / 10.0;
        int avgDurMin = durationCount > 0 ? Math.round((float) durationSumMin / durationCount) : 0;
        double adherence = planned30 > 0 ? Math.min(1.0, (double) completed30 / planned30) : 0.0;
        boolean highFatigue = avgRpe >= 8.8 || failureRate >= 0.25 || avgWeeklySets >= 85;

        return new WorkoutPerformanceSignals(
                completed30,
                planned30,
                adherence,
                avgWeeklySets,
                avgWeeklyVol,
                avgDurMin,
                avgRpe,
                failureRate,
                avgReps,
                plateau,
                highFatigue
        );
    }

    @Transactional(readOnly = true)
    public AthleteIntelligenceReport getAthleteIntelligence(
            UUID authenticatedUserId,
            String requestedLanguage,
            String acceptLanguage
    ) {
        User user = userRepository.findById(authenticatedUserId).orElse(null);
        AppLanguage lang = resolveLanguage(requestedLanguage, user, acceptLanguage);
        return buildIntelligenceReport(authenticatedUserId, user, lang);
    }

    @Transactional(readOnly = true)
    public CoachAnswer askCoach(
            UUID authenticatedUserId,
            String question,
            String requestedLanguage,
            String acceptLanguage
    ) {
        User user = userRepository.findById(authenticatedUserId).orElse(null);
        AppLanguage lang = resolveLanguage(requestedLanguage, user, acceptLanguage);
        SystemicCoachOverview overview = userProgressService.getCoachOverview(authenticatedUserId, lang);
        AthleteIntelligenceReport report = buildIntelligenceReport(authenticatedUserId, user, lang);
        return AdaptiveRoutineIntelligenceEngine.answerCoachQuestion(question, user, overview, report, lang);
    }

    @Transactional
    public WorkoutSplitDetailView applyExerciseSwap(
            UUID authenticatedUserId,
            UUID workoutItemId,
            UUID newExerciseId
    ) {
        WorkoutItem item = workoutItemRepository.findById(workoutItemId)
                .orElseThrow(() -> new ResourceNotFoundException("Item de treino não encontrado."));
        SplitDay day = splitDayRepository.findById(item.getSplitDayId())
                .orElseThrow(() -> new ResourceNotFoundException("Dia de treino não encontrado."));
        WorkoutSplit split = workoutSplitRepository.findById(day.getWorkoutSplitId())
                .orElseThrow(() -> new ResourceNotFoundException("Rotina não encontrada."));
        OwnershipGuard.assertOwnedBy(split.getUserId(), authenticatedUserId);

        Exercise newEx = exerciseRepository.findById(newExerciseId)
                .orElseThrow(() -> new ResourceNotFoundException("Novo exercício não encontrado."));
        Map<UUID, BigDecimal> calibrated = userProgressService.computeCalibratedWeightsByExercise(authenticatedUserId);
        BigDecimal nextWeight = calibrated.get(newEx.getId());

        item.updateConfiguration(
                newEx.getId(),
                item.getSetMode(),
                item.getTrainingTechnique(),
                item.getCadence(),
                item.getSupersetGroup(),
                item.getSetsCount(),
                item.getRepsTarget(),
                item.getWorkSeconds(),
                item.getRestSeconds(),
                item.getIntraRestSeconds(),
                item.getClustersPerSet(),
                nextWeight,
                "Substituído pela IA para renovar o estímulo e destravar progressão.",
                Instant.now()
        );
        workoutItemRepository.save(item);
        return workoutSplitService.getSplit(authenticatedUserId, split.getId());
    }

    @Transactional
    public LocalAiAppliedPlanView evolveActiveRoutine(
            UUID authenticatedUserId,
            String requestedLanguage,
            String acceptLanguage
    ) {
        User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        AppLanguage lang = resolveLanguage(requestedLanguage, user, acceptLanguage);
        AthleteIntelligenceReport report = buildIntelligenceReport(authenticatedUserId, user, lang);

        // Identify lagging (< MEV) muscles + user priorities to emphasize in the evolved mesocycle
        Set<String> evolvedPriorities = new LinkedHashSet<>();
        if (user.getPriorityMuscleGroups() != null) {
            evolvedPriorities.addAll(user.getPriorityMuscleGroups());
        }
        for (MuscleVolumeStatus mv : report.muscleVolumes()) {
            if (mv.zone() == VolumeZone.UNDER_MEV && evolvedPriorities.size() < 4) {
                evolvedPriorities.add(mv.muscleKey());
            }
        }

        // Adapt days/week slightly if user consistently trains fewer days than their current split
        int targetDays = user.getDaysPerWeekAvailable() != null ? user.getDaysPerWeekAvailable() : 4;
        if (report.plannedDaysPerWeek() >= 4 && report.avgSessionsPerWeek().doubleValue() >= 2.0
                && report.avgSessionsPerWeek().doubleValue() <= report.plannedDaysPerWeek() - 1.5) {
            targetDays = Math.max(3, (int) Math.round(report.avgSessionsPerWeek().doubleValue()));
        }

        // Exclude currently plateaued exercises from catalog during evolution so fresh variations get chosen!
        Set<UUID> staleIds = report.swapSuggestions().stream()
                .map(AdaptiveRoutineIntelligenceEngine.ExerciseSwapSuggestion::currentExerciseId)
                .collect(Collectors.toSet());
        List<Exercise> fullCatalog = exerciseRepository.findAll();
        List<Exercise> rotatedCatalog = fullCatalog.stream()
                .filter(e -> !staleIds.contains(e.getId()))
                .toList();
        if (rotatedCatalog.size() < 100) {
            rotatedCatalog = fullCatalog;
        }

        BiometricProfileInput profile = new BiometricProfileInput(
                user.getWeightKg() != null ? user.getWeightKg() : new BigDecimal("75.0"),
                user.getHeightCm() != null ? user.getHeightCm() : new BigDecimal("175.0"),
                user.getAge() != null ? user.getAge() : 28,
                user.getSex() != null ? user.getSex() : Sex.PREFER_NOT_TO_SAY,
                user.getFitnessLevel() != null ? user.getFitnessLevel() : FitnessLevel.INTERMEDIATE,
                user.getSessionDurationMinutes() != null ? user.getSessionDurationMinutes() : 55,
                targetDays,
                user.getFitnessLevel() != FitnessLevel.BEGINNER,
                user.getPrimaryGoal() != null ? user.getPrimaryGoal() : TrainingGoal.HYPERTROPHY,
                user.getTrainingExperienceMonths(),
                user.getEquipmentAccess() != null ? user.getEquipmentAccess() : EquipmentAccess.FULL_GYM,
                user.getSleepHoursAvg(),
                user.getStressLevel(),
                user.getRecoveryCapacity(),
                user.getActivityLevel(),
                user.getInjuriesLimitations() != null ? user.getInjuriesLimitations() : List.of(),
                new ArrayList<>(evolvedPriorities),
                null,
                QuestionnaireMode.SHORT,
                Map.of("q_exercise_variety", "VARIED_MESOCYCLE"),
                user.getMissingGymEquipment() != null ? user.getMissingGymEquipment() : List.of(),
                user.getHomeEquipment() != null ? user.getHomeEquipment() : List.of(),
                user.getPracticedSports() != null ? user.getPracticedSports() : List.of(),
                user.getSportFocus()
        );

        Map<UUID, BigDecimal> calibrated = userProgressService.computeCalibratedWeightsByExercise(authenticatedUserId);
        GeneratedWorkoutPlan generated = localWorkoutEngine.generate(profile, rotatedCatalog, lang, calibrated);

        String evolvedName = generated.name() + " · Mesociclo " + Math.max(2, (report.weeksOnCurrentRoutine() / 6) + 2);
        String evolvedRationale = "Rotina evoluída automaticamente após " + Math.max(1, report.weeksOnCurrentRoutine())
                + " semana(s) · " + staleIds.size() + " exercício(s) rotacionado(s) para quebrar platôs · "
                + generated.rationale();

        WorkoutSplitService.CreateSplitCommand createCommand = new WorkoutSplitService.CreateSplitCommand(
                evolvedName.length() > 120 ? evolvedName.substring(0, 120) : evolvedName,
                generated.description(),
                generated.splitType(),
                generated.daysPerWeek(),
                true,
                true,
                evolvedRationale,
                generated.days().stream().map(this::toDayInput).toList()
        );
        WorkoutSplitDetailView savedSplit = workoutSplitService.createSplit(authenticatedUserId, createCommand);
        // createSplit(activate=true) already synced current year; only read calendar view cleanly
        AnnualCalendarView calendar = annualCalendarService.getAnnualCalendar(
                authenticatedUserId,
                LocalDate.now().getYear()
        );
        return new LocalAiAppliedPlanView(savedSplit, calendar);
    }

    private AthleteIntelligenceReport buildIntelligenceReport(UUID userId, User user, AppLanguage lang) {
        WorkoutSplit activeSplit = workoutSplitRepository.findActiveByUserId(userId).orElse(null);
        List<SplitDay> activeDays = activeSplit != null
                ? splitDayRepository.findByWorkoutSplitIdOrderByDayOfWeekAsc(activeSplit.getId())
                : List.of();
        Map<UUID, List<WorkoutItem>> itemsByDayId = new HashMap<>();
        List<UUID> dayIds = activeDays.stream().map(SplitDay::getId).toList();
        if (!dayIds.isEmpty()) {
            for (WorkoutItem wi : workoutItemRepository.findBySplitDayIdInOrderByOrderIndexAsc(dayIds)) {
                itemsByDayId.computeIfAbsent(wi.getSplitDayId(), k -> new ArrayList<>()).add(wi);
            }
        }
        List<TrainingLog> allLogs = trainingLogRepository.findAllByUserIdOrderByScheduledDateAsc(userId);
        List<WorkoutSetLog> allSets = workoutSetLogRepository.findAllByUserIdOrdered(userId);
        SystemicCoachOverview coachOverview = userProgressService.getCoachOverview(userId, lang);
        List<Exercise> fullCatalog = exerciseRepository.findAll();
        Map<UUID, Exercise> byId = fullCatalog.stream()
                .collect(Collectors.toMap(Exercise::getId, Function.identity()));

        return AdaptiveRoutineIntelligenceEngine.studyAthlete(
                user,
                activeSplit,
                activeDays,
                itemsByDayId,
                allLogs,
                allSets,
                coachOverview,
                byId,
                fullCatalog,
                LocalDate.now(),
                lang
        );
    }

    private BiometricProfileInput buildProfileInput(
            User savedUser,
            BigDecimal weightKg,
            BigDecimal heightCm,
            int age,
            Sex sex,
            FitnessLevel fitnessLevel,
            int sessionDurationMinutes,
            Integer daysPerWeek,
            boolean allowAdvancedSetModes,
            TrainingGoal primaryGoal,
            Integer trainingExperienceMonths,
            EquipmentAccess equipmentAccess,
            BigDecimal sleepHoursAvg,
            StressLevel stressLevel,
            RecoveryCapacity recoveryCapacity,
            ActivityLevel activityLevel,
            List<String> injuriesLimitations,
            List<String> priorityMuscleGroups,
            List<String> missingGymEquipment,
            List<String> homeEquipment,
            List<String> practicedSports,
            String sportFocus,
            SplitType preferredSplitType,
            QuestionnaireMode questionnaireMode,
            Map<String, String> questionnaireAnswers
    ) {
        List<String> resolvedSports = resolveSportsFromAnswersOrCommand(
                practicedSports != null ? practicedSports : (savedUser != null ? savedUser.getPracticedSports() : List.of()),
                questionnaireAnswers
        );
        String resolvedSportFocus = resolveSportFocusFromAnswersOrCommand(
                sportFocus != null ? sportFocus : (savedUser != null ? savedUser.getSportFocus() : null),
                questionnaireAnswers
        );
        return new BiometricProfileInput(
                weightKg,
                heightCm,
                age,
                sex,
                fitnessLevel,
                sessionDurationMinutes,
                daysPerWeek,
                allowAdvancedSetModes,
                primaryGoal != null ? primaryGoal : (savedUser != null ? savedUser.getPrimaryGoal() : null),
                trainingExperienceMonths != null ? trainingExperienceMonths : (savedUser != null ? savedUser.getTrainingExperienceMonths() : null),
                equipmentAccess != null ? equipmentAccess : (savedUser != null ? savedUser.getEquipmentAccess() : null),
                sleepHoursAvg != null ? sleepHoursAvg : (savedUser != null ? savedUser.getSleepHoursAvg() : null),
                stressLevel != null ? stressLevel : (savedUser != null ? savedUser.getStressLevel() : null),
                recoveryCapacity != null ? recoveryCapacity : (savedUser != null ? savedUser.getRecoveryCapacity() : null),
                activityLevel != null ? activityLevel : (savedUser != null ? savedUser.getActivityLevel() : null),
                injuriesLimitations != null ? injuriesLimitations : (savedUser != null ? savedUser.getInjuriesLimitations() : List.of()),
                priorityMuscleGroups != null ? priorityMuscleGroups : (savedUser != null ? savedUser.getPriorityMuscleGroups() : List.of()),
                preferredSplitType != null ? preferredSplitType : (savedUser != null ? savedUser.getPreferredSplitType() : null),
                questionnaireMode,
                questionnaireAnswers,
                missingGymEquipment != null ? missingGymEquipment : (savedUser != null ? savedUser.getMissingGymEquipment() : List.of()),
                homeEquipment != null ? homeEquipment : (savedUser != null ? savedUser.getHomeEquipment() : List.of()),
                resolvedSports != null ? resolvedSports : List.of(),
                resolvedSportFocus
        );
    }

    private static List<String> resolveSportsFromAnswersOrCommand(
            List<String> baseSports,
            Map<String, String> answers
    ) {
        if (answers != null && answers.containsKey("q_practiced_sports")) {
            String raw = answers.get("q_practiced_sports");
            if (raw == null || raw.isBlank() || raw.equalsIgnoreCase("NONE")) {
                return List.of();
            }
            List<String> parsed = new ArrayList<>();
            for (String token : raw.split(",")) {
                String clean = token.trim().toUpperCase();
                if (!clean.isEmpty() && !"NONE".equals(clean)) {
                    parsed.add(clean);
                }
            }
            return parsed;
        }
        return baseSports;
    }

    private static String resolveSportFocusFromAnswersOrCommand(
            String baseFocus,
            Map<String, String> answers
    ) {
        if (answers != null && answers.containsKey("q_sport_focus")) {
            String raw = answers.get("q_sport_focus");
            if (raw != null && !raw.isBlank()) {
                return raw.trim().toUpperCase();
            }
        }
        return baseFocus;
    }

    private LocalAiPlanPreviewView.PreviewDayView toPreviewDayView(
            GeneratedDay day,
            Map<UUID, Exercise> exercisesById
    ) {
        List<LocalAiPlanPreviewView.PreviewItemView> itemViews = day.items().stream()
                .map(item -> toPreviewItemView(item, exercisesById.get(item.exerciseId())))
                .toList();
        return new LocalAiPlanPreviewView.PreviewDayView(
                day.dayOfWeek(),
                day.name(),
                day.restDay(),
                day.notes(),
                day.estimatedMinutes(),
                itemViews
        );
    }

    private LocalAiPlanPreviewView.PreviewItemView toPreviewItemView(GeneratedItem item, Exercise exercise) {
        WorkoutItemView.ExerciseSnapshot snapshot = exercise == null
                ? null
                : new WorkoutItemView.ExerciseSnapshot(
                        exercise.getId(),
                        exercise.getExternalId(),
                        exercise.getNameEn(),
                        exercise.getNamePt(),
                        exercise.getNameEs(),
                        exercise.getBodyPart(),
                        exercise.getTargetMuscle(),
                        exercise.getSecondaryMuscles(),
                        exercise.getEquipment(),
                        exercise.getInstructionsPt(),
                        exercise.getInstructionsEn(),
                        exercise.getInstructionsEs(),
                        exercise.getExplanationPt(),
                        exercise.getExplanationEn(),
                        exercise.getExplanationEs(),
                        exercise.getPurposePt(),
                        exercise.getPurposeEn(),
                        exercise.getPurposeEs(),
                        exercise.resolveMediaUrl(mediaStoragePort::resolveUrl)
                );
        return new LocalAiPlanPreviewView.PreviewItemView(
                item.exerciseId(),
                item.orderIndex(),
                item.setMode(),
                item.trainingTechnique(),
                WorkoutItemRole.resolve(null, item.notes()),
                item.cadence(),
                item.supersetGroup(),
                item.setsCount(),
                item.repsTarget(),
                item.workSeconds(),
                item.restSeconds(),
                item.intraRestSeconds(),
                item.clustersPerSet(),
                item.targetWeight(),
                item.notes(),
                snapshot
        );
    }

    private WorkoutSplitService.DayInput toDayInput(GeneratedDay day) {
        List<WorkoutSplitService.WorkoutItemInput> itemInputs = day.items().stream()
                .map(item -> new WorkoutSplitService.WorkoutItemInput(
                        item.exerciseId(),
                        item.setMode(),
                        item.trainingTechnique(),
                        WorkoutItemRole.resolve(null, item.notes()),
                        item.cadence(),
                        item.supersetGroup(),
                        item.setsCount(),
                        item.repsTarget(),
                        item.workSeconds(),
                        item.restSeconds(),
                        item.intraRestSeconds(),
                        item.clustersPerSet(),
                        item.targetWeight(),
                        item.notes()
                ))
                .toList();
        return new WorkoutSplitService.DayInput(
                day.dayOfWeek(),
                day.name(),
                day.restDay(),
                day.notes(),
                itemInputs
        );
    }

    private static AppLanguage resolveLanguage(String requestedLanguage, User savedUser, String acceptLanguage) {
        if (requestedLanguage != null && !requestedLanguage.isBlank()) {
            return AppLanguage.fromCode(requestedLanguage);
        }
        if (savedUser != null && savedUser.getLanguage() != null && !savedUser.getLanguage().isBlank()) {
            return savedUser.getAppLanguage();
        }
        if (acceptLanguage != null && !acceptLanguage.isBlank()) {
            return AppLanguage.fromCode(acceptLanguage);
        }
        return AppLanguage.PT_BR;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public record PreviewCommand(
            BigDecimal weightKg,
            BigDecimal heightCm,
            int age,
            Sex sex,
            FitnessLevel fitnessLevel,
            int sessionDurationMinutes,
            Integer daysPerWeek,
            boolean allowAdvancedSetModes,
            TrainingGoal primaryGoal,
            Integer trainingExperienceMonths,
            EquipmentAccess equipmentAccess,
            BigDecimal sleepHoursAvg,
            StressLevel stressLevel,
            RecoveryCapacity recoveryCapacity,
            ActivityLevel activityLevel,
            List<String> injuriesLimitations,
            List<String> priorityMuscleGroups,
            List<String> missingGymEquipment,
            List<String> homeEquipment,
            List<String> practicedSports,
            String sportFocus,
            SplitType preferredSplitType,
            QuestionnaireMode questionnaireMode,
            Map<String, String> questionnaireAnswers,
            String language,
            String acceptLanguage
    ) {
    }

    public record ApplyCommand(
            BigDecimal weightKg,
            BigDecimal heightCm,
            int age,
            Sex sex,
            FitnessLevel fitnessLevel,
            int sessionDurationMinutes,
            Integer daysPerWeek,
            boolean allowAdvancedSetModes,
            TrainingGoal primaryGoal,
            Integer trainingExperienceMonths,
            EquipmentAccess equipmentAccess,
            BigDecimal sleepHoursAvg,
            StressLevel stressLevel,
            RecoveryCapacity recoveryCapacity,
            ActivityLevel activityLevel,
            List<String> injuriesLimitations,
            List<String> priorityMuscleGroups,
            List<String> missingGymEquipment,
            List<String> homeEquipment,
            List<String> practicedSports,
            String sportFocus,
            SplitType preferredSplitType,
            QuestionnaireMode questionnaireMode,
            Map<String, String> questionnaireAnswers,
            String language,
            String acceptLanguage,
            String name,
            String description,
            SplitType splitType,
            String rationale,
            List<WorkoutSplitService.DayInput> days,
            Integer calendarYear,
            boolean syncProfileToUser
    ) {
    }
}
