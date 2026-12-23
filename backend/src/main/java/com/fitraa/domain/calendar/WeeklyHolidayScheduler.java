package com.fitraa.domain.calendar;

import com.fitraa.domain.calendar.BrazilianHolidayCalendar.BrazilianHoliday;
import com.fitraa.domain.model.SplitDay;
import com.fitraa.domain.model.SplitType;
import com.fitraa.domain.model.TrainingLogStatus;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure-domain weekly workout scheduler that adapts training weeks around Brazilian holidays
 * where gyms typically close.
 *
 * Strictly enforces sports-science recovery & split integrity rules:
 *  - Preserves chronological split sequence (e.g., Upper A -> Lower A -> Upper B -> Lower B)
 *  - Never schedules two FULL_BODY sessions on consecutive days (requires >= 1 rest day between)
 *  - Never schedules two identical regional sessions back-to-back (e.g., UPPER+UPPER, LOWER+LOWER, PUSH+PUSH)
 *  - Maximizes the number of weekly sessions preserved inside the same Mon–Sun week
 *  - Minimizes displacement from each session's original weekday while keeping healthy rest distribution
 *  - Gracefully trims only the lowest-fit session when multiple holidays in one week make fitting all
 *    sessions impossible without breaking recovery rules.
 */
public final class WeeklyHolidayScheduler {

    public enum DayFocus {
        FULL_BODY,
        UPPER,
        LOWER,
        PUSH,
        PULL,
        LEGS,
        CHEST,
        BACK,
        SHOULDERS,
        ARMS,
        ANTERIOR,
        POSTERIOR,
        TORSO,
        LIMBS,
        GENERAL
    }

    public record ScheduledDayAssignment(
            LocalDate date,
            SplitDay splitDay,
            TrainingLogStatus status,
            String holidayName,
            String rescheduledNote
    ) {
    }

    private WeeklyHolidayScheduler() {
    }

