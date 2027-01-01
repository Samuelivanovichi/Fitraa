package com.fitraa.application.security;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * LGPD Art. 37 & Art. 48 security and privacy audit trail service.
 *
 * <p>Records authentication, consent, data portability, and account erasure events using
 * data-minimization rules (LGPD Art. 6º, III): IP addresses are masked to subnet precision
 * and subject identifiers are SHA-256 hashed so audit integrity survives account deletion
 * without retaining any personal identifiable information (PII).
 */
@Service
public class SecurityAuditService {

    private static final Logger log = LoggerFactory.getLogger(SecurityAuditService.class);

    public static final String CURRENT_LGPD_POLICY_VERSION = "2026-01";

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final byte[] hmacPepper;

    public SecurityAuditService(
            JdbcTemplate jdbcTemplate,
            ObjectMapper objectMapper,
            com.fitraa.infrastructure.config.SecurityProperties securityProperties
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
        String base = (securityProperties != null && securityProperties.jwt() != null && securityProperties.jwt().secret() != null)
                ? securityProperties.jwt().secret()
                : "fitraa-audit-default-pepper";
        this.hmacPepper = ("fitraa-audit-hmac-v1:" + base).getBytes(StandardCharsets.UTF_8);
    }

    /** LGPD Art. 13 §4º keyed pseudonymization (HMAC-SHA256 with server-side pepper). */
    public String hmacHex(String input) {
        if (input == null) {
            return sha256Hex("null");
        }
        try {
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new javax.crypto.spec.SecretKeySpec(hmacPepper, "HmacSHA256"));
            byte[] hash = mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception ex) {
            return sha256Hex(input);
        }
    }

    public void record(
            UUID userId,
            String subjectIdentifier,
            String eventType,
            String outcome,
            String rawIp,
            String rawUserAgent,
            Map<String, Object> details
    ) {
        String subjectHash = hmacHex(subjectIdentifier != null && !subjectIdentifier.isBlank()
                ? subjectIdentifier
                : (userId != null ? userId.toString() : "anonymous"));
        String maskedIp = maskIpAddress(rawIp);
        String uaSummary = summarizeUserAgent(rawUserAgent);
        String json = toSafeJson(details);
        Timestamp nowTs = Timestamp.from(Instant.now());

        CompletableFuture.runAsync(() -> {
            try {
                jdbcTemplate.update("""
                        INSERT INTO security_audit_logs
                            (id, user_id, subject_hash, event_type, outcome, masked_ip, user_agent_summary, details_json, created_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb), ?)
                        """,
                        UUID.randomUUID(),
                        userId,
                        subjectHash,
                        truncate(eventType, 64),
                        truncate(outcome, 24),
                        maskedIp,
                        uaSummary,
                        json,
                        nowTs
                );
            } catch (Exception ex) {
                log.warn("Could not persist security audit event type={}: {}", eventType, ex.getMessage());
            }
        });
    }

    public List<SecurityAuditEventView> listRecentForUser(UUID userId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        return jdbcTemplate.query("""
                SELECT id, event_type, outcome, masked_ip, user_agent_summary, created_at
                FROM security_audit_logs
                WHERE user_id = ?
                ORDER BY created_at DESC
                LIMIT ?
                """,
                (rs, rowNum) -> new SecurityAuditEventView(
                        rs.getObject("id", UUID.class),
                        rs.getString("event_type"),
                        rs.getString("outcome"),
                        rs.getString("masked_ip"),
                        rs.getString("user_agent_summary"),
                        rs.getTimestamp("created_at").toInstant()
                ),
                userId,
                safeLimit
        );
    }

    /**
     * Masks an IPv4 address to its /24 prefix (e.g., 192.168.1.0/24) or IPv6 to its first 3 groups,
     * adhering to LGPD Art. 6º, III (data minimization).
     */
    public static String maskIpAddress(String rawIp) {
        if (rawIp == null || rawIp.isBlank()) {
            return null;
        }
        String ip = rawIp.trim();
        if (ip.contains(".")) {
            String[] parts = ip.split("\\.");
            if (parts.length == 4) {
                return parts[0] + "." + parts[1] + "." + parts[2] + ".x";
            }
        }
        if (ip.contains(":")) {
            String[] parts = ip.split(":");
            if (parts.length >= 3) {
                return parts[0] + ":" + parts[1] + ":" + parts[2] + "::";
            }
        }
        return "masked";
    }

    public static String summarizeUserAgent(String rawUserAgent) {
        if (rawUserAgent == null || rawUserAgent.isBlank()) {
            return null;
        }
        String clean = rawUserAgent.replaceAll("[\\r\\n\\t]+", " ").trim();
        return truncate(clean, 160);
    }

    public static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private String toSafeJson(Map<String, Object> details) {
        if (details == null || details.isEmpty()) {
            return "{}";
        }
        try {
            return objectMapper.writeValueAsString(details);
        } catch (JsonProcessingException ex) {
            return "{}";
        }
    }

    private static String truncate(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }

    public record SecurityAuditEventView(
            UUID id,
            String eventType,
            String outcome,
            String maskedIp,
            String userAgentSummary,
            Instant createdAt
    ) {
    }
}
