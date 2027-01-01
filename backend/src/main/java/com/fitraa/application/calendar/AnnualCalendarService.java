package com.fitraa.application.calendar;

import com.fitraa.domain.calendar.BrazilianHolidayCalendar;
import com.fitraa.domain.calendar.BrazilianHolidayCalendar.BrazilianHoliday;
import com.fitraa.domain.calendar.WeeklyHolidayScheduler;
import com.fitraa.domain.calendar.WeeklyHolidayScheduler.ScheduledDayAssignment;
import com.fitraa.domain.exception.BusinessRuleException;
import com.fitraa.domain.exception.ResourceNotFoundException;
import com.fitraa.domain.model.SplitDay;
import com.fitraa.domain.model.SplitType;
import com.fitraa.domain.model.TrainingLog;
import com.fitraa.domain.model.TrainingLogStatus;
import com.fitraa.domain.model.TrainingSessionMode;
import com.fitraa.domain.model.WorkoutSplit;
import com.fitraa.domain.repository.SplitDayRepository;
import com.fitraa.domain.repository.TrainingLogRepository;
import com.fitraa.domain.repository.WorkoutSplitRepository;
import com.fitraa.domain.security.OwnershipGuard;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnnualCalendarService {

    private static final int MIN_YEAR = 2020;
    private static final int MAX_YEAR = 2100;

    private final WorkoutSplitRepository splitRepository;
    private final SplitDayRepository splitDayRepository;
    private final TrainingLogRepository trainingLogRepository;

    public AnnualCalendarService(
            WorkoutSplitRepository splitRepository,
            SplitDayRepository splitDayRepository,
            TrainingLogRepository trainingLogRepository
    ) {
        this.splitRepository = splitRepository;
        this.splitDayRepository = splitDayRepository;
        this.trainingLogRepository = trainingLogRepository;
    }

    @Transactional
    public AnnualCalendarView generateAnnualCalendar(UUID authenticatedUserId, int year, UUID splitId) {
        validateYear(year);

        WorkoutSplit targetSplit = resolveSplitForGeneration(authenticatedUserId, splitId);
        List<SplitDay> splitDays = splitDayRepository.findByWorkoutSplitIdOrderByDayOfWeekAsc(targetSplit.getId());
        syncAnnualCalendarOnly(authenticatedUserId, year, targetSplit, splitDays);
        return getAnnualCalendar(authenticatedUserId, year);
    }

    /**
     * Fast write-only annual calendar sync: executes the single UNNEST batch upsert without
     * redundant split/day reloads or discarding a 365-row read-back.
     */
    @Transactional
    public void syncAnnualCalendarOnly(
            UUID authenticatedUserId,
            int year,
            WorkoutSplit targetSplit,
            List<SplitDay> splitDays
    ) {
        validateYear(year);
        if (targetSplit == null) {
            return;
        }
        List<SplitDay> effectiveDays = splitDays != null
                ? splitDays
                : splitDayRepository.findByWorkoutSplitIdOrderByDayOfWeekAsc(targetSplit.getId());
        Map<Integer, SplitDay> splitDayByDow = effectiveDays.stream()
                .collect(Collectors.toMap(SplitDay::getDayOfWeek, Function.identity()));

        Map<LocalDate, BrazilianHoliday> holidayWindow = buildHolidayWindow(year);

        LocalDate startOfYear = LocalDate.of(year, 1, 1);
        LocalDate endOfYear = LocalDate.of(year, 12, 31);
        LocalDate firstMonday = startOfYear.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

        Instant now = Instant.now();
        List<TrainingLog> toUpsert = new ArrayList<>(366);

        for (LocalDate weekMonday = firstMonday; !weekMonday.isAfter(endOfYear); weekMonday = weekMonday.plusWeeks(1)) {
            Map<LocalDate, ScheduledDayAssignment> weekPlan = WeeklyHolidayScheduler.scheduleWeek(
                    weekMonday,
                    targetSplit.getSplitType(),
                    splitDayByDow,
                    holidayWindow
            );

            for (int offset = 0; offset < 7; offset++) {
                LocalDate date = weekMonday.plusDays(offset);
                if (date.getYear() != year) {
                    continue;
                }
                ScheduledDayAssignment assignment = weekPlan.get(date);
                SplitDay day = assignment != null ? assignment.splitDay() : splitDayByDow.get(date.getDayOfWeek().getValue());
                TrainingLogStatus projectedStatus = assignment != null
                        ? assignment.status()
                        : ((day == null || day.isRestDay()) ? TrainingLogStatus.REST : TrainingLogStatus.PLANNED);
                UUID splitDayId = day != null ? day.getId() : null;
                String holidayName = assignment != null ? assignment.holidayName() : null;
                String rescheduledNote = assignment != null ? assignment.rescheduledNote() : null;

                toUpsert.add(TrainingLog.createScheduled(
                        authenticatedUserId,
                        targetSplit.getId(),
                        splitDayId,
                        date,
                        projectedStatus,
                        holidayName,
                        rescheduledNote,
                        now
                ));
            }
        }

        trainingLogRepository.upsertScheduledBatch(toUpsert);
    }

    @Transactional(readOnly = true)
    public AnnualCalendarView getAnnualCalendar(UUID authenticatedUserId, int year) {
        validateYear(year);

        Optional<WorkoutSplit> activeSplitOpt = splitRepository.findActiveByUserId(authenticatedUserId);
        Map<LocalDate, BrazilianHoliday> holidaysForYear = BrazilianHolidayCalendar.getHolidaysForYear(year);

        LocalDate startOfYear = LocalDate.of(year, 1, 1);
        LocalDate endOfYear = LocalDate.of(year, 12, 31);
        List<TrainingLog> yearLogs = trainingLogRepository.findByUserIdAndDateRange(
                authenticatedUserId,
                startOfYear,
                endOfYear
        );

        Map<LocalDate, TrainingLog> logsByDate = new HashMap<>(yearLogs.size());
        for (TrainingLog log : yearLogs) {
            logsByDate.put(log.getScheduledDate(), log);
        }

        Set<UUID> splitDayIds = yearLogs.stream()
                .map(TrainingLog::getSplitDayId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, SplitDay> splitDaysById = splitDayRepository.findAllById(splitDayIds).stream()
                .collect(Collectors.toMap(SplitDay::getId, Function.identity()));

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
                activeSplitOpt.map(WorkoutSplit::getId).orElse(null),
                activeSplitOpt.map(WorkoutSplit::getName).orElse(null),
                totalPlanned,
                totalCompleted,
                totalSkipped,
                totalRest,
                months
        );
    }

    /**
     * Resolves the holiday-adapted schedule for a single date using its ISO week context.
     */
    public static ScheduledDayAssignment resolveDateWithHolidayAdaptation(
            LocalDate date,
            SplitType splitType,
            List<SplitDay> splitDays
    ) {
        Map<Integer, SplitDay> splitDayByDow = splitDays.stream()
                .collect(Collectors.toMap(SplitDay::getDayOfWeek, Function.identity()));
        LocalDate monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        Map<LocalDate, BrazilianHoliday> window = buildHolidayWindow(date.getYear());
        Map<LocalDate, ScheduledDayAssignment> week = WeeklyHolidayScheduler.scheduleWeek(
                monday,
                splitType,
                splitDayByDow,
                window
        );
        return week.get(date);
    }

    private static Map<LocalDate, BrazilianHoliday> buildHolidayWindow(int year) {
        Map<LocalDate, BrazilianHoliday> combined = new HashMap<>();
        if (year - 1 >= MIN_YEAR) {
            combined.putAll(BrazilianHolidayCalendar.getHolidaysForYear(year - 1));
        }
        combined.putAll(BrazilianHolidayCalendar.getHolidaysForYear(year));
        if (year + 1 <= MAX_YEAR) {
            combined.putAll(BrazilianHolidayCalendar.getHolidaysForYear(year + 1));
        }
        return combined;
    }

    private WorkoutSplit resolveSplitForGeneration(UUID authenticatedUserId, UUID splitId) {
        if (splitId != null) {
            WorkoutSplit split = splitRepository.findById(splitId)
                    .orElseThrow(() -> new ResourceNotFoundException("Rotina informada não foi encontrada."));
            OwnershipGuard.assertOwnedBy(split.getUserId(), authenticatedUserId);
            return split;
        }
        return splitRepository.findActiveByUserId(authenticatedUserId)
                .orElseThrow(() -> new BusinessRuleException(
                        "no-active-split",
                        "Nenhuma rotina ativa encontrada. Ative uma rotina ou informe splitId para gerar o calendário."
                ));
    }

    private static void validateYear(int year) {
        if (year < MIN_YEAR || year > MAX_YEAR) {
            throw new BusinessRuleException(
                    "invalid-calendar-year",
                    "Ano do calendário deve estar entre " + MIN_YEAR + " e " + MAX_YEAR + "."
            );
        }
    }
}