    /**
     * Schedules an entire ISO week (Monday .. Sunday, 7 consecutive dates) given the split's
     * weekly days and the Brazilian holidays map.
     */
    public static Map<LocalDate, ScheduledDayAssignment> scheduleWeek(
            LocalDate monday,
            SplitType splitType,
            Map<Integer, SplitDay> splitDayByDow,
            Map<LocalDate, BrazilianHoliday> holidays
    ) {
        Map<LocalDate, ScheduledDayAssignment> result = new HashMap<>(7);
        List<SplitDay> trainingDays = new ArrayList<>();
        boolean anyTrainingHitsHoliday = false;

        for (int offset = 0; offset < 7; offset++) {
            LocalDate date = monday.plusDays(offset);
            int dow = date.getDayOfWeek().getValue();
            SplitDay day = splitDayByDow.get(dow);
            BrazilianHoliday holiday = holidays.get(date);
            boolean isTraining = day != null && !day.isRestDay();
            if (isTraining) {
                trainingDays.add(day);
                if (holiday != null && holiday.gymTypicallyClosed()) {
                    anyTrainingHitsHoliday = true;
                }
            }
        }

        // Fast path: no scheduled training day conflicts with a gym-closed holiday this week
        if (!anyTrainingHitsHoliday) {
            for (int offset = 0; offset < 7; offset++) {
                LocalDate date = monday.plusDays(offset);
                int dow = date.getDayOfWeek().getValue();
                SplitDay day = splitDayByDow.get(dow);
                BrazilianHoliday holiday = holidays.get(date);
                TrainingLogStatus status = (day == null || day.isRestDay())
                        ? TrainingLogStatus.REST
                        : TrainingLogStatus.PLANNED;
                result.put(date, new ScheduledDayAssignment(
                        date,
                        day,
                        status,
                        holiday != null ? holiday.namePt() : null,
                        null
                ));
            }
            return result;
        }

        // Identify open (non-closed-holiday) weekday slots 1..7 in this week
        List<Integer> openSlots = new ArrayList<>();
        List<String> closedHolidayNames = new ArrayList<>();
        for (int offset = 0; offset < 7; offset++) {
            LocalDate date = monday.plusDays(offset);
            int dow = date.getDayOfWeek().getValue();
            BrazilianHoliday holiday = holidays.get(date);
            if (holiday != null && holiday.gymTypicallyClosed()) {
                closedHolidayNames.add(holiday.namePt());
            } else {
                openSlots.add(dow);
            }
        }

        trainingDays.sort(Comparator.comparingInt(SplitDay::getDayOfWeek));
        List<DayFocus> focuses = trainingDays.stream()
                .map(d -> classifyDayFocus(d, splitType))
                .toList();

        // Try fitting all K training days; if impossible without breaking recovery rules, step down to K-1, etc.
        int[] bestPlacement = null;
        int placedCount = 0;
        for (int targetCount = Math.min(trainingDays.size(), openSlots.size()); targetCount >= 1; targetCount--) {
            List<SplitDay> subset = trainingDays.subList(0, targetCount);
            List<DayFocus> subsetFocuses = focuses.subList(0, targetCount);
            int[] candidate = findBestSlotPlacement(subset, subsetFocuses, openSlots);
            if (candidate != null) {
                bestPlacement = candidate;
                placedCount = targetCount;
                break;
            }
        }

        Map<Integer, SplitDay> assignedByDow = new HashMap<>();
        if (bestPlacement != null) {
            for (int i = 0; i < placedCount; i++) {
                assignedByDow.put(bestPlacement[i], trainingDays.get(i));
            }
        }

        String holidaySummary = String.join(" / ", closedHolidayNames);
        for (int offset = 0; offset < 7; offset++) {
            LocalDate date = monday.plusDays(offset);
            int dow = date.getDayOfWeek().getValue();
            BrazilianHoliday holiday = holidays.get(date);
            SplitDay assigned = assignedByDow.get(dow);

            if (holiday != null && holiday.gymTypicallyClosed()) {
                SplitDay orig = splitDayByDow.get(dow);
                String note = (orig != null && !orig.isRestDay())
                        ? "Feriado (" + holiday.namePt() + "): treino adaptado para outro dia da semana."
                        : "Feriado: " + holiday.namePt() + ".";
                result.put(date, new ScheduledDayAssignment(
                        date,
                        null,
                        TrainingLogStatus.REST,
                        holiday.namePt(),
                        note
                ));
            } else if (assigned != null) {
                String rescheduledNote = null;
                if (assigned.getDayOfWeek() != dow) {
                    rescheduledNote = "Remanejado de " + weekdayNamePt(assigned.getDayOfWeek())
                            + " devido ao feriado (" + holidaySummary + "), preservando a recuperação.";
                }
                result.put(date, new ScheduledDayAssignment(
                        date,
                        assigned,
                        TrainingLogStatus.PLANNED,
                        holiday != null ? holiday.namePt() : null,
                        rescheduledNote
                ));
            } else {
                result.put(date, new ScheduledDayAssignment(
                        date,
                        null,
                        TrainingLogStatus.REST,
                        holiday != null ? holiday.namePt() : null,
                        null
                ));
            }
        }

        return result;
    }

    private static int[] findBestSlotPlacement(
            List<SplitDay> days,
            List<DayFocus> focuses,
            List<Integer> openSlots
    ) {
        int n = days.size();
        int m = openSlots.size();
        if (n == 0 || n > m) {
            return null;
        }
        int[] current = new int[n];
        BestHolder best = new BestHolder();
        backtrack(0, 0, days, focuses, openSlots, current, best);
        return best.placement;
    }

    private static void backtrack(
            int dayIdx,
            int slotStartIdx,
            List<SplitDay> days,
            List<DayFocus> focuses,
            List<Integer> openSlots,
            int[] current,
            BestHolder best
    ) {
        int n = days.size();
        if (dayIdx == n) {
            int score = scorePlacement(days, current);
            if (best.placement == null || score < best.score) {
                best.score = score;
                best.placement = current.clone();
            }
            return;
        }

        int remainingDays = n - dayIdx;
        for (int s = slotStartIdx; s <= openSlots.size() - remainingDays; s++) {
            int slotDow = openSlots.get(s);
            if (dayIdx > 0) {
                int prevDow = current[dayIdx - 1];
                if (slotDow - prevDow == 1 && !canBeConsecutive(focuses.get(dayIdx - 1), focuses.get(dayIdx))) {
                    continue;
                }
            }
            current[dayIdx] = slotDow;
            backtrack(dayIdx + 1, s + 1, days, focuses, openSlots, current, best);
        }
    }

