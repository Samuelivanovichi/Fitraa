package com.fitraa.application.support;

import com.fitraa.application.auth.port.EmailSenderPort;
import com.fitraa.domain.exception.BadRequestException;
import com.fitraa.domain.exception.ResourceNotFoundException;
import com.fitraa.domain.model.User;
import com.fitraa.domain.repository.UserRepository;
import com.fitraa.infrastructure.config.MailProperties;
import com.fitraa.infrastructure.persistence.entity.SupportTicketJpaEntity;
import com.fitraa.infrastructure.persistence.repository.SupportTicketJpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SupportService {

    private static final Set<String> ALLOWED_CATEGORIES = Set.of(
            "BUG", "TREINO", "CONTA", "SUGESTAO", "LGPD", "OUTRO"
    );

    private final SupportTicketJpaRepository ticketRepository;
    private final UserRepository userRepository;
    private final EmailSenderPort emailSenderPort;
    private final MailProperties mailProperties;

    public SupportService(
            SupportTicketJpaRepository ticketRepository,
            UserRepository userRepository,
            EmailSenderPort emailSenderPort,
            MailProperties mailProperties
    ) {
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.emailSenderPort = emailSenderPort;
        this.mailProperties = mailProperties;
    }

    @Transactional
    public SupportTicketView createTicket(UUID userId, String rawCategory, String rawSubject, String rawMessage) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));

        String category = (rawCategory == null || rawCategory.isBlank())
                ? "OUTRO"
                : rawCategory.trim().toUpperCase();
        if (!ALLOWED_CATEGORIES.contains(category)) {
            category = "OUTRO";
        }
        String subject = rawSubject == null ? "" : rawSubject.trim();
        String message = rawMessage == null ? "" : rawMessage.trim();
        if (subject.length() < 3 || subject.length() > 160) {
            throw new BadRequestException("invalid-subject", "Informe um assunto entre 3 e 160 caracteres.");
        }
        if (message.length() < 10 || message.length() > 3000) {
            throw new BadRequestException("invalid-message", "Escreva uma mensagem entre 10 e 3000 caracteres.");
        }

        UUID ticketId = UUID.randomUUID();
        Instant now = Instant.now();
        SupportTicketJpaEntity saved = ticketRepository.save(new SupportTicketJpaEntity(
                ticketId,
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                category,
                subject,
                message,
                "OPEN",
                now
        ));

        emailSenderPort.sendSupportTicketEmails(
                saved.getId(),
                user.getEmail(),
                user.getFullName(),
                category,
                subject,
                message,
                user.getAppLanguage()
        );

        return toView(saved);
    }

    @Transactional(readOnly = true)
    public List<SupportTicketView> listMyTickets(UUID userId) {
        return ticketRepository.findTop20ByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toView)
                .toList();
    }

    public String supportEmailAddress() {
        return mailProperties.resolvedSupportInbox();
    }

    private SupportTicketView toView(SupportTicketJpaEntity e) {
        String protocol = e.getId().toString().substring(0, 8).toUpperCase();
        return new SupportTicketView(
                e.getId(),
                protocol,
                e.getCategory(),
                e.getSubject(),
                e.getMessage(),
                e.getStatus(),
                mailProperties.resolvedSupportInbox(),
                e.getCreatedAt()
        );
    }

    public record SupportTicketView(
            UUID id,
            String protocol,
            String category,
            String subject,
            String message,
            String status,
            String supportEmail,
            Instant createdAt
    ) {
    }
}
