package com.fitraa.web.exercise;

import com.fitraa.application.exercise.ExerciseDetailResult;
import com.fitraa.application.exercise.ExerciseFiltersResult;
import com.fitraa.application.exercise.ExerciseSummaryResult;
import com.fitraa.application.exercise.GetExerciseDetailUseCase;
import com.fitraa.application.exercise.GetExerciseFiltersUseCase;
import com.fitraa.application.exercise.SearchExercisesUseCase;
import com.fitraa.domain.model.PageResult;
import com.fitraa.domain.repository.ExerciseRepository;
import com.fitraa.infrastructure.config.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/exercises")
@Tag(name = "Exercises", description = "Catálogo de exercícios paginado, filtrável e cacheado no Redis")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class ExerciseController {

    private final SearchExercisesUseCase searchExercisesUseCase;
    private final GetExerciseDetailUseCase getExerciseDetailUseCase;
    private final GetExerciseFiltersUseCase getExerciseFiltersUseCase;

    public ExerciseController(
            SearchExercisesUseCase searchExercisesUseCase,
            GetExerciseDetailUseCase getExerciseDetailUseCase,
            GetExerciseFiltersUseCase getExerciseFiltersUseCase
    ) {
        this.searchExercisesUseCase = searchExercisesUseCase;
        this.getExerciseDetailUseCase = getExerciseDetailUseCase;
        this.getExerciseFiltersUseCase = getExerciseFiltersUseCase;
    }

    @GetMapping
    @Operation(summary = "Lista exercícios com paginação e filtros por nome, grupo muscular, músculo alvo e equipamento")
    public ResponseEntity<ExercisePageResponse> listExercises(
            @RequestParam(required = false) @Size(max = 100, message = "Filtro de nome muito longo.") String name,
            @RequestParam(required = false) @Size(max = 64, message = "Grupo muscular muito longo.") String bodyPart,
            @RequestParam(required = false) @Size(max = 64, message = "Músculo alvo muito longo.") String targetMuscle,
            @RequestParam(required = false) @Size(max = 64, message = "Equipamento muito longo.") String equipment,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Página deve ser >= 0.")
            @Max(value = 1000, message = "Página deve ser <= 1000.") int page,
            @RequestParam(defaultValue = "20")
            @Min(value = 1, message = "Tamanho da página deve ser >= 1.")
            @Max(value = 100, message = "Tamanho da página deve ser <= 100.") int size
    ) {
        ExerciseRepository.SearchCriteria criteria = new ExerciseRepository.SearchCriteria(
                name,
                bodyPart,
                targetMuscle,
                equipment,
                page,
                size
        );
        PageResult<ExerciseSummaryResult> result = searchExercisesUseCase.execute(criteria);
        return ResponseEntity.ok(ExercisePageResponse.from(result));
    }

    @GetMapping("/catalog-compact")
    @Operation(summary = "Retorna resumo compacto de todo o catálogo para sincronização offline local no celular")
    public ResponseEntity<List<SearchExercisesUseCase.CompactExerciseItem>> listCompactCatalog() {
        List<SearchExercisesUseCase.CompactExerciseItem> items = searchExercisesUseCase.listCompactCatalog();
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(6, TimeUnit.HOURS).cachePrivate())
                .body(items);
    }

    @GetMapping("/filters")
    @Operation(summary = "Retorna as opções distintas e ordenadas de grupo muscular, músculo alvo e equipamento disponíveis no catálogo")
    public ResponseEntity<ExerciseFiltersResult> listExerciseFilters() {
        return ResponseEntity.ok(getExerciseFiltersUseCase.execute());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Retorna detalhes completos do exercício e URL de mídia hospedada no MinIO")
    public ResponseEntity<ExerciseDetailResult> getExerciseById(@PathVariable UUID id) {
        ExerciseDetailResult detail = getExerciseDetailUseCase.execute(id);
        return ResponseEntity.ok(detail);
    }
}
