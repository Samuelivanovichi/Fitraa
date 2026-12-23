package com.fitraa.infrastructure.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitraa.application.exercise.ExerciseDetailResult;
import com.fitraa.application.exercise.ExerciseFiltersResult;
import com.fitraa.application.exercise.ExerciseSummaryResult;
import com.fitraa.application.exercise.port.ExerciseCatalogCachePort;
import com.fitraa.domain.model.PageResult;
import com.fitraa.domain.repository.ExerciseRepository;
import com.fitraa.infrastructure.config.S3StorageProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class RedisExerciseCatalogCacheAdapter implements ExerciseCatalogCachePort {

    private static final Logger log = LoggerFactory.getLogger(RedisExerciseCatalogCacheAdapter.class);
    private static final String VERSION_KEY = "fitraa:exercises:cache-version";
    private static final String PAGE_PREFIX = "fitraa:exercises:page:";
    private static final String DETAIL_PREFIX = "fitraa:exercises:detail:";
    private static final String FILTERS_PREFIX = "fitraa:exercises:filters:";
    private static final Duration DEFAULT_PAGE_TTL = Duration.ofMinutes(10);
    private static final Duration DEFAULT_DETAIL_TTL = Duration.ofMinutes(15);

    private static final TypeReference<PageResult<ExerciseSummaryResult>> PAGE_TYPE_REF = new TypeReference<>() {
    };

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final Duration pageTtl;
    private final Duration detailTtl;

    public RedisExerciseCatalogCacheAdapter(
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper,
            S3StorageProperties storageProperties
    ) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        if (storageProperties.presignedUrls()) {
            long halfPresignSeconds = Math.max(60L, (storageProperties.presignedUrlTtlMinutes() * 60L) / 2L);
            this.pageTtl = Duration.ofSeconds(Math.min(DEFAULT_PAGE_TTL.toSeconds(), halfPresignSeconds));
            this.detailTtl = Duration.ofSeconds(Math.min(DEFAULT_DETAIL_TTL.toSeconds(), halfPresignSeconds));
        } else {
            this.pageTtl = DEFAULT_PAGE_TTL;
            this.detailTtl = DEFAULT_DETAIL_TTL;
        }
    }

    @Override
    public Optional<PageResult<ExerciseSummaryResult>> getPage(ExerciseRepository.SearchCriteria criteria) {
        try {
            String key = buildPageKey(currentVersion(), criteria);
            String cached = redisTemplate.opsForValue().get(key);
            if (cached == null || cached.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(cached, PAGE_TYPE_REF));
        } catch (Exception ex) {
            log.warn("Failed to read exercise page cache from Redis: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public void putPage(ExerciseRepository.SearchCriteria criteria, PageResult<ExerciseSummaryResult> page) {
        try {
            String key = buildPageKey(currentVersion(), criteria);
            String payload = objectMapper.writeValueAsString(page);
            redisTemplate.opsForValue().set(key, payload, pageTtl);
        } catch (Exception ex) {
            log.warn("Failed to write exercise page cache to Redis: {}", ex.getMessage());
        }
    }

    @Override
    public Optional<ExerciseDetailResult> getDetail(UUID exerciseId) {
        try {
            String key = buildDetailKey(currentVersion(), exerciseId);
            String cached = redisTemplate.opsForValue().get(key);
            if (cached == null || cached.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(cached, ExerciseDetailResult.class));
        } catch (Exception ex) {
            log.warn("Failed to read exercise detail cache from Redis: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public void putDetail(UUID exerciseId, ExerciseDetailResult detail) {
        try {
            String key = buildDetailKey(currentVersion(), exerciseId);
            String payload = objectMapper.writeValueAsString(detail);
            redisTemplate.opsForValue().set(key, payload, detailTtl);
        } catch (Exception ex) {
            log.warn("Failed to write exercise detail cache to Redis: {}", ex.getMessage());
        }
    }

    @Override
    public Optional<ExerciseFiltersResult> getFilters() {
        try {
            String key = buildFiltersKey(currentVersion());
            String cached = redisTemplate.opsForValue().get(key);
            if (cached == null || cached.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(cached, ExerciseFiltersResult.class));
        } catch (Exception ex) {
            log.warn("Failed to read exercise filters cache from Redis: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public void putFilters(ExerciseFiltersResult filters) {
        try {
            String key = buildFiltersKey(currentVersion());
            String payload = objectMapper.writeValueAsString(filters);
            redisTemplate.opsForValue().set(key, payload, detailTtl);
        } catch (Exception ex) {
            log.warn("Failed to write exercise filters cache to Redis: {}", ex.getMessage());
        }
    }

    @Override
    public void invalidateAll() {
        try {
            redisTemplate.opsForValue().increment(VERSION_KEY);
        } catch (Exception ex) {
            log.warn("Failed to invalidate exercise catalog cache in Redis: {}", ex.getMessage());
        }
    }

    private String currentVersion() {
        String version = redisTemplate.opsForValue().get(VERSION_KEY);
        return (version != null && !version.isBlank()) ? version : "1";
    }

    private String buildPageKey(String version, ExerciseRepository.SearchCriteria criteria) {
        String canonical = String.join("|",
                normalize(criteria.name()),
                normalize(criteria.bodyPart()),
                normalize(criteria.targetMuscle()),
                normalize(criteria.equipment()),
                String.valueOf(criteria.page()),
                String.valueOf(criteria.size())
        );
        return PAGE_PREFIX + "v" + version + ":" + sha256(canonical);
    }

    private String buildDetailKey(String version, UUID exerciseId) {
        return DETAIL_PREFIX + "v" + version + ":" + exerciseId;
    }

    private String buildFiltersKey(String version) {
        return FILTERS_PREFIX + "v" + version;
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 not available", ex);
        }
    }
}
