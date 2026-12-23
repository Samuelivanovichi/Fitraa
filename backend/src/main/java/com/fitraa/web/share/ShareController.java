package com.fitraa.web.share;

import com.fitraa.application.routine.WorkoutSplitDetailView;
import com.fitraa.application.share.ImportSharedWorkoutCommand;
import com.fitraa.application.share.ShareWorkoutService;
import com.fitraa.application.share.SharedWorkoutDetailView;
import com.fitraa.application.share.SharedWorkoutSummaryView;
import com.fitraa.infrastructure.config.OpenApiConfig;
import com.fitraa.infrastructure.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@Tag(name = "Workout Sharing", description = "Compartilhamento e importação de rotinas por código FIT-XXXX-XXXX e link público")
public class ShareController {

    private final ShareWorkoutService shareWorkoutService;

    public ShareController(ShareWorkoutService shareWorkoutService) {
        this.shareWorkoutService = shareWorkoutService;
    }

    @PostMapping("/api/v1/splits/{splitId}/share")
    @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
    @Operation(summary = "Gera um código FIT-XXXX-XXXX e snapshot imutável público da rotina do usuário autenticado")
    public ResponseEntity<SharedWorkoutDetailView> createShare(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID splitId
    ) {
        SharedWorkoutDetailView created = shareWorkoutService.createShare(currentUser.userId(), splitId);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/api/v1/shares/mine")
    @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
    @Operation(summary = "Lista todos os códigos de compartilhamento criados pelo usuário autenticado")
    public ResponseEntity<List<SharedWorkoutSummaryView>> listMyShares(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(shareWorkoutService.listMyShares(currentUser.userId()));
    }

    @DeleteMapping("/api/v1/shares/{shareId}")
    @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
    @Operation(summary = "Remove um código de compartilhamento criado pelo usuário autenticado")
    public ResponseEntity<Void> deleteShare(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID shareId
    ) {
        shareWorkoutService.deleteShare(currentUser.userId(), shareId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/v1/shares/{code}")
    @Operation(summary = "Visualiza publicamente uma rotina compartilhada pelo código FIT-XXXX-XXXX (sem dados privados)")
    public ResponseEntity<SharedWorkoutDetailView> getSharedByCode(@PathVariable String code) {
        return ResponseEntity.ok(shareWorkoutService.getByCode(code));
    }

    @PostMapping("/api/v1/shares/{code}/import")
    @SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
    @Operation(summary = "Importa uma cópia independente da rotina compartilhada para a conta do usuário autenticado")
    public ResponseEntity<WorkoutSplitDetailView> importSharedByCode(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable String code,
            @Valid @RequestBody(required = false) ImportSharedWorkoutRequest request
    ) {
        ImportSharedWorkoutCommand command = request == null
                ? new ImportSharedWorkoutCommand(null, false, null)
                : new ImportSharedWorkoutCommand(request.customName(), request.resolveActivate(), request.calendarYear());
        WorkoutSplitDetailView imported = shareWorkoutService.importByCode(currentUser.userId(), code, command);
        return ResponseEntity.status(HttpStatus.CREATED).body(imported);
    }
}
