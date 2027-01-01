package com.fitraa.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitraa.application.auth.port.RateLimiterPort;
import com.fitraa.infrastructure.config.SecurityProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.filter.OncePerRequestFilter;

public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(AuthRateLimitFilter.class);
    private static final String LOGIN_PATH = "/api/v1/auth/login";
    private static final String GOOGLE_AUTH_PATH = "/api/v1/auth/google";
    private static final String REGISTER_PATH = "/api/v1/auth/register";
    private static final String SUPPORT_CONTACT_PATH = "/api/v1/support/contact";
    private static final String REFRESH_PATH = "/api/v1/auth/refresh";
    private static final String FORGOT_PASSWORD_PATH = "/api/v1/auth/forgot-password";
    private static final String RESET_PASSWORD_PATH = "/api/v1/auth/reset-password";
    private static final String CHANGE_PASSWORD_PATH = "/api/v1/auth/change-password";
    private static final String AVATAR_UPLOAD_PATH = "/api/v1/me/avatar";
    private static final String DATA_EXPORT_PATH = "/api/v1/me/export";
    private static final String ACCOUNT_ME_PATH = "/api/v1/me";
    private static final String PRIVACY_CONSENT_PATH = "/api/v1/me/privacy/consent";
    private static final String LOGOUT_ALL_PATH = "/api/v1/auth/logout-all";
    private static final String AI_PREVIEW_PATH = "/api/v1/ai-local/preview";
    private static final String AI_APPLY_PATH = "/api/v1/ai-local/apply";
    private static final String AI_EVOLVE_PATH = "/api/v1/ai-local/evolve-routine";
    private static final String AI_ASK_PATH = "/api/v1/ai-local/ask";
    private static final String AI_SUPPLEMENTS_PATH = "/api/v1/ai-local/supplements";
    private static final String EXERCISES_PATH = "/api/v1/exercises";
    private static final String SOCIAL_SEARCH_PATH = "/api/v1/social/search";
    private static final String SOCIAL_FRIEND_REQ_PATH = "/api/v1/social/friends/request";
    private static final String SOCIAL_JOINT_INVITE_PATH = "/api/v1/social/joint-workouts/invite";
    private static final String SOCIAL_POSTS_PATH = "/api/v1/social/posts";
    private static final String SHARES_PREFIX = "/api/v1/shares/";
    private static final String SHARES_MINE_PATH = "/api/v1/shares/mine";
    private static final String SPLITS_PREFIX = "/api/v1/splits/";

    /** Bounded local in-memory fallback bucket when Redis is transiently unavailable (never fails wide open!). */
    private static final int MAX_LOCAL_BUCKETS = 4096;
    private final ConcurrentHashMap<String, LocalBucket> localFallbackBuckets = new ConcurrentHashMap<>();

    private static final class LocalBucket {
        final long windowEndMs;
        final AtomicInteger count = new AtomicInteger(0);

        LocalBucket(long windowEndMs) {
            this.windowEndMs = windowEndMs;
        }
    }

    private final RateLimiterPort rateLimiter;
    private final SecurityProperties.RateLimit properties;
    private final ClientIpResolver clientIpResolver;
    private final ObjectMapper objectMapper;

    public AuthRateLimitFilter(
            RateLimiterPort rateLimiter,
            SecurityProperties securityProperties,
            ClientIpResolver clientIpResolver,
            ObjectMapper objectMapper
    ) {
        this.rateLimiter = rateLimiter;
        this.properties = securityProperties.rateLimit();
        this.clientIpResolver = clientIpResolver;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!properties.enabled()) {
            return true;
        }
        String path = resolvePath(request);
        if (HttpMethod.POST.matches(request.getMethod())) {
            return !LOGIN_PATH.equals(path)
                    && !GOOGLE_AUTH_PATH.equals(path)
                    && !REGISTER_PATH.equals(path)
                    && !REFRESH_PATH.equals(path)
                    && !FORGOT_PASSWORD_PATH.equals(path)
                    && !RESET_PASSWORD_PATH.equals(path)
                    && !CHANGE_PASSWORD_PATH.equals(path)
                    && !LOGOUT_ALL_PATH.equals(path)
                    && !AVATAR_UPLOAD_PATH.equals(path)
                    && !SUPPORT_CONTACT_PATH.equals(path)
                    && !AI_PREVIEW_PATH.equals(path)
                    && !AI_APPLY_PATH.equals(path)
                    && !AI_EVOLVE_PATH.equals(path)
                    && !AI_ASK_PATH.equals(path)
                    && !SOCIAL_FRIEND_REQ_PATH.equals(path)
                    && !SOCIAL_JOINT_INVITE_PATH.equals(path)
                    && !SOCIAL_POSTS_PATH.equals(path)
                    && !isSocialActionPath(path)
                    && !isShareOrImportPath(path);
        }
        if (HttpMethod.GET.matches(request.getMethod())) {
            return !isPublicShareLookupPath(path)
                    && !DATA_EXPORT_PATH.equals(path)
                    && !AI_SUPPLEMENTS_PATH.equals(path)
                    && !SOCIAL_SEARCH_PATH.equals(path)
                    && !EXERCISES_PATH.equals(path);
        }
        if (HttpMethod.DELETE.matches(request.getMethod())) {
            return !ACCOUNT_ME_PATH.equals(path);
        }
        if (HttpMethod.PUT.matches(request.getMethod())) {
            return !PRIVACY_CONSENT_PATH.equals(path);
        }
        return true;
    }

    private boolean isSocialActionPath(String path) {
        return path.startsWith(SOCIAL_POSTS_PATH + "/")
                && (path.endsWith("/comments") || path.endsWith("/report") || path.endsWith("/react"));
    }

    private boolean isShareOrImportPath(String path) {
        return (path.startsWith(SPLITS_PREFIX) && path.endsWith("/share"))
                || (path.startsWith(SHARES_PREFIX) && path.endsWith("/import"));
    }

    private boolean isPublicShareLookupPath(String path) {
        if (!path.startsWith(SHARES_PREFIX) || SHARES_MINE_PATH.equals(path)) {
            return false;
        }
        String codeSegment = path.substring(SHARES_PREFIX.length());
        return !codeSegment.isEmpty() && !codeSegment.contains("/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String path = resolvePath(request);
        String clientIp = clientIpResolver.resolve(request);

        String action;
        int maxRequests;
        Duration window;

        if (LOGIN_PATH.equals(path) || GOOGLE_AUTH_PATH.equals(path)) {
            action = "auth:login";
            maxRequests = properties.loginMaxRequests();
            window = Duration.ofSeconds(properties.loginWindowSeconds());
        } else if (SUPPORT_CONTACT_PATH.equals(path)) {
            action = "support:contact";
            maxRequests = 5;
            window = Duration.ofSeconds(900);
        } else if (REFRESH_PATH.equals(path)) {
            action = "auth:refresh";
            maxRequests = properties.refreshMaxRequests();
            window = Duration.ofSeconds(properties.refreshWindowSeconds());
        } else if (FORGOT_PASSWORD_PATH.equals(path)) {
            action = "auth:forgot-password";
            maxRequests = properties.forgotPasswordMaxRequests();
            window = Duration.ofSeconds(properties.forgotPasswordWindowSeconds());
        } else if (RESET_PASSWORD_PATH.equals(path)) {
            action = "auth:reset-password";
            maxRequests = properties.resetPasswordMaxRequests();
            window = Duration.ofSeconds(properties.resetPasswordWindowSeconds());
        } else if (CHANGE_PASSWORD_PATH.equals(path) || LOGOUT_ALL_PATH.equals(path)) {
            action = "auth:change-password";
            maxRequests = properties.changePasswordMaxRequests();
            window = Duration.ofSeconds(properties.changePasswordWindowSeconds());
        } else if (AVATAR_UPLOAD_PATH.equals(path)) {
            action = "me:avatar";
            maxRequests = properties.avatarUploadMaxRequests();
            window = Duration.ofSeconds(properties.avatarUploadWindowSeconds());
        } else if (DATA_EXPORT_PATH.equals(path)) {
            action = "me:export";
            maxRequests = 10;
            window = Duration.ofSeconds(600);
        } else if (ACCOUNT_ME_PATH.equals(path)) {
            action = "me:delete";
            maxRequests = 5;
            window = Duration.ofSeconds(900);
        } else if (PRIVACY_CONSENT_PATH.equals(path)) {
            action = "me:consent";
            maxRequests = 15;
            window = Duration.ofSeconds(900);
        } else if (AI_PREVIEW_PATH.equals(path) || AI_APPLY_PATH.equals(path)
                || AI_EVOLVE_PATH.equals(path) || AI_ASK_PATH.equals(path)
                || AI_SUPPLEMENTS_PATH.equals(path)) {
            action = "ai:generate";
            maxRequests = 30;
            window = Duration.ofSeconds(300);
        } else if (EXERCISES_PATH.equals(path)) {
            action = "exercises:search";
            maxRequests = 120;
            window = Duration.ofSeconds(60);
        } else if (SOCIAL_SEARCH_PATH.equals(path)) {
            action = "social:search";
            maxRequests = 40;
            window = Duration.ofSeconds(60);
        } else if (SOCIAL_FRIEND_REQ_PATH.equals(path) || SOCIAL_JOINT_INVITE_PATH.equals(path)) {
            action = "social:invite";
            maxRequests = 25;
            window = Duration.ofSeconds(300);
        } else if (SOCIAL_POSTS_PATH.equals(path)) {
            action = "social:post";
            maxRequests = 12;
            window = Duration.ofSeconds(600);
        } else if (path.endsWith("/comments") && path.startsWith(SOCIAL_POSTS_PATH + "/")) {
            action = "social:comment";
            maxRequests = 30;
            window = Duration.ofSeconds(300);
        } else if (path.endsWith("/react") && path.startsWith(SOCIAL_POSTS_PATH + "/")) {
            action = "social:react";
            maxRequests = 90;
            window = Duration.ofSeconds(60);
        } else if (path.endsWith("/report") && path.startsWith(SOCIAL_POSTS_PATH + "/")) {
            action = "social:report";
            maxRequests = 10;
            window = Duration.ofSeconds(900);
        } else if (isShareOrImportPath(path)) {
            action = "share:mutate";
            maxRequests = 20;
            window = Duration.ofSeconds(300);
        } else if (isPublicShareLookupPath(path)) {
            action = "share:lookup";
            maxRequests = properties.shareLookupMaxRequests();
            window = Duration.ofSeconds(properties.shareLookupWindowSeconds());
        } else {
            action = "auth:register";
            maxRequests = properties.registerMaxRequests();
            window = Duration.ofSeconds(properties.registerWindowSeconds());
        }

        String bucketKey = action + ":" + clientIp;
        RateLimiterPort.RateLimitDecision decision;
        try {
            decision = rateLimiter.checkAndConsume(bucketKey, maxRequests, window);
        } catch (DataAccessException ex) {
            log.warn("Redis rate limiter unavailable for key={}; engaging local in-memory limiter: {}", bucketKey, ex.getMessage());
            decision = checkLocalFallback(bucketKey, maxRequests, window);
        }

        response.setHeader("X-RateLimit-Limit", String.valueOf(decision.limit()));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(decision.remaining()));

        if (!decision.allowed()) {
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(decision.retryAfterSeconds()));
            writeRateLimitExceeded(response, request.getRequestURI(), decision.retryAfterSeconds());
            return;
        }

        filterChain.doFilter(request, response);
    }

    private RateLimiterPort.RateLimitDecision checkLocalFallback(String bucketKey, int maxRequests, Duration window) {
        long nowMs = System.currentTimeMillis();
        long windowMs = Math.max(1000L, window.toMillis());
        if (localFallbackBuckets.size() > MAX_LOCAL_BUCKETS) {
            localFallbackBuckets.entrySet().removeIf(e -> e.getValue().windowEndMs <= nowMs);
            if (localFallbackBuckets.size() > MAX_LOCAL_BUCKETS) {
                localFallbackBuckets.clear();
            }
        }
        LocalBucket bucket = localFallbackBuckets.compute(bucketKey, (k, existing) -> {
            if (existing == null || existing.windowEndMs <= nowMs) {
                return new LocalBucket(nowMs + windowMs);
            }
            return existing;
        });
        int current = bucket.count.incrementAndGet();
        boolean allowed = current <= maxRequests;
        int remaining = Math.max(0, maxRequests - current);
        long retryAfterSec = allowed ? 0L : Math.max(1L, (bucket.windowEndMs - nowMs + 999L) / 1000L);
        return new RateLimiterPort.RateLimitDecision(allowed, maxRequests, remaining, retryAfterSec);
    }

    private String resolvePath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (uri == null) {
            return "";
        }
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            uri = uri.substring(contextPath.length());
        }
        try {
            // Normalize percent-encoded path segments so /api/v1/auth/%6cogin cannot bypass rate limits
            String decoded = URLDecoder.decode(uri, StandardCharsets.UTF_8);
            while (decoded.contains("//")) {
                decoded = decoded.replace("//", "/");
            }
            if (decoded.length() > 1 && decoded.endsWith("/")) {
                decoded = decoded.substring(0, decoded.length() - 1);
            }
            return decoded;
        } catch (IllegalArgumentException ex) {
            return uri;
        }
    }

    private void writeRateLimitExceeded(
            HttpServletResponse response,
            String instancePath,
            long retryAfterSeconds
    ) throws IOException {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.TOO_MANY_REQUESTS,
                "Muitas tentativas em sequência. Aguarde " + retryAfterSeconds + " segundo(s) e tente novamente."
        );
        problem.setType(URI.create("https://fitraa.app/errors/rate-limit-exceeded"));
        problem.setTitle("Limite de requisições excedido");
        problem.setInstance(URI.create(instancePath));
        problem.setProperty("timestamp", Instant.now().toString());
        problem.setProperty("retryAfterSeconds", retryAfterSeconds);

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), problem);
    }
}
