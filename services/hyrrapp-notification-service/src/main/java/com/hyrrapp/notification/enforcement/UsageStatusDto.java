package com.hyrrapp.notification.enforcement;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Module 28: DTO representing current usage and quota status for a tenant.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UsageStatusDto {

    private Long tenantId;
    private String featureKey;
    private String periodKey;
    private int quotaLimit;
    private int consumedCount;
    private int reservedCount;
    private int availableQuota;
    private LocalDateTime lastUpdatedAt;
}

