package com.fitraa.web.sync;

import com.fitraa.application.sync.MobileSyncService;
import com.fitraa.application.sync.MobileSyncService.MobileBootstrapSyncView;
import com.fitraa.infrastructure.config.OpenApiConfig;
import com.fitraa.infrastructure.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sync")
@Tag(name = "Mobile Sync", description = "Sincronização em lote das rotinas e janela de treinos (±2 meses) para cache local offline")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class MobileSyncController {

    private final MobileSyncService mobileSyncService;

    public MobileSyncController(MobileSyncService mobileSyncService) {
        this.mobileSyncService = mobileSyncService;
    }

    @GetMapping("/bootstrap")
    @Operation(summary = "Retorna todas as rotinas, calendário anual e janela de treinos dos últimos e próximos 2 meses em uma única chamada")
    public ResponseEntity<MobileBootstrapSyncView> getBootstrapSync(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam(required = false) Integer year,
            @RequestParam(defaultValue = "62") int pastDays,
            @RequestParam(defaultValue = "62") int futureDays,
            @RequestParam(required = false) String zone
    ) {
        ZoneId zoneId = resolveZone(zone);
        LocalDate today = LocalDate.now(zoneId);
        int targetYear = year != null ? Math.max(2020, Math.min(2100, year)) : today.getYear();
        return ResponseEntity.ok(
                mobileSyncService.buildBootstrapSync(
                        currentUser.userId(),
                        today,
                        targetYear,
                        pastDays,
                        futureDays
                )
        );
    }

    private static ZoneId resolveZone(String zone) {
        if (zone == null || zone.isBlank()) {
            return ZoneId.of("America/Sao_Paulo");
        }
        try {
            return ZoneId.of(zone.trim());
        } catch (DateTimeException ex) {
            return ZoneId.of("America/Sao_Paulo");
        }
    }
}
