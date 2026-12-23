package com.fitraa.web.calendar;

import com.fitraa.application.calendar.AnnualCalendarService;
import com.fitraa.application.calendar.AnnualCalendarView;
import com.fitraa.infrastructure.config.OpenApiConfig;
import com.fitraa.infrastructure.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/calendar")
@Tag(name = "Annual Calendar", description = "Geração e consulta do calendário anual de treinos do usuário autenticado")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
public class CalendarController {

    private final AnnualCalendarService annualCalendarService;

    public CalendarController(AnnualCalendarService annualCalendarService) {
        this.annualCalendarService = annualCalendarService;
    }

    @PostMapping("/generate")
    @Operation(summary = "Gera ou atualiza a projeção anual de treinos preservando dias concluídos e pulados")
    public ResponseEntity<AnnualCalendarView> generateCalendar(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam
            @Min(value = 2020, message = "Ano deve estar entre 2020 e 2100.")
            @Max(value = 2100, message = "Ano deve estar entre 2020 e 2100.") int year,
            @RequestParam(required = false) UUID splitId
    ) {
        AnnualCalendarView calendar = annualCalendarService.generateAnnualCalendar(
                currentUser.userId(),
                year,
                splitId
        );
        return ResponseEntity.ok(calendar);
    }

    @GetMapping
    @Operation(summary = "Retorna o calendário anual de 12 meses com status de cada dia")
    public ResponseEntity<AnnualCalendarView> getCalendar(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam
            @Min(value = 2020, message = "Ano deve estar entre 2020 e 2100.")
            @Max(value = 2100, message = "Ano deve estar entre 2020 e 2100.") int year
    ) {
        return ResponseEntity.ok(annualCalendarService.getAnnualCalendar(currentUser.userId(), year));
    }
}
