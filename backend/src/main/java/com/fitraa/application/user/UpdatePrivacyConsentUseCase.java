package com.fitraa.application.user;

import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.application.security.SecurityAuditService;
import com.fitraa.domain.exception.ResourceNotFoundException;
import com.fitraa.domain.model.User;
import com.fitraa.domain.repository.UserRepository;
import com.fitraa.domain.security.OwnershipGuard;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages explicit LGPD privacy and sensitive health-data consent (Art. 7º, I; Art. 8º; Art. 11º, I).
 */
@Service
public class UpdatePrivacyConsentUseCase {

    private final UserRepository userRepository;
    private final MediaStoragePort mediaStoragePort;
    private final SecurityAuditService securityAuditService;

    public UpdatePrivacyConsentUseCase(
            UserRepository userRepository,
            MediaStoragePort mediaStoragePort,
            SecurityAuditService securityAuditService
    ) {
        this.userRepository = userRepository;
        this.mediaStoragePort = mediaStoragePort;
        this.securityAuditService = securityAuditService;
    }

    @Transactional
    public UserProfileResult execute(
            UUID authenticatedUserId,
            boolean lgpdAccepted,
            boolean healthDataAccepted,
            String clientIp,
            String userAgent
    ) {
        User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        OwnershipGuard.assertOwnedBy(user.getId(), authenticatedUserId);

        Instant now = Instant.now();
        user.updatePrivacyConsent(
                lgpdAccepted,
                healthDataAccepted,
                SecurityAuditService.CURRENT_LGPD_POLICY_VERSION,
                now
        );
        User saved = userRepository.save(user);

        securityAuditService.record(
                saved.getId(),
                saved.getId().toString(),
                "CONSENT_UPDATED",
                "SUCCESS",
                clientIp,
                userAgent,
                Map.of(
                        "lgpdAccepted", lgpdAccepted,
                        "healthDataAccepted", healthDataAccepted,
                        "version", SecurityAuditService.CURRENT_LGPD_POLICY_VERSION
                )
        );

        return UserProfileResult.from(saved, mediaStoragePort.resolveUrl(saved.getAvatarObjectKey()));
    }
}
