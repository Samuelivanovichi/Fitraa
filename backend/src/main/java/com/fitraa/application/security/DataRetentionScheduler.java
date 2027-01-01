package com.fitraa.application.security;

import com.fitraa.application.exercise.port.MediaStoragePort;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * LGPD Art. 15 & Art. 16 automated data lifecycle & retention purge scheduler.
 *
 * <p>Eliminates expired 24h stories, expired 7-day feed posts (both DB rows and S3 binaries),
 * stale revoked/expired refresh tokens (which contain session IP/UA metadata),
 * expired password reset tokens, and security audit entries past the 365-day retention window.
 */
@Service
public class DataRetentionScheduler {

    private static final Logger log = LoggerFactory.getLogger(DataRetentionScheduler.class);

    private final JdbcTemplate jdbcTemplate;
    private final MediaStoragePort mediaStoragePort;

    public DataRetentionScheduler(JdbcTemplate jdbcTemplate, MediaStoragePort mediaStoragePort) {
        this.jdbcTemplate = jdbcTemplate;
        this.mediaStoragePort = mediaStoragePort;
    }

    @Scheduled(cron = "0 30 3 * * *")
    public void purgeExpiredData() {
        Instant now = Instant.now();
        try {
            // 1. Find & delete expired stories (>24h) and expired feed posts (>7d) from DB + S3
            Timestamp nowTs = Timestamp.from(now);
            List<String> expiredMediaKeys = jdbcTemplate.queryForList(
                    "SELECT media_object_key FROM workout_posts WHERE expires_at IS NOT NULL AND expires_at <= ? LIMIT 200",
                    String.class,
                    nowTs
            );
            int deletedPosts = jdbcTemplate.update(
                    "DELETE FROM workout_posts WHERE expires_at IS NOT NULL AND expires_at <= ?",
                    nowTs
            );
            for (String key : expiredMediaKeys) {
                if (key != null && !key.isBlank()) {
                    try {
                        mediaStoragePort.delete(key);
                    } catch (Exception ex) {
                        log.debug("Could not delete expired social binary {}: {}", key, ex.getMessage());
                    }
                }
            }

            // 2. Purge expired or revoked refresh tokens older than 7 days (LGPD Art. 6º III minimization)
            Timestamp tokenCutoff = Timestamp.from(now.minus(7, ChronoUnit.DAYS));
            int deletedRefresh = jdbcTemplate.update(
                    "DELETE FROM refresh_tokens WHERE (revoked_at IS NOT NULL AND revoked_at < ?) OR expires_at < ?",
                    tokenCutoff,
                    tokenCutoff
            );

            // 3. Purge expired or used password reset tokens older than 24h
            Timestamp resetCutoff = Timestamp.from(now.minus(1, ChronoUnit.DAYS));
            int deletedResets = jdbcTemplate.update(
                    "DELETE FROM password_reset_tokens WHERE expires_at < ? OR (used_at IS NOT NULL AND used_at < ?)",
                    resetCutoff,
                    resetCutoff
            );

            // 4. Purge security audit logs beyond 365-day legal retention window
            Timestamp auditCutoff = Timestamp.from(now.minus(365, ChronoUnit.DAYS));
            int deletedAudits = jdbcTemplate.update(
                    "DELETE FROM security_audit_logs WHERE created_at < ?",
                    auditCutoff
            );

            if (deletedPosts > 0 || deletedRefresh > 0 || deletedResets > 0 || deletedAudits > 0) {
                log.info(
                        "LGPD retention purge completed: posts={}, refreshTokens={}, resetTokens={}, auditLogs={}",
                        deletedPosts, deletedRefresh, deletedResets, deletedAudits
                );
            }
        } catch (Exception ex) {
            log.warn("LGPD retention purge skipped due to transient error: {}", ex.getMessage());
        }
    }
}
