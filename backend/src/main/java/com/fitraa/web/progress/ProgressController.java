package com.fitraa.web.progress;

import com.fitraa.application.progress.ExerciseProgressDetailView;
import com.fitraa.application.progress.ProgressOverviewView;
import com.fitraa.application.progress.UserProgressService;
import com.fitraa.domain.engine.LoadSafetyEvaluator.LoadRiskAssessment;
import com.fitraa.domain.engine.ProgressionCoachEngine.SystemicCoachOverview;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.infrastructure.config.OpenApiConfig;
import com.fitraa.infrastructure.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/progress")
@Tag(name = "User Progression", description = "Banco de evolução pessoal, recordes, volume, e1RM e aderência por exercício")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class ProgressController {

    private final UserProgressService userProgressService;

    public ProgressController(UserProgressService userProgressService) {
        this.userProgressService = userProgressService;
    }

    @GetMapping("/overview")
    @Operation(summary = "Retorna o panorama completo de evolução, consistência mensal/diária, streaks, volume e exercícios registrados")
    public ResponseEntity<ProgressOverviewView> getOverview(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) @Min(2000) @Max(2100) Integer year,
            @RequestParam(required = false) @Min(1) @Max(12) Integer month
    ) {
        return ResponseEntity.ok(userProgressService.getOverview(currentUser.userId(), year, month));
    }

    @GetMapping("/coach")
    @Operation(summary = "Retorna análise científica de sobrecarga progressiva, redução de carga, platôs e necessidade de deload")
    public ResponseEntity<SystemicCoachOverview> getCoachOverview(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) String lang
    ) {
        AppLanguage resolvedLang = (lang != null && !lang.isBlank()) ? AppLanguage.fromCode(lang) : null;
        return ResponseEntity.ok(userProgressService.getCoachOverview(currentUser.userId(), resolvedLang));
    }

    @GetMapping("/exercises/{exerciseId}")
    @Operation(summary = "Retorna histórico cronológico, PRs, e1RM, limites personalizados de segurança de carga e curva de tendência de um exercício")
    public ResponseEntity<ExerciseProgressDetailView> getExerciseProgress(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID exerciseId
    ) {
        return ResponseEntity.ok(userProgressService.getExerciseProgress(currentUser.userId(), exerciseId));
    }

    @PostMapping("/exercises/{exerciseId}/evaluate-load")
    @Operation(summary = "Avalia uma carga candidata contra o perfil biométrico e histórico do usuário para alertas de segurança e prevenção de lesões")
    public ResponseEntity<LoadRiskAssessment> evaluateExerciseLoad(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID exerciseId,
            @Valid @RequestBody EvaluateLoadRequest request
    ) {
        return ResponseEntity.ok(
                userProgressService.evaluateExerciseLoad(currentUser.userId(), exerciseId, request.weight())
        );
    }
}
