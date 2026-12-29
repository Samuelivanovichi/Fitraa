package com.fitraa.application.workout;

import com.fitraa.application.calendar.AnnualCalendarService;
import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.application.progress.UserProgressService;
import com.fitraa.application.progress.UserProgressService.StreakResult;
import com.fitraa.application.routine.WorkoutItemView;
import com.fitraa.application.routine.WorkoutSplitAssembler;
import com.fitraa.application.social.SocialService;
import com.fitraa.domain.calendar.BrazilianHolidayCalendar;
import com.fitraa.domain.calendar.BrazilianHolidayCalendar.BrazilianHoliday;
import com.fitraa.domain.calendar.WeeklyHolidayScheduler.ScheduledDayAssignment;
import com.fitraa.domain.engine.DailyCustomWorkoutEngine;
import com.fitraa.domain.engine.DailyCustomWorkoutEngine.CustomDailyWorkoutPlan;
import com.fitraa.domain.engine.HomeCalisthenicsEngine;
import com.fitraa.domain.engine.HomeCalisthenicsEngine.HomeSwapPreview;
import com.fitraa.domain.engine.ProgressionCoachEngine;
import com.fitraa.domain.engine.ProgressionCoachEngine.ExerciseCoachRecommendation;
import com.fitraa.domain.engine.ProgressionCoachEngine.InstantSetFeedback;
import com.fitraa.domain.engine.ProgressionCoachEngine.SystemicCoachOverview;
import com.fitraa.domain.exception.BusinessRuleException;
import com.fitraa.domain.exception.ResourceNotFoundException;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.CustomWorkoutItemSpec;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.SplitDay;
import com.fitraa.domain.model.TrainingLog;
import com.fitraa.domain.model.TrainingLogStatus;
import com.fitraa.domain.model.TrainingSessionMode;
import com.fitraa.domain.model.TrainingTechnique;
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
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DailyWorkoutService {

    private static final double MIN_COMPLETION_RATIO = 0.20;

    private final TrainingLogRepository trainingLogRepository;
    private final WorkoutSplitRepository splitRepository;
    private final SplitDayRepository splitDayRepository;
    private final WorkoutItemRepository workoutItemRepository;
    private final WorkoutSetLogRepository workoutSetLogRepository;
    private final ExerciseRepository exerciseRepository;
    private final UserRepository userRepository;
    private final WorkoutSplitAssembler assembler;
    private final MediaStoragePort mediaStoragePort;
    private final UserProgressService userProgressService;
    private final SocialService socialService;

    public DailyWorkoutService(
            TrainingLogRepository trainingLogRepository,
            WorkoutSplitRepository splitRepository,
            SplitDayRepository splitDayRepository,
            WorkoutItemRepository workoutItemRepository,
            WorkoutSetLogRepository workoutSetLogRepository,
            ExerciseRepository exerciseRepository,
            UserRepository userRepository,
            WorkoutSplitAssembler assembler,
            MediaStoragePort mediaStoragePort,
            UserProgressService userProgressService,
            SocialService socialService
    ) {
        this.trainingLogRepository = trainingLogRepository;
        this.splitRepository = splitRepository;
        this.splitDayRepository = splitDayRepository;
        this.workoutItemRepository = workoutItemRepository;
        this.workoutSetLogRepository = workoutSetLogRepository;
        this.exerciseRepository = exerciseRepository;
        this.userRepository = userRepository;
        this.assembler = assembler;
        this.mediaStoragePort = mediaStoragePort;
        this.userProgressService = userProgressService;
        this.socialService = socialService;
    }

    @Transactional
    public DailyWorkoutView getWorkoutByDate(UUID authenticatedUserId, LocalDate date) {
        Optional<TrainingLog> existingOpt = trainingLogRepository.findByUserIdAndScheduledDate(authenticatedUserId, date);
        TrainingLog log;

        if (existingOpt.isPresent()) {
            log = existingOpt.get();
            OwnershipGuard.assertOwnedBy(log.getUserId(), authenticatedUserId);
            // Recover orphaned empty COMPLETED log left behind after deleting an old split
            if (isOrphanedEmptyLog(log)) {
                log.resetOrphanedEmptyLog(Instant.now());
                log = trainingLogRepository.save(log);
            }
            if ((log.getStatus() == TrainingLogStatus.PLANNED || log.getStatus() == TrainingLogStatus.REST)
                    && log.getSessionMode() == TrainingSessionMode.STANDARD) {
                log = reconcileUncompletedLog(authenticatedUserId, date, log);
            }
        } else {
            Optional<WorkoutSplit> activeSplitOpt = splitRepository.findActiveByUserId(authenticatedUserId);
            Optional<BrazilianHoliday> holidayOpt = BrazilianHolidayCalendar.findHoliday(date);
            if (activeSplitOpt.isEmpty()) {
                StreakResult streak = computeStreak(authenticatedUserId, date);
                return new DailyWorkoutView(
                        null,
                        date,
                        date.getDayOfWeek().getValue(),
                        TrainingLogStatus.REST,
                        null,
                        null,
                        null,
                        "Sem rotina ativa",
                        true,
                        null,
                        null,
                        null,
                        null,
                        streak.currentStreakDays(),
                        streak.streakAtRisk(),
                        null,
                        TrainingSessionMode.STANDARD,
                        holidayOpt.isPresent(),
                        holidayOpt.map(BrazilianHoliday::namePt).orElse(null),
                        false,
                        null,
                        0,
                        0,
                        false,
                        BigDecimal.ZERO,
                        List.of(),
                        List.of(),
                        List.of(),
                        null,
                        List.of()
                );
            }

            WorkoutSplit activeSplit = activeSplitOpt.get();
            List<SplitDay> allSplitDays = splitDayRepository.findByWorkoutSplitIdOrderByDayOfWeekAsc(activeSplit.getId());
            ScheduledDayAssignment assignment = AnnualCalendarService.resolveDateWithHolidayAdaptation(
                    date,
                    activeSplit.getSplitType(),
                    allSplitDays
            );

            SplitDay resolvedDay = assignment != null ? assignment.splitDay() : null;
            TrainingLogStatus initialStatus = assignment != null
                    ? assignment.status()
                    : TrainingLogStatus.REST;

            TrainingLog candidate = TrainingLog.createScheduled(
                    authenticatedUserId,
                    activeSplit.getId(),
                    resolvedDay != null ? resolvedDay.getId() : null,
                    date,
                    initialStatus,
                    assignment != null ? assignment.holidayName() : holidayOpt.map(BrazilianHoliday::namePt).orElse(null),
                    assignment != null ? assignment.rescheduledNote() : null,
                    Instant.now()
            );
            trainingLogRepository.insertIfAbsent(candidate);
            log = trainingLogRepository.findByUserIdAndScheduledDate(authenticatedUserId, date)
                    .orElseThrow(() -> new ResourceNotFoundException("Registro de treino não encontrado."));
            OwnershipGuard.assertOwnedBy(log.getUserId(), authenticatedUserId);
        }

        return assembleDailyWorkout(log);
    }

    private TrainingLog reconcileUncompletedLog(UUID authenticatedUserId, LocalDate date, TrainingLog log) {
        Instant now = Instant.now();
        Optional<WorkoutSplit> activeSplitOpt = splitRepository.findActiveByUserId(authenticatedUserId);
        if (activeSplitOpt.isEmpty()) {
            if (log.rescheduleFromSplit(null, null, TrainingLogStatus.REST, now)) {
                return trainingLogRepository.save(log);
            }
            return log;
        }

        WorkoutSplit activeSplit = activeSplitOpt.get();
        List<SplitDay> allSplitDays = splitDayRepository.findByWorkoutSplitIdOrderByDayOfWeekAsc(activeSplit.getId());
        ScheduledDayAssignment assignment = AnnualCalendarService.resolveDateWithHolidayAdaptation(
                date,
                activeSplit.getSplitType(),
                allSplitDays
        );

        UUID desiredDayId = (assignment != null && assignment.splitDay() != null)
                ? assignment.splitDay().getId()
                : null;
        TrainingLogStatus desiredStatus = assignment != null ? assignment.status() : TrainingLogStatus.REST;
        String holidayName = assignment != null ? assignment.holidayName() : null;
        String rescheduledNote = assignment != null ? assignment.rescheduledNote() : null;

        if (log.rescheduleFromSplit(activeSplit.getId(), desiredDayId, desiredStatus, holidayName, rescheduledNote, now)) {
            return trainingLogRepository.save(log);
        }
        return log;
    }

    @Transactional
    public WorkoutSetLogView recordSetLog(UUID authenticatedUserId, UUID logId, RecordSetLogCommand command) {
        Instant now = Instant.now();
        TrainingLog log = loadOwnedLog(authenticatedUserId, logId);
        if (log.getScheduledDate().isAfter(LocalDate.now().plusDays(1))) {
            throw new BusinessRuleException(
                    "future-workout-locked",
                    "Não é possível registrar séries em dias futuros. Treine apenas no dia atual."
            );
        }

        Exercise exercise = exerciseRepository.findById(command.exerciseId())
                .orElseThrow(() -> new ResourceNotFoundException("Exercício informado não foi encontrado."));

        UUID persistedWorkoutItemId = null;
        String prescribedRepsTarget = null;

        if (log.getSessionMode() != TrainingSessionMode.STANDARD && log.getCustomItems() != null && !log.getCustomItems().isEmpty()) {
            // Custom / Home mode items live in JSONB, not workout_items table (so workout_item_id FK stays null)
            CustomWorkoutItemSpec matchedSpec = log.getCustomItems().stream()
                    .filter(s -> (command.workoutItemId() != null && command.workoutItemId().equals(s.itemId()))
                            || s.exerciseId().equals(command.exerciseId()))
                    .findFirst()
                    .orElse(null);
            if (matchedSpec != null) {
                prescribedRepsTarget = matchedSpec.repsTarget();
            }
        } else if (command.workoutItemId() != null) {
            WorkoutItem item = workoutItemRepository.findById(command.workoutItemId())
                    .orElseThrow(() -> new ResourceNotFoundException("Item de treino informado não foi encontrado."));
            SplitDay day = splitDayRepository.findById(item.getSplitDayId())
                    .orElseThrow(() -> new ResourceNotFoundException("Dia de treino não encontrado."));
            WorkoutSplit split = splitRepository.findById(day.getWorkoutSplitId())
                    .orElseThrow(() -> new ResourceNotFoundException("Rotina de treino não encontrada."));
            OwnershipGuard.assertOwnedBy(split.getUserId(), authenticatedUserId);
            if (!item.getExerciseId().equals(command.exerciseId())) {
                throw new BusinessRuleException(
                        "mismatched-exercise",
                        "O exercício informado não corresponde ao item de treino selecionado."
                );
            }
            persistedWorkoutItemId = item.getId();
            prescribedRepsTarget = item.getRepsTarget();
        }

        List<WorkoutSetLog> priorExerciseSets = workoutSetLogRepository.findAllByUserIdAndExerciseIdOrdered(
                authenticatedUserId,
                command.exerciseId()
        );
        List<WorkoutSetLog> sameSessionBefore = new ArrayList<>();
        BigDecimal priorBestWeight = null;
        BigDecimal priorBestE1Rm = null;
        for (WorkoutSetLog prev : priorExerciseSets) {
            if (prev.getTrainingLogId().equals(log.getId())) {
                sameSessionBefore.add(prev);
            }
            if (prev.getWeightUsed() != null && (priorBestWeight == null || prev.getWeightUsed().compareTo(priorBestWeight) > 0)) {
                priorBestWeight = prev.getWeightUsed();
            }
            BigDecimal e1rm = UserProgressService.calculateEstimated1Rm(prev.getWeightUsed(), prev.getRepsCompleted());
            if (e1rm != null && (priorBestE1Rm == null || e1rm.compareTo(priorBestE1Rm) > 0)) {
                priorBestE1Rm = e1rm;
            }
        }

        log.markStartedIfNeeded(now);
        trainingLogRepository.save(log);

        WorkoutSetLog saved = workoutSetLogRepository.save(WorkoutSetLog.record(
                log.getId(),
                persistedWorkoutItemId,
                command.exerciseId(),
                command.setNumber(),
                command.setMode(),
                command.trainingTechnique(),
                command.repsCompleted(),
                command.weightUsed(),
                command.workSecondsActual(),
                command.restSecondsActual(),
                command.intraRestSecondsActual(),
                command.clustersCompleted(),
                command.completedToEnd(),
                command.rpe(),
                command.notes(),
                now
        ));

        User user = userRepository.findById(authenticatedUserId).orElse(null);
        InstantSetFeedback feedback = ProgressionCoachEngine.evaluateSetInRealTime(
                user,
                exercise,
                saved,
                sameSessionBefore,
                priorBestWeight,
                priorBestE1Rm,
                prescribedRepsTarget,
                user != null ? user.getAppLanguage() : AppLanguage.PT_BR
        );

        return WorkoutSetLogView.from(saved, feedback);
    }

    @Transactional
    public void deleteSetLog(UUID authenticatedUserId, UUID logId, UUID setLogId) {
        loadOwnedLog(authenticatedUserId, logId);
        WorkoutSetLog setLog = workoutSetLogRepository.findById(setLogId)
                .orElseThrow(() -> new ResourceNotFoundException("Registro de série não encontrado."));
        if (!setLog.getTrainingLogId().equals(logId)) {
            throw new ResourceNotFoundException("Registro de série não pertence ao treino informado.");
        }
        workoutSetLogRepository.deleteById(setLog.getId());
    }

    @Transactional
    public DailyWorkoutView completeWorkout(
            UUID authenticatedUserId,
            UUID logId,
            Integer durationSeconds,
            String notes
    ) {
        TrainingLog log = loadOwnedLog(authenticatedUserId, logId);

        // Enforce ~20% minimum exercise/set completion rule before allowing completion
        if (log.getStatus() != TrainingLogStatus.COMPLETED) {
            List<WorkoutItemView> plannedItems = resolveItemsForLog(log);
            if (!plannedItems.isEmpty()) {
                List<WorkoutSetLogView> loggedSets = workoutSetLogRepository
                        .findByTrainingLogIdOrderByCompletedAtAsc(log.getId())
                        .stream()
                        .map(WorkoutSetLogView::from)
                        .toList();
                CompletionProgress progress = evaluateCompletionProgress(plannedItems, loggedSets);
                if (!progress.canComplete()) {
                    throw new BusinessRuleException(
                            "min-workout-progress-required",
                            "Conclua pelo menos 20% dos exercícios do treino (mínimo de " + progress.minExercisesRequired()
                                    + " exercício(s) concluído(s) ou 20% das séries registradas) antes de finalizar."
                    );
                }
            }
        }

        log.complete(durationSeconds, notes, Instant.now());
        TrainingLog saved = trainingLogRepository.save(log);
        if (socialService != null) {
            socialService.onWorkoutCompleted(authenticatedUserId, saved.getScheduledDate());
        }
        return assembleDailyWorkout(saved);
    }

    @Transactional
    public DailyWorkoutView skipWorkout(UUID authenticatedUserId, UUID logId, String notes) {
        TrainingLog log = loadOwnedLog(authenticatedUserId, logId);
        log.skip(notes, Instant.now());
        TrainingLog saved = trainingLogRepository.save(log);
        return assembleDailyWorkout(saved);
    }

    // =========================================================================
    // Home Calisthenics Mode ("Treino em Casa")
    // =========================================================================

    @Transactional(readOnly = true)
    public HomeSwapPreview previewHomeCalisthenics(UUID authenticatedUserId, UUID logId) {
        TrainingLog log = loadOwnedLog(authenticatedUserId, logId);
        return buildHomeSwapForLog(authenticatedUserId, log);
    }

    @Transactional
    public DailyWorkoutView activateHomeCalisthenics(UUID authenticatedUserId, UUID logId) {
        TrainingLog log = loadOwnedLog(authenticatedUserId, logId);
        if (log.getStatus() == TrainingLogStatus.COMPLETED) {
            throw new BusinessRuleException("workout-already-completed", "Não é possível alterar um treino já concluído.");
        }
        List<WorkoutSetLog> existingSets = workoutSetLogRepository.findByTrainingLogIdOrderByCompletedAtAsc(log.getId());
        for (WorkoutSetLog s : existingSets) {
            workoutSetLogRepository.deleteById(s.getId());
        }
        HomeSwapPreview preview = buildHomeSwapForLog(authenticatedUserId, log);
        log.activateHomeCalisthenics(preview.title(), preview.customItems(), preview.howItWorks(), Instant.now());
        TrainingLog saved = trainingLogRepository.save(log);
        return assembleDailyWorkout(saved);
    }

    @Transactional
    public DailyWorkoutView revertToStandardMode(UUID authenticatedUserId, UUID logId) {
        TrainingLog log = loadOwnedLog(authenticatedUserId, logId);
        if (log.getStatus() == TrainingLogStatus.COMPLETED) {
            throw new BusinessRuleException("workout-already-completed", "Não é possível reverter um treino já concluído.");
        }
        List<WorkoutSetLog> existingSets = workoutSetLogRepository.findByTrainingLogIdOrderByCompletedAtAsc(log.getId());
        for (WorkoutSetLog s : existingSets) {
            workoutSetLogRepository.deleteById(s.getId());
        }
        SplitDay splitDay = log.getSplitDayId() != null
                ? splitDayRepository.findById(log.getSplitDayId()).orElse(null)
                : null;
        if (splitDay == null && log.getWorkoutSplitId() != null) {
            int dow = log.getScheduledDate().getDayOfWeek().getValue();
            splitDay = splitDayRepository.findByWorkoutSplitIdOrderByDayOfWeekAsc(log.getWorkoutSplitId())
                    .stream()
                    .filter(d -> d.getDayOfWeek() == dow)
                    .findFirst()
                    .orElse(null);
        }
        TrainingLogStatus restored = (splitDay == null || splitDay.isRestDay())
                ? TrainingLogStatus.REST
                : TrainingLogStatus.PLANNED;
        log.revertToStandardMode(restored, Instant.now());
        TrainingLog saved = trainingLogRepository.save(log);
        return assembleDailyWorkout(saved);
    }

    private HomeSwapPreview buildHomeSwapForLog(UUID authenticatedUserId, TrainingLog log) {
        SplitDay splitDay = log.getSplitDayId() != null
                ? splitDayRepository.findById(log.getSplitDayId()).orElse(null)
                : null;

        String title;
        List<WorkoutItem> gymItems;
        if (splitDay != null && !splitDay.isRestDay()) {
            title = splitDay.getName();
            gymItems = workoutItemRepository.findBySplitDayIdOrderByOrderIndexAsc(splitDay.getId());
        } else if (log.getCustomItems() != null && !log.getCustomItems().isEmpty()) {
            title = log.getCustomTitle() != null && !log.getCustomTitle().isBlank()
                    ? log.getCustomTitle()
                    : "Treino de hoje";
            Instant now = Instant.now();
            gymItems = log.getCustomItems().stream()
                    .map(spec -> new WorkoutItem(
                            spec.itemId() != null ? spec.itemId() : UUID.randomUUID(),
                            log.getId(),
                            spec.exerciseId(),
                            spec.orderIndex(),
                            spec.setMode() != null ? spec.setMode() : SetMode.STANDARD,
                            spec.trainingTechnique() != null ? spec.trainingTechnique() : TrainingTechnique.STRAIGHT_SETS,
                            spec.cadence(),
                            spec.supersetGroup(),
                            spec.setsCount(),
                            spec.repsTarget(),
                            spec.workSeconds(),
                            spec.restSeconds(),
                            spec.intraRestSeconds(),
                            spec.clustersPerSet(),
                            spec.targetWeight(),
                            spec.notes(),
                            now,
                            now
                    ))
                    .toList();
        } else {
            throw new BusinessRuleException(
                    "rest-day-no-home-swap",
                    "Este dia é de descanso. Use 'Trocar treino' para montar um treino sob medida."
            );
        }
        if (gymItems.isEmpty()) {
            throw new BusinessRuleException("empty-day", "Este dia não possui exercícios para adaptar para casa.");
        }
        User user = userRepository.findById(authenticatedUserId).orElse(null);
        AppLanguage lang = user != null ? user.getAppLanguage() : AppLanguage.PT_BR;
        List<Exercise> fullCatalog = exerciseRepository.findAll();
        Map<UUID, Exercise> byId = fullCatalog.stream()
                .collect(Collectors.toMap(Exercise::getId, Function.identity()));
        return HomeCalisthenicsEngine.buildHomeSwap(
                title,
                gymItems,
                byId,
                fullCatalog,
                lang,
                user != null ? user.getInjuriesLimitations() : List.of(),
                user != null ? user.getHomeEquipment() : List.of()
        );
    }

    // =========================================================================
    // Custom Daily AI Workout ("Treino do Dia Personalizado")
    // =========================================================================

    @Transactional(readOnly = true)
    public CustomDailyWorkoutPreviewView previewCustomDailyWorkout(
            UUID authenticatedUserId,
            LocalDate date,
            boolean homeOnly
    ) {
        CustomDailyWorkoutPlan plan = generateCustomDailyPlan(authenticatedUserId, date, homeOnly);
        List<Exercise> catalog = exerciseRepository.findAll();
        Map<UUID, Exercise> byId = catalog.stream().collect(Collectors.toMap(Exercise::getId, Function.identity()));
        List<WorkoutItemView> itemViews = toCustomItemViews(plan.items(), byId);
        return new CustomDailyWorkoutPreviewView(
                date,
                plan.title(),
                plan.focusSummary(),
                plan.aiRationale(),
                plan.targetMuscleGroups(),
                plan.protectedMuscleGroups(),
                plan.homeOnly(),
                plan.estimatedMinutes(),
                itemViews
        );
    }

    @Transactional
    public DailyWorkoutView createCustomDailyWorkout(
            UUID authenticatedUserId,
            LocalDate date,
            boolean homeOnly
    ) {
        if (date.isAfter(LocalDate.now().plusDays(1))) {
            throw new BusinessRuleException(
                    "future-workout-locked",
                    "Só é possível montar um treino para o dia atual."
            );
        }
        TrainingLog log = ensureWritableDailyLog(authenticatedUserId, date, null);

        CustomDailyWorkoutPlan plan = generateCustomDailyPlan(authenticatedUserId, date, homeOnly);
        log.activateCustomAiDay(plan.title(), plan.items(), plan.aiRationale(), Instant.now());
        TrainingLog saved = trainingLogRepository.save(log);
        return assembleDailyWorkout(saved);
    }

    @Transactional
    public DailyWorkoutView applyExistingSplitDayToDate(
            UUID authenticatedUserId,
            LocalDate date,
            UUID splitDayId
    ) {
        LocalDate serverToday = LocalDate.now();
        if (date.isBefore(serverToday.minusDays(1)) || date.isAfter(serverToday.plusDays(1))) {
            throw new BusinessRuleException(
                    "only-today-allowed",
                    "Só é possível aplicar um treino para o dia de hoje."
            );
        }

        SplitDay sourceDay = splitDayRepository.findById(splitDayId)
                .orElseThrow(() -> new ResourceNotFoundException("Dia de treino selecionado não foi encontrado."));
        WorkoutSplit sourceSplit = splitRepository.findById(sourceDay.getWorkoutSplitId())
                .orElseThrow(() -> new ResourceNotFoundException("Rotina de origem não foi encontrada."));
        OwnershipGuard.assertOwnedBy(sourceSplit.getUserId(), authenticatedUserId);

        if (sourceDay.isRestDay()) {
            throw new BusinessRuleException("rest-day-selected", "Selecione um dia com exercícios cadastrados.");
        }

        List<WorkoutItem> sourceItems = workoutItemRepository.findBySplitDayIdOrderByOrderIndexAsc(sourceDay.getId());
        if (sourceItems.isEmpty()) {
            throw new BusinessRuleException("empty-day", "Este dia de treino não possui exercícios cadastrados.");
        }

        TrainingLog log = ensureWritableDailyLog(authenticatedUserId, date, sourceSplit.getId());

        List<CustomWorkoutItemSpec> specs = new ArrayList<>(sourceItems.size());
        int idx = 0;
        for (WorkoutItem item : sourceItems) {
            specs.add(new CustomWorkoutItemSpec(
                    UUID.randomUUID(),
                    item.getExerciseId(),
                    idx++,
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
                    item.getTargetWeight(),
                    item.getNotes(),
                    null
            ));
        }

        String note = "Treino escolhido da rotina \"" + sourceSplit.getName() + "\".";
        log.activateCustomAiDay(sourceDay.getName(), specs, note, Instant.now());
        TrainingLog saved = trainingLogRepository.save(log);
        return assembleDailyWorkout(saved);
    }

    private boolean isOrphanedEmptyLog(TrainingLog log) {
        if (log.getStatus() != TrainingLogStatus.COMPLETED) {
            return false;
        }
        boolean hasNoSource = log.getWorkoutSplitId() == null
                && log.getSplitDayId() == null
                && log.getSessionMode() == TrainingSessionMode.STANDARD
                && (log.getCustomItems() == null || log.getCustomItems().isEmpty());
        if (!hasNoSource) {
            return false;
        }
        return workoutSetLogRepository.findByTrainingLogIdOrderByCompletedAtAsc(log.getId()).isEmpty();
    }

    private TrainingLog ensureWritableDailyLog(UUID authenticatedUserId, LocalDate date, UUID fallbackSplitId) {
        TrainingLog log = trainingLogRepository.findByUserIdAndScheduledDate(authenticatedUserId, date).orElse(null);
        if (log == null) {
            Optional<WorkoutSplit> activeSplitOpt = splitRepository.findActiveByUserId(authenticatedUserId);
            Optional<BrazilianHoliday> holidayOpt = BrazilianHolidayCalendar.findHoliday(date);
            UUID originalSplitId = activeSplitOpt.map(WorkoutSplit::getId).orElse(fallbackSplitId);
            UUID originalDayId = null;
            String holidayName = holidayOpt.map(BrazilianHoliday::namePt).orElse(null);
            String rescheduledNote = null;

            if (activeSplitOpt.isPresent()) {
                WorkoutSplit activeSplit = activeSplitOpt.get();
                List<SplitDay> allSplitDays = splitDayRepository.findByWorkoutSplitIdOrderByDayOfWeekAsc(activeSplit.getId());
                ScheduledDayAssignment assignment = AnnualCalendarService.resolveDateWithHolidayAdaptation(
                        date,
                        activeSplit.getSplitType(),
                        allSplitDays
                );
                if (assignment != null) {
                    if (assignment.splitDay() != null) {
                        originalDayId = assignment.splitDay().getId();
                    }
                    if (assignment.holidayName() != null) {
                        holidayName = assignment.holidayName();
                    }
                    rescheduledNote = assignment.rescheduledNote();
                }
            }

            TrainingLog candidate = TrainingLog.createScheduled(
                    authenticatedUserId,
                    originalSplitId,
                    originalDayId,
                    date,
                    TrainingLogStatus.PLANNED,
                    holidayName,
                    rescheduledNote,
                    Instant.now()
            );
            trainingLogRepository.insertIfAbsent(candidate);
            log = trainingLogRepository.findByUserIdAndScheduledDate(authenticatedUserId, date)
                    .orElseThrow(() -> new ResourceNotFoundException("Registro de treino não encontrado."));
        }

        OwnershipGuard.assertOwnedBy(log.getUserId(), authenticatedUserId);

        if (isOrphanedEmptyLog(log)) {
            log.resetOrphanedEmptyLog(Instant.now());
            log = reconcileUncompletedLog(authenticatedUserId, date, log);
        }

        List<WorkoutSetLog> loggedSets = workoutSetLogRepository.findByTrainingLogIdOrderByCompletedAtAsc(log.getId());
        if (log.getStatus() == TrainingLogStatus.COMPLETED && !loggedSets.isEmpty()) {
            throw new BusinessRuleException("workout-already-completed", "Este dia já possui um treino concluído.");
        }
        for (WorkoutSetLog s : loggedSets) {
            workoutSetLogRepository.deleteById(s.getId());
        }
        if (log.getStatus() == TrainingLogStatus.COMPLETED) {
            log.resetOrphanedEmptyLog(Instant.now());
        }
        return log;
    }

    private CustomDailyWorkoutPlan generateCustomDailyPlan(UUID userId, LocalDate date, boolean homeOnly) {
        User user = userRepository.findById(userId).orElse(null);
        AppLanguage lang = user != null ? user.getAppLanguage() : AppLanguage.PT_BR;

        Optional<WorkoutSplit> activeSplitOpt = splitRepository.findActiveByUserId(userId);
        List<SplitDay> activeSplitDays = activeSplitOpt
                .map(s -> splitDayRepository.findByWorkoutSplitIdOrderByDayOfWeekAsc(s.getId()))
                .orElse(List.of());

        List<UUID> dayIds = activeSplitDays.stream().map(SplitDay::getId).toList();
        Map<UUID, List<WorkoutItem>> itemsByDayId = new HashMap<>();
        if (!dayIds.isEmpty()) {
            for (WorkoutItem wi : workoutItemRepository.findBySplitDayIdInOrderByOrderIndexAsc(dayIds)) {
                itemsByDayId.computeIfAbsent(wi.getSplitDayId(), k -> new ArrayList<>()).add(wi);
            }
        }

        List<TrainingLog> windowLogs = trainingLogRepository.findByUserIdAndDateRange(
                userId,
                date.minusDays(10),
                date.plusDays(4)
        );
        List<WorkoutSetLog> allSets = workoutSetLogRepository.findAllByUserIdOrdered(userId);
        List<Exercise> fullCatalog = exerciseRepository.findAll();
        Map<UUID, Exercise> byId = fullCatalog.stream().collect(Collectors.toMap(Exercise::getId, Function.identity()));
        Map<UUID, BigDecimal> calibratedWeights = userProgressService.computeCalibratedWeightsByExercise(userId);

        return DailyCustomWorkoutEngine.generate(
                date,
                user,
                activeSplitDays,
                itemsByDayId,
                windowLogs,
                allSets,
                byId,
                fullCatalog,
                calibratedWeights,
                homeOnly,
                lang
        );
    }

    private TrainingLog loadOwnedLog(UUID authenticatedUserId, UUID logId) {
        TrainingLog log = trainingLogRepository.findById(logId)
                .orElseThrow(() -> new ResourceNotFoundException("Registro de treino não encontrado."));
        OwnershipGuard.assertOwnedBy(log.getUserId(), authenticatedUserId);
        return log;
    }

    private List<WorkoutItemView> resolveItemsForLog(TrainingLog log) {
        if (log.getSessionMode() != TrainingSessionMode.STANDARD
                && log.getCustomItems() != null
                && !log.getCustomItems().isEmpty()) {
            Set<UUID> exIds = log.getCustomItems().stream().map(CustomWorkoutItemSpec::exerciseId).collect(Collectors.toSet());
            Map<UUID, Exercise> byId = exerciseRepository.findAllById(exIds).stream()
                    .collect(Collectors.toMap(Exercise::getId, Function.identity()));
            return toCustomItemViews(log.getCustomItems(), byId);
        }
        SplitDay splitDay = log.getSplitDayId() != null
                ? splitDayRepository.findById(log.getSplitDayId()).orElse(null)
                : null;
        if (splitDay != null && !splitDay.isRestDay()) {
            List<WorkoutItem> items = workoutItemRepository.findBySplitDayIdOrderByOrderIndexAsc(splitDay.getId());
            return assembler.toItemViews(items);
        }
        return List.of();
    }

    private List<WorkoutItemView> toCustomItemViews(List<CustomWorkoutItemSpec> specs, Map<UUID, Exercise> byId) {
        return specs.stream()
                .sorted(Comparator.comparingInt(CustomWorkoutItemSpec::orderIndex))
                .map(spec -> {
                    Exercise ex = byId.get(spec.exerciseId());
                    WorkoutItemView.ExerciseSnapshot snap = ex == null ? null : new WorkoutItemView.ExerciseSnapshot(
                            ex.getId(),
                            ex.getExternalId(),
                            ex.getNameEn(),
                            ex.getNamePt(),
                            ex.getNameEs(),
                            ex.getBodyPart(),
                            ex.getTargetMuscle(),
                            ex.getSecondaryMuscles(),
                            ex.getEquipment(),
                            ex.getInstructionsPt(),
                            ex.getInstructionsEn(),
                            ex.getInstructionsEs(),
                            ex.getExplanationPt(),
                            ex.getExplanationEn(),
                            ex.getExplanationEs(),
                            ex.getPurposePt(),
                            ex.getPurposeEn(),
                            ex.getPurposeEs(),
                            mediaStoragePort.resolveUrl(ex.getMediaObjectKey())
                    );
                    return new WorkoutItemView(
                            spec.itemId(),
                            null,
                            spec.exerciseId(),
                            spec.orderIndex(),
                            spec.setMode() != null ? spec.setMode() : SetMode.STANDARD,
                            spec.trainingTechnique() != null ? spec.trainingTechnique() : TrainingTechnique.STRAIGHT_SETS,
                            WorkoutItemRole.resolve(null, spec.notes()),
                            spec.cadence(),
                            spec.supersetGroup(),
                            spec.setsCount(),
                            spec.repsTarget(),
                            spec.workSeconds(),
                            spec.restSeconds(),
                            spec.intraRestSeconds(),
                            spec.clustersPerSet(),
                            spec.targetWeight(),
                            spec.notes(),
                            snap
                    );
                })
                .toList();
    }

    private DailyWorkoutView assembleDailyWorkout(TrainingLog log) {
        return assembleDailyWorkout(log, null, null);
    }

    private DailyWorkoutView assembleDailyWorkout(TrainingLog log, WorkoutSplit preloadedSplit, SplitDay preloadedDay) {
        WorkoutSplit split = (preloadedSplit != null && preloadedSplit.getId().equals(log.getWorkoutSplitId()))
                ? preloadedSplit
                : (log.getWorkoutSplitId() != null
                        ? splitRepository.findById(log.getWorkoutSplitId()).orElse(null)
                        : null);
        SplitDay splitDay = (preloadedDay != null && preloadedDay.getId().equals(log.getSplitDayId()))
                ? preloadedDay
                : (log.getSplitDayId() != null
                        ? splitDayRepository.findById(log.getSplitDayId()).orElse(null)
                        : null);

        TrainingSessionMode sessionMode = log.getSessionMode() != null ? log.getSessionMode() : TrainingSessionMode.STANDARD;
        List<WorkoutItemView> itemViews = resolveItemsForLog(log);

        List<WorkoutSetLogView> setLogs = workoutSetLogRepository
                .findByTrainingLogIdOrderByCompletedAtAsc(log.getId())
                .stream()
                .map(WorkoutSetLogView::from)
                .toList();

        boolean isCustomActive = sessionMode != TrainingSessionMode.STANDARD && !itemViews.isEmpty();
        boolean restDay = !isCustomActive && (splitDay == null || splitDay.isRestDay() || log.getStatus() == TrainingLogStatus.REST);

        User cachedUser = userRepository.findById(log.getUserId()).orElse(null);
        Integer durationMinutes = computeDurationMinutes(log, setLogs, cachedUser);
        List<TrainingLog> allUserLogs = trainingLogRepository.findAllByUserIdOrderByScheduledDateAsc(log.getUserId());
        StreakResult streak = UserProgressService.calculateStreaks(allUserLogs, LocalDate.now());
        List<WorkoutItemLogSummaryView> itemSummaries = buildItemSummaries(itemViews, setLogs);
        CoachBundle coachBundle = buildCoachBundle(log.getUserId(), cachedUser, allUserLogs, itemViews);

        Optional<BrazilianHoliday> holidayOpt = BrazilianHolidayCalendar.findHoliday(log.getScheduledDate());
        boolean isHoliday = holidayOpt.isPresent() || (log.getHolidayName() != null && !log.getHolidayName().isBlank());
        String holidayName = holidayOpt.map(BrazilianHoliday::namePt).orElse(log.getHolidayName());
        boolean rescheduled = log.getRescheduledNote() != null && !log.getRescheduledNote().isBlank();

        CompletionProgress progress = evaluateCompletionProgress(itemViews, setLogs);

        BigDecimal totalVolume = BigDecimal.ZERO;
        for (WorkoutSetLogView s : setLogs) {
            if (s.weightUsed() != null && s.repsCompleted() != null && s.repsCompleted() > 0) {
                totalVolume = totalVolume.add(s.weightUsed().multiply(BigDecimal.valueOf(s.repsCompleted())));
            }
        }

        String dayTitle = (log.getCustomTitle() != null && !log.getCustomTitle().isBlank())
                ? log.getCustomTitle()
                : (splitDay != null ? splitDay.getName() : (isHoliday ? "Feriado - " + holidayName : "Descanso"));

        return new DailyWorkoutView(
                log.getId(),
                log.getScheduledDate(),
                log.getScheduledDate().getDayOfWeek().getValue(),
                log.getStatus(),
                log.getWorkoutSplitId(),
                split != null ? split.getName() : null,
                log.getSplitDayId(),
                dayTitle,
                restDay,
                log.getStartedAt(),
                log.getCompletedAt(),
                log.getDurationSeconds(),
                durationMinutes,
                streak.currentStreakDays(),
                streak.streakAtRisk(),
                log.getNotes(),
                sessionMode,
                isHoliday,
                holidayName,
                rescheduled,
                log.getRescheduledNote(),
                progress.completedExercisesCount(),
                progress.minExercisesRequired(),
                progress.canComplete(),
                totalVolume.setScale(1, RoundingMode.HALF_UP),
                itemViews,
                setLogs,
                itemSummaries,
                coachBundle.summary(),
                coachBundle.recommendations()
        );
    }

    public static CompletionProgress evaluateCompletionProgress(
            List<WorkoutItemView> items,
            List<WorkoutSetLogView> setLogs
    ) {
        if (items == null || items.isEmpty()) {
            return new CompletionProgress(0, 0, true);
        }
        int totalExercises = items.size();
        int totalPlannedSets = items.stream().mapToInt(WorkoutItemView::setsCount).sum();
        int minExercisesRequired = Math.max(1, (int) Math.round(totalExercises * MIN_COMPLETION_RATIO));

        int completedExercises = 0;
        for (WorkoutItemView item : items) {
            long matchedSets = setLogs.stream()
                    .filter(s -> (s.workoutItemId() != null && s.workoutItemId().equals(item.id()))
                            || (s.workoutItemId() == null && s.exerciseId().equals(item.exerciseId())))
                    .count();
            if (matchedSets >= item.setsCount()) {
                completedExercises++;
            }
        }

        int completedSetsCount = setLogs != null ? setLogs.size() : 0;
        double setsPct = totalPlannedSets > 0 ? (completedSetsCount * 100.0) / totalPlannedSets : 0.0;

        // Require at least 1 logged set AND either >= ~20% completed exercises OR >= 20% planned sets logged
        boolean canComplete = completedSetsCount > 0
                && (completedExercises >= minExercisesRequired || setsPct >= 20.0);

        return new CompletionProgress(completedExercises, minExercisesRequired, canComplete);
    }

    public record CompletionProgress(int completedExercisesCount, int minExercisesRequired, boolean canComplete) {
    }

    public record CustomDailyWorkoutPreviewView(
            LocalDate date,
            String title,
            String focusSummary,
            String aiRationale,
            List<String> targetMuscleGroups,
            List<String> protectedMuscleGroups,
            boolean homeOnly,
            int estimatedMinutes,
            List<WorkoutItemView> items
    ) {
    }

    private CoachBundle buildCoachBundle(
            UUID userId,
            User preloadedUser,
            List<TrainingLog> allUserLogs,
            List<WorkoutItemView> itemViews
    ) {
        if (itemViews.isEmpty()) {
            return new CoachBundle(null, List.of());
        }
        User user = preloadedUser != null ? preloadedUser : userRepository.findById(userId).orElse(null);
        AppLanguage lang = user != null ? user.getAppLanguage() : AppLanguage.PT_BR;
        LocalDate today = LocalDate.now();

        Map<UUID, LocalDate> dateByLogId = new HashMap<>(allUserLogs.size());
        for (TrainingLog tl : allUserLogs) {
            dateByLogId.put(tl.getId(), tl.getScheduledDate());
        }

        List<WorkoutSetLog> allSets = workoutSetLogRepository.findAllByUserIdOrdered(userId);
        Map<UUID, List<WorkoutSetLog>> setsByExercise = new HashMap<>();
        for (WorkoutSetLog s : allSets) {
            setsByExercise.computeIfAbsent(s.getExerciseId(), k -> new ArrayList<>()).add(s);
        }

        Set<UUID> dayExerciseIds = itemViews.stream().map(WorkoutItemView::exerciseId).collect(Collectors.toSet());
        Map<UUID, Exercise> exercisesById = exerciseRepository.findAllById(dayExerciseIds).stream()
                .collect(Collectors.toMap(Exercise::getId, Function.identity()));

        List<ExerciseCoachRecommendation> dayRecs = new ArrayList<>();
        Set<UUID> seen = new java.util.HashSet<>();
        for (WorkoutItemView item : itemViews) {
            if (!seen.add(item.exerciseId())) {
                continue;
            }
            Exercise ex = exercisesById.get(item.exerciseId());
            if (ex == null) {
                continue;
            }
            dayRecs.add(ProgressionCoachEngine.analyzeExercise(
                    user,
                    ex,
                    setsByExercise.getOrDefault(item.exerciseId(), List.of()),
                    dateByLogId,
                    item.repsTarget(),
                    item.targetWeight(),
                    today,
                    lang
            ));
        }

        SystemicCoachOverview summary = ProgressionCoachEngine.analyzeSystemicReadiness(
                allUserLogs,
                allSets,
                dayRecs,
                today,
                lang
        );
        return new CoachBundle(summary, dayRecs);
    }

    private record CoachBundle(
            SystemicCoachOverview summary,
            List<ExerciseCoachRecommendation> recommendations
    ) {
    }

    private Integer computeDurationMinutes(TrainingLog log, List<WorkoutSetLogView> setLogs, User preloadedUser) {
        Integer fromLog = UserProgressService.resolveDurationMinutes(log);
        if (fromLog != null) {
            return fromLog;
        }
        if (!setLogs.isEmpty()) {
            int totalSeconds = 0;
            for (WorkoutSetLogView s : setLogs) {
                int work = s.workSecondsActual() != null && s.workSecondsActual() > 0 ? s.workSecondsActual() : 40;
                int rest = s.restSecondsActual() != null && s.restSecondsActual() >= 0 ? s.restSecondsActual() : 75;
                totalSeconds += work + rest;
            }
            if (totalSeconds > 0) {
                return Math.max(1, (int) Math.round(totalSeconds / 60.0));
            }
        }
        User user = preloadedUser != null ? preloadedUser : userRepository.findById(log.getUserId()).orElse(null);
        return (user != null && user.getSessionDurationMinutes() != null)
                ? user.getSessionDurationMinutes()
                : null;
    }

    private StreakResult computeStreak(UUID userId, LocalDate today) {
        List<TrainingLog> allLogs = trainingLogRepository.findAllByUserIdOrderByScheduledDateAsc(userId);
        return UserProgressService.calculateStreaks(allLogs, today);
    }

    private List<WorkoutItemLogSummaryView> buildItemSummaries(
            List<WorkoutItemView> items,
            List<WorkoutSetLogView> setLogs
    ) {
        if (items.isEmpty() && setLogs.isEmpty()) {
            return List.of();
        }
        Map<String, List<WorkoutSetLogView>> grouped = new LinkedHashMap<>();
        Map<UUID, WorkoutItemView> itemById = new LinkedHashMap<>();
        for (WorkoutItemView item : items) {
            itemById.put(item.id(), item);
            grouped.put("ITEM:" + item.id(), new ArrayList<>());
        }
        for (WorkoutSetLogView s : setLogs) {
            String key = (s.workoutItemId() != null && itemById.containsKey(s.workoutItemId()))
                    ? "ITEM:" + s.workoutItemId()
                    : items.stream()
                            .filter(i -> i.exerciseId().equals(s.exerciseId()))
                            .map(i -> "ITEM:" + i.id())
                            .findFirst()
                            .orElse("EX:" + s.exerciseId());
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(s);
        }

        Set<UUID> extraExerciseIds = setLogs.stream()
                .map(WorkoutSetLogView::exerciseId)
                .collect(Collectors.toSet());
        Map<UUID, Exercise> exercisesById = extraExerciseIds.isEmpty()
                ? Map.of()
                : exerciseRepository.findAllById(extraExerciseIds).stream()
                        .collect(Collectors.toMap(Exercise::getId, Function.identity()));

        List<WorkoutItemLogSummaryView> summaries = new ArrayList<>(grouped.size());
        for (Map.Entry<String, List<WorkoutSetLogView>> entry : grouped.entrySet()) {
            String key = entry.getKey();
            List<WorkoutSetLogView> logs = entry.getValue();

            UUID workoutItemId = null;
            UUID exerciseId;
            String namePt;
            String nameEn;
            String nameEs;

            if (key.startsWith("ITEM:")) {
                workoutItemId = UUID.fromString(key.substring(5));
                WorkoutItemView item = itemById.get(workoutItemId);
                exerciseId = item.exerciseId();
                namePt = item.exercise() != null ? item.exercise().namePt() : null;
                nameEn = item.exercise() != null ? item.exercise().nameEn() : null;
                nameEs = item.exercise() != null ? item.exercise().nameEs() : null;
            } else {
                exerciseId = UUID.fromString(key.substring(3));
                Exercise ex = exercisesById.get(exerciseId);
                namePt = ex != null ? ex.getNamePt() : null;
                nameEn = ex != null ? ex.getNameEn() : null;
                nameEs = ex != null ? ex.getNameEs() : null;
            }

            BigDecimal maxWeight = null;
            int totalReps = 0;
            BigDecimal totalVolume = BigDecimal.ZERO;
            for (WorkoutSetLogView s : logs) {
                if (s.weightUsed() != null && (maxWeight == null || s.weightUsed().compareTo(maxWeight) > 0)) {
                    maxWeight = s.weightUsed();
                }
                int reps = s.repsCompleted() != null ? s.repsCompleted() : 0;
                totalReps += reps;
                if (s.weightUsed() != null && reps > 0) {
                    totalVolume = totalVolume.add(s.weightUsed().multiply(BigDecimal.valueOf(reps)));
                }
            }

            summaries.add(new WorkoutItemLogSummaryView(
                    workoutItemId,
                    exerciseId,
                    namePt,
                    nameEn,
                    nameEs,
                    logs.size(),
                    maxWeight,
                    totalReps,
                    totalVolume.setScale(2, RoundingMode.HALF_UP)
            ));
        }
        return summaries;
    }

    public record RecordSetLogCommand(
            UUID workoutItemId,
            UUID exerciseId,
            int setNumber,
            SetMode setMode,
            TrainingTechnique trainingTechnique,
            Integer repsCompleted,
            BigDecimal weightUsed,
            Integer workSecondsActual,
            Integer restSecondsActual,
            Integer intraRestSecondsActual,
            Integer clustersCompleted,
            Boolean completedToEnd,
            Integer rpe,
            String notes
    ) {
    }
}
