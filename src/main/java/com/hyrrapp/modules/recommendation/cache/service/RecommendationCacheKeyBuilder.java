package com.hyrrapp.modules.recommendation.cache.service;

import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Standardized recommendation cache key generator and validator.
 * Enforces cross-user isolation, tenant boundaries, and rejection of sensitive parameters in Redis keys.
 */
@Slf4j
@Component
public class RecommendationCacheKeyBuilder {

    private static final String NAMESPACE_PREFIX = "hirr:rec";
    private static final int MAX_KEY_LENGTH = 256;

    private static final List<String> SENSITIVE_PATTERNS = List.of(
            "@", "bearer", "token", "password", "secret", "jwt", "authorization"
    );

    private static final Pattern SAFE_KEY_PATTERN = Pattern.compile("^[a-zA-Z0-9:_-]+$");

    /**
     * Builds a personalized recommendation cache key for a specific candidate or user.
     * Pattern: hirr:rec:{category}:u:{userId}:cv:{configVersion}:v:{variant}:p{page}:s{size}:{filterHash}
     */
    public String buildPersonalizedKey(
            RecommendationCategory category,
            Long userId,
            String configVersion,
            String variant,
            int page,
            int size,
            String filterPayload) {

        String catPart = (category != null) ? category.name().toLowerCase() : "general";
        String uPart = (userId != null) ? "u:" + userId : "u:anon";
        String cvPart = (configVersion != null && !configVersion.isBlank()) ? "cv:" + sanitize(configVersion) : "cv:default";
        String vPart = (variant != null && !variant.isBlank()) ? "v:" + sanitize(variant) : "v:control";
        String fHash = hashFilter(filterPayload);

        String key = String.format("%s:%s:%s:%s:%s:p%d:s%d:%s",
                NAMESPACE_PREFIX, catPart, uPart, cvPart, vPart, page, size, fHash);

        validateKey(key);
        return key;
    }

    /**
     * Builds a company/recruiter scoped candidate discovery or hiring action cache key.
     * Pattern: hirr:rec:{category}:c:{companyId}:r:{recruiterId}:j:{jobId}:p{page}:s{size}:{filterHash}
     */
    public String buildTenantKey(
            RecommendationCategory category,
            Long companyId,
            Long recruiterId,
            Long jobId,
            int page,
            int size,
            String filterPayload) {

        String catPart = (category != null) ? category.name().toLowerCase() : "cand";
        String cPart = (companyId != null) ? "c:" + companyId : "c:none";
        String rPart = (recruiterId != null) ? "r:" + recruiterId : "r:none";
        String jPart = (jobId != null) ? "j:" + jobId : "j:none";
        String fHash = hashFilter(filterPayload);

        String key = String.format("%s:%s:%s:%s:%s:p%d:s%d:%s",
                NAMESPACE_PREFIX, catPart, cPart, rPart, jPart, page, size, fHash);

        validateKey(key);
        return key;
    }

    /**
     * Builds an entity-to-entity similarity key (e.g., similar jobs or similar candidates).
     * Pattern: hirr:rec:{category}:e:{entityId}:p{page}:s{size}:{filterHash}
     */
    public String buildEntitySimilarityKey(
            RecommendationCategory category,
            Long entityId,
            int page,
            int size,
            String filterPayload) {

        String catPart = (category != null) ? category.name().toLowerCase() : "sim";
        String ePart = (entityId != null) ? "e:" + entityId : "e:none";
        String fHash = hashFilter(filterPayload);

        String key = String.format("%s:%s:%s:p%d:s%d:%s",
                NAMESPACE_PREFIX, catPart, ePart, page, size, fHash);

        validateKey(key);
        return key;
    }

    /**
     * Builds a candidate-to-job compatibility match key.
     * Pattern: hirr:rec:match:u:{candidateId}:j:{jobId}
     */
    public String buildCandidateJobMatchKey(Long candidateId, Long jobId) {
        String uPart = (candidateId != null) ? "u:" + candidateId : "u:none";
        String jPart = (jobId != null) ? "j:" + jobId : "j:none";
        String key = String.format("%s:match:%s:%s", NAMESPACE_PREFIX, uPart, jPart);
        validateKey(key);
        return key;
    }

    /**
     * Builds a unified feed recommendation key.
     * Pattern: hirr:rec:unified:feed:u:{userId}:r:{role}:cv:{configVersion}:v:{variant}:p{page}:s{size}:{filterHash}
     */
    public String buildUnifiedFeedKey(
            Long userId,
            String role,
            String configVersion,
            String variant,
            int page,
            int size,
            String filterPayload) {

        String uPart = (userId != null) ? "u:" + userId : "u:anon";
        String rPart = (role != null) ? "r:" + sanitize(role) : "r:user";
        String cvPart = (configVersion != null && !configVersion.isBlank()) ? "cv:" + sanitize(configVersion) : "cv:default";
        String vPart = (variant != null && !variant.isBlank()) ? "v:" + sanitize(variant) : "v:control";
        String fHash = hashFilter(filterPayload);

        String key = String.format("%s:unified:feed:%s:%s:%s:%s:p%d:s%d:%s",
                NAMESPACE_PREFIX, uPart, rPart, cvPart, vPart, page, size, fHash);

        validateKey(key);
        return key;
    }

    /**
     * Builds a stampede distributed lock key for a target recommendation cache key.
     */
    public String buildStampedeLockKey(String cacheKey) {
        String hash = sha256(cacheKey != null ? cacheKey : "unknown");
        return "hirr:lock:rec:stampede:" + hash;
    }

    /**
     * Validates that the cache key conforms to security policies:
     * - Does not exceed MAX_KEY_LENGTH.
     * - Contains no sensitive PII (emails, tokens, passwords).
     * - Only uses safe ASCII characters.
     *
     * @param key Candidate Redis key
     * @return true if valid
     * @throws IllegalArgumentException if the key violates security or length rules
     */
    public boolean validateKey(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Cache key cannot be null or blank");
        }
        if (key.length() > MAX_KEY_LENGTH) {
            throw new IllegalArgumentException("Cache key length (" + key.length() + ") exceeds maximum allowed limit (" + MAX_KEY_LENGTH + ")");
        }

        String lowerKey = key.toLowerCase();
        for (String sensitive : SENSITIVE_PATTERNS) {
            if (lowerKey.contains(sensitive)) {
                log.warn("Blocked potentially sensitive string in cache key: [{}] matched sensitive pattern [{}]", key, sensitive);
                throw new SecurityException("Cache key contains disallowed sensitive pattern: " + sensitive);
            }
        }

        if (!SAFE_KEY_PATTERN.matcher(key).matches()) {
            throw new IllegalArgumentException("Cache key contains illegal characters: " + key);
        }

        return true;
    }

    public String hashFilter(String filterPayload) {
        if (filterPayload == null || filterPayload.isBlank()) {
            return "default";
        }
        return sha256(filterPayload).substring(0, 16);
    }

    private String sanitize(String input) {
        if (input == null) return "none";
        return input.trim().toLowerCase().replaceAll("[^a-zA-Z0-9_-]", "");
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.trim().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }
}
