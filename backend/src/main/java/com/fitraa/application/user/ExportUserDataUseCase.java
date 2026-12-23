package com.fitraa.application.user;

import com.fitraa.application.progress.ProgressOverviewView;
import com.fitraa.application.progress.UserProgressService;
import com.fitraa.application.routine.WorkoutSplitDetailView;
import com.fitraa.application.routine.WorkoutSplitService;
import com.fitraa.application.routine.WorkoutSplitSummaryView;
import com.fitraa.application.security.SecurityAuditService;
import com.fitraa.application.security.SecurityAuditService.SecurityAuditEventView;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * LGPD Art. 18, II & V — Right of Access and Data Portability.
 *
 * <p>Exports a complete machine-readable JSON archive of the authenticated user's
 * personal, biometric, health, consent, training, and security audit data.
 */
@Service
public class ExportUserDataUseCase {

    private final GetUserProfileUseCase getUserProfileUseCase;
    private final WorkoutSplitService workoutSplitService;
    private final UserProgressService userProgressService;
    private final SecurityAuditService securityAuditService;

    public ExportUserDataUseCase(
            GetUserProfileUseCase getUserProfileUseCase,
            WorkoutSplitService workoutSplitService,
            UserProgressService userProgressService,
            SecurityAuditService securityAuditService
    ) {
        this.getUserProfileUseCase = getUserProfileUseCase;
        this.workoutSplitService = workoutSplitService;
        this.userProgressService = userProgressService;
        this.securityAuditService = securityAuditService;
    }

    @Transactional(readOnly = true)
    public UserDataExportView execute(UUID authenticatedUserId) {
        return execute(authenticatedUserId, null, null);
    }

    @Transactional
    public UserDataExportView execute(UUID authenticatedUserId, String clientIp, String userAgent) {
        UserProfileResult profile = getUserProfileUseCase.execute(authenticatedUserId);
        List<WorkoutSplitSummaryView> summaries = workoutSplitService.listSplits(authenticatedUserId);
        List<WorkoutSplitDetailView> splits = summaries.stream()
                .map(s -> workoutSplitService.getSplit(authenticatedUserId, s.id()))
                .toList();
        ProgressOverviewView trainingSummary = userProgressService.getOverview(authenticatedUserId);
        List<SecurityAuditEventView> recentSecurityEvents =
                securityAuditService.listRecentForUser(authenticatedUserId, 25);

        securityAuditService.record(
                authenticatedUserId,
                authenticatedUserId.toString(),
                "DATA_EXPORTED",
                "SUCCESS",
                clientIp,
                userAgent,
                Map.of("basis", "LGPD_ART_18_V")
        );

        LgpdExportMetadata lgpd = new LgpdExportMetadata(
                "Lei nº 13.709/2018 (LGPD) — Art. 18, II e V",
                SecurityAuditService.CURRENT_LGPD_POLICY_VERSION,
                profile.lgpdConsentAcceptedAt(),
                profile.lgpdConsentVersion(),
                profile.healthDataConsentAcceptedAt(),
                List.of(
                        "Execução de contrato (Art. 7º, V)",
                        "Consentimento específico para dados de saúde (Art. 11º, I)"
                ),
                "Dados mantidos enquanto a conta estiver ativa; eliminação imediata via DELETE /api/v1/me."
        );

        return new UserDataExportView(
                Instant.now(),
                lgpd,
                profile,
                splits,
                trainingSummary,
                recentSecurityEvents
        );
    }

    public record LgpdExportMetadata(
            String legalReference,
            String currentPolicyVersion,
            Instant lgpdConsentAcceptedAt,
            String lgpdConsentVersion,
            Instant healthDataConsentAcceptedAt,
            List<String> legalBases,
            String retentionPolicy
    ) {
    }

    public record UserDataExportView(
            Instant exportedAt,
            LgpdExportMetadata lgpd,
            UserProfileResult profile,
            List<WorkoutSplitDetailView> splits,
            ProgressOverviewView trainingSummary,
            List<SecurityAuditEventView> recentSecurityEvents
    ) {
    }
}
