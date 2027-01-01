package com.fitraa.application.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitraa.application.auth.port.AccessTokenPort;
import com.fitraa.application.auth.port.EmailSenderPort;
import com.fitraa.application.auth.port.PasswordHasherPort;
import com.fitraa.application.auth.port.RefreshTokenGeneratorPort;
import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.application.security.SecurityAuditService;
import com.fitraa.application.user.UserProfileResult;
import com.fitraa.domain.exception.BadRequestException;
import com.fitraa.domain.exception.BusinessRuleException;
import com.fitraa.domain.exception.UnauthorizedException;
import com.fitraa.domain.model.RefreshToken;
import com.fitraa.domain.model.User;
import com.fitraa.domain.repository.RefreshTokenRepository;
import com.fitraa.domain.repository.UserRepository;
import com.fitraa.infrastructure.config.SecurityProperties;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Authenticates or registers a FITRAA user via a verified Google Identity Services ID Token.
 *
 * <p>Validates signature, issuer, expiration, email_verified, and exact audience (GOOGLE_CLIENT_ID)
 * against Google's official tokeninfo endpoint before issuing FITRAA's standard JWT + HttpOnly refresh cookie.
 */
@Service
public class GoogleAuthUseCase {

    private static final String GOOGLE_TOKENINFO_URL = "https://oauth2.googleapis.com/tokeninfo?id_token=";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordHasherPort passwordHasher;
    private final AccessTokenPort accessTokenPort;
    private final RefreshTokenGeneratorPort refreshTokenGenerator;
    private final MediaStoragePort mediaStoragePort;
    private final EmailSenderPort emailSender;
    private final SecurityAuditService securityAuditService;
    private final SecurityProperties securityProperties;
    private final ObjectMapper objectMapper;
    private final Duration refreshTokenTtl;
    private final TransactionTemplate writeTransaction;
    private final HttpClient httpClient;

