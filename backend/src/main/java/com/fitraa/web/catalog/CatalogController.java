package com.fitraa.web.catalog;

import com.fitraa.domain.engine.EquipmentCatalog;
import com.fitraa.domain.engine.EquipmentCatalog.EquipmentCatalogView;
import com.fitraa.domain.engine.InjuryRehabCatalog;
import com.fitraa.domain.engine.InjuryRehabCatalog.InjuryProtocolView;
import com.fitraa.domain.engine.SetTechniqueProfile;
import com.fitraa.domain.engine.SplitCatalog;
import com.fitraa.domain.engine.SplitProfile;
import com.fitraa.domain.engine.SportsPerformanceCatalog;
import com.fitraa.domain.engine.SportsPerformanceCatalog.SportProfileView;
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
@Tag(name = "Scientific Catalogs", description = "Catálogos científicos oficiais de técnicas, divisões, equipamentos e protocolos fisioterapêuticos de lesões")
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

    @GetMapping("/equipment")
    @Operation(summary = "Lista equipamentos convencionais de academia (para excluir os ausentes) e de casa (para ativar os disponíveis)")
    public ResponseEntity<EquipmentCatalogView> listEquipment(
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage
    ) {
        AppLanguage resolved = resolveLanguage(lang, acceptLanguage);
        return ResponseEntity.ok(EquipmentCatalog.getCatalog(resolved));
    }

    @GetMapping("/injuries")
    @Operation(summary = "Lista os 13 protocolos fisioterapêuticos de lesões com contraindicações, músculos protetores e impacto na IA")
    public ResponseEntity<List<InjuryProtocolView>> listInjuries(
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage
    ) {
        AppLanguage resolved = resolveLanguage(lang, acceptLanguage);
        return ResponseEntity.ok(InjuryRehabCatalog.getAll(resolved));
    }

    @GetMapping("/sports")
    @Operation(summary = "Lista os 12 principais esportes do Brasil com demandas físicas, músculos protetores e recomendações de treino")
    public ResponseEntity<List<SportProfileView>> listSports(
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage
    ) {
        AppLanguage resolved = resolveLanguage(lang, acceptLanguage);
        return ResponseEntity.ok(SportsPerformanceCatalog.getAllViews(resolved));
    }

    private static AppLanguage resolveLanguage(String langParam, String acceptLanguage) {
        if (langParam != null && !langParam.isBlank()) {
            return AppLanguage.fromCode(langParam);
        }
        return AppLanguage.fromCode(acceptLanguage);
    }
}
