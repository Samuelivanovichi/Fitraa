package com.fitraa.domain.calendar;

import static org.assertj.core.api.Assertions.assertThat;

import com.fitraa.domain.calendar.BrazilianHolidayCalendar.BrazilianHoliday;
import com.fitraa.domain.calendar.WeeklyHolidayScheduler.ScheduledDayAssignment;
import com.fitraa.domain.model.SplitDay;
import com.fitraa.domain.model.SplitType;
import com.fitraa.domain.model.TrainingLogStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BrazilianHolidayAndSchedulerTest {

    @Test
    void shouldComputeExactBrazilianNationalAndMovableHolidaysFor2026And2027() {
        Map<LocalDate, BrazilianHoliday> h2026 = BrazilianHolidayCalendar.getHolidaysForYear(2026);
        assertThat(h2026).containsKeys(
                LocalDate.of(2026, 1, 1),   // Ano-Novo
                LocalDate.of(2026, 2, 17),  // Carnaval Terça
                LocalDate.of(2026, 4, 3),   // Sexta-Feira Santa
                LocalDate.of(2026, 4, 5),   // Páscoa
                LocalDate.of(2026, 4, 21),  // Tiradentes
                LocalDate.of(2026, 5, 1),   // Dia do Trabalho
                LocalDate.of(2026, 6, 4),   // Corpus Christi
                LocalDate.of(2026, 9, 7),   // Independência
                LocalDate.of(2026, 10, 12), // Nossa Sra Aparecida
                LocalDate.of(2026, 11, 2),  // Finados
                LocalDate.of(2026, 11, 15), // Proclamação
                LocalDate.of(2026, 11, 20), // Consciência Negra (Lei 14.759/2023)
                LocalDate.of(2026, 12, 25)  // Natal
        );

        Map<LocalDate, BrazilianHoliday> h2027 = BrazilianHolidayCalendar.getHolidaysForYear(2027);
        assertThat(h2027).containsKeys(
                LocalDate.of(2027, 2, 9),   // Carnaval Terça
                LocalDate.of(2027, 3, 26),  // Sexta-Feira Santa
                LocalDate.of(2027, 3, 28),  // Páscoa
                LocalDate.of(2027, 5, 27)   // Corpus Christi
        );
    }

    @Test
    void shouldAdaptUpperLower4xAroundChristmas2026PreservingAll4WorkoutsWithoutViolatingRecovery() {
        UUID splitId = UUID.randomUUID();
        Map<Integer, SplitDay> days = new LinkedHashMap<>();
        days.put(1, day(splitId, 1, "Upper A", false));
        days.put(2, day(splitId, 2, "Lower A", false));
        days.put(3, day(splitId, 3, "Descanso", true));
        days.put(4, day(splitId, 4, "Upper B", false));
        days.put(5, day(splitId, 5, "Lower B", false));
        days.put(6, day(splitId, 6, "Descanso", true));
        days.put(7, day(splitId, 7, "Descanso", true));

        // Monday Dec 21, 2026 .. Sunday Dec 27, 2026 (Fri Dec 25 = Natal)
        LocalDate monday = LocalDate.of(2026, 12, 21);
        Map<LocalDate, ScheduledDayAssignment> plan = WeeklyHolidayScheduler.scheduleWeek(
                monday,
                SplitType.UPPER_LOWER,
                days,
                BrazilianHolidayCalendar.getHolidaysForYear(2026)
        );

        assertThat(plan.get(LocalDate.of(2026, 12, 25)).status()).isEqualTo(TrainingLogStatus.REST);
        assertThat(plan.get(LocalDate.of(2026, 12, 25)).holidayName()).isEqualTo("Natal");

        long plannedCount = plan.values().stream()
                .filter(a -> a.status() == TrainingLogStatus.PLANNED)
                .count();
        assertThat(plannedCount).isEqualTo(4);
        assertThat(plan.get(LocalDate.of(2026, 12, 26)).status()).isEqualTo(TrainingLogStatus.PLANNED);
        assertThat(plan.get(LocalDate.of(2026, 12, 26)).splitDay().getName()).isEqualTo("Lower B");
        assertThat(plan.get(LocalDate.of(2026, 12, 26)).rescheduledNote()).contains("Natal");
    }

    @Test
    void shouldNeverScheduleConsecutiveFullBodyDaysWhenAdaptingAroundGoodFriday2026() {
        UUID splitId = UUID.randomUUID();
        Map<Integer, SplitDay> days = new LinkedHashMap<>();
        days.put(1, day(splitId, 1, "Full Body A", false));
        days.put(2, day(splitId, 2, "Descanso", true));
        days.put(3, day(splitId, 3, "Full Body B", false));
        days.put(4, day(splitId, 4, "Descanso", true));
        days.put(5, day(splitId, 5, "Full Body C", false));
        days.put(6, day(splitId, 6, "Descanso", true));
        days.put(7, day(splitId, 7, "Descanso", true));

        // Week of March 30, 2026 (Fri Apr 3 = Sexta-Feira Santa, Sun Apr 5 = Páscoa)
        LocalDate monday = LocalDate.of(2026, 3, 30);
        Map<LocalDate, ScheduledDayAssignment> plan = WeeklyHolidayScheduler.scheduleWeek(
                monday,
                SplitType.FULL_BODY,
                days,
                BrazilianHolidayCalendar.getHolidaysForYear(2026)
        );

        // Must keep all 3 sessions: Mon (30), Wed (1), Sat (4) — NEVER consecutive!
        assertThat(plan.get(LocalDate.of(2026, 3, 30)).status()).isEqualTo(TrainingLogStatus.PLANNED);
        assertThat(plan.get(LocalDate.of(2026, 4, 1)).status()).isEqualTo(TrainingLogStatus.PLANNED);
        assertThat(plan.get(LocalDate.of(2026, 4, 3)).status()).isEqualTo(TrainingLogStatus.REST);
        assertThat(plan.get(LocalDate.of(2026, 4, 4)).status()).isEqualTo(TrainingLogStatus.PLANNED);
        assertThat(plan.get(LocalDate.of(2026, 4, 5)).status()).isEqualTo(TrainingLogStatus.REST);

        // Verify zero consecutive Full Body sessions
        for (int i = 0; i < 6; i++) {
            LocalDate d1 = monday.plusDays(i);
            LocalDate d2 = monday.plusDays(i + 1);
            boolean bothPlanned = plan.get(d1).status() == TrainingLogStatus.PLANNED
                    && plan.get(d2).status() == TrainingLogStatus.PLANNED;
            assertThat(bothPlanned).isFalse();
        }
    }

    private static SplitDay day(UUID splitId, int dow, String name, boolean rest) {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        return new SplitDay(UUID.randomUUID(), splitId, dow, name, rest, null, now, now);
    }
}
