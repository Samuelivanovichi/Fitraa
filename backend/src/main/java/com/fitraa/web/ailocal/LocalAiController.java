package com.fitraa.web.ailocal;

import com.fitraa.application.ailocal.LocalAiAppliedPlanView;
import com.fitraa.application.ailocal.LocalAiPlanPreviewView;
import com.fitraa.application.ailocal.LocalAiWorkoutService;
import com.fitraa.application.routine.WorkoutSplitDetailView;
import com.fitraa.application.routine.WorkoutSplitService;
import com.fitraa.domain.engine.AdaptiveRoutineIntelligenceEngine.AthleteIntelligenceReport;
import com.fitraa.domain.engine.AdaptiveRoutineIntelligenceEngine.CoachAnswer;
import com.fitraa.domain.engine.QuestionnaireQuestion;
import com.fitraa.domain.engine.SupplementAdvisorEngine.SupplementPlanView;
import com.fitraa.domain.engine.WorkoutQuestionnaireCatalog;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.QuestionnaireMode;
import com.fitraa.infrastructure.config.OpenApiConfig;
import com.fitraa.infrastructure.security.AuthenticatedUser;
import com.fitraa.web.routine.SplitDayRequest;
import com.fitraa.web.routine.WorkoutItemRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/ai-local")
@Tag(
        name = "Local AI Workout Generator",
        description = "Motor determinístico local de geração de planos de treino personalizados sem APIs externas"
)
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class LocalAiController {

    private final LocalAiWorkoutService localAiWorkoutService;

    public LocalAiController(LocalAiWorkoutService localAiWorkoutService) {
        this.localAiWorkoutService = localAiWorkoutService;
    }

    @GetMapping("/questionnaire")
    @Operation(summary = "Retorna o questionário científico biomecânico (SHORT = 10 ou LONG = 30 perguntas) em pt-BR, en ou es")
    public ResponseEntity<List<QuestionnaireQuestion>> getQuestionnaire(
            @RequestParam(defaultValue = "SHORT") QuestionnaireMode mode,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage
    ) {
        AppLanguage resolvedLang = (lang != null && !lang.isBlank())
                ? AppLanguage.fromCode(lang)
                : AppLanguage.fromCode(acceptLanguage);
        return ResponseEntity.ok(WorkoutQuestionnaireCatalog.getQuestions(mode, resolvedLang));
    }

    @PostMapping("/preview")
    @Operation(summary = "Gera uma prévia completa de plano de treino personalizado a partir da ficha técnica e questionário")
    public ResponseEntity<LocalAiPlanPreviewView> preview(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage,
            @Valid @RequestBody LocalAiPreviewRequest request
    ) {
        LocalAiWorkoutService.PreviewCommand command = new LocalAiWorkoutService.PreviewCommand(
                request.weightKg(),
                request.heightCm(),
                request.age(),
                request.sex(),
                request.fitnessLevel(),
                request.sessionDurationMinutes(),
                request.daysPerWeek(),
                request.resolveAllowAdvancedSetModes(),
                request.primaryGoal(),
                request.trainingExperienceMonths(),
                request.equipmentAccess(),
                request.sleepHoursAvg(),
                request.stressLevel(),
                request.recoveryCapacity(),
                request.activityLevel(),
                request.injuriesLimitations(),
                request.priorityMuscleGroups(),
                request.missingGymEquipment(),
                request.homeEquipment(),
                request.practicedSports(),
                request.sportFocus(),
                request.preferredSplitType(),
                request.questionnaireMode(),
                request.questionnaireAnswers(),
                request.language(),
                acceptLanguage
        );
        return ResponseEntity.ok(localAiWorkoutService.preview(currentUser.userId(), command));
    }

    @PostMapping("/apply")
    @Operation(summary = "Aplica um plano gerado pela IA local (direto ou editado), ativa a rotina e regenera o calendário anual")
    public ResponseEntity<LocalAiAppliedPlanView> apply(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage,
            @Valid @RequestBody LocalAiApplyRequest request
    ) {
        LocalAiWorkoutService.ApplyCommand command = new LocalAiWorkoutService.ApplyCommand(
                request.weightKg(),
                request.heightCm(),
                request.age(),
                request.sex(),
                request.fitnessLevel(),
                request.sessionDurationMinutes(),
                request.daysPerWeek(),
                request.resolveAllowAdvancedSetModes(),
                request.primaryGoal(),
                request.trainingExperienceMonths(),
                request.equipmentAccess(),
                request.sleepHoursAvg(),
                request.stressLevel(),
                request.recoveryCapacity(),
                request.activityLevel(),
                request.injuriesLimitations(),
                request.priorityMuscleGroups(),
                request.missingGymEquipment(),
                request.homeEquipment(),
                request.practicedSports(),
                request.sportFocus(),
                request.preferredSplitType(),
                request.questionnaireMode(),
                request.questionnaireAnswers(),
                request.language(),
                acceptLanguage,
                request.name(),
                request.description(),
                request.splitType(),
                request.rationale(),
                mapDays(request.days()),
                request.calendarYear(),
                request.resolveSyncProfile()
        );
        LocalAiAppliedPlanView applied = localAiWorkoutService.apply(currentUser.userId(), command);
        return ResponseEntity.status(HttpStatus.CREATED).body(applied);
    }

    @GetMapping("/intelligence")
    @Operation(summary = "Retorna estudo contínuo do perfil do atleta: volume MEV/MAV/MRV, fase do mesociclo, trocas e alertas de evolução")
    public ResponseEntity<AthleteIntelligenceReport> getIntelligence(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage
    ) {
        return ResponseEntity.ok(localAiWorkoutService.getAthleteIntelligence(currentUser.userId(), lang, acceptLanguage));
    }

    @PostMapping("/ask")
    @Operation(summary = "Consultor IA interativo baseado no histórico real de cargas, volume e recuperação do atleta")
    public ResponseEntity<CoachAnswer> askCoach(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage,
            @Valid @RequestBody AskCoachRequest request
    ) {
        return ResponseEntity.ok(localAiWorkoutService.askCoach(
                currentUser.userId(),
                request.question(),
                request.language(),
                acceptLanguage
        ));
    }

    @PostMapping("/apply-swap")
    @Operation(summary = "Aplica em 1 clique a substituição de exercício recomendada pela IA na rotina ativa")
    public ResponseEntity<WorkoutSplitDetailView> applySwap(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody ApplyExerciseSwapRequest request
    ) {
        return ResponseEntity.ok(localAiWorkoutService.applyExerciseSwap(
                currentUser.userId(),
                request.workoutItemId(),
                request.newExerciseId()
        ));
    }

    @GetMapping("/supplements")
    @Operation(summary = "Retorna recomendações personalizadas de suplementação calibradas pelo perfil biométrico, sexo, sono e lesões")
    public ResponseEntity<SupplementPlanView> getSupplementRecommendations(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage
    ) {
        return ResponseEntity.ok(
                localAiWorkoutService.getSupplementRecommendations(currentUser.userId(), lang, acceptLanguage)
        );
    }

    @PostMapping("/evolve-routine")
    @Operation(summary = "Evolui automaticamente a rotina ativa para o próximo mesociclo rotacionando exercícios estagnados e ajustando volumes")
    public ResponseEntity<LocalAiAppliedPlanView> evolveRoutine(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                localAiWorkoutService.evolveActiveRoutine(currentUser.userId(), lang, acceptLanguage)
        );
    }

    public record AskCoachRequest(
            @NotBlank(message = "Informe uma pergunta para o Coach.")
            @jakarta.validation.constraints.Size(max = 500, message = "Pergunta deve ter no máximo 500 caracteres.")
            String question,
            @jakarta.validation.constraints.Size(max = 16, message = "Idioma inválido.")
            String language
    ) {
    }

    public record ApplyExerciseSwapRequest(
            @NotNull(message = "Informe o item de treino a substituir.") UUID workoutItemId,
            @NotNull(message = "Informe o novo exercício.") UUID newExerciseId
    ) {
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
        return items.stream()
                .map(item -> new WorkoutSplitService.WorkoutItemInput(
                        item.exerciseId(),
                        item.setMode(),
                        item.resolveTrainingTechnique(),
                        item.resolveItemRole(),
                        item.cadence(),
                        item.supersetGroup(),
                        item.setsCount(),
                        item.repsTarget(),
                        item.workSeconds(),
                        item.restSeconds(),
                        item.intraRestSeconds(),
                        item.clustersPerSet(),
                        item.targetWeight(),
                        item.notes()
                ))
                .toList();
    }
}
