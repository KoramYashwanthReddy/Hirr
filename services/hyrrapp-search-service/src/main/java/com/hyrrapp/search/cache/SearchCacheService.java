package com.hyrrapp.search.cache;

import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.security.SearchPrincipal;

import java.util.Optional;

/**
 * Authoritative interface for HUSP Search Caching and Invalidation (Module 43).
 *
 * <p>Enforces multi-tier caching (L1 local + L2 Redis), tenant and role authorization verification,
 * bounded fail-safe degradation on Redis outage, and precise cache invalidation upon entity mutation.</p>
 */
public interface SearchCacheService {

    /**
     * Retrieves an entry from cache if present and valid.
     *
     * <p>Enforces post-deserialization tenant and authorization tier checks.
     * Returns empty if expired, missing, corrupted, or if caller's credentials do not match.</p>
     */
    <T> Optional<T> get(String key, Class<T> targetClass, SearchPrincipal principal, Long expectedTenantId, String expectedAuthTier);

    /**
     * Convenience overload for retrieval without principal instance.
     */
    <T> Optional<T> get(String key, Class<T> targetClass, Long expectedTenantId, String expectedAuthTier);

    /**
     * Puts an entry into cache with the specified time-to-live and security attributes.
     */
    <T> void put(String key, T value, long ttlSeconds, Long tenantId, String authTier);

    /**
     * Overload supporting (key, value, tenantId, authTier, ttlSeconds).
     */
    default <T> void put(String key, T value, Long tenantId, String authTier, long ttlSeconds) {
        put(key, value, ttlSeconds, tenantId, authTier);
    }

    /**
     * Evicts a single key from all cache tiers.
     */
    void evict(String key);

    /**
     * Evicts cached entries belonging to a given search domain and tenant.
     */
    void evictByDomain(SearchEntityType domain, Long tenantId);

    /**
     * Overload allowing domain name as string.
     */
    void evictByDomain(String domain, Long tenantId);

    /**
     * Evicts all cached entries associated with a tenant.
     */
    void evictByTenant(Long tenantId);

    /**
     * Clears all cache entries across all tiers.
     */
    void clearAll();

    /**
     * Retrieves operational metrics for the search cache.
     */
    SearchCacheMetrics getMetrics();

    /**
     * Returns true if distributed Redis (L2) is currently configured and operational.
     */
    boolean isRedisConnected();

    /**
     * Estimated number of active entries in the L1 memory cache.
     */
    long getL1Size();
}
