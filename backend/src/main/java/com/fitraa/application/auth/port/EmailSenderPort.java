package com.fitraa.application.auth.port;

import com.fitraa.domain.model.AppLanguage;
import java.util.UUID;

public interface EmailSenderPort {

    void sendPasswordResetEmail(String recipientEmail, String recipientName, String rawResetToken, AppLanguage language);

    default void sendWelcomeEmail(String recipientEmail, String recipientName, AppLanguage language) {
        // Optional hook
    }

    default void sendPasswordChangedEmail(String recipientEmail, String recipientName, AppLanguage language) {
        // Optional hook
    }

    default void sendSupportTicketEmails(
            UUID ticketId,
            String userEmail,
            String userName,
            String category,
            String subject,
            String message,
            AppLanguage language
    ) {
        // Optional hook
    }

    default void sendModerationReportEmail(
            UUID ticketId,
            String reporterName,
            String reporterEmail,
            UUID reportedUserId,
            String reportedUserName,
            UUID postId,
            String postType,
            String reasonCategory,
            String ticketContent,
            String postCaption,
            String evidenceMediaUrl,
            byte[] evidenceImageBytes,
            String evidenceContentType,
            String evidenceFilename
    ) {
        // Optional hook
    }
}
