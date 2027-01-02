package com.fitraa.web.health;

import com.fitraa.application.health.GetSystemHealthUseCase;
import com.fitraa.application.health.SystemHealth;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/health")
@Tag(name = "Health", description = "Verificação de saúde da API e dependências de infraestrutura")
public class HealthController {

    private final GetSystemHealthUseCase getSystemHealthUseCase;

    public HealthController(GetSystemHealthUseCase getSystemHealthUseCase) {
        this.getSystemHealthUseCase = getSystemHealthUseCase;
    }

    @GetMapping
    @Operation(summary = "Verifica o status do back-end, PostgreSQL, Redis e MinIO")
    public ResponseEntity<HealthResponse> getHealth() {
        SystemHealth health = getSystemHealthUseCase.execute();
        HttpStatus status = health.isUp() ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status).body(HealthResponse.from(health));
    }

    @GetMapping("/live")
    @Operation(summary = "Sonda leve de disponibilidade do processo JVM (zero alocação externa)")
    public ResponseEntity<java.util.Map<String, String>> getLiveness() {
        return ResponseEntity.ok(java.util.Map.of("status", "UP"));
    }
}
