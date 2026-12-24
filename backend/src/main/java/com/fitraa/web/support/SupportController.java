package com.fitraa.web.support;

import com.fitraa.application.support.SupportService;
import com.fitraa.application.support.SupportService.SupportTicketView;
import com.fitraa.infrastructure.config.OpenApiConfig;
import com.fitraa.infrastructure.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/support")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@Tag(name = "Support", description = "Canal direto de comunicação entre usuário e equipe de suporte FITRAA")
public class SupportController {

    private final SupportService supportService;

    public SupportController(SupportService supportService) {
        this.supportService = supportService;
    }

    @PostMapping("/contact")
    @Operation(summary = "Abre um chamado de suporte e envia e-mail direto para fitraa.suporte.oficial@gmail.com com Reply-To do usuário")
    public ResponseEntity<SupportTicketView> createTicket(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody CreateSupportTicketRequest request
    ) {
        SupportTicketView created = supportService.createTicket(
                currentUser.userId(),
                request.category(),
                request.subject(),
                request.message()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/tickets")
    @Operation(summary = "Lista os últimos chamados de suporte abertos pelo usuário autenticado")
    public ResponseEntity<List<SupportTicketView>> listMyTickets(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(supportService.listMyTickets(currentUser.userId()));
    }

    public record CreateSupportTicketRequest(
            @Size(max = 40) String category,
            @NotBlank @Size(min = 3, max = 160) String subject,
            @NotBlank @Size(min = 10, max = 3000) String message
    ) {
    }
}
