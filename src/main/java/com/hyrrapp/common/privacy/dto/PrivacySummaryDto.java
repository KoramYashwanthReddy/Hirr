package com.hyrrapp.common.privacy.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class PrivacySummaryDto {
    private long totalCategories;
    private long totalRetentionPolicies;
    private long activeRetentionPolicies;
    private long totalPrivacyRequests;
    private long pendingPrivacyRequests;
    private long completedPrivacyRequests;
    private long totalDeletionPlans;
    private long pendingOrExecutingPlans;
    private long activeRetentionHolds;
    private long totalAuditEvents;
    private double privacyHealthScore; // e.g. 98.5%
    private boolean auditorZeroMutationGuard;
}

