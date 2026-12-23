package com.fitraa.web.catalog;

import com.fitraa.domain.engine.SetTechniqueProfile;
import com.fitraa.domain.engine.SplitCatalog;
import com.fitraa.domain.engine.SplitProfile;
import com.fitraa.domain.engine.TechniqueCatalog;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.infrastructure.config.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/catalog")
@Tag(name = "Scientific Catalogs", description = "Catálogos científicos oficiais de técnicas de treino e divisões semanais em pt-BR, en e es")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class CatalogController {

    @GetMapping("/techniques")
    @Operation(summary = "Lista todas as 28 técnicas científicas de treino com regras, fadiga, eficiência e parâmetros padrão")
    public ResponseEntity<List<SetTechniqueProfile>> listTechniques(
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage
    ) {
        AppLanguage resolved = resolveLanguage(lang, acceptLanguage);
        return ResponseEntity.ok(TechniqueCatalog.getAll(resolved));
    }

    @GetMapping("/splits")
    @Operation(summary = "Lista todas as 14 divisões de treino com frequência recomendada, distribuição e notas científicas")
    public ResponseEntity<List<SplitProfile>> listSplits(
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage
    ) {
        AppLanguage resolved = resolveLanguage(lang, acceptLanguage);
        return ResponseEntity.ok(SplitCatalog.getAll(resolved));
    }

    private static AppLanguage resolveLanguage(String langParam, String acceptLanguage) {
        if (langParam != null && !langParam.isBlank()) {
            return AppLanguage.fromCode(langParam);
        }
        return AppLanguage.fromCode(acceptLanguage);
    }
}
