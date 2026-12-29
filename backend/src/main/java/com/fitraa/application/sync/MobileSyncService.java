package com.fitraa.application.sync;

import com.fitraa.application.calendar.AnnualCalendarService;
import com.fitraa.application.calendar.AnnualCalendarView;
import com.fitraa.application.calendar.CalendarDayView;
import com.fitraa.application.calendar.CalendarMonthView;
import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.application.progress.ProgressOverviewView;
import com.fitraa.application.progress.UserProgressService;
import com.fitraa.application.progress.UserProgressService.StreakResult;
import com.fitraa.application.routine.SplitDayView;
import com.fitraa.application.routine.WorkoutItemView;
import com.fitraa.application.routine.WorkoutSplitAssembler;
import com.fitraa.application.routine.WorkoutSplitDetailView;
import com.fitraa.application.routine.WorkoutSplitSummaryView;
import com.fitraa.application.workout.WorkoutSetLogView;
import com.fitraa.domain.calendar.BrazilianHolidayCalendar;
import com.fitraa.domain.calendar.BrazilianHolidayCalendar.BrazilianHoliday;
import com.fitraa.domain.calendar.WeeklyHolidayScheduler;
import com.fitraa.domain.calendar.WeeklyHolidayScheduler.ScheduledDayAssignment;
import com.fitraa.domain.engine.ProgressionCoachEngine;
import com.fitraa.domain.engine.ProgressionCoachEngine.ExerciseCoachRecommendation;
import com.fitraa.domain.engine.ProgressionCoachEngine.SystemicCoachOverview;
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
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Single-shot bootstrap sync for the mobile offline-first engine.
 *
 * Loads ALL user routines, full exercise items, annual calendar, coach recommendations,
 * and a normalized 4-month daily workout window (default: -62 days .. +62 days = 125 days)
 * using ~6 batched SQL queries total and zero N+1 roundtrips.
 */
@Service
public class MobileSyncService {

    private final UserRepository userRepository;
    private final WorkoutSplitRepository splitRepository;
    private final SplitDayRepository splitDayRepository;
    private final WorkoutItemRepository workoutItemRepository;
    private final TrainingLogRepository trainingLogRepository;
    private final WorkoutSetLogRepository workoutSetLogRepository;
    private final ExerciseRepository exerciseRepository;
    private final WorkoutSplitAssembler splitAssembler;
    private final MediaStoragePort mediaStoragePort;
    private final UserProgressService userProgressService;

    public MobileSyncService(
            UserRepository userRepository,
            WorkoutSplitRepository splitRepository,
            SplitDayRepository splitDayRepository,
            WorkoutItemRepository workoutItemRepository,
            TrainingLogRepository trainingLogRepository,
            WorkoutSetLogRepository workoutSetLogRepository,
            ExerciseRepository exerciseRepository,
            WorkoutSplitAssembler splitAssembler,
            MediaStoragePort mediaStoragePort,
            UserProgressService userProgressService
    ) {
        this.userRepository = userRepository;
        this.splitRepository = splitRepository;
        this.splitDayRepository = splitDayRepository;
        this.workoutItemRepository = workoutItemRepository;
        this.trainingLogRepository = trainingLogRepository;
        this.workoutSetLogRepository = workoutSetLogRepository;
        this.exerciseRepository = exerciseRepository;
        this.splitAssembler = splitAssembler;
        this.mediaStoragePort = mediaStoragePort;
        this.userProgressService = userProgressService;
    }

    public record CompactDailyLogSync(
            UUID logId,
            LocalDate date,
            int dayOfWeek,
            TrainingLogStatus status,
            UUID workoutSplitId,
            String splitName,
            UUID splitDayId,
            String splitDayName,
            boolean restDay,
            Instant startedAt,
            Instant completedAt,
            Integer durationSeconds,
            Integer durationMinutes,
            String notes,
            TrainingSessionMode sessionMode,
            boolean holiday,
            String holidayName,
            boolean rescheduled,
            String rescheduledNote,
            List<WorkoutItemView> customItems,
            List<WorkoutSetLogView> completedSets
    ) {
    }

