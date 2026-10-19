package com.hyrrapp.modules.billing.cache;

import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CacheMetricsDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private boolean redisAvailable;
    private long cacheHitCount;
    private long cacheMissCount;
    private double hitRatio;
    private long cacheFallbackCount;
    private long invalidationCount;
    private long staleWritesSuppressedCount;
    private long redisErrorCount;
    private Map<String, Long> currentGenerations;
    private long pendingInvalidationsCount;
    private LocalDateTime sampledAt;
}
