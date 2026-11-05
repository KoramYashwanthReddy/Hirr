package com.hyrrapp.modules.cache.distributed.dto;

import lombok.*;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DistributedCacheMetricsDto {
    private boolean redisAvailable;
    private double hitRatio;
    private long totalRequests;
    private long cacheHits;
    private long cacheMisses;
    private long cacheFallbacks;
    private long staleWritesSuppressed;
    private long invalidationCount;
    private long pendingInvalidations;
    private long failedInvalidations;
    private int registeredNamespacesCount;
    private String connectionStatus;
    private Map<String, Object> additionalDetails;
}