    public record MobileBootstrapSyncView(
            Instant syncedAt,
            LocalDate today,
            LocalDate windowStart,
            LocalDate windowEnd,
            int currentStreakDays,
            boolean streakAtRisk,
            List<WorkoutSplitSummaryView> splits,
            List<WorkoutSplitDetailView> splitDetails,
            AnnualCalendarView calendar,
            List<CompactDailyLogSync> dailyLogs,
            SystemicCoachOverview coachSummary,
            List<ExerciseCoachRecommendation> coachRecommendations,
            ProgressOverviewView progressOverview
    ) {
    }

    @Transactional
    public MobileBootstrapSyncView buildBootstrapSync(
            UUID authenticatedUserId,
            LocalDate today,
            int calendarYear,
            int pastDays,
            int futureDays
    ) {
        int clampedPast = Math.max(14, Math.min(90, pastDays));
        int clampedFuture = Math.max(14, Math.min(90, futureDays));
        LocalDate windowStart = today.minusDays(clampedPast);
        LocalDate windowEnd = today.plusDays(clampedFuture);

        // 1. Batch-load user, splits, split days, workout items, training logs, and set logs (6 queries total!)
        User user = userRepository.findById(authenticatedUserId).orElse(null);
        List<WorkoutSplit> splits = splitRepository.findAllByUserId(authenticatedUserId);
        Map<UUID, WorkoutSplit> splitById = splits.stream()
                .collect(Collectors.toMap(WorkoutSplit::getId, Function.identity()));
        WorkoutSplit activeSplit = splits.stream().filter(WorkoutSplit::isActive).findFirst().orElse(null);

        List<UUID> splitIds = splits.stream().map(WorkoutSplit::getId).toList();
        List<SplitDay> allDays = splitIds.isEmpty()
                ? List.of()
                : splitDayRepository.findByWorkoutSplitIdInOrderByDayOfWeekAsc(splitIds);

        Map<UUID, SplitDay> dayById = allDays.stream()
                .collect(Collectors.toMap(SplitDay::getId, Function.identity()));
        Map<UUID, List<SplitDay>> daysBySplitId = allDays.stream()
                .collect(Collectors.groupingBy(SplitDay::getWorkoutSplitId));

        List<UUID> allDayIds = allDays.stream().map(SplitDay::getId).toList();
        List<WorkoutItem> allItems = allDayIds.isEmpty()
                ? List.of()
                : workoutItemRepository.findBySplitDayIdInOrderByOrderIndexAsc(allDayIds);

        Map<UUID, List<WorkoutItem>> itemsByDayId = new LinkedHashMap<>();
        for (WorkoutItem item : allItems) {
            itemsByDayId.computeIfAbsent(item.getSplitDayId(), k -> new ArrayList<>()).add(item);
        }

        List<TrainingLog> allUserLogs = new ArrayList<>(
                trainingLogRepository.findAllByUserIdOrderByScheduledDateAsc(authenticatedUserId)
        );
        Map<LocalDate, TrainingLog> logByDate = new HashMap<>(allUserLogs.size() * 2);
        for (TrainingLog tl : allUserLogs) {
            logByDate.put(tl.getScheduledDate(), tl);
        }

        // Ensure today has a real TrainingLog row if user has an active split (so recording sets works immediately!)
        if (activeSplit != null && !logByDate.containsKey(today)) {
            List<SplitDay> activeDays = daysBySplitId.getOrDefault(activeSplit.getId(), List.of());
            ScheduledDayAssignment todayAssignment = AnnualCalendarService.resolveDateWithHolidayAdaptation(
                    today,
                    activeSplit.getSplitType(),
                    activeDays
            );
            SplitDay resolvedDay = todayAssignment != null ? todayAssignment.splitDay() : null;
            TrainingLogStatus initialStatus = todayAssignment != null ? todayAssignment.status() : TrainingLogStatus.REST;
            TrainingLog candidate = TrainingLog.createScheduled(
                    authenticatedUserId,
                    activeSplit.getId(),
                    resolvedDay != null ? resolvedDay.getId() : null,
                    today,
                    initialStatus,
                    todayAssignment != null ? todayAssignment.holidayName() : null,
                    todayAssignment != null ? todayAssignment.rescheduledNote() : null,
                    Instant.now()
            );
            trainingLogRepository.insertIfAbsent(candidate);
            trainingLogRepository.findByUserIdAndScheduledDate(authenticatedUserId, today).ifPresent(persisted -> {
                logByDate.put(today, persisted);
                allUserLogs.add(persisted);
            });
        }

        List<WorkoutSetLog> allUserSets = workoutSetLogRepository.findAllByUserIdOrdered(authenticatedUserId);

        // Collect every referenced exercise ID (resolved 100% from RAM catalog!)
        Set<UUID> neededExerciseIds = new HashSet<>();
        for (WorkoutItem item : allItems) {
            neededExerciseIds.add(item.getExerciseId());
        }
        for (WorkoutSetLog setLog : allUserSets) {
            if (setLog.getExerciseId() != null) {
                neededExerciseIds.add(setLog.getExerciseId());
            }
        }
        for (TrainingLog tl : allUserLogs) {
            if (tl.getCustomItems() != null) {
                for (CustomWorkoutItemSpec spec : tl.getCustomItems()) {
                    if (spec.exerciseId() != null) {
                        neededExerciseIds.add(spec.exerciseId());
                    }
                }
            }
        }
        Map<UUID, Exercise> exercisesById = neededExerciseIds.isEmpty()
                ? Map.of()
                : exerciseRepository.findAllById(neededExerciseIds).stream()
                        .collect(Collectors.toMap(Exercise::getId, Function.identity()));

        // 2. Build Split Summaries & Full Details (0 DB queries!)
        List<WorkoutSplitSummaryView> splitSummaries = new ArrayList<>(splits.size());
        List<WorkoutSplitDetailView> splitDetails = new ArrayList<>(splits.size());
        for (WorkoutSplit sp : splits) {
            List<SplitDay> spDays = daysBySplitId.getOrDefault(sp.getId(), List.of());
            int restCount = (int) spDays.stream().filter(SplitDay::isRestDay).count();
            int trainingCount = spDays.size() - restCount;
            splitSummaries.add(new WorkoutSplitSummaryView(
                    sp.getId(),
                    sp.getName(),
                    sp.getDescription(),
                    sp.getSplitType(),
                    sp.getDaysPerWeek(),
                    sp.isActive(),
                    sp.isGeneratedByLocalAi(),
                    trainingCount,
                    restCount,
                    sp.getCreatedAt(),
                    sp.getUpdatedAt()
            ));

            List<SplitDayView> dayViews = spDays.stream()
                    .map(day -> {
                        List<WorkoutItemView> ivs = itemsByDayId.getOrDefault(day.getId(), List.of())
                                .stream()
                                .map(it -> splitAssembler.toItemView(it, exercisesById.get(it.getExerciseId())))
                                .toList();
                        return new SplitDayView(
                                day.getId(),
                                day.getDayOfWeek(),
                                day.getName(),
                                day.isRestDay(),
                                day.getNotes(),
                                ivs
                        );
                    })
                    .toList();

            splitDetails.add(new WorkoutSplitDetailView(
                    sp.getId(),
                    sp.getName(),
                    sp.getDescription(),
                    sp.getSplitType(),
                    sp.getDaysPerWeek(),
                    sp.isActive(),
                    sp.isGeneratedByLocalAi(),
                    sp.getAiRationale(),
                    sp.getCreatedAt(),
                    sp.getUpdatedAt(),
                    dayViews
            ));
        }

        // 3. Build Annual Calendar for calendarYear (0 DB queries!)
        AnnualCalendarView calendarView = buildAnnualCalendarInMemory(
                calendarYear,
                activeSplit,
                logByDate,
                dayById
        );

        // 4. Index sets by trainingLogId and by exerciseId
        Map<UUID, List<WorkoutSetLogView>> setsByLogId = new HashMap<>();
        Map<UUID, List<WorkoutSetLog>> setsByExerciseId = new HashMap<>();
        for (WorkoutSetLog s : allUserSets) {
            setsByLogId.computeIfAbsent(s.getTrainingLogId(), k -> new ArrayList<>())
                    .add(WorkoutSetLogView.from(s));
            setsByExerciseId.computeIfAbsent(s.getExerciseId(), k -> new ArrayList<>())
                    .add(s);
        }

        // 5. Build 4-month daily logs window (windowStart .. windowEnd, 125 days, 0 extra DB queries!)
        Map<Integer, BrazilianHoliday> holidayCacheYears = new HashMap<>();
        Map<LocalDate, BrazilianHoliday> combinedHolidays = new HashMap<>();
        for (int y = windowStart.getYear() - 1; y <= windowEnd.getYear() + 1; y++) {
            if (y >= 2020 && y <= 2100 && !holidayCacheYears.containsKey(y)) {
                holidayCacheYears.put(y, null);
                combinedHolidays.putAll(BrazilianHolidayCalendar.getHolidaysForYear(y));
            }
        }

        Map<Integer, SplitDay> activeSplitDayByDow = activeSplit != null
                ? daysBySplitId.getOrDefault(activeSplit.getId(), List.of())
                        .stream()
                        .collect(Collectors.toMap(SplitDay::getDayOfWeek, Function.identity(), (a, b) -> a))
                : Map.of();

        // Cache weekly holiday schedules so each ISO week in the 4-month window is computed once
        Map<LocalDate, Map<LocalDate, ScheduledDayAssignment>> weekScheduleCache = new HashMap<>();

        List<CompactDailyLogSync> dailyLogs = new ArrayList<>(clampedPast + clampedFuture + 1);
        for (LocalDate date = windowStart; !date.isAfter(windowEnd); date = date.plusDays(1)) {
            TrainingLog existing = logByDate.get(date);
            BrazilianHoliday holiday = combinedHolidays.get(date);
            boolean isHoliday = holiday != null;
            String holidayName = holiday != null ? holiday.namePt() : null;

            if (existing != null) {
                TrainingSessionMode sessionMode = existing.getSessionMode() != null
                        ? existing.getSessionMode()
                        : TrainingSessionMode.STANDARD;
                UUID splitId = existing.getWorkoutSplitId();
                UUID splitDayId = existing.getSplitDayId();
                TrainingLogStatus status = existing.getStatus();
                String logHoliday = holidayName != null ? holidayName : existing.getHolidayName();
                String rescheduledNote = existing.getRescheduledNote();

                // Project active split in-memory for uncompleted STANDARD days if split changed
                if (activeSplit != null
                        && sessionMode == TrainingSessionMode.STANDARD
                        && (status == TrainingLogStatus.PLANNED || status == TrainingLogStatus.REST)
                        && !Objects.equals(splitId, activeSplit.getId())) {
                    ScheduledDayAssignment projected = resolveProjectedAssignment(
                            date,
                            activeSplit,
                            activeSplitDayByDow,
                            combinedHolidays,
                            weekScheduleCache
                    );
                    splitId = activeSplit.getId();
                    splitDayId = (projected != null && projected.splitDay() != null) ? projected.splitDay().getId() : null;
                    status = projected != null ? projected.status() : TrainingLogStatus.REST;
                    if (projected != null && projected.holidayName() != null) {
                        logHoliday = projected.holidayName();
                    }
                    rescheduledNote = projected != null ? projected.rescheduledNote() : null;
                }

                WorkoutSplit sp = splitId != null ? splitById.get(splitId) : null;
                SplitDay sd = splitDayId != null ? dayById.get(splitDayId) : null;
                List<WorkoutItemView> customItems = (sessionMode != TrainingSessionMode.STANDARD
                        && existing.getCustomItems() != null
                        && !existing.getCustomItems().isEmpty())
                        ? toCustomItemViews(existing.getCustomItems(), exercisesById)
                        : List.of();
                List<WorkoutSetLogView> daySets = setsByLogId.getOrDefault(existing.getId(), List.of());

                boolean isCustomActive = sessionMode != TrainingSessionMode.STANDARD && !customItems.isEmpty();
                boolean restDay = !isCustomActive && (sd == null || sd.isRestDay() || status == TrainingLogStatus.REST);
                boolean finalHoliday = isHoliday || (logHoliday != null && !logHoliday.isBlank());
                String dayTitle = (existing.getCustomTitle() != null && !existing.getCustomTitle().isBlank())
                        ? existing.getCustomTitle()
                        : (sd != null ? sd.getName() : (finalHoliday ? "Feriado - " + logHoliday : "Descanso"));

                Integer durationMin = resolveDurationMinutes(existing, daySets, user);

                dailyLogs.add(new CompactDailyLogSync(
                        existing.getId(),
                        date,
                        date.getDayOfWeek().getValue(),
                        status,
                        splitId,
                        sp != null ? sp.getName() : null,
                        splitDayId,
                        dayTitle,
                        restDay,
                        existing.getStartedAt(),
                        existing.getCompletedAt(),
                        existing.getDurationSeconds(),
                        durationMin,
                        existing.getNotes(),
                        sessionMode,
                        finalHoliday,
                        logHoliday,
                        rescheduledNote != null && !rescheduledNote.isBlank(),
                        rescheduledNote,
                        customItems,
                        daySets
                ));
            } else if (activeSplit != null) {
                ScheduledDayAssignment projected = resolveProjectedAssignment(
                        date,
                        activeSplit,
                        activeSplitDayByDow,
                        combinedHolidays,
                        weekScheduleCache
                );
                SplitDay sd = projected != null ? projected.splitDay() : null;
                TrainingLogStatus status = projected != null ? projected.status() : TrainingLogStatus.REST;
                String logHoliday = (projected != null && projected.holidayName() != null)
                        ? projected.holidayName()
                        : holidayName;
                String rescheduledNote = projected != null ? projected.rescheduledNote() : null;
                boolean finalHoliday = isHoliday || (logHoliday != null && !logHoliday.isBlank());
                boolean restDay = sd == null || sd.isRestDay() || status == TrainingLogStatus.REST;
                String dayTitle = sd != null
                        ? sd.getName()
                        : (finalHoliday ? "Feriado - " + logHoliday : "Descanso");

                dailyLogs.add(new CompactDailyLogSync(
                        null,
                        date,
                        date.getDayOfWeek().getValue(),
                        status,
                        activeSplit.getId(),
                        activeSplit.getName(),
                        sd != null ? sd.getId() : null,
                        dayTitle,
                        restDay,
                        null,
                        null,
                        null,
                        user != null ? user.getSessionDurationMinutes() : null,
                        null,
                        TrainingSessionMode.STANDARD,
                        finalHoliday,
                        logHoliday,
                        rescheduledNote != null && !rescheduledNote.isBlank(),
                        rescheduledNote,
                        List.of(),
                        List.of()
                ));
            } else {
                dailyLogs.add(new CompactDailyLogSync(
                        null,
                        date,
                        date.getDayOfWeek().getValue(),
                        TrainingLogStatus.REST,
                        null,
                        null,
                        null,
                        isHoliday ? "Feriado - " + holidayName : "Sem rotina ativa",
                        true,
                        null,
                        null,
                        null,
                        null,
                        null,
                        TrainingSessionMode.STANDARD,
                        isHoliday,
                        holidayName,
                        false,
                        null,
                        List.of(),
                        List.of()
                ));
            }
        }

        // 6. Streaks & Coach Recommendations (computed once for all active exercises, 0 DB queries!)
        StreakResult streak = UserProgressService.calculateStreaks(allUserLogs, today);
        AppLanguage lang = user != null ? user.getAppLanguage() : AppLanguage.PT_BR;

        Map<UUID, LocalDate> dateByLogId = new HashMap<>(allUserLogs.size() * 2);
        for (TrainingLog tl : allUserLogs) {
            dateByLogId.put(tl.getId(), tl.getScheduledDate());
        }

        List<ExerciseCoachRecommendation> coachRecs = new ArrayList<>();
        Set<UUID> seenExIds = new HashSet<>();
        for (WorkoutItem item : allItems) {
            if (!seenExIds.add(item.getExerciseId())) {
                continue;
            }
            Exercise ex = exercisesById.get(item.getExerciseId());
            if (ex == null) {
                continue;
            }
            coachRecs.add(ProgressionCoachEngine.analyzeExercise(
                    user,
                    ex,
                    setsByExerciseId.getOrDefault(item.getExerciseId(), List.of()),
                    dateByLogId,
                    item.getRepsTarget(),
                    item.getTargetWeight(),
                    today,
                    lang
            ));
        }

        SystemicCoachOverview coachSummary = coachRecs.isEmpty()
                ? null
                : ProgressionCoachEngine.analyzeSystemicReadiness(
                        allUserLogs,
                        allUserSets,
                        coachRecs,
                        today,
                        lang
                );

        ProgressOverviewView progressOverview = userProgressService.buildOverviewFromPreloaded(
                allUserLogs,
                allUserSets,
                dayById,
                exercisesById,
                today,
                today.getYear(),
                today.getMonthValue()
        );

        return new MobileBootstrapSyncView(
                Instant.now(),
                today,
                windowStart,
                windowEnd,
                streak.currentStreakDays(),
                streak.streakAtRisk(),
                splitSummaries,
                splitDetails,
                calendarView,
                dailyLogs,
                coachSummary,
                coachRecs,
                progressOverview
        );
    }

