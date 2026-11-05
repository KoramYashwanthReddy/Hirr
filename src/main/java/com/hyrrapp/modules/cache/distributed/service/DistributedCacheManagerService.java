package com.hyrrapp.modules.cache.distributed.service;

import com.hyrrapp.modules.cache.distributed.dto.CacheReadResult;
import com.hyrrapp.modules.cache.distributed.dto.DistributedCacheMetricsDto;
import com.hyrrapp.modules.cache.distributed.dto.TargetedEvictionRequest;

import java.time.Duration;
import java.util.Optional;
import java.util.function.Supplier;

public interface DistributedCacheManagerService {

    String buildKey(String service, String domain, String version, String tenantId, String resourceKey);

    <T> CacheReadResult<T> getOrLoad(String namespace,
                                     String resourceKey,
                                     String tenantId,
                                     Class<T> type,
                                     Supplier<Optional<T>> dbLoader);

    <T> CacheReadResult<T> getOrLoadWithVersion(String namespace,
                                                String resourceKey,
                                                String tenantId,
                                                Long expectedVersion,
                                                Class<T> type,
                                                Supplier<Optional<T>> dbLoader);

    boolean evictTargeted(TargetedEvictionRequest request);

    DistributedCacheMetricsDto getDistributedCacheMetrics();

    boolean isRedisAvailable();
}