    public GoogleAuthUseCase(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordHasherPort passwordHasher,
            AccessTokenPort accessTokenPort,
            RefreshTokenGeneratorPort refreshTokenGenerator,
            MediaStoragePort mediaStoragePort,
            EmailSenderPort emailSender,
            SecurityAuditService securityAuditService,
            SecurityProperties securityProperties,
            ObjectMapper objectMapper,
            TransactionTemplate transactionTemplate
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordHasher = passwordHasher;
        this.accessTokenPort = accessTokenPort;
        this.refreshTokenGenerator = refreshTokenGenerator;
        this.mediaStoragePort = mediaStoragePort;
        this.emailSender = emailSender;
        this.securityAuditService = securityAuditService;
        this.securityProperties = securityProperties;
        this.objectMapper = objectMapper;
        this.refreshTokenTtl = Duration.ofDays(securityProperties.jwt().refreshTokenTtlDays());
        this.writeTransaction = transactionTemplate;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public AuthSessionResult execute(GoogleAuthCommand command) {
        if (!securityProperties.isGoogleAuthConfigured()) {
            throw new BusinessRuleException(
                    "google-auth-not-configured",
                    "Login com Google ainda não está ativado neste servidor. Use seu e-mail e senha."
            );
        }
        if (command.idToken() == null || command.idToken().isBlank()) {
            throw new BadRequestException("missing-google-token", "Token do Google inválido.");
        }

        VerifiedGoogleIdentity identity = verifyGoogleIdToken(command.idToken().trim());
        String normalizedEmail = User.normalizeEmail(identity.email());

        Optional<User> existingOpt = userRepository.findByEmail(normalizedEmail);
        boolean isNewUser = existingOpt.isEmpty();

        String generatedPasswordHash = null;
        if (isNewUser) {
            // LGPD Art. 7º I & Art. 8º: explicit opt-in required for new Google accounts too
            if (!Boolean.TRUE.equals(command.lgpdConsentAccepted())) {
                throw new BadRequestException(
                        "lgpd-consent-required",
                        "Aceite a Política de Privacidade (LGPD) para criar sua conta com Google."
                );
            }
            byte[] randomBytes = new byte[32];
            SECURE_RANDOM.nextBytes(randomBytes);
            String randomSecret = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
            generatedPasswordHash = passwordHasher.hash(randomSecret);
        }

        String rawRefreshToken = refreshTokenGenerator.generateOpaqueToken();
        String refreshTokenHash = refreshTokenGenerator.hashToken(rawRefreshToken);
        final String finalPasswordHash = generatedPasswordHash;

        User user = writeTransaction.execute(status -> {
            Instant now = Instant.now();
            User resolved = userRepository.findByEmail(normalizedEmail).orElseGet(() -> {
                String safeName = sanitizeFullName(identity.fullName(), normalizedEmail);
                User created = User.registerNew(normalizedEmail, finalPasswordHash, safeName, now);
                boolean healthConsent = Boolean.TRUE.equals(command.healthDataConsentAccepted());
                created.updatePrivacyConsent(true, healthConsent, SecurityAuditService.CURRENT_LGPD_POLICY_VERSION, now);
                return userRepository.save(created);
            });

            RefreshToken refreshToken = RefreshToken.issue(
                    resolved.getId(),
                    refreshTokenHash,
                    UUID.randomUUID(),
                    now,
                    now.plus(refreshTokenTtl),
                    command.userAgent(),
                    command.ipAddress(),
                    command.mobileClient() ? "MOBILE" : "WEB"
            );
            refreshTokenRepository.save(refreshToken);
            return resolved;
        });

        AccessTokenPort.IssuedAccessToken accessToken = accessTokenPort.issue(user);
        securityAuditService.record(
                user.getId(),
                user.getId().toString(),
                isNewUser ? "GOOGLE_REGISTER_SUCCESS" : "GOOGLE_LOGIN_SUCCESS",
                "SUCCESS",
                command.ipAddress(),
                command.userAgent(),
                Map.of("provider", "google")
        );

        if (isNewUser) {
            emailSender.sendWelcomeEmail(user.getEmail(), user.getFullName(), user.getAppLanguage());
        }

        return new AuthSessionResult(
                accessToken.token(),
                accessToken.expiresInSeconds(),
                rawRefreshToken,
                UserProfileResult.from(user, mediaStoragePort.resolveUrl(user.getAvatarObjectKey()))
        );
    }

    VerifiedGoogleIdentity verifyGoogleIdToken(String idToken) {
        try {
            String encoded = URLEncoder.encode(idToken, StandardCharsets.UTF_8);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(GOOGLE_TOKENINFO_URL + encoded))
                    .timeout(Duration.ofSeconds(6))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new UnauthorizedException("Não foi possível validar sua conta Google. Tente novamente.");
            }
            return parseAndValidateTokenInfo(response.body(), securityProperties.googleClientId().trim(), Instant.now());
        } catch (UnauthorizedException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new UnauthorizedException("Falha ao validar login com Google. Tente novamente.");
        }
    }

    VerifiedGoogleIdentity parseAndValidateTokenInfo(String jsonBody, String expectedClientId, Instant now) {
        try {
            JsonNode node = objectMapper.readTree(jsonBody);
            String aud = node.path("aud").asText("");
            String iss = node.path("iss").asText("");
            String email = node.path("email").asText("");
            String emailVerified = node.path("email_verified").asText("");
            long expEpoch = node.path("exp").asLong(0L);
            String name = node.path("name").asText("");

            boolean audienceMatches = false;
            if (expectedClientId != null && !expectedClientId.isBlank()) {
                for (String candidate : expectedClientId.split(",")) {
                    if (!candidate.isBlank() && candidate.trim().equals(aud)) {
                        audienceMatches = true;
                        break;
                    }
                }
            }
            if (!audienceMatches) {
                throw new UnauthorizedException("Token Google inválido para este aplicativo.");
            }
            if (!"https://accounts.google.com".equals(iss) && !"accounts.google.com".equals(iss)) {
                throw new UnauthorizedException("Emissor do token Google inválido.");
            }
            if (!"true".equalsIgnoreCase(emailVerified) || email.isBlank()) {
                throw new UnauthorizedException("O e-mail da conta Google precisa estar verificado.");
            }
            if (expEpoch <= now.getEpochSecond()) {
                throw new UnauthorizedException("Sessão do Google expirada. Tente entrar novamente.");
            }
            return new VerifiedGoogleIdentity(email, name);
        } catch (UnauthorizedException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new UnauthorizedException("Resposta inválida na validação do Google.");
        }
    }

    private static String sanitizeFullName(String googleName, String email) {
        String candidate = googleName != null ? googleName.trim() : "";
        if (candidate.length() >= 2) {
            return candidate.length() > 120 ? candidate.substring(0, 120).trim() : candidate;
        }
        int at = email.indexOf('@');
        String prefix = at > 0 ? email.substring(0, at) : "Atleta";
        return prefix.length() >= 2 ? prefix : "Atleta FITRAA";
    }

    public record GoogleAuthCommand(
            String idToken,
            Boolean lgpdConsentAccepted,
            Boolean healthDataConsentAccepted,
            String userAgent,
            String ipAddress,
            boolean mobileClient
    ) {
        public GoogleAuthCommand(
                String idToken,
                Boolean lgpdConsentAccepted,
                String userAgent,
                String ipAddress
        ) {
            this(idToken, lgpdConsentAccepted, Boolean.FALSE, userAgent, ipAddress, false);
        }
    }

    record VerifiedGoogleIdentity(String email, String fullName) {
    }
}
