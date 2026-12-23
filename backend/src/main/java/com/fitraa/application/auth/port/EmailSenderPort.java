package com.fitraa.application.auth.port;

import com.fitraa.domain.model.AppLanguage;

public interface EmailSenderPort {

    void sendPasswordResetEmail(String recipientEmail, String recipientName, String rawResetToken, AppLanguage language);

    default void sendWelcomeEmail(String recipientEmail, String recipientName, AppLanguage language) {
        // Optional hook
    }

    default void sendPasswordChangedEmail(String recipientEmail, String recipientName, AppLanguage language) {
        // Optional hook
    }
}
