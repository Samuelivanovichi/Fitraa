package com.fitraa.infrastructure.security;

import com.fitraa.application.auth.port.AccessTokenPort;
import com.fitraa.domain.model.User;
import com.fitraa.infrastructure.config.SecurityProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class JwtAccessTokenAdapter implements AccessTokenPort {

    private static final String CLAIM_EMAIL = "email";
    private static final String CLAIM_TYPE = "type";
    private static final String CLAIM_IAT_MS = "iat_ms";
    private static final String TYPE_ACCESS = "access";

    private final SecretKey secretKey;
    private final String issuer;
    private final Duration accessTokenTtl;
    private final Clock clock;

    private static final String KNOWN_DEV_PLACEHOLDER =
            "change-this-to-a-strong-256-bit-random-secret-key-at-least-32-chars";

    @Autowired
    public JwtAccessTokenAdapter(SecurityProperties properties) {
        this(properties, Clock.systemUTC());
    }

    JwtAccessTokenAdapter(SecurityProperties properties, Clock clock) {
        SecurityProperties.Jwt jwtProps = properties.jwt();
        String rawSecret = jwtProps.secret() == null ? "" : jwtProps.secret();
        byte[] keyBytes = rawSecret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalStateException("fitraa.security.jwt.secret must be at least 32 bytes (256 bits)");
        }
        boolean productionCookieSecure = properties.cookie() != null && properties.cookie().secure();
        if (productionCookieSecure && KNOWN_DEV_PLACEHOLDER.equals(rawSecret)) {
            throw new IllegalStateException(
                    "Refusing to start in production (COOKIE_SECURE=true) with the default placeholder JWT_SECRET."
            );
        }
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
        this.issuer = jwtProps.issuer();
        this.accessTokenTtl = Duration.ofMinutes(jwtProps.accessTokenTtlMinutes());
        this.clock = clock;
    }

    @Override
    public IssuedAccessToken issue(User user) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(accessTokenTtl);
        String jti = UUID.randomUUID().toString();

        String token = Jwts.builder()
                .id(jti)
                .issuer(issuer)
                .subject(user.getId().toString())
                .claim(CLAIM_EMAIL, user.getEmail())
                .claim(CLAIM_TYPE, TYPE_ACCESS)
                .claim(CLAIM_IAT_MS, now.toEpochMilli())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(secretKey, Jwts.SIG.HS256)
                .compact();

        return new IssuedAccessToken(token, jti, now, expiresAt, accessTokenTtl.toSeconds());
    }

    @Override
    public Optional<VerifiedAccessToken> parseAndVerify(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(secretKey)
                    .requireIssuer(issuer)
                    .clock(() -> Date.from(clock.instant()))
                    .build()
                    .parseSignedClaims(rawToken)
                    .getPayload();

            if (!TYPE_ACCESS.equals(claims.get(CLAIM_TYPE, String.class))) {
                return Optional.empty();
            }

            String subject = claims.getSubject();
            String jti = claims.getId();
            String email = claims.get(CLAIM_EMAIL, String.class);
            Date expiration = claims.getExpiration();
            Date issuedAtDate = claims.getIssuedAt();
            Long iatMs = claims.get(CLAIM_IAT_MS, Long.class);

            if (subject == null || jti == null || jti.isBlank() || email == null || expiration == null) {
                return Optional.empty();
            }

            Instant issuedAt = iatMs != null
                    ? Instant.ofEpochMilli(iatMs)
                    : (issuedAtDate != null ? issuedAtDate.toInstant() : Instant.EPOCH);

            return Optional.of(new VerifiedAccessToken(
                    UUID.fromString(subject),
                    email,
                    jti,
                    issuedAt,
                    expiration.toInstant()
            ));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