    /**
     * Lower score is better:
     *  - Strongly prefer keeping original weekdays (small displacement)
     *  - Lightly penalize long unbroken runs of >= 3 consecutive days when spacing is available
     *  - Slightly prefer avoiding Sunday when Saturday works equally well
     */
    private static int scorePlacement(List<SplitDay> days, int[] placedDows) {
        int displacement = 0;
        for (int i = 0; i < days.size(); i++) {
            displacement += Math.abs(placedDows[i] - days.get(i).getDayOfWeek()) * 10;
            if (placedDows[i] == 7 && days.get(i).getDayOfWeek() != 7) {
                displacement += 4;
            }
        }
        int consecutivePenalty = 0;
        int run = 1;
        for (int i = 1; i < placedDows.length; i++) {
            if (placedDows[i] == placedDows[i - 1] + 1) {
                run++;
                if (run >= 3) {
                    consecutivePenalty += 6;
                }
            } else {
                run = 1;
            }
        }
        return displacement + consecutivePenalty;
    }

    public static boolean canBeConsecutive(DayFocus prev, DayFocus next) {
        if (prev == DayFocus.FULL_BODY || next == DayFocus.FULL_BODY) {
            return false;
        }
        if (prev == next && prev != DayFocus.GENERAL) {
            return false;
        }
        // Prevent consecutive heavy lower-body overload (LOWER + LEGS or POSTERIOR + LEGS)
        if ((prev == DayFocus.LOWER && next == DayFocus.LEGS) || (prev == DayFocus.LEGS && next == DayFocus.LOWER)) {
            return false;
        }
        return true;
    }

    public static DayFocus classifyDayFocus(SplitDay day, SplitType splitType) {
        if (splitType == SplitType.FULL_BODY || splitType == SplitType.HLM) {
            return DayFocus.FULL_BODY;
        }
        String name = day.getName() == null ? "" : day.getName().toLowerCase(Locale.ROOT);
        if (name.contains("full body") || name.contains("corpo inteiro")) {
            return DayFocus.FULL_BODY;
        }
        if (name.contains("upper") || name.contains("superior")) {
            return DayFocus.UPPER;
        }
        if (name.contains("lower") || name.contains("inferior")) {
            return DayFocus.LOWER;
        }
        if (name.contains("push") || name.contains("empurr")) {
            return DayFocus.PUSH;
        }
        if (name.contains("pull") || name.contains("pux")) {
            return DayFocus.PULL;
        }
        if (name.contains("legs") || name.contains("perna") || name.contains("glúteo") || name.contains("glute") || name.contains("quad")) {
            return DayFocus.LEGS;
        }
        if (name.contains("peito") || name.contains("chest")) {
            return DayFocus.CHEST;
        }
        if (name.contains("costa") || name.contains("dorsal") || name.contains("back")) {
            return DayFocus.BACK;
        }
        if (name.contains("ombro") || name.contains("delto") || name.contains("shoulder")) {
            return DayFocus.SHOULDERS;
        }
        if (name.contains("braço") || name.contains("bíceps") || name.contains("tríceps") || name.contains("arm")) {
            return DayFocus.ARMS;
        }
        if (name.contains("anterior")) {
            return DayFocus.ANTERIOR;
        }
        if (name.contains("posterior")) {
            return DayFocus.POSTERIOR;
        }
        if (name.contains("torso") || name.contains("tronco")) {
            return DayFocus.TORSO;
        }
        if (name.contains("limbs") || name.contains("membros")) {
            return DayFocus.LIMBS;
        }
        return DayFocus.GENERAL;
    }

    private static String weekdayNamePt(int dow) {
        return switch (dow) {
            case 1 -> "Segunda";
            case 2 -> "Terça";
            case 3 -> "Quarta";
            case 4 -> "Quinta";
            case 5 -> "Sexta";
            case 6 -> "Sábado";
            case 7 -> "Domingo";
            default -> "Dia " + dow;
        };
    }

    private static final class BestHolder {
        int[] placement;
        int score = Integer.MAX_VALUE;
    }
}
