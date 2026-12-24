package com.fitraa.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "fitraa.mail")
public record MailProperties(
        String host,
        String username,
        String password,
        String from,
        String supportInbox,
        String frontendUrl,
        boolean devLogResetLink
) {
    public boolean isSmtpConfigured() {
        if (host == null || host.isBlank()) {
            return false;
        }
        if (username == null || username.isBlank()) {
            return false;
        }
        if (password == null || password.isBlank()) {
            return false;
        }
        String normalizedPass = password.trim().toUpperCase();
        return !normalizedPass.startsWith("COLOQUE_") && !normalizedPass.startsWith("YOUR_");
    }

    public String resolvedFrom() {
        return (from != null && !from.isBlank()) ? from.trim() : "FITRAA <fitraa.suporte.oficial@gmail.com>";
    }

    public String resolvedSupportInbox() {
        return (supportInbox != null && !supportInbox.isBlank()) ? supportInbox.trim() : "fitraa.suporte.oficial@gmail.com";
    }

    public String resolvedFrontendUrl() {
        String url = (frontendUrl != null && !frontendUrl.isBlank()) ? frontendUrl.trim() : "http://localhost:3000";
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
