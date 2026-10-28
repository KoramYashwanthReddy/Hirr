package com.hyrrapp.modules.jobs.dto;

import lombok.*;

import java.time.LocalDateTime;

/**
 * Standardized entitlement and quota response for individual and company job posters (Module 17).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobPostingEntitlementDto {

    private String ownerType; // "INDIVIDUAL" | "COMPANY"
    private Long userId;
    private Long companyId;
    private Long planId;
    private String planTier; // "FREE" | "PREMIUM" | "PRO" | "STARTER" | "ENTERPRISE" etc.
    private String planName;
    private String subscriptionStatus; // "ACTIVE" | "NONE" | "PAST_DUE" | "EXPIRED"

    // Posting credits (Dimension 1)
    private Integer totalPostsAllocated;
    private Integer postsConsumed;
    private Integer remainingPosts;
    private boolean lifetimeCredit;

    // Active jobs capacity (Dimension 2)
    private Integer maxActiveJobs;
    private Integer activeJobsCount;
    private Integer remainingActiveCapacity;

    // Temporal Billing Period
    private LocalDateTime billingPeriodStart;
    private LocalDateTime billingPeriodEnd;

    // Operation Permissions
    private boolean canCreateJob;
    private boolean canPublishJob;
    private boolean canReactivateJob;

    // Blocked Reason (if an operation is blocked)
    private String blockedReasonCode;
    private String blockedReasonMessage;

    public Integer getRemainingPostingCredits() {
        return remainingPosts != null ? remainingPosts : 0;
    }

    public Integer getRemainingActiveJobCapacity() {
        return remainingActiveCapacity != null ? remainingActiveCapacity : 0;
    }
}
