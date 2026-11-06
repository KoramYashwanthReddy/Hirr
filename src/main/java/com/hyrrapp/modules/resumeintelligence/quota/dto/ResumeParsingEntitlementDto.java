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
public class ResumeParsingEntitlementDto {
    private Long userId;
    private Long billingAccountId;
    private Long subscriptionId;
    private String planCode;
    private String planName;
    private String subscriptionStatus;
    private boolean parsingAllowed;
    private boolean unlimited;
    private int allocatedQuota;
    private int consumedCount;
    private int reservedCount;
    private int remainingQuota;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private LocalDateTime nextResetDate;
    private String restrictionReason;

    public String getSubscriptionTier() {
        return planCode != null ? planCode : planName;
    }

    public int getMonthlyLimit() {
        return allocatedQuota;
    }

    public String getFeatureCode() {
        return "RESUME_PARSING";
    }

    public boolean isUnlimited() {
        return unlimited;
    }
}

