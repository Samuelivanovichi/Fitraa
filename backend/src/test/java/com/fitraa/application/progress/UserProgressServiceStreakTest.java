package com.fitraa.application.progress;

import static org.assertj.core.api.Assertions.assertThat;

import com.fitraa.application.progress.UserProgressService.StreakResult;
import com.fitraa.domain.model.TrainingLog;
import com.fitraa.domain.model.TrainingLogStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UserProgressServiceStreakTest {

    @Test
    void shouldPreserveActiveAndLongestStreakAcrossScheduledRestDays() {
        UUID userId = UUID.randomUUID();
        LocalDate today = LocalDate.of(2026, 12, 18); // Friday

        List<TrainingLog> logs = List.of(
                log(userId, today.minusDays(4), TrainingLogStatus.COMPLETED), // Mon
                log(userId, today.minusDays(3), TrainingLogStatus.REST),      // Tue (Rest)
                log(userId, today.minusDays(2), TrainingLogStatus.COMPLETED), // Wed
                log(userId, today.minusDays(1), TrainingLogStatus.REST),      // Thu (Rest)
                log(userId, today, TrainingLogStatus.COMPLETED)               // Fri
        );

        StreakResult result = UserProgressService.calculateStreaks(logs, today);

        assertThat(result.currentStreakDays()).isEqualTo(3);
        assertThat(result.longestStreakDays()).isEqualTo(3);
        assertThat(result.streakAtRisk()).isFalse();
    }

    @Test
    void shouldKeepActiveStreakWhenTodayIsRestOrStillPlannedAfterYesterdayCompleted() {
        UUID userId = UUID.randomUUID();
        LocalDate today = LocalDate.of(2026, 12, 18);

        List<TrainingLog> logs = List.of(
                log(userId, today.minusDays(3), TrainingLogStatus.COMPLETED),
                log(userId, today.minusDays(2), TrainingLogStatus.REST),
                log(userId, today.minusDays(1), TrainingLogStatus.COMPLETED),
                log(userId, today, TrainingLogStatus.REST)
        );

        StreakResult result = UserProgressService.calculateStreaks(logs, today);

        assertThat(result.currentStreakDays()).isEqualTo(2);
        assertThat(result.longestStreakDays()).isEqualTo(2);
        assertThat(result.streakAtRisk()).isFalse();
    }

    @Test
    void shouldPreserveStreakOnSingleMissedTrainingDayAndFlagAtRisk() {
        UUID userId = UUID.randomUUID();
        LocalDate today = LocalDate.of(2026, 12, 18);

        List<TrainingLog> logs = List.of(
                log(userId, today.minusDays(4), TrainingLogStatus.COMPLETED),
                log(userId, today.minusDays(3), TrainingLogStatus.COMPLETED),
                log(userId, today.minusDays(2), TrainingLogStatus.REST),
                log(userId, today.minusDays(1), TrainingLogStatus.SKIPPED), // 1 missed training day -> flame survives!
                log(userId, today, TrainingLogStatus.PLANNED)
        );

        StreakResult result = UserProgressService.calculateStreaks(logs, today);

        assertThat(result.currentStreakDays()).isEqualTo(2);
        assertThat(result.longestStreakDays()).isEqualTo(2);
        assertThat(result.streakAtRisk()).isTrue();
    }

    @Test
    void shouldResetStreakOnlyWhenMissingTwoConsecutiveScheduledTrainingDaysAcrossRestDays() {
        UUID userId = UUID.randomUUID();
        LocalDate today = LocalDate.of(2026, 12, 18);

        List<TrainingLog> logs = List.of(
                log(userId, today.minusDays(8), TrainingLogStatus.COMPLETED),
                log(userId, today.minusDays(7), TrainingLogStatus.COMPLETED),
                log(userId, today.minusDays(6), TrainingLogStatus.COMPLETED), // run = 3
                log(userId, today.minusDays(5), TrainingLogStatus.REST),      // rest
                log(userId, today.minusDays(4), TrainingLogStatus.SKIPPED),   // miss #1
                log(userId, today.minusDays(3), TrainingLogStatus.REST),      // rest (does not reset consecutive miss count)
                log(userId, today.minusDays(2), TrainingLogStatus.SKIPPED),   // miss #2 -> RESET!
                log(userId, today.minusDays(1), TrainingLogStatus.COMPLETED), // new run = 1
                log(userId, today, TrainingLogStatus.COMPLETED)               // new run = 2
        );

        StreakResult result = UserProgressService.calculateStreaks(logs, today);

        assertThat(result.longestStreakDays()).isEqualTo(3);
        assertThat(result.currentStreakDays()).isEqualTo(2);
        assertThat(result.streakAtRisk()).isFalse();
    }

    private static TrainingLog log(UUID userId, LocalDate date, TrainingLogStatus status) {
        Instant now = Instant.parse("2026-12-18T12:00:00Z");
        return new TrainingLog(
                UUID.randomUUID(),
                userId,
                null,
                null,
                date,
                status,
                status == TrainingLogStatus.COMPLETED ? now.minusSeconds(2400) : null,
                status == TrainingLogStatus.COMPLETED ? now : null,
                status == TrainingLogStatus.COMPLETED ? 2400 : null,
                null,
                now,
                now
        );
    }
}
