package com.fitraa.infrastructure.security;

import com.fitraa.infrastructure.config.SecurityProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;

/**
 * Generates and verifies short-lived HMAC-SHA256 signed URLs for private UGC media
 * (friends-only stories & feed posts), ensuring unauthenticated scraping, URL guessing,
 * post-expiry access, and post-unfriend hotlinking are blocked cryptographically.
 */
@Service
public class SignedMediaUrlService {

    private static final String HMAC_ALG = "HmacSHA256";
    private final byte[] signingKey;

    public SignedMediaUrlService(SecurityProperties securityProperties) {
        String secret = securityProperties.jwt().secret();
        // Domain-separated derived key (distinct from JWT signing key)
        this.signingKey = ("fitraa-media-sig-v1:" + secret).getBytes(StandardCharsets.UTF_8);
    }

    public String signObjectPath(String objectKey, Instant expiresAt) {
        long expEpoch = expiresAt.getEpochSecond();
        String sig = computeSignature(objectKey, expEpoch);
        return "/api/v1/media/" + objectKey + "?exp=" + expEpoch + "&sig=" + sig;
    }

    public boolean verifySignature(String objectKey, Long expEpoch, String presentedSig, Instant now) {
        if (objectKey == null || objectKey.isBlank() || expEpoch == null || presentedSig == null || presentedSig.isBlank()) {
            return false;
        }
        if (expEpoch < now.getEpochSecond()) {
            return false;
        }
        String expected = computeSignature(objectKey, expEpoch);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                presentedSig.trim().getBytes(StandardCharsets.UTF_8)
        );
    }

    private String computeSignature(String objectKey, long expEpoch) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALG);
            mac.init(new SecretKeySpec(signingKey, HMAC_ALG));
            byte[] raw = mac.doFinal((objectKey + "|" + expEpoch).getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        } catch (Exception ex) {
            throw new IllegalStateException("HMAC-SHA256 unavailable for media signing", ex);
        }
    }
}
