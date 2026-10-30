package com.hyrrapp.modules.recruitment.cache;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * Enterprise recruitment caching interface (Module 36).
 * Provides robust Cache-Aside access, non-blocking invalidation, and seamless fallback to PostgreSQL.
 */
public interface RecruitmentCacheService {

    <T> T getOrCompute(String key, Class<T> returnType, long baseTtlSeconds, Supplier<T> databaseLoader);

    <T> Optional<T> get(String key, Class<T> returnType);

    void put(String key, Object value, long baseTtlSeconds);

    void evict(String key);

    void evictTenantRecruitmentCaches(Long tenantId);

    void evictJobCaches(Long tenantId, Long jobId);

    boolean isAvailable();
}

