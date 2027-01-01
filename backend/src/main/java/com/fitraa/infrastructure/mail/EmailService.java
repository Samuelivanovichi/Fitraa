package com.fitraa.infrastructure.mail;

import com.fitraa.application.auth.port.EmailSenderPort;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.infrastructure.config.MailProperties;
import jakarta.mail.internet.MimeMessage;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class EmailService implements EmailSenderPort {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final MailProperties mailProperties;
    private final JavaMailSender mailSender;

    public EmailService(
            MailProperties mailProperties,
            @Autowired(required = false) JavaMailSender mailSender
    ) {
        this.mailProperties = mailProperties;
        this.mailSender = mailSender;
    }

    @Override
    public void sendPasswordResetEmail(
            String recipientEmail,
            String recipientName,
            String rawResetToken,
            AppLanguage language
    ) {
        AppLanguage lang = language != null ? language : AppLanguage.PT_BR;
        String encodedToken = URLEncoder.encode(rawResetToken, StandardCharsets.UTF_8);
        String resetLink = mailProperties.resolvedFrontendUrl() + "/reset-password?token=" + encodedToken;
        String safeName = escapeHtml(resolveDisplayName(recipientName));

        String subject = switch (lang) {
            case PT_BR -> "FITRAA — Redefinição de senha";
            case EN -> "FITRAA — Reset your password";
            case ES -> "FITRAA — Restablece tu contraseña";
        };
        String plainText = buildResetPlainText(lang, resolveDisplayName(recipientName), resetLink);
        String htmlBody = buildBrandedHtml(
                lang,
                switch (lang) {
                    case PT_BR -> "Redefinir sua senha";
                    case EN -> "Reset your password";
                    case ES -> "Restablece tu contraseña";
                },
                switch (lang) {
                    case PT_BR -> "Olá, <strong>" + safeName + "</strong>. Recebemos um pedido para redefinir a senha da sua conta FITRAA. O link abaixo expira em 30 minutos e pode ser usado apenas uma vez.";
                    case EN -> "Hi <strong>" + safeName + "</strong>. We received a request to reset your FITRAA account password. The link below expires in 30 minutes and can only be used once.";
                    case ES -> "Hola, <strong>" + safeName + "</strong>. Recibimos una solicitud para restablecer la contraseña de tu cuenta FITRAA. El enlace expira en 30 minutos y es de un solo uso.";
                },
                resetLink,
                switch (lang) {
                    case PT_BR -> "Criar nova senha";
                    case EN -> "Create new password";
                    case ES -> "Crear nueva contraseña";
                },
                switch (lang) {
                    case PT_BR -> "Se você não solicitou essa alteração, ignore este e-mail — sua senha atual permanece protegida.";
                    case EN -> "If you did not request this change, ignore this email — your current password remains safe.";
                    case ES -> "Si no solicitaste este cambio, ignora este correo — tu contraseña actual sigue protegida.";
                }
        );

        if (!mailProperties.isSmtpConfigured() || mailSender == null) {
            if (mailProperties.devLogResetLink()) {
                log.info("SMTP not ready (configure FITRAA_MAIL_PASSWORD in .env). Dev password reset link for '{}': {}",
                        recipientEmail, resetLink);
            } else {
                log.info("SMTP not ready (set Gmail App Password in FITRAA_MAIL_PASSWORD). Password reset email skipped for domain='{}' (token redacted).",
                        extractDomain(recipientEmail));
            }
            return;
        }

        // Dispatch asynchronously to eliminate forgot-password timing-based email enumeration oracle
        java.util.concurrent.CompletableFuture.runAsync(() ->
                dispatchMimeMessage("password-reset", recipientEmail, subject, plainText, htmlBody)
        );
    }

    @Override
    public void sendWelcomeEmail(String recipientEmail, String recipientName, AppLanguage language) {
        if (!mailProperties.isSmtpConfigured() || mailSender == null) {
            return;
        }
        AppLanguage lang = language != null ? language : AppLanguage.PT_BR;
        String displayName = resolveDisplayName(recipientName);
        String safeName = escapeHtml(displayName);
        String appLink = mailProperties.resolvedFrontendUrl() + "/today";

        String subject = switch (lang) {
            case PT_BR -> "Bem-vindo ao FITRAA — Sua ficha técnica e evolução começam hoje";
            case EN -> "Welcome to FITRAA — Your training telemetry starts today";
            case ES -> "Bienvenido a FITRAA — Tu evolución de entrenamiento comienza hoy";
        };
        String plainText = switch (lang) {
            case PT_BR -> """
                    Olá, %s!

                    Sua conta no FITRAA está ativa. Complete sua ficha técnica para gerar uma rotina personalizada com acompanhamento automático de cargas, repetições e evolução.

                    Abrir o FITRAA: %s

                    Equipe FITRAA
                    """.formatted(displayName, appLink);
            case EN -> """
                    Hi %s,

                    Your FITRAA account is ready. Complete your athlete profile to build a tailored program with automatic progressive overload coaching and workout telemetry.

                    Open FITRAA: %s

                    FITRAA Team
                    """.formatted(displayName, appLink);
            case ES -> """
                    ¡Hola, %s!

                    Tu cuenta FITRAA está lista. Completa tu ficha técnica para crear una rutina personalizada con seguimiento automático de cargas y progresión.

                    Abrir FITRAA: %s

                    Equipo FITRAA
                    """.formatted(displayName, appLink);
        };
        String htmlBody = buildBrandedHtml(
                lang,
                switch (lang) {
                    case PT_BR -> "Sua conta FITRAA está pronta";
                    case EN -> "Your FITRAA account is ready";
                    case ES -> "Tu cuenta FITRAA está lista";
                },
                switch (lang) {
                    case PT_BR -> "Olá, <strong>" + safeName + "</strong>. Bem-vindo ao FITRAA! Agora você tem acesso ao catálogo completo com 1.324 exercícios animados, cronômetro adaptativo, gerador científico de rotinas e acompanhamento inteligente de progressão de cargas.";
                    case EN -> "Hi <strong>" + safeName + "</strong>. Welcome to FITRAA! You now have full access to 1,324 animated exercises, adaptive training timers, scientific workout prescription, and intelligent progressive overload coaching.";
                    case ES -> "Hola, <strong>" + safeName + "</strong>. ¡Bienvenido a FITRAA! Ahora tienes acceso a 1.324 ejercicios animados, cronómetro adaptativo, generador científico de rutinas y coach inteligente de progresión.";
                },
                appLink,
                switch (lang) {
                    case PT_BR -> "Abrir meu treino";
                    case EN -> "Open my workout";
                    case ES -> "Abrir mi entrenamiento";
                },
                switch (lang) {
                    case PT_BR -> "Se você não criou esta conta, basta ignorar este e-mail.";
                    case EN -> "If you did not create this account, you can safely ignore this email.";
                    case ES -> "Si no creaste esta cuenta, puedes ignorar este correo con seguridad.";
                }
        );

        CompletableFuture.runAsync(() -> dispatchMimeMessage("welcome", recipientEmail, subject, plainText, htmlBody));
    }

    @Override
    public void sendPasswordChangedEmail(String recipientEmail, String recipientName, AppLanguage language) {
        if (!mailProperties.isSmtpConfigured() || mailSender == null) {
            return;
        }
        AppLanguage lang = language != null ? language : AppLanguage.PT_BR;
        String displayName = resolveDisplayName(recipientName);
        String safeName = escapeHtml(displayName);
        String recoveryLink = mailProperties.resolvedFrontendUrl() + "/forgot-password";

        String subject = switch (lang) {
            case PT_BR -> "FITRAA — Alerta de segurança: sua senha foi alterada";
            case EN -> "FITRAA — Security alert: your password was changed";
            case ES -> "FITRAA — Alerta de seguridad: tu contraseña ha sido cambiada";
        };
        String plainText = switch (lang) {
            case PT_BR -> """
                    Olá, %s!

                    A senha da sua conta FITRAA acabou de ser alterada e todas as sessões anteriores foram encerradas por segurança.
                    Se não foi você quem realizou essa alteração, redefina sua senha imediatamente em: %s

                    Equipe FITRAA
                    """.formatted(displayName, recoveryLink);
            case EN -> """
                    Hi %s,

                    Your FITRAA account password was just changed and all prior sessions were revoked for security.
                    If you did not make this change, reset your password immediately at: %s

                    FITRAA Team
                    """.formatted(displayName, recoveryLink);
            case ES -> """
                    ¡Hola, %s!

                    La contraseña de tu cuenta FITRAA acaba de cambiar y todas las sesiones anteriores fueron cerradas por seguridad.
                    Si no realizaste este cambio, restablece tu contraseña de inmediato en: %s

                    Equipo FITRAA
                    """.formatted(displayName, recoveryLink);
        };
        String htmlBody = buildBrandedHtml(
                lang,
                switch (lang) {
                    case PT_BR -> "Sua senha foi alterada";
                    case EN -> "Your password was changed";
                    case ES -> "Tu contraseña fue modificada";
                },
                switch (lang) {
                    case PT_BR -> "Olá, <strong>" + safeName + "</strong>. Confirmamos que a senha da sua conta FITRAA foi atualizada com sucesso e todas as sessões antigas foram desconectadas.";
                    case EN -> "Hi <strong>" + safeName + "</strong>. This confirms your FITRAA account password was updated and all previous sessions were signed out.";
                    case ES -> "Hola, <strong>" + safeName + "</strong>. Confirmamos que la contraseña de tu cuenta FITRAA se actualizó y se cerraron todas las sesiones anteriores.";
                },
                recoveryLink,
                switch (lang) {
                    case PT_BR -> "Não fui eu — proteger conta";
                    case EN -> "Not me — secure account";
                    case ES -> "No fui yo — proteger cuenta";
                },
                switch (lang) {
                    case PT_BR -> "Se você mesmo fez essa alteração, nenhuma ação adicional é necessária.";
                    case EN -> "If you made this change yourself, no further action is needed.";
                    case ES -> "Si realizaste este cambio tú mismo, no es necesario hacer nada más.";
                }
        );

        CompletableFuture.runAsync(() -> dispatchMimeMessage("password-changed", recipientEmail, subject, plainText, htmlBody, null));
    }

    @Override
    public void sendSupportTicketEmails(
            UUID ticketId,
            String userEmail,
            String userName,
            String category,
            String subject,
            String message,
            AppLanguage language
    ) {
        if (!mailProperties.isSmtpConfigured() || mailSender == null) {
            log.info("SMTP not ready (configure FITRAA_MAIL_PASSWORD). Support ticket {} saved in database without email dispatch.", ticketId);
            return;
        }
        AppLanguage lang = language != null ? language : AppLanguage.PT_BR;
        String shortCode = ticketId.toString().substring(0, 8).toUpperCase();
        String displayName = resolveDisplayName(userName);
        String safeName = escapeHtml(displayName);
        String safeEmail = escapeHtml(userEmail);
        String safeCategory = escapeHtml(category);
        String safeSubject = escapeHtml(subject);
        String safeMessage = escapeHtml(message).replace("\n", "<br/>");
        String supportInbox = mailProperties.resolvedSupportInbox();

        String teamSubject = "[FITRAA Suporte #" + shortCode + "] (" + category + ") " + subject;
        String teamPlain = """
                Novo chamado de suporte FITRAA (#%s)

                Usuário: %s <%s>
                Categoria: %s
                Assunto: %s

                Mensagem:
                %s

                Responda diretamente a este e-mail para falar com o usuário (Reply-To configurado).
                """.formatted(shortCode, displayName, userEmail, category, subject, message);
        String teamHtml = """
                <!DOCTYPE html>
                <html lang="pt-BR">
                <body style="margin:0;padding:24px;background-color:#0b0c10;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;color:#f3f4f6;">
                  <div style="max-width:560px;margin:0 auto;background:#14161d;border:1px solid #262936;border-radius:18px;padding:28px;">
                    <div style="font-size:18px;font-weight:800;letter-spacing:0.12em;color:#e11d48;margin-bottom:14px;">FITRAA SUPORTE · #%s</div>
                    <h2 style="margin:0 0 12px 0;font-size:19px;color:#ffffff;">%s</h2>
                    <p style="margin:0 0 8px 0;font-size:13px;color:#9ca3af;"><strong>Atleta:</strong> %s (%s)</p>
                    <p style="margin:0 0 18px 0;font-size:13px;color:#9ca3af;"><strong>Categoria:</strong> %s</p>
                    <div style="background:#0b0c10;border:1px solid #262936;border-radius:12px;padding:16px;font-size:14px;line-height:1.6;color:#e5e7eb;">%s</div>
                    <p style="margin:18px 0 0 0;font-size:12px;color:#9ca3af;">Clique em <strong>Responder</strong> no Gmail para responder diretamente para %s.</p>
                  </div>
                </body>
                </html>
                """.formatted(shortCode, safeSubject, safeName, safeEmail, safeCategory, safeMessage, safeEmail);

        String userSubject = switch (lang) {
            case EN -> "FITRAA Support #" + shortCode + " — We received your message";
            case ES -> "Soporte FITRAA #" + shortCode + " — Recibimos tu mensaje";
            case PT_BR -> "Suporte FITRAA #" + shortCode + " — Recebemos sua mensagem";
        };
        String userPlain = switch (lang) {
            case EN -> """
                    Hi %s,

                    We received your support request (#%s) with subject "%s".
                    Our team at %s will reply directly to this email as soon as possible.

                    FITRAA Support
                    """.formatted(displayName, shortCode, subject, supportInbox);
            case ES -> """
                    Hola %s,

                    Recibimos tu solicitud de soporte (#%s) con el asunto "%s".
                    Nuestro equipo en %s te responderá directamente a este correo lo antes posible.

                    Soporte FITRAA
                    """.formatted(displayName, shortCode, subject, supportInbox);
            case PT_BR -> """
                    Olá, %s!

                    Recebemos sua mensagem para o suporte FITRAA (protocolo #%s) com o assunto "%s".
                    Nossa equipe (%s) vai responder diretamente para este e-mail o quanto antes.

                    Equipe FITRAA
                    """.formatted(displayName, shortCode, subject, supportInbox);
        };
        String userHtml = buildBrandedHtml(
                lang,
                switch (lang) {
                    case EN -> "Support request #" + shortCode + " received";
                    case ES -> "Solicitud #" + shortCode + " recibida";
                    case PT_BR -> "Chamado #" + shortCode + " recebido";
                },
                switch (lang) {
                    case EN -> "Hi <strong>" + safeName + "</strong>, we received your message about <strong>" + safeSubject + "</strong>. Our support team will reply directly to this email.";
                    case ES -> "Hola <strong>" + safeName + "</strong>, recibimos tu mensaje sobre <strong>" + safeSubject + "</strong>. Nuestro equipo te responderá directamente a este correo.";
                    case PT_BR -> "Olá, <strong>" + safeName + "</strong>. Recebemos sua mensagem sobre <strong>" + safeSubject + "</strong>. Responderemos diretamente neste e-mail assim que possível.";
                },
                mailProperties.resolvedFrontendUrl() + "/settings",
                switch (lang) {
                    case EN -> "Open FITRAA";
                    case ES -> "Abrir FITRAA";
                    case PT_BR -> "Abrir o FITRAA";
                },
                switch (lang) {
                    case EN -> "Official support channel: " + escapeHtml(supportInbox);
                    case ES -> "Canal oficial de soporte: " + escapeHtml(supportInbox);
                    case PT_BR -> "Canal oficial de suporte: " + escapeHtml(supportInbox);
                }
        );

        CompletableFuture.runAsync(() -> {
            dispatchMimeMessage("support-team", supportInbox, teamSubject, teamPlain, teamHtml, userEmail);
            dispatchMimeMessage("support-receipt", userEmail, userSubject, userPlain, userHtml, supportInbox);
        });
    }

    @Override
    public void sendModerationReportEmail(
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
        if (!mailProperties.isSmtpConfigured() || mailSender == null) {
            log.info("SMTP not ready. Moderation ticket {} saved in database without email dispatch.", ticketId);
            return;
        }
        String shortCode = ticketId.toString().substring(0, 8).toUpperCase();
        String supportInbox = mailProperties.resolvedSupportInbox();
        String safeReporter = escapeHtml(resolveDisplayName(reporterName));
        String safeReporterEmail = escapeHtml(reporterEmail == null ? "" : reporterEmail);
        String safeReported = escapeHtml(resolveDisplayName(reportedUserName));
        String safeCategory = escapeHtml(reasonCategory == null ? "OUTRO" : reasonCategory);
        String safePostType = escapeHtml(postType == null ? "FEED" : postType);
        String safeCaption = (postCaption == null || postCaption.isBlank())
                ? "<em>(sem legenda)</em>"
                : escapeHtml(postCaption).replace("\n", "<br/>");
        String safeTicketText = escapeHtml(ticketContent == null ? "" : ticketContent).replace("\n", "<br/>");
        String safeMediaUrl = escapeHtml(evidenceMediaUrl == null ? "" : evidenceMediaUrl);
        boolean hasInlineImage = evidenceImageBytes != null && evidenceImageBytes.length > 0;

        String subject = "[FITRAA DENÚNCIA #" + shortCode + "] (" + reasonCategory + " · " + postType + ")";
        String plain = """
                Nova denúncia de conteúdo no FITRAA (Ticket #%s)

                Denunciante: %s <%s>
                Autor denunciado: %s (ID: %s)
                Tipo de publicação: %s (Post ID: %s)
                Motivo: %s

                Texto/Legenda da imagem:
                %s

                Conteúdo do ticket (relato do denunciante):
                %s

                Imagem anexada a este e-mail (URL de referência: %s).
                """.formatted(
                shortCode,
                resolveDisplayName(reporterName),
                reporterEmail == null ? "" : reporterEmail,
                resolveDisplayName(reportedUserName),
                reportedUserId,
                postType,
                postId,
                reasonCategory,
                (postCaption == null || postCaption.isBlank()) ? "(sem legenda)" : postCaption,
                ticketContent == null ? "" : ticketContent,
                evidenceMediaUrl == null ? "(anexada)" : evidenceMediaUrl
        );

        String imageBlockHtml = hasInlineImage
                ? "<div style=\"margin-top:16px;\"><p style=\"margin:0 0 8px 0;font-size:12px;color:#9ca3af;\"><strong>Imagem denunciada (preservada como evidência):</strong></p><img src=\"cid:reported-evidence\" alt=\"Evidência\" style=\"max-width:100%;max-height:420px;border-radius:12px;border:1px solid #262936;\"/></div>"
                : "<p style=\"margin-top:14px;font-size:12px;color:#9ca3af;\">URL da imagem: " + safeMediaUrl + "</p>";

        String html = """
                <!DOCTYPE html>
                <html lang="pt-BR">
                <body style="margin:0;padding:24px;background-color:#0b0c10;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;color:#f3f4f6;">
                  <div style="max-width:600px;margin:0 auto;background:#14161d;border:1px solid #262936;border-radius:18px;padding:28px;">
                    <div style="font-size:16px;font-weight:800;letter-spacing:0.12em;color:#ef4444;margin-bottom:12px;">FITRAA MODERAÇÃO · TICKET #%s</div>
                    <h2 style="margin:0 0 12px 0;font-size:19px;color:#ffffff;">Denúncia de %s (%s)</h2>
                    <p style="margin:0 0 6px 0;font-size:13px;color:#9ca3af;"><strong>Denunciante:</strong> %s (%s)</p>
                    <p style="margin:0 0 6px 0;font-size:13px;color:#9ca3af;"><strong>Autor denunciado:</strong> %s (<code>%s</code>)</p>
                    <p style="margin:0 0 16px 0;font-size:13px;color:#9ca3af;"><strong>Post ID:</strong> <code>%s</code></p>
                    <div style="background:#0b0c10;border:1px solid #262936;border-radius:12px;padding:14px;margin-bottom:12px;">
                      <div style="font-size:11px;font-weight:700;color:#9ca3af;margin-bottom:4px;">TEXTO DA IMAGEM</div>
                      <div style="font-size:14px;line-height:1.5;color:#e5e7eb;">%s</div>
                    </div>
                    <div style="background:#0b0c10;border:1px solid #ef444466;border-radius:12px;padding:14px;">
                      <div style="font-size:11px;font-weight:700;color:#fca5a5;margin-bottom:4px;">CONTEÚDO DO TICKET</div>
                      <div style="font-size:14px;line-height:1.6;color:#ffffff;">%s</div>
                    </div>
                    %s
                  </div>
                </body>
                </html>
                """.formatted(
                shortCode,
                safePostType,
                safeCategory,
                safeReporter,
                safeReporterEmail,
                safeReported,
                reportedUserId,
                postId,
                safeCaption,
                safeTicketText,
                imageBlockHtml
        );

        String contentType = (evidenceContentType == null || evidenceContentType.isBlank())
                ? "image/jpeg"
                : evidenceContentType;
        String fileName = (evidenceFilename == null || evidenceFilename.isBlank())
                ? "evidencia-" + shortCode + ".jpg"
                : evidenceFilename;

        CompletableFuture.runAsync(() -> {
            try {
                MimeMessage message = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
                String fromAddress = mailProperties.resolvedFrom();
                if (fromAddress.contains("<")) {
                    helper.setFrom(fromAddress);
                } else {
                    helper.setFrom(fromAddress, "FITRAA Moderação");
                }
                if (reporterEmail != null && !reporterEmail.isBlank()) {
                    helper.setReplyTo(reporterEmail.trim());
                }
                helper.setTo(supportInbox);
                helper.setSubject(subject);
                helper.setText(plain, html);
                if (hasInlineImage) {
                    helper.addInline("reported-evidence", new ByteArrayResource(evidenceImageBytes), contentType);
                    helper.addAttachment(fileName, new ByteArrayResource(evidenceImageBytes), contentType);
                }
                mailSender.send(message);
                log.info("Moderation ticket {} dispatched to support inbox.", ticketId);
            } catch (Exception ex) {
                log.error("Failed to dispatch moderation report email for ticket {}: {}", ticketId, ex.getMessage());
            }
        });
    }

    private void dispatchMimeMessage(
            String emailType,
            String recipientEmail,
            String subject,
            String plainText,
            String htmlBody
    ) {
        dispatchMimeMessage(emailType, recipientEmail, subject, plainText, htmlBody, null);
    }

    private void dispatchMimeMessage(
            String emailType,
            String recipientEmail,
            String subject,
            String plainText,
            String htmlBody,
            String replyTo
    ) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            String fromAddress = mailProperties.resolvedFrom();
            if (fromAddress.contains("<")) {
                helper.setFrom(fromAddress);
            } else {
                helper.setFrom(fromAddress, "FITRAA");
            }
            if (replyTo != null && !replyTo.isBlank()) {
                helper.setReplyTo(replyTo.trim());
            }
            helper.setTo(recipientEmail);
            helper.setSubject(subject);
            helper.setText(plainText, htmlBody);
            mailSender.send(message);
            log.info("Email '{}' dispatched via SMTP to domain='{}'.", emailType, extractDomain(recipientEmail));
        } catch (Exception ex) {
            log.error("Failed to dispatch '{}' email via SMTP to domain='{}': {}",
                    emailType, extractDomain(recipientEmail), ex.getMessage());
        }
    }

    private static String buildResetPlainText(AppLanguage lang, String displayName, String resetLink) {
        return switch (lang) {
            case PT_BR -> """
                    Olá, %s!

                    Recebemos uma solicitação para redefinir a senha da sua conta FITRAA.
                    Acesse o link abaixo para criar uma nova senha (válido por 30 minutos):

                    %s

                    Se você não solicitou esta alteração, ignore este e-mail com segurança.

                    Equipe FITRAA
                    """.formatted(displayName, resetLink);
            case EN -> """
                    Hi %s,

                    We received a request to reset your FITRAA account password.
                    Open the link below to set a new password (valid for 30 minutes):

                    %s

                    If you did not request this change, you can safely ignore this email.

                    FITRAA Team
                    """.formatted(displayName, resetLink);
            case ES -> """
                    ¡Hola, %s!

                    Recibimos una solicitud para restablecer la contraseña de tu cuenta FITRAA.
                    Abre el siguiente enlace para crear una nueva contraseña (válido por 30 minutos):

                    %s

                    Si no solicitaste este cambio, puedes ignorar este correo de forma segura.

                    Equipo FITRAA
                    """.formatted(displayName, resetLink);
        };
    }

    private static String buildBrandedHtml(
            AppLanguage lang,
            String headline,
            String intro,
            String actionUrl,
            String ctaLabel,
            String footer
    ) {
        return """
                <!DOCTYPE html>
                <html lang="%s">
                <body style="margin:0;padding:24px;background-color:#0b0c10;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;color:#f3f4f6;">
                  <div style="max-width:520px;margin:0 auto;background:#14161d;border:1px solid #262936;border-radius:18px;padding:32px;">
                    <div style="font-size:20px;font-weight:800;letter-spacing:0.12em;color:#e11d48;margin-bottom:20px;">FITRAA</div>
                    <h1 style="margin:0 0 12px 0;font-size:22px;color:#ffffff;">%s</h1>
                    <p style="margin:0 0 24px 0;line-height:1.6;color:#d1d5db;font-size:15px;">%s</p>
                    <a href="%s" style="display:inline-block;background:#e11d48;color:#ffffff;text-decoration:none;font-weight:700;padding:13px 24px;border-radius:12px;font-size:15px;">%s</a>
                    <p style="margin:24px 0 0 0;font-size:12px;line-height:1.5;color:#9ca3af;">%s</p>
                  </div>
                </body>
                </html>
                """.formatted(lang.code(), headline, intro, actionUrl, ctaLabel, footer);
    }

    private static String resolveDisplayName(String name) {
        return (name == null || name.isBlank()) ? "Atleta" : name.trim();
    }

    private static String escapeHtml(String input) {
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String extractDomain(String email) {
        if (email == null) {
            return "unknown";
        }
        int at = email.indexOf('@');
        return at >= 0 && at < email.length() - 1 ? email.substring(at + 1) : "unknown";
    }
}
