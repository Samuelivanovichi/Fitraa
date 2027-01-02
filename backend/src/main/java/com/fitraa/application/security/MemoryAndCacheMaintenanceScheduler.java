package com.fitraa.application.security;

import com.fitraa.domain.engine.HumanKinesiologyAndExerciseBrain;
import com.fitraa.domain.engine.LocalWorkoutEngine;
import com.fitraa.infrastructure.security.RedisTokenBlacklistAdapter;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Self-healing JVM memory watchdog & periodic cache cleaner designed specifically
 * for constrained 512MB cloud containers (Render Free Tier).
 *
 * <ul>
 *   <li>Every 10 minutes: evicts expired token revocation cache entries and monitors heap pressure.
 *       If heap exceeds 72% of max, trims auxiliary memoization caches; if above 82%, triggers
 *       a rate-limited GC cycle so {@code -XX:MaxHeapFreeRatio=25} returns free pages to Linux.</li>
 *   <li>Every 4 hours: executes a routine preventive cache sweep to guarantee flat long-term RSS.</li>
 * </ul>
 */
@Service
public class MemoryAndCacheMaintenanceScheduler {

    private static final Logger log = LoggerFactory.getLogger(MemoryAndCacheMaintenanceScheduler.class);
    private static final double SOFT_HEAP_THRESHOLD = 0.72;
    private static final double HIGH_HEAP_THRESHOLD = 0.82;
    private static final long GC_COOLDOWN_MS = 5 * 60_000L;

    private final RedisTokenBlacklistAdapter tokenBlacklistAdapter;
    private final AtomicLong lastGcTriggerMs = new AtomicLong(0L);

    public MemoryAndCacheMaintenanceScheduler(RedisTokenBlacklistAdapter tokenBlacklistAdapter) {
        this.tokenBlacklistAdapter = tokenBlacklistAdapter;
    }

    @Scheduled(fixedDelay = 600_000L, initialDelay = 300_000L)
    public void monitorMemoryAndEvictExpired() {
        try {
            int evictedTokens = tokenBlacklistAdapter.evictExpiredLocalEntries();

            Runtime rt = Runtime.getRuntime();
            long maxBytes = rt.maxMemory();
            long usedBytes = rt.totalMemory() - rt.freeMemory();
            double ratio = maxBytes > 0 ? (double) usedBytes / (double) maxBytes : 0.0;

            if (ratio >= SOFT_HEAP_THRESHOLD) {
                int clearedKin = HumanKinesiologyAndExerciseBrain.clearCache();
                int clearedCls = LocalWorkoutEngine.clearCache();
                log.info(
                        "Memory watchdog trimmed auxiliary caches (heap={}MB/{}MB [{}%], clearedKin={}, clearedCls={}, evictedTokens={})",
                        toMb(usedBytes), toMb(maxBytes), Math.round(ratio * 100),
                        clearedKin, clearedCls, evictedTokens
                );
                if (ratio >= HIGH_HEAP_THRESHOLD) {
                    triggerRateLimitedGc();
                }
            } else if (evictedTokens > 0) {
                log.debug("Evicted {} expired local token cache entries (heap={}MB/{}MB).",
                        evictedTokens, toMb(usedBytes), toMb(maxBytes));
            }
        } catch (Exception ex) {
            log.debug("Memory maintenance tick skipped: {}", ex.getMessage());
        }
    }

    @Scheduled(fixedDelay = 14_400_000L, initialDelay = 14_400_000L)
    public void routineFourHourCacheSweep() {
        try {
            int evictedTokens = tokenBlacklistAdapter.evictExpiredLocalEntries();
            int clearedKin = HumanKinesiologyAndExerciseBrain.clearCache();
            int clearedCls = LocalWorkoutEngine.clearCache();
            triggerRateLimitedGc();

            Runtime rt = Runtime.getRuntime();
            long usedMb = toMb(rt.totalMemory() - rt.freeMemory());
            long committedMb = toMb(rt.totalMemory());
            long maxMb = toMb(rt.maxMemory());
            log.info(
                    "Scheduled 4h preventive cache sweep complete: evictedTokens={}, clearedKin={}, clearedCls={}, heap={}MB (committed={}MB, max={}MB)",
                    evictedTokens, clearedKin, clearedCls, usedMb, committedMb, maxMb
            );
        } catch (Exception ex) {
            log.debug("Scheduled 4h cache sweep skipped: {}", ex.getMessage());
        }
    }

    private void triggerRateLimitedGc() {
        long now = System.currentTimeMillis();
        long prev = lastGcTriggerMs.get();
        if (now - prev >= GC_COOLDOWN_MS && lastGcTriggerMs.compareAndSet(prev, now)) {
            System.gc();
        }
    }

    private static long toMb(long bytes) {
        return Math.max(0L, bytes / (1024L * 1024L));
    }
}
