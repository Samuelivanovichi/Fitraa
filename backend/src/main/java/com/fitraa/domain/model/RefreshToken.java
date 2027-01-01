package com.fitraa.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class RefreshToken {

    private final UUID id;
    private final UUID userId;
    private final String tokenHash;
    private final UUID tokenFamilyId;
    private Instant expiresAt;
    private Instant revokedAt;
    private UUID replacedByTokenId;
    private final String userAgent;
    private final String ipAddress;
    private final String clientType;
    private final Instant createdAt;

    public RefreshToken(
            UUID id,
            UUID userId,
            String tokenHash,
            UUID tokenFamilyId,
            Instant expiresAt,
            Instant revokedAt,
            UUID replacedByTokenId,
            String userAgent,
            String ipAddress,
            Instant createdAt
    ) {
        this(id, userId, tokenHash, tokenFamilyId, expiresAt, revokedAt, replacedByTokenId, userAgent, ipAddress, "WEB", createdAt);
    }

    public RefreshToken(
            UUID id,
            UUID userId,
            String tokenHash,
            UUID tokenFamilyId,
            Instant expiresAt,
            Instant revokedAt,
            UUID replacedByTokenId,
            String userAgent,
            String ipAddress,
            String clientType,
            Instant createdAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.tokenHash = Objects.requireNonNull(tokenHash, "tokenHash must not be null");
        this.tokenFamilyId = Objects.requireNonNull(tokenFamilyId, "tokenFamilyId must not be null");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        this.revokedAt = revokedAt;
        this.replacedByTokenId = replacedByTokenId;
        this.userAgent = truncate(userAgent, 512);
        this.ipAddress = truncate(ipAddress, 64);
        this.clientType = "MOBILE".equalsIgnoreCase(clientType) ? "MOBILE" : "WEB";
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public static RefreshToken issue(
            UUID userId,
            String tokenHash,
            UUID tokenFamilyId,
            Instant createdAt,
            Instant expiresAt,
            String userAgent,
            String ipAddress
    ) {
        return issue(userId, tokenHash, tokenFamilyId, createdAt, expiresAt, userAgent, ipAddress, "WEB");
    }

    public static RefreshToken issue(
            UUID userId,
            String tokenHash,
            UUID tokenFamilyId,
            Instant createdAt,
            Instant expiresAt,
            String userAgent,
            String ipAddress,
            String clientType
    ) {
        return new RefreshToken(
                UUID.randomUUID(),
                userId,
                tokenHash,
                tokenFamilyId,
                expiresAt,
                null,
                null,
                userAgent,
                ipAddress,
                clientType,
                createdAt
        );
    }

    public boolean isMobileClient() {
        return "MOBILE".equals(clientType);
    }

    public String getClientType() {
        return clientType;
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isReplaced() {
        return replacedByTokenId != null;
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public void revoke(Instant now) {
        if (this.revokedAt == null) {
            this.revokedAt = now;
        }
    }

    public void extendExpiration(Instant newExpiresAt) {
        if (newExpiresAt != null && newExpiresAt.isAfter(this.expiresAt)) {
            this.expiresAt = newExpiresAt;
        }
    }

    public void markRotated(UUID replacementTokenId, Instant now) {
        this.replacedByTokenId = Objects.requireNonNull(replacementTokenId, "replacementTokenId must not be null");
        this.revokedAt = Objects.requireNonNull(now, "now must not be null");
    }

    private static String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public UUID getTokenFamilyId() {
        return tokenFamilyId;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public UUID getReplacedByTokenId() {
        return replacedByTokenId;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
