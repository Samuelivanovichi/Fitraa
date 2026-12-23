package com.fitraa.application.auth;

import com.fitraa.application.auth.port.AccessTokenPort;
import com.fitraa.application.auth.port.RefreshTokenGeneratorPort;
import com.fitraa.application.auth.port.TokenBlacklistPort;
import com.fitraa.domain.model.RefreshToken;
import com.fitraa.domain.repository.RefreshTokenRepository;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LogoutUserUseCase {

    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokenGeneratorPort refreshTokenGenerator;
    private final AccessTokenPort accessTokenPort;
    private final TokenBlacklistPort tokenBlacklist;

    public LogoutUserUseCase(
            RefreshTokenRepository refreshTokenRepository,
            RefreshTokenGeneratorPort refreshTokenGenerator,
            AccessTokenPort accessTokenPort,
            TokenBlacklistPort tokenBlacklist
    ) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.refreshTokenGenerator = refreshTokenGenerator;
        this.accessTokenPort = accessTokenPort;
        this.tokenBlacklist = tokenBlacklist;
    }

    @Transactional
    public void execute(LogoutCommand command) {
        Instant now = Instant.now();

        if (command.rawAccessToken() != null && !command.rawAccessToken().isBlank()) {
            accessTokenPort.parseAndVerify(command.rawAccessToken())
                    .ifPresent(verified -> tokenBlacklist.blacklistAccessToken(verified.jti(), verified.expiresAt()));
        }

        if (command.rawRefreshToken() != null && !command.rawRefreshToken().isBlank()) {
            String tokenHash = refreshTokenGenerator.hashToken(command.rawRefreshToken());
            Optional<RefreshToken> existingOpt = refreshTokenRepository.findByTokenHashForUpdate(tokenHash);
            if (existingOpt.isPresent()) {
                RefreshToken existing = existingOpt.get();
                if (!existing.isRevoked()) {
                    existing.revoke(now);
                    refreshTokenRepository.save(existing);
                }
                tokenBlacklist.blacklistRefreshTokenHash(tokenHash, existing.getExpiresAt());
            }
        }
    }

    public record LogoutCommand(
            String rawRefreshToken,
            String rawAccessToken
    ) {
    }
}
