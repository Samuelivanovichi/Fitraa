package com.fitraa.web.workout;

import com.fitraa.application.workout.DailyWorkoutService;
import com.fitraa.application.workout.DailyWorkoutService.CustomDailyWorkoutPreviewView;
import com.fitraa.application.workout.DailyWorkoutView;
import com.fitraa.application.workout.WorkoutSetLogView;
import com.fitraa.domain.engine.HomeCalisthenicsEngine.HomeSwapPreview;
import com.fitraa.domain.exception.BusinessRuleException;
import com.fitraa.infrastructure.config.OpenApiConfig;
import com.fitraa.infrastructure.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/workouts")
@Tag(name = "Daily Workouts", description = "Execução diária de treinos, registro de séries e conclusão/pulo de sessões")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class WorkoutController {

    private final DailyWorkoutService dailyWorkoutService;

    public WorkoutController(DailyWorkoutService dailyWorkoutService) {
        this.dailyWorkoutService = dailyWorkoutService;
    }

    @GetMapping("/today")
    @Operation(summary = "Retorna o treino agendado para hoje com exercícios e séries já registradas")
    public ResponseEntity<DailyWorkoutView> getTodayWorkout(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) String zone
    ) {
        ZoneId zoneId = resolveZoneId(zone);
        return ResponseEntity.ok(dailyWorkoutService.getWorkoutByDate(currentUser.userId(), LocalDate.now(zoneId)));
    }

    private static ZoneId resolveZoneId(String zone) {
        if (zone == null || zone.isBlank()) {
            return ZoneId.systemDefault();
        }
        String trimmed = zone.trim();
        if (trimmed.length() > 64) {
            throw new BusinessRuleException(
                    "invalid-timezone",
                    "Fuso horário inválido. Utilize um identificador IANA válido (ex.: America/Sao_Paulo)."
            );
        }
        try {
            return ZoneId.of(trimmed);
        } catch (DateTimeException ex) {
            throw new BusinessRuleException(
                    "invalid-timezone",
                    "Fuso horário inválido. Utilize um identificador IANA válido (ex.: America/Sao_Paulo)."
            );
        }
    }

    @GetMapping("/by-date")
    @Operation(summary = "Retorna o treino de uma data específica (YYYY-MM-DD)")
    public ResponseEntity<DailyWorkoutView> getWorkoutByDate(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        if (date == null || date.getYear() < 2020 || date.getYear() > 2100) {
            throw new BusinessRuleException("invalid-date", "Data fora do intervalo suportado (2020-2100).");
        }
        return ResponseEntity.ok(dailyWorkoutService.getWorkoutByDate(currentUser.userId(), date));
    }

    @PostMapping("/logs/{logId}/sets")
    @Operation(summary = "Registra uma série executada em uma sessão de treino")
    public ResponseEntity<WorkoutSetLogView> recordSetLog(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID logId,
            @Valid @RequestBody RecordSetLogRequest request
    ) {
        DailyWorkoutService.RecordSetLogCommand command = new DailyWorkoutService.RecordSetLogCommand(
                request.workoutItemId(),
                request.exerciseId(),
                request.setNumber(),
                request.setMode(),
                request.resolveTrainingTechnique(),
                request.repsCompleted(),
                request.weightUsed(),
                request.workSecondsActual(),
                request.restSecondsActual(),
                request.intraRestSecondsActual(),
                request.clustersCompleted(),
                request.resolveCompletedToEnd(),
                request.rpe(),
                request.notes()
        );
        WorkoutSetLogView recorded = dailyWorkoutService.recordSetLog(currentUser.userId(), logId, command);
        return ResponseEntity.status(HttpStatus.CREATED).body(recorded);
    }

    @DeleteMapping("/logs/{logId}/sets/{setLogId}")
    @Operation(summary = "Remove um registro de série da sessão de treino")
    public ResponseEntity<Void> deleteSetLog(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID logId,
            @PathVariable UUID setLogId
    ) {
        dailyWorkoutService.deleteSetLog(currentUser.userId(), logId, setLogId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logs/{logId}/complete")
    @Operation(summary = "Marca a sessão de treino como concluída (COMPLETED)")
    public ResponseEntity<DailyWorkoutView> completeWorkout(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID logId,
            @Valid @RequestBody(required = false) CompleteWorkoutRequest request
    ) {
        Integer durationSeconds = request != null ? request.durationSeconds() : null;
        String notes = request != null ? request.notes() : null;
        return ResponseEntity.ok(
                dailyWorkoutService.completeWorkout(currentUser.userId(), logId, durationSeconds, notes)
        );
    }

    @PostMapping("/logs/{logId}/skip")
    @Operation(summary = "Marca a sessão de treino como pulada (SKIPPED)")
    public ResponseEntity<DailyWorkoutView> skipWorkout(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID logId,
            @Valid @RequestBody(required = false) SkipWorkoutRequest request
    ) {
        String notes = request != null ? request.notes() : null;
        return ResponseEntity.ok(dailyWorkoutService.skipWorkout(currentUser.userId(), logId, notes));
    }

    @GetMapping("/logs/{logId}/home-mode/preview")
    @Operation(summary = "Gera a prévia da adaptação calistênica (Treino em Casa) para a sessão do dia")
    public ResponseEntity<HomeSwapPreview> previewHomeMode(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID logId
    ) {
        return ResponseEntity.ok(dailyWorkoutService.previewHomeCalisthenics(currentUser.userId(), logId));
    }

    @PostMapping("/logs/{logId}/home-mode/activate")
    @Operation(summary = "Ativa o modo Treino em Casa (calistenia) apenas para o dia da sessão informada")
    public ResponseEntity<DailyWorkoutView> activateHomeMode(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID logId
    ) {
        return ResponseEntity.ok(dailyWorkoutService.activateHomeCalisthenics(currentUser.userId(), logId));
    }

    @PostMapping("/logs/{logId}/home-mode/revert")
    @Operation(summary = "Reverte uma sessão em modo casa ou personalizada de volta para a rotina padrão")
    public ResponseEntity<DailyWorkoutView> revertHomeMode(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID logId
    ) {
        return ResponseEntity.ok(dailyWorkoutService.revertToStandardMode(currentUser.userId(), logId));
    }

    @GetMapping("/by-date/custom-ai/preview")
    @Operation(summary = "Gera prévia de um Treino do Dia Personalizado pela IA com base na semana e perfil do usuário")
    public ResponseEntity<CustomDailyWorkoutPreviewView> previewCustomDailyWorkout(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(defaultValue = "false") boolean homeOnly
    ) {
        return ResponseEntity.ok(
                dailyWorkoutService.previewCustomDailyWorkout(currentUser.userId(), date, homeOnly)
        );
    }

    @PostMapping("/by-date/custom-ai/create")
    @Operation(summary = "Cria e salva um Treino do Dia Personalizado pela IA para uma data específica")
    public ResponseEntity<DailyWorkoutView> createCustomDailyWorkout(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(defaultValue = "false") boolean homeOnly
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                dailyWorkoutService.createCustomDailyWorkout(currentUser.userId(), date, homeOnly)
        );
    }

    @PostMapping("/by-date/apply-existing-day")
    @Operation(summary = "Aplica um dia de treino já existente de qualquer rotina do usuário para o treino de hoje")
    public ResponseEntity<DailyWorkoutView> applyExistingSplitDay(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam UUID splitDayId
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                dailyWorkoutService.applyExistingSplitDayToDate(currentUser.userId(), date, splitDayId)
        );
    }
}
