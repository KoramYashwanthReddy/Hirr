package com.hyrrapp.modules.cache.distributed.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DistributedCachePolicyDto {
    private String namespace;
    private String serviceName;
    private String domain;
    private String canonicalSource;
    private Long defaultTtlSeconds;
    private Long maxTtlSeconds;
    private BigDecimal jitterRatio;
    private Boolean allowNegativeCaching;
    private Long negativeTtlSeconds;
    private Boolean tenantIsolated;
    private Boolean evictionEligible;
    private String status;
    private LocalDateTime updatedAt;
}

