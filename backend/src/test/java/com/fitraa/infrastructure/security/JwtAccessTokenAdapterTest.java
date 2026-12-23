package com.fitraa.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fitraa.application.auth.port.AccessTokenPort;
import com.fitraa.domain.model.User;
import com.fitraa.infrastructure.config.SecurityProperties;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class JwtAccessTokenAdapterTest {

    private static final String VALID_SECRET = "super-secure-256-bit-test-secret-key-for-fitraa-unit-tests-1234";

    @Test
    void shouldIssueAndVerifyAccessTokenWith15MinuteTtl() {
        Instant fixedNow = Instant.parse("2026-12-16T18:00:00Z");
        Clock clock = Clock.fixed(fixedNow, ZoneOffset.UTC);
        JwtAccessTokenAdapter adapter = new JwtAccessTokenAdapter(buildProperties(VALID_SECRET, 15), clock);

        User user = User.registerNew("athlete@fitraa.app", "$argon2id$dummy", "Atleta Teste", fixedNow);
        AccessTokenPort.IssuedAccessToken issued = adapter.issue(user);

        assertThat(issued.expiresInSeconds()).isEqualTo(900L);
        assertThat(issued.expiresAt()).isEqualTo(fixedNow.plusSeconds(900));

        Optional<AccessTokenPort.VerifiedAccessToken> verifiedOpt = adapter.parseAndVerify(issued.token());
        assertThat(verifiedOpt).isPresent();
        AccessTokenPort.VerifiedAccessToken verified = verifiedOpt.get();
        assertThat(verified.userId()).isEqualTo(user.getId());
        assertThat(verified.email()).isEqualTo("athlete@fitraa.app");
        assertThat(verified.jti()).isEqualTo(issued.jti());
        assertThat(verified.issuedAt()).isEqualTo(fixedNow);
    }

    @Test
    void shouldRejectExpiredToken() {
        Instant issuedAt = Instant.parse("2026-12-16T18:00:00Z");
        JwtAccessTokenAdapter issuerAdapter = new JwtAccessTokenAdapter(
                buildProperties(VALID_SECRET, 15),
                Clock.fixed(issuedAt, ZoneOffset.UTC)
        );
        JwtAccessTokenAdapter verifierAfterExpiry = new JwtAccessTokenAdapter(
                buildProperties(VALID_SECRET, 15),
                Clock.fixed(issuedAt.plusSeconds(901), ZoneOffset.UTC)
        );

        User user = User.registerNew("expired@fitraa.app", "$argon2id$dummy", "Expirado", issuedAt);
        String token = issuerAdapter.issue(user).token();

        assertThat(verifierAfterExpiry.parseAndVerify(token)).isEmpty();
    }

    @Test
    void shouldRejectTokenSignedWithDifferentSecret() {
        Instant now = Instant.parse("2026-12-16T18:00:00Z");
        Clock clock = Clock.fixed(now, ZoneOffset.UTC);
        JwtAccessTokenAdapter adapterA = new JwtAccessTokenAdapter(buildProperties(VALID_SECRET, 15), clock);
        JwtAccessTokenAdapter adapterB = new JwtAccessTokenAdapter(
                buildProperties("another-completely-different-256-bit-secret-key-for-testing-9999", 15),
                clock
        );

        User user = User.registerNew("tamper@fitraa.app", "$argon2id$dummy", "Tamper", now);
        String token = adapterA.issue(user).token();

        assertThat(adapterB.parseAndVerify(token)).isEmpty();
    }

    @Test
    void shouldFailFastWhenSecretIsShorterThan32Bytes() {
        assertThatThrownBy(() -> new JwtAccessTokenAdapter(buildProperties("too-short-secret", 15)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }

    private SecurityProperties buildProperties(String secret, long accessTtlMinutes) {
        return new SecurityProperties(
                new SecurityProperties.Jwt(secret, "fitraa-api", accessTtlMinutes, 30),
                new SecurityProperties.Cookie("fitraa_refresh_token", "/api/v1/auth", false, "Strict"),
                new SecurityProperties.Argon2(16, 32, 1, 19456, 2),
                new SecurityProperties.RateLimit(false, false, 10, 60, 5, 60, 30, 60, 60, 60)
        );
    }
}