    private ScheduledDayAssignment resolveProjectedAssignment(
            LocalDate date,
            WorkoutSplit activeSplit,
            Map<Integer, SplitDay> activeSplitDayByDow,
            Map<LocalDate, BrazilianHoliday> holidays,
            Map<LocalDate, Map<LocalDate, ScheduledDayAssignment>> weekScheduleCache
    ) {
        LocalDate monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        Map<LocalDate, ScheduledDayAssignment> weekPlan = weekScheduleCache.computeIfAbsent(
                monday,
                m -> WeeklyHolidayScheduler.scheduleWeek(m, activeSplit.getSplitType(), activeSplitDayByDow, holidays)
        );
        return weekPlan.get(date);
    }

    private AnnualCalendarView buildAnnualCalendarInMemory(
            int year,
            WorkoutSplit activeSplit,
            Map<LocalDate, TrainingLog> logsByDate,
            Map<UUID, SplitDay> splitDaysById
    ) {
        Map<LocalDate, BrazilianHoliday> holidaysForYear = BrazilianHolidayCalendar.getHolidaysForYear(year);
        int totalPlanned = 0;
        int totalCompleted = 0;
        int totalSkipped = 0;
        int totalRest = 0;

        List<CalendarMonthView> months = new ArrayList<>(12);
        for (int month = 1; month <= 12; month++) {
            YearMonth ym = YearMonth.of(year, month);
            int daysInMonth = ym.lengthOfMonth();
            int plannedCount = 0;
            int completedCount = 0;
            int skippedCount = 0;
            int restCount = 0;

            List<CalendarDayView> dayViews = new ArrayList<>(daysInMonth);
            for (int dayNum = 1; dayNum <= daysInMonth; dayNum++) {
                LocalDate date = LocalDate.of(year, month, dayNum);
                TrainingLog log = logsByDate.get(date);
                BrazilianHoliday holiday = holidaysForYear.get(date);
                boolean isHoliday = holiday != null;
                String holidayName = holiday != null
                        ? holiday.namePt()
                        : (log != null ? log.getHolidayName() : null);
                boolean gymClosed = holiday != null && holiday.gymTypicallyClosed();

                if (log != null) {
                    SplitDay splitDay = log.getSplitDayId() != null ? splitDaysById.get(log.getSplitDayId()) : null;
                    switch (log.getStatus()) {
                        case PLANNED -> plannedCount++;
                        case COMPLETED -> completedCount++;
                        case SKIPPED -> skippedCount++;
                        case REST -> restCount++;
                    }
                    String dayTitle = (log.getCustomTitle() != null && !log.getCustomTitle().isBlank())
                            ? log.getCustomTitle()
                            : (splitDay != null ? splitDay.getName() : null);
                    boolean rescheduled = log.getRescheduledNote() != null && !log.getRescheduledNote().isBlank();
                    dayViews.add(new CalendarDayView(
                            date,
                            date.getDayOfWeek().getValue(),
                            log.getId(),
                            log.getStatus(),
                            log.getWorkoutSplitId(),
                            log.getSplitDayId(),
                            dayTitle,
                            log.getCompletedAt(),
                            log.getDurationSeconds(),
                            isHoliday,
                            holidayName,
                            gymClosed,
                            rescheduled,
                            log.getRescheduledNote(),
                            log.getSessionMode() != null ? log.getSessionMode() : TrainingSessionMode.STANDARD
                    ));
                } else {
                    dayViews.add(new CalendarDayView(
                            date,
                            date.getDayOfWeek().getValue(),
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            isHoliday,
                            holidayName,
                            gymClosed,
                            false,
                            null,
                            TrainingSessionMode.STANDARD
                    ));
                }
            }

            totalPlanned += plannedCount;
            totalCompleted += completedCount;
            totalSkipped += skippedCount;
            totalRest += restCount;

            months.add(new CalendarMonthView(
                    month,
                    plannedCount,
                    completedCount,
                    skippedCount,
                    restCount,
                    dayViews
            ));
        }

        return new AnnualCalendarView(
                year,
                activeSplit != null ? activeSplit.getId() : null,
                activeSplit != null ? activeSplit.getName() : null,
                totalPlanned,
                totalCompleted,
                totalSkipped,
                totalRest,
                months
        );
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

    private static Integer resolveDurationMinutes(TrainingLog log, List<WorkoutSetLogView> setLogs, User user) {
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
        return (user != null && user.getSessionDurationMinutes() != null)
                ? user.getSessionDurationMinutes()
                : null;
    }
}
