package com.fitraa.web.routine;

import com.fitraa.application.routine.SplitDayView;
import com.fitraa.application.routine.WorkoutItemView;
import com.fitraa.application.routine.WorkoutSplitDetailView;
import com.fitraa.application.routine.WorkoutSplitService;
import com.fitraa.application.routine.WorkoutSplitSummaryView;
import com.fitraa.infrastructure.config.OpenApiConfig;
import com.fitraa.infrastructure.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/splits")
@Tag(name = "Workout Splits", description = "Gestão de rotinas de treino, dias da semana e itens/séries do usuário autenticado")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class WorkoutSplitController {

    private final WorkoutSplitService workoutSplitService;

    public WorkoutSplitController(WorkoutSplitService workoutSplitService) {
        this.workoutSplitService = workoutSplitService;
    }

    @PostMapping
    @Operation(summary = "Cria uma nova rotina de treino (split) para o usuário autenticado")
    public ResponseEntity<WorkoutSplitDetailView> createSplit(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody CreateSplitRequest request
    ) {
        WorkoutSplitService.CreateSplitCommand command = new WorkoutSplitService.CreateSplitCommand(
                request.name(),
                request.description(),
                request.splitType(),
                request.daysPerWeek(),
                request.activate(),
                false,
                null,
                mapDays(request.days())
        );
        WorkoutSplitDetailView created = workoutSplitService.createSplit(currentUser.userId(), command);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    @Operation(summary = "Lista todas as rotinas de treino do usuário autenticado")
    public ResponseEntity<List<WorkoutSplitSummaryView>> listSplits(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(workoutSplitService.listSplits(currentUser.userId()));
    }

    @GetMapping("/{splitId}")
    @Operation(summary = "Retorna detalhes completos de uma rotina de treino com dias e exercícios")
    public ResponseEntity<WorkoutSplitDetailView> getSplit(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID splitId
    ) {
        return ResponseEntity.ok(workoutSplitService.getSplit(currentUser.userId(), splitId));
    }

    @PutMapping("/{splitId}")
    @Operation(summary = "Atualiza dados da rotina e opcionalmente substitui os dias e exercícios")
    public ResponseEntity<WorkoutSplitDetailView> updateSplit(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID splitId,
            @Valid @RequestBody UpdateSplitRequest request
    ) {
        WorkoutSplitService.UpdateSplitCommand command = new WorkoutSplitService.UpdateSplitCommand(
                request.name(),
                request.description(),
                request.splitType(),
                request.daysPerWeek(),
                mapDays(request.days())
        );
        return ResponseEntity.ok(workoutSplitService.updateSplit(currentUser.userId(), splitId, command));
    }

    @PostMapping("/{splitId}/activate")
    @Operation(summary = "Ativa a rotina informada, desativando qualquer outra rotina ativa do usuário")
    public ResponseEntity<WorkoutSplitDetailView> activateSplit(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID splitId
    ) {
        return ResponseEntity.ok(workoutSplitService.activateSplit(currentUser.userId(), splitId));
    }

    @PostMapping("/{splitId}/duplicate")
    @Operation(summary = "Duplica uma rotina existente com todos os seus dias e exercícios")
    public ResponseEntity<WorkoutSplitDetailView> duplicateSplit(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID splitId,
            @Valid @RequestBody(required = false) SplitActionRequests.DuplicateSplitRequest request
    ) {
        String customName = request != null ? request.name() : null;
        WorkoutSplitDetailView copy = workoutSplitService.duplicateSplit(currentUser.userId(), splitId, customName);
        return ResponseEntity.status(HttpStatus.CREATED).body(copy);
    }

    @DeleteMapping("/{splitId}")
    @Operation(summary = "Remove uma rotina de treino do usuário autenticado")
    public ResponseEntity<Void> deleteSplit(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID splitId
    ) {
        workoutSplitService.deleteSplit(currentUser.userId(), splitId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{splitId}/days/{dayOfWeek}")
    @Operation(summary = "Configura ou atualiza um dia da semana (1=Segunda .. 7=Domingo) na rotina")
    public ResponseEntity<SplitDayView> upsertDay(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID splitId,
            @PathVariable
            @Min(value = 1, message = "dayOfWeek deve estar entre 1 e 7.")
            @Max(value = 7, message = "dayOfWeek deve estar entre 1 e 7.") int dayOfWeek,
            @Valid @RequestBody SplitActionRequests.UpsertDayRequest request
    ) {
        WorkoutSplitService.UpsertDayCommand command = new WorkoutSplitService.UpsertDayCommand(
                request.name(),
                request.restDay(),
                request.notes()
        );
        return ResponseEntity.ok(workoutSplitService.upsertDay(currentUser.userId(), splitId, dayOfWeek, command));
    }

    @PostMapping("/{splitId}/days/{dayId}/items")
    @Operation(summary = "Adiciona um exercício configurado a um dia de treino")
    public ResponseEntity<WorkoutItemView> addItem(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID splitId,
            @PathVariable UUID dayId,
            @Valid @RequestBody WorkoutItemRequest request
    ) {
        WorkoutItemView created = workoutSplitService.addItem(
                currentUser.userId(),
                splitId,
                dayId,
                toItemInput(request)
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{splitId}/days/{dayId}/items/{itemId}")
    @Operation(summary = "Atualiza a configuração de um exercício dentro do dia de treino")
    public ResponseEntity<WorkoutItemView> updateItem(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID splitId,
            @PathVariable UUID dayId,
            @PathVariable UUID itemId,
            @Valid @RequestBody WorkoutItemRequest request
    ) {
        WorkoutItemView updated = workoutSplitService.updateItem(
                currentUser.userId(),
                splitId,
                dayId,
                itemId,
                toItemInput(request)
        );
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{splitId}/days/{dayId}/items/{itemId}")
    @Operation(summary = "Remove um exercício do dia de treino e compacta a ordenação restante")
    public ResponseEntity<Void> deleteItem(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID splitId,
            @PathVariable UUID dayId,
            @PathVariable UUID itemId
    ) {
        workoutSplitService.deleteItem(currentUser.userId(), splitId, dayId, itemId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{splitId}/days/{dayId}/items/reorder")
    @Operation(summary = "Reordena os exercícios de um dia de treino")
    public ResponseEntity<List<WorkoutItemView>> reorderItems(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID splitId,
            @PathVariable UUID dayId,
            @Valid @RequestBody SplitActionRequests.ReorderItemsRequest request
    ) {
        return ResponseEntity.ok(
                workoutSplitService.reorderItems(currentUser.userId(), splitId, dayId, request.itemIds())
        );
    }

    private List<WorkoutSplitService.DayInput> mapDays(List<SplitDayRequest> days) {
        if (days == null) {
            return null;
        }
        return days.stream()
                .map(day -> new WorkoutSplitService.DayInput(
                        day.dayOfWeek(),
                        day.name(),
                        day.restDay(),
                        day.notes(),
                        mapItems(day.items())
                ))
                .toList();
    }

    private List<WorkoutSplitService.WorkoutItemInput> mapItems(List<WorkoutItemRequest> items) {
        if (items == null) {
            return null;
        }
        return items.stream().map(this::toItemInput).toList();
    }

    private WorkoutSplitService.WorkoutItemInput toItemInput(WorkoutItemRequest request) {
        return new WorkoutSplitService.WorkoutItemInput(
                request.exerciseId(),
                request.setMode(),
                request.resolveTrainingTechnique(),
                request.resolveItemRole(),
                request.cadence(),
                request.supersetGroup(),
                request.setsCount(),
                request.repsTarget(),
                request.workSeconds(),
                request.restSeconds(),
                request.intraRestSeconds(),
                request.clustersPerSet(),
                request.targetWeight(),
                request.notes()
        );
    }
}
