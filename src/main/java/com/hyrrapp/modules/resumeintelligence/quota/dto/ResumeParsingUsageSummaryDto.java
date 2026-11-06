package com.hyrrapp.modules.resumeintelligence.quota.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeParsingUsageSummaryDto {
    private Long userId;
    private String planCode;
    private String planName;
    private int totalAllocatedQuota;
    private int totalConsumed;
    private int totalReserved;
    private int remainingQuota;
    private double usagePercentage;
    private long lifetimeParsedCount;
    private long successfulParsesCount;
    private long failedParsesCount;
    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;
    private LocalDateTime nextResetDate;
    private boolean quotaExhausted;

    public int getTotalAllocated() {
        return totalAllocatedQuota;
    }

    public int getConsumedCount() {
        return totalConsumed;
    }

    public int getReservedCount() {
        return totalReserved;
    }

    public int getRemainingAvailable() {
        return remainingQuota;
    }

    public boolean isUnlimited() {
        return totalAllocatedQuota == -1;
    }

    public String getSubscriptionTier() {
        return planName != null ? planName : planCode;
    }

    public LocalDateTime getPeriodEnd() {
        return currentPeriodEnd;
    }
}

