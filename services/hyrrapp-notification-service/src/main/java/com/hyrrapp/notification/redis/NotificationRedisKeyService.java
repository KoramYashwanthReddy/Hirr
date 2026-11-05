package com.hyrrapp.notification.redis;

import org.springframework.stereotype.Service;

/**
 * Module 37: Redis Key and Namespace Governance.
 * Standardizes key construction: hirr:notification:{domain}:{purpose}:{identifier}
 * Enforces tenant isolation and sanitization to eliminate key collisions and delimiter injections.
 */
@Service
public class NotificationRedisKeyService {

    private static final String ROOT_NAMESPACE = "hirr:notification:";

    /**
     * Cache key for user notification preferences.
     * Category A (Disposable Cache)
     */
    public String getPreferenceCacheKey(Long userId, Long tenantId) {
        if (userId == null) {
            throw new IllegalArgumentException("userId cannot be null for preference cache key");
        }
        if (tenantId != null) {
            return ROOT_NAMESPACE + "pref:tenant:" + tenantId + ":user:" + userId;
        }
        return ROOT_NAMESPACE + "pref:user:" + userId;
    }

    /**
     * Cache key for user unread notification count.
     * Category A (Disposable Cache)
     */
    public String getUnreadCountCacheKey(Long userId, Long tenantId) {
        if (userId == null) {
            throw new IllegalArgumentException("userId cannot be null for unread count cache key");
        }
        if (tenantId != null) {
            return ROOT_NAMESPACE + "unread:tenant:" + tenantId + ":user:" + userId;
        }
        return ROOT_NAMESPACE + "unread:user:" + userId;
    }

    /**
     * Coordination key for distributed locking.
     * Category B (Coordination State)
     */
    public String getLockKey(String domain, String resourceId) {
        if (domain == null || resourceId == null) {
            throw new IllegalArgumentException("domain and resourceId must not be null for lock key");
        }
        return ROOT_NAMESPACE + "lock:" + sanitize(domain) + ":" + sanitize(resourceId);
    }

    /**
     * Key for rate limiting evaluation.
     * Category C (Correctness-sensitive Counter)
     */
    public String getRateLimitKey(String scope, String identifier) {
        if (scope == null || identifier == null) {
            throw new IllegalArgumentException("scope and identifier must not be null for rate limit key");
        }
        return ROOT_NAMESPACE + "rate:" + sanitize(scope) + ":" + sanitize(identifier);
    }

    /**
     * Deduplication key for message event inbox.
     * Category B/C (Idempotency Token)
     */
    public String getEventDeduplicationKey(String eventKey) {
        if (eventKey == null || eventKey.isBlank()) {
            throw new IllegalArgumentException("eventKey must not be null or blank");
        }
        return ROOT_NAMESPACE + "dedup:" + sanitize(eventKey);
    }

    /**
     * Cache key for tenant notification configuration.
     * Category A (Disposable Cache, isolated per tenant)
     */
    public String getTenantConfigCacheKey(Long tenantId) {
        if (tenantId == null) {
            throw new IllegalArgumentException("tenantId cannot be null for tenant config cache key");
        }
        return ROOT_NAMESPACE + "tenant-config:" + tenantId;
    }

    /**
     * Pattern matcher for invalidating all user keys.
     */
    public String getUserWildcardPattern(Long userId, Long tenantId) {
        if (tenantId != null) {
            return ROOT_NAMESPACE + "*:tenant:" + tenantId + ":user:" + userId;
        }
        return ROOT_NAMESPACE + "*:user:" + userId;
    }

    /**
     * Sanitizes key fragments to prevent Redis key injection and delimiter attacks.
     */
    public String sanitize(String input) {
        if (input == null) {
            return "null";
        }
        // Strip colons, whitespace, newlines, and control chars
        return input.trim()
                .replace(":", "_")
                .replace(" ", "_")
                .replace("\n", "")
                .replace("\r", "")
                .replace("\t", "");
    }
}

