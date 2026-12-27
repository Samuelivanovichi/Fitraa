package com.fitraa.application.progress;

import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.domain.engine.LoadSafetyEvaluator;
import com.fitraa.domain.engine.LoadSafetyEvaluator.LoadRiskAssessment;
import com.fitraa.domain.engine.LoadSafetyEvaluator.LoadSafetyProfile;
import com.fitraa.domain.engine.ProgressionCoachEngine;
import com.fitraa.domain.engine.ProgressionCoachEngine.ExerciseCoachRecommendation;
import com.fitraa.domain.engine.ProgressionCoachEngine.SystemicCoachOverview;
import com.fitraa.domain.exception.ResourceNotFoundException;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.Exercise;
import com.fitraa.domain.model.SplitDay;
import com.fitraa.domain.model.TrainingLog;
import com.fitraa.domain.model.TrainingLogStatus;
import com.fitraa.domain.model.User;
import com.fitraa.domain.model.WorkoutItem;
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
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserProgressService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal THIRTY = new BigDecimal("30");

    private final TrainingLogRepository trainingLogRepository;
    private final WorkoutSetLogRepository workoutSetLogRepository;
    private final ExerciseRepository exerciseRepository;
    private final SplitDayRepository splitDayRepository;
    private final WorkoutSplitRepository workoutSplitRepository;
    private final WorkoutItemRepository workoutItemRepository;
    private final UserRepository userRepository;
    private final MediaStoragePort mediaStoragePort;

    public UserProgressService(
            TrainingLogRepository trainingLogRepository,
            WorkoutSetLogRepository workoutSetLogRepository,
            ExerciseRepository exerciseRepository,
            SplitDayRepository splitDayRepository,
            WorkoutSplitRepository workoutSplitRepository,
            WorkoutItemRepository workoutItemRepository,
            UserRepository userRepository,
            MediaStoragePort mediaStoragePort
    ) {
        this.trainingLogRepository = trainingLogRepository;
        this.workoutSetLogRepository = workoutSetLogRepository;
        this.exerciseRepository = exerciseRepository;
        this.splitDayRepository = splitDayRepository;
        this.workoutSplitRepository = workoutSplitRepository;
        this.workoutItemRepository = workoutItemRepository;
        this.userRepository = userRepository;
        this.mediaStoragePort = mediaStoragePort;
    }

    @Transactional(readOnly = true)
    public ProgressOverviewView getOverview(UUID authenticatedUserId) {
        LocalDate today = LocalDate.now();
        return getOverview(authenticatedUserId, today.getYear(), today.getMonthValue());
    }

    @Transactional(readOnly = true)
    public ProgressOverviewView getOverview(UUID authenticatedUserId, Integer requestedYear, Integer requestedMonth) {
        LocalDate today = LocalDate.now();
        int selectedYear = (requestedYear != null) ? requestedYear : today.getYear();
        int selectedMonth = (requestedMonth != null) ? requestedMonth : today.getMonthValue();

        List<TrainingLog> userLogs = trainingLogRepository.findAllByUserIdOrderByScheduledDateAsc(authenticatedUserId);
        List<WorkoutSetLog> allSets = workoutSetLogRepository.findAllByUserIdOrdered(authenticatedUserId);
        return buildOverviewFromPreloaded(userLogs, allSets, null, null, today, selectedYear, selectedMonth);
    }

    public ProgressOverviewView buildOverviewFromPreloaded(
            List<TrainingLog> userLogs,
            List<WorkoutSetLog> allSets,
            Map<UUID, SplitDay> preloadedSplitDaysById,
            Map<UUID, Exercise> preloadedExercisesById,
            LocalDate today,
            int selectedYear,
            int selectedMonth
    ) {
        Map<UUID, LocalDate> dateByTrainingLogId = new HashMap<>(userLogs.size());
        Map<LocalDate, TrainingLog> logByDate = new HashMap<>(userLogs.size());
        Set<UUID> splitDayIdsForSelectedMonth = new java.util.HashSet<>();

        List<LocalDate> completedDates = new ArrayList<>();
        int[] monthlyCompleted = new int[12];
        int[] monthlyPlanned = new int[12];
        int[] monthlySkipped = new int[12];
        int[] monthlyRest = new int[12];
        int workoutsThisMonth = 0;
        int workoutsThisYear = 0;

        for (TrainingLog log : userLogs) {
            LocalDate d = log.getScheduledDate();
            dateByTrainingLogId.put(log.getId(), d);
            logByDate.put(d, log);

            if (log.getStatus() == TrainingLogStatus.COMPLETED) {
                completedDates.add(d);
            }
            if (d.getYear() == selectedYear) {
                int mIdx = d.getMonthValue() - 1;
                switch (log.getStatus()) {
                    case COMPLETED -> {
                        monthlyCompleted[mIdx]++;
                        workoutsThisYear++;
                        if (d.getMonthValue() == selectedMonth) {
                            workoutsThisMonth++;
                        }
                    }
                    case PLANNED -> monthlyPlanned[mIdx]++;
                    case SKIPPED -> monthlySkipped[mIdx]++;
                    case REST -> monthlyRest[mIdx]++;
                }
                if (d.getMonthValue() == selectedMonth && log.getSplitDayId() != null) {
                    splitDayIdsForSelectedMonth.add(log.getSplitDayId());
                }
            }
        }

        List<LocalDate> distinctCompletedDates = completedDates.stream().distinct().sorted().toList();
        StreakResult streaks = calculateStreaks(userLogs, today);

        List<MonthlyWorkoutCountView> monthlyWorkouts = new ArrayList<>(12);
        List<MonthlyConsistencyView> monthlyConsistency = new ArrayList<>(12);
        for (int m = 1; m <= 12; m++) {
            int idx = m - 1;
            int completed = monthlyCompleted[idx];
            int planned = monthlyPlanned[idx];
            int skipped = monthlySkipped[idx];
            int rest = monthlyRest[idx];
            int trainingTotal = completed + planned + skipped;
            BigDecimal adherence = calculatePercentage(completed, trainingTotal);

            monthlyWorkouts.add(new MonthlyWorkoutCountView(m, completed));
            monthlyConsistency.add(new MonthlyConsistencyView(m, planned, completed, skipped, rest, adherence));
        }

        int totalSetsCompleted = allSets.size();
        int totalRepsCompleted = 0;
        int completedToEndCount = 0;
        BigDecimal totalVolumeLifted = BigDecimal.ZERO;

        Map<UUID, Integer> setsCountByLogId = new HashMap<>();
        Map<UUID, Set<UUID>> distinctExercisesByLogId = new HashMap<>();
        Map<UUID, List<WorkoutSetLog>> setsByExerciseId = new LinkedHashMap<>();
        for (WorkoutSetLog setLog : allSets) {
            int reps = setLog.getRepsCompleted() != null ? setLog.getRepsCompleted() : 0;
            totalRepsCompleted += reps;
            if (setLog.isCompletedToEnd()) {
                completedToEndCount++;
            }
            totalVolumeLifted = totalVolumeLifted.add(calculateVolume(setLog.getWeightUsed(), setLog.getRepsCompleted()));
            setsCountByLogId.merge(setLog.getTrainingLogId(), 1, Integer::sum);
            distinctExercisesByLogId
                    .computeIfAbsent(setLog.getTrainingLogId(), k -> new java.util.HashSet<>())
                    .add(setLog.getExerciseId());
            setsByExerciseId.computeIfAbsent(setLog.getExerciseId(), k -> new ArrayList<>()).add(setLog);
        }

        Map<UUID, SplitDay> splitDayById;
        if (preloadedSplitDaysById != null) {
            splitDayById = preloadedSplitDaysById;
        } else {
            splitDayById = splitDayIdsForSelectedMonth.isEmpty()
                    ? Map.of()
                    : splitDayRepository.findAllById(splitDayIdsForSelectedMonth).stream()
                            .collect(Collectors.toMap(SplitDay::getId, Function.identity()));
        }

        YearMonth ym = YearMonth.of(selectedYear, selectedMonth);
        List<DailyConsistencyView> dailyConsistency = new ArrayList<>(ym.lengthOfMonth());
        for (int dayOfMonth = 1; dayOfMonth <= ym.lengthOfMonth(); dayOfMonth++) {
            LocalDate date = ym.atDay(dayOfMonth);
            TrainingLog log = logByDate.get(date);
            if (log == null) {
                dailyConsistency.add(new DailyConsistencyView(
                        date,
                        dayOfMonth,
                        date.getDayOfWeek().getValue(),
                        "NONE",
                        null,
                        0,
                        0,
                        false,
                        null
                ));
            } else {
                SplitDay splitDay = log.getSplitDayId() != null ? splitDayById.get(log.getSplitDayId()) : null;
                String label = (log.getCustomTitle() != null && !log.getCustomTitle().isBlank())
                        ? log.getCustomTitle()
                        : (splitDay != null ? splitDay.getName()
                                : (log.getStatus() == TrainingLogStatus.REST ? "Descanso" : null));
                int setsCount = setsCountByLogId.getOrDefault(log.getId(), 0);
                int distinctExercises = distinctExercisesByLogId.getOrDefault(log.getId(), Set.of()).size();
                Integer durationMin = resolveDurationMinutes(log);

                boolean isTrainingDay;
                int exercisesExecuted;
                if (log.getStatus() == TrainingLogStatus.COMPLETED) {
                    isTrainingDay = true;
                    exercisesExecuted = distinctExercises;
                } else if (log.getStatus() == TrainingLogStatus.SKIPPED) {
                    isTrainingDay = true;
                    exercisesExecuted = 0;
                } else if (log.getStatus() == TrainingLogStatus.PLANNED) {
                    // Count scheduled/custom training days up to today (plus any day that already has logged sets)
                    isTrainingDay = !date.isAfter(today) || distinctExercises > 0;
                    exercisesExecuted = distinctExercises;
                } else {
                    isTrainingDay = false;
                    exercisesExecuted = 0;
                }

                dailyConsistency.add(new DailyConsistencyView(
                        date,
                        dayOfMonth,
                        date.getDayOfWeek().getValue(),
                        log.getStatus().name(),
                        label,
                        setsCount,
                        exercisesExecuted,
                        isTrainingDay,
                        durationMin
                ));
            }
        }

        BigDecimal overallCompletionRate = calculatePercentage(completedToEndCount, totalSetsCompleted);

        Set<UUID> exerciseIds = setsByExerciseId.keySet();
        Map<UUID, Exercise> exercisesById;
        if (exerciseIds.isEmpty()) {
            exercisesById = Map.of();
        } else if (preloadedExercisesById != null && preloadedExercisesById.keySet().containsAll(exerciseIds)) {
            exercisesById = preloadedExercisesById;
        } else {
            exercisesById = exerciseRepository.findAllById(exerciseIds).stream()
                    .collect(Collectors.toMap(Exercise::getId, Function.identity()));
        }

        List<TrackedExerciseSummaryView> trackedExercises = new ArrayList<>(setsByExerciseId.size());
        for (Map.Entry<UUID, List<WorkoutSetLog>> entry : setsByExerciseId.entrySet()) {
            Exercise exercise = exercisesById.get(entry.getKey());
            if (exercise == null) {
                continue;
            }
            trackedExercises.add(buildExerciseSummary(exercise, entry.getValue(), dateByTrainingLogId));
        }

        trackedExercises.sort(Comparator.comparing(
                TrackedExerciseSummaryView::lastPerformedAt,
                Comparator.nullsLast(Comparator.reverseOrder())
        ));

        List<TrackedExerciseSummaryView> topProgressed = trackedExercises.stream()
                .sorted(Comparator
                        .comparing(
                                (TrackedExerciseSummaryView e) -> e.weightProgressionPct() != null
                                        ? e.weightProgressionPct()
                                        : BigDecimal.valueOf(-999999),
                                Comparator.reverseOrder()
                        )
                        .thenComparing(
                                e -> e.bestEstimated1Rm() != null ? e.bestEstimated1Rm() : BigDecimal.ZERO,
                                Comparator.reverseOrder()
                        )
                        .thenComparing(TrackedExerciseSummaryView::totalSets, Comparator.reverseOrder()))
                .limit(5)
                .toList();

        return new ProgressOverviewView(
                distinctCompletedDates.size(),
                totalSetsCompleted,
                totalRepsCompleted,
                totalVolumeLifted.setScale(2, RoundingMode.HALF_UP),
                overallCompletionRate,
                streaks.currentStreakDays(),
                streaks.longestStreakDays(),
                workoutsThisMonth,
                workoutsThisYear,
                selectedYear,
                selectedMonth,
                monthlyWorkouts,
                monthlyConsistency,
                dailyConsistency,
                topProgressed,
                trackedExercises
        );
    }

    @Transactional(readOnly = true)
    public ExerciseProgressDetailView getExerciseProgress(UUID authenticatedUserId, UUID exerciseId) {
        Exercise exercise = exerciseRepository.findById(exerciseId)
                .orElseThrow(() -> new ResourceNotFoundException("Exercício não encontrado."));
        User user = userRepository.findById(authenticatedUserId).orElse(null);

        List<TrainingLog> userLogs = trainingLogRepository.findAllByUserIdOrderByScheduledDateAsc(authenticatedUserId);
        Map<UUID, LocalDate> dateByTrainingLogId = new HashMap<>(userLogs.size());
        for (TrainingLog log : userLogs) {
            dateByTrainingLogId.put(log.getId(), log.getScheduledDate());
        }

        List<WorkoutSetLog> sets = workoutSetLogRepository.findAllByUserIdAndExerciseIdOrdered(
                authenticatedUserId,
                exerciseId
        );

        String mediaUrl = mediaStoragePort.resolveUrl(exercise.getMediaObjectKey());
        Map<UUID, WorkoutItem> activeItemsByExercise = loadActiveSplitItemsByExercise(authenticatedUserId);
        WorkoutItem activeItem = activeItemsByExercise.get(exerciseId);
        String prescribedReps = activeItem != null ? activeItem.getRepsTarget() : null;
        BigDecimal prescribedWeight = activeItem != null ? activeItem.getTargetWeight() : null;
        AppLanguage lang = user != null ? user.getAppLanguage() : AppLanguage.PT_BR;
        ExerciseCoachRecommendation coachRec = ProgressionCoachEngine.analyzeExercise(
                user,
                exercise,
                sets,
                dateByTrainingLogId,
                prescribedReps,
                prescribedWeight,
                LocalDate.now(),
                lang
        );

        if (sets.isEmpty()) {
            LoadSafetyProfile loadSafety = LoadSafetyEvaluator.evaluateProfile(user, exercise, null, null, 0);
            return new ExerciseProgressDetailView(
                    exercise.getId(),
                    exercise.getNamePt(),
                    exercise.getBodyPart(),
                    exercise.getTargetMuscle(),
                    exercise.getEquipment(),
                    mediaUrl,
                    0,
                    0,
                    null,
                    null,
                    null,
                    null,
                    true,
                    BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP),
                    loadSafety,
                    coachRec,
                    List.of(),
                    List.of()
            );
        }

        List<ExerciseSetHistoryEntryView> history = new ArrayList<>(sets.size());
        TreeMap<LocalDate, List<WorkoutSetLog>> setsByDate = new TreeMap<>();

        BigDecimal prWeight = null;
        BigDecimal bestE1Rm = null;
        int completedToEndCount = 0;

        for (WorkoutSetLog s : sets) {
            LocalDate date = dateByTrainingLogId.getOrDefault(
                    s.getTrainingLogId(),
                    s.getCompletedAt().atZone(java.time.ZoneOffset.UTC).toLocalDate()
            );
            setsByDate.computeIfAbsent(date, k -> new ArrayList<>()).add(s);

            BigDecimal e1rm = calculateEstimated1Rm(s.getWeightUsed(), s.getRepsCompleted());
            BigDecimal volume = calculateVolume(s.getWeightUsed(), s.getRepsCompleted());

            if (s.getWeightUsed() != null && (prWeight == null || s.getWeightUsed().compareTo(prWeight) > 0)) {
                prWeight = s.getWeightUsed();
            }
            if (e1rm != null && (bestE1Rm == null || e1rm.compareTo(bestE1Rm) > 0)) {
                bestE1Rm = e1rm;
            }
            if (s.isCompletedToEnd()) {
                completedToEndCount++;
            }

            history.add(new ExerciseSetHistoryEntryView(
                    s.getId(),
                    s.getTrainingLogId(),
                    date,
                    s.getSetNumber(),
                    s.getSetMode(),
                    s.getTrainingTechnique(),
                    s.getWeightUsed(),
                    s.getRepsCompleted(),
                    s.isCompletedToEnd(),
                    s.getRpe(),
                    e1rm,
                    volume.setScale(2, RoundingMode.HALF_UP),
                    s.getWorkSecondsActual(),
                    s.getRestSecondsActual(),
                    s.getCompletedAt(),
                    s.getNotes()
            ));
        }

        List<ExerciseSessionTrendPointView> sessionTrend = new ArrayList<>(setsByDate.size());
        BigDecimal firstPositiveSessionMaxWeight = null;
        BigDecimal lastPositiveSessionMaxWeight = null;

        for (Map.Entry<LocalDate, List<WorkoutSetLog>> entry : setsByDate.entrySet()) {
            BigDecimal sessionMaxWeight = null;
            BigDecimal sessionBestE1Rm = null;
            BigDecimal sessionVolume = BigDecimal.ZERO;
            int sessionReps = 0;
            boolean allToEnd = true;

            for (WorkoutSetLog s : entry.getValue()) {
                if (s.getWeightUsed() != null
                        && (sessionMaxWeight == null || s.getWeightUsed().compareTo(sessionMaxWeight) > 0)) {
                    sessionMaxWeight = s.getWeightUsed();
                }
                BigDecimal e1rm = calculateEstimated1Rm(s.getWeightUsed(), s.getRepsCompleted());
                if (e1rm != null && (sessionBestE1Rm == null || e1rm.compareTo(sessionBestE1Rm) > 0)) {
                    sessionBestE1Rm = e1rm;
                }
                sessionVolume = sessionVolume.add(calculateVolume(s.getWeightUsed(), s.getRepsCompleted()));
                sessionReps += s.getRepsCompleted() != null ? s.getRepsCompleted() : 0;
                if (!s.isCompletedToEnd()) {
                    allToEnd = false;
                }
            }

            if (sessionMaxWeight != null && sessionMaxWeight.compareTo(BigDecimal.ZERO) > 0) {
                if (firstPositiveSessionMaxWeight == null) {
                    firstPositiveSessionMaxWeight = sessionMaxWeight;
                }
                lastPositiveSessionMaxWeight = sessionMaxWeight;
            }

            sessionTrend.add(new ExerciseSessionTrendPointView(
                    entry.getKey(),
                    sessionMaxWeight,
                    sessionBestE1Rm,
                    sessionVolume.setScale(2, RoundingMode.HALF_UP),
                    sessionReps,
                    allToEnd
            ));
        }

        WorkoutSetLog lastSet = sets.get(sets.size() - 1);
        BigDecimal weightDelta = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal weightPct = BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        if (firstPositiveSessionMaxWeight != null && lastPositiveSessionMaxWeight != null) {
            weightDelta = lastPositiveSessionMaxWeight.subtract(firstPositiveSessionMaxWeight).setScale(2, RoundingMode.HALF_UP);
            weightPct = weightDelta.multiply(HUNDRED)
                    .divide(firstPositiveSessionMaxWeight, 1, RoundingMode.HALF_UP);
        }

        LoadSafetyProfile loadSafety = LoadSafetyEvaluator.evaluateProfile(
                user,
                exercise,
                lastSet.getWeightUsed(),
                prWeight,
                setsByDate.size()
        );

        return new ExerciseProgressDetailView(
                exercise.getId(),
                exercise.getNamePt(),
                exercise.getBodyPart(),
                exercise.getTargetMuscle(),
                exercise.getEquipment(),
                mediaUrl,
                setsByDate.size(),
                sets.size(),
                prWeight,
                bestE1Rm,
                lastSet.getWeightUsed(),
                lastSet.getRepsCompleted(),
                lastSet.isCompletedToEnd(),
                calculatePercentage(completedToEndCount, sets.size()),
                weightDelta,
                weightPct,
                loadSafety,
                coachRec,
                history,
                sessionTrend
        );
    }

    @Transactional(readOnly = true)
    public SystemicCoachOverview getCoachOverview(UUID authenticatedUserId, AppLanguage requestedLanguage) {
        User user = userRepository.findById(authenticatedUserId).orElse(null);
        AppLanguage lang = requestedLanguage != null
                ? requestedLanguage
                : (user != null ? user.getAppLanguage() : AppLanguage.PT_BR);
        LocalDate today = LocalDate.now();

        List<TrainingLog> allLogs = trainingLogRepository.findAllByUserIdOrderByScheduledDateAsc(authenticatedUserId);
        Map<UUID, LocalDate> dateByLogId = new HashMap<>(allLogs.size());
        for (TrainingLog log : allLogs) {
            dateByLogId.put(log.getId(), log.getScheduledDate());
        }

        List<WorkoutSetLog> allSets = workoutSetLogRepository.findAllByUserIdOrdered(authenticatedUserId);
        Map<UUID, List<WorkoutSetLog>> setsByExercise = new LinkedHashMap<>();
        for (WorkoutSetLog s : allSets) {
            setsByExercise.computeIfAbsent(s.getExerciseId(), k -> new ArrayList<>()).add(s);
        }

        Map<UUID, WorkoutItem> activeItemsByExercise = loadActiveSplitItemsByExercise(authenticatedUserId);
        Set<UUID> targetExerciseIds = new java.util.LinkedHashSet<>();
        targetExerciseIds.addAll(activeItemsByExercise.keySet());
        targetExerciseIds.addAll(setsByExercise.keySet());

        Map<UUID, Exercise> exercisesById = targetExerciseIds.isEmpty()
                ? Map.of()
                : exerciseRepository.findAllById(targetExerciseIds).stream()
                        .collect(Collectors.toMap(Exercise::getId, Function.identity()));

        List<ExerciseCoachRecommendation> recommendations = new ArrayList<>();
        for (UUID exId : targetExerciseIds) {
            Exercise ex = exercisesById.get(exId);
            if (ex == null) {
                continue;
            }
            List<WorkoutSetLog> history = setsByExercise.getOrDefault(exId, List.of());
            WorkoutItem activeItem = activeItemsByExercise.get(exId);
            // Skip exercises with zero history unless they are in the active routine
            if (history.isEmpty() && activeItem == null) {
                continue;
            }
            recommendations.add(ProgressionCoachEngine.analyzeExercise(
                    user,
                    ex,
                    history,
                    dateByLogId,
                    activeItem != null ? activeItem.getRepsTarget() : null,
                    activeItem != null ? activeItem.getTargetWeight() : null,
                    today,
                    lang
            ));
        }

        return ProgressionCoachEngine.analyzeSystemicReadiness(allLogs, allSets, recommendations, today, lang);
    }

    @Transactional(readOnly = true)
    public Map<UUID, BigDecimal> computeCalibratedWeightsByExercise(UUID authenticatedUserId) {
        SystemicCoachOverview overview = getCoachOverview(authenticatedUserId, null);
        Map<UUID, BigDecimal> calibrated = new HashMap<>();
        for (ExerciseCoachRecommendation rec : overview.recommendations()) {
            if (rec.sessionsAnalyzed() > 0 && rec.recommendedWeight() != null
                    && rec.recommendedWeight().compareTo(BigDecimal.ZERO) > 0) {
                calibrated.put(rec.exerciseId(), rec.recommendedWeight());
            }
        }
        return calibrated;
    }

    private Map<UUID, WorkoutItem> loadActiveSplitItemsByExercise(UUID authenticatedUserId) {
        WorkoutSplit activeSplit = workoutSplitRepository.findActiveByUserId(authenticatedUserId).orElse(null);
        if (activeSplit == null) {
            return Map.of();
        }
        List<SplitDay> days = splitDayRepository.findByWorkoutSplitIdOrderByDayOfWeekAsc(activeSplit.getId());
        List<UUID> dayIds = days.stream().filter(d -> !d.isRestDay()).map(SplitDay::getId).toList();
        if (dayIds.isEmpty()) {
            return Map.of();
        }
        List<WorkoutItem> items = workoutItemRepository.findBySplitDayIdInOrderByOrderIndexAsc(dayIds);
        Map<UUID, WorkoutItem> byExercise = new LinkedHashMap<>();
        for (WorkoutItem item : items) {
            byExercise.putIfAbsent(item.getExerciseId(), item);
        }
        return byExercise;
    }

    @Transactional(readOnly = true)
    public LoadRiskAssessment evaluateExerciseLoad(
            UUID authenticatedUserId,
            UUID exerciseId,
            BigDecimal candidateWeight
    ) {
        ExerciseProgressDetailView detail = getExerciseProgress(authenticatedUserId, exerciseId);
        double weight = candidateWeight != null ? candidateWeight.doubleValue() : 0.0;
        return LoadSafetyEvaluator.evaluateCandidateWeight(detail.loadSafety(), weight);
    }

    private TrackedExerciseSummaryView buildExerciseSummary(
            Exercise exercise,
            List<WorkoutSetLog> sets,
            Map<UUID, LocalDate> dateByTrainingLogId
    ) {
        TreeMap<LocalDate, BigDecimal> maxWeightByDate = new TreeMap<>();
        BigDecimal bestWeight = null;
        BigDecimal bestE1Rm = null;
        int completedToEndCount = 0;

        for (WorkoutSetLog s : sets) {
            LocalDate date = dateByTrainingLogId.getOrDefault(
                    s.getTrainingLogId(),
                    s.getCompletedAt().atZone(java.time.ZoneOffset.UTC).toLocalDate()
            );
            BigDecimal currentMax = maxWeightByDate.get(date);
            if (s.getWeightUsed() != null) {
                if (currentMax == null || s.getWeightUsed().compareTo(currentMax) > 0) {
                    maxWeightByDate.put(date, s.getWeightUsed());
                }
                if (bestWeight == null || s.getWeightUsed().compareTo(bestWeight) > 0) {
                    bestWeight = s.getWeightUsed();
                }
            } else {
                maxWeightByDate.putIfAbsent(date, null);
            }

            BigDecimal e1rm = calculateEstimated1Rm(s.getWeightUsed(), s.getRepsCompleted());
            if (e1rm != null && (bestE1Rm == null || e1rm.compareTo(bestE1Rm) > 0)) {
                bestE1Rm = e1rm;
            }
            if (s.isCompletedToEnd()) {
                completedToEndCount++;
            }
        }

        BigDecimal firstPositive = null;
        BigDecimal lastPositive = null;
        for (BigDecimal w : maxWeightByDate.values()) {
            if (w != null && w.compareTo(BigDecimal.ZERO) > 0) {
                if (firstPositive == null) {
                    firstPositive = w;
                }
                lastPositive = w;
            }
        }

        BigDecimal progressionPct = BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        if (firstPositive != null && lastPositive != null) {
            progressionPct = lastPositive.subtract(firstPositive)
                    .multiply(HUNDRED)
                    .divide(firstPositive, 1, RoundingMode.HALF_UP);
        }

        WorkoutSetLog last = sets.get(sets.size() - 1);
        Instant lastPerformedAt = last.getCompletedAt();

        return new TrackedExerciseSummaryView(
                exercise.getId(),
                exercise.getNamePt(),
                exercise.getBodyPart(),
                exercise.getTargetMuscle(),
                exercise.getEquipment(),
                mediaStoragePort.resolveUrl(exercise.getMediaObjectKey()),
                maxWeightByDate.size(),
                sets.size(),
                last.getWeightUsed(),
                bestWeight,
                bestE1Rm,
                last.getRepsCompleted(),
                last.isCompletedToEnd(),
                calculatePercentage(completedToEndCount, sets.size()),
                progressionPct,
                lastPerformedAt
        );
    }

    public static BigDecimal calculateEstimated1Rm(BigDecimal weightUsed, Integer repsCompleted) {
        if (weightUsed == null || weightUsed.compareTo(BigDecimal.ZERO) <= 0
                || repsCompleted == null || repsCompleted <= 0) {
            return null;
        }
        if (repsCompleted == 1) {
            return weightUsed.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal factor = BigDecimal.ONE.add(
                BigDecimal.valueOf(repsCompleted).divide(THIRTY, 6, RoundingMode.HALF_UP)
        );
        return weightUsed.multiply(factor).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal calculateVolume(BigDecimal weightUsed, Integer repsCompleted) {
        if (weightUsed == null || repsCompleted == null || repsCompleted <= 0) {
            return BigDecimal.ZERO;
        }
        return weightUsed.multiply(BigDecimal.valueOf(repsCompleted));
    }

    private static BigDecimal calculatePercentage(int numerator, int denominator) {
        if (denominator <= 0) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(numerator)
                .multiply(HUNDRED)
                .divide(BigDecimal.valueOf(denominator), 1, RoundingMode.HALF_UP);
    }

    public static Integer resolveDurationMinutes(TrainingLog log) {
        if (log == null) {
            return null;
        }
        if (log.getDurationSeconds() != null && log.getDurationSeconds() > 0) {
            return Math.max(1, (int) Math.round(log.getDurationSeconds() / 60.0));
        }
        if (log.getStartedAt() != null && log.getCompletedAt() != null
                && !log.getCompletedAt().isBefore(log.getStartedAt())) {
            long secs = java.time.Duration.between(log.getStartedAt(), log.getCompletedAt()).getSeconds();
            if (secs > 0) {
                return Math.max(1, (int) Math.round(secs / 60.0));
            }
        }
        return null;
    }

    /**
     * Computes consecutive training-day streaks respecting the user's calendar:
     *  - Scheduled REST days (including holidays) NEVER break the streak and do not count as missed.
     *  - Both scheduled workouts AND custom extra-day workouts (COMPLETED) increment the streak (+1 flame).
     *  - Missing 1 scheduled training day (SKIPPED or past uncompleted PLANNED) preserves the streak (Duolingo-style shield).
     *  - Missing 2 consecutive scheduled training days (ignoring REST days in between) resets the streak to 0.
     */
    public static StreakResult calculateStreaks(List<TrainingLog> userLogs, LocalDate today) {
        if (userLogs == null || userLogs.isEmpty()) {
            return new StreakResult(0, 0, false);
        }

        Map<LocalDate, TrainingLogStatus> statusByDate = new HashMap<>(userLogs.size());
        LocalDate minCompleted = null;
        LocalDate maxRelevant = today;

        for (TrainingLog log : userLogs) {
            LocalDate d = log.getScheduledDate();
            statusByDate.put(d, log.getStatus());
            if (log.getStatus() == TrainingLogStatus.COMPLETED) {
                if (minCompleted == null || d.isBefore(minCompleted)) {
                    minCompleted = d;
                }
                if (d.isAfter(maxRelevant)) {
                    maxRelevant = d;
                }
            }
        }

        if (minCompleted == null) {
            return new StreakResult(0, 0, false);
        }

        int longest = 0;
        int currentRun = 0;
        int consecutiveMissedTrainingDays = 0;

        for (LocalDate cursor = minCompleted; !cursor.isAfter(maxRelevant); cursor = cursor.plusDays(1)) {
            TrainingLogStatus status = statusByDate.get(cursor);
            if (status == TrainingLogStatus.COMPLETED) {
                currentRun++;
                consecutiveMissedTrainingDays = 0;
                if (currentRun > longest) {
                    longest = currentRun;
                }
            } else if (status == TrainingLogStatus.REST) {
                // Rest day or holiday: respects the user's calendar (neither adds nor resets!)
            } else if (status == TrainingLogStatus.SKIPPED) {
                consecutiveMissedTrainingDays++;
                if (consecutiveMissedTrainingDays >= 2) {
                    currentRun = 0;
                }
            } else if (status == TrainingLogStatus.PLANNED) {
                if (cursor.isBefore(today)) {
                    consecutiveMissedTrainingDays++;
                    if (consecutiveMissedTrainingDays >= 2) {
                        currentRun = 0;
                    }
                }
                // If cursor is today or future PLANNED, still in progress -> does not count as missed yet
            } else {
                // Unlogged day (null): only counts as missed if strictly in the past
                if (cursor.isBefore(today)) {
                    consecutiveMissedTrainingDays++;
                    if (consecutiveMissedTrainingDays >= 2) {
                        currentRun = 0;
                    }
                }
            }
        }

        boolean streakAtRisk = currentRun > 0 && consecutiveMissedTrainingDays == 1;
        return new StreakResult(currentRun, longest, streakAtRisk);
    }

    public record StreakResult(int currentStreakDays, int longestStreakDays, boolean streakAtRisk) {
        public StreakResult(int currentStreakDays, int longestStreakDays) {
            this(currentStreakDays, longestStreakDays, false);
        }
    }
}
