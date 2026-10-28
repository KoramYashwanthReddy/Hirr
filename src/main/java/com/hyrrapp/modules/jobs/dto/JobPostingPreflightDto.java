package com.hyrrapp.modules.jobs.dto;

import lombok.*;

/**
 * Advisory preflight check result for job creation, publication, or reactivation (Module 17).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobPostingPreflightDto {

    private String operation; // "CREATE_JOB" | "PUBLISH_JOB" | "REACTIVATE_JOB"
    private boolean permitted;
    private String reasonCode; // "OK" | "POSTING_CREDIT_EXHAUSTED" | "ACTIVE_JOB_CAPACITY_EXHAUSTED" | "SUBSCRIPTION_INACTIVE" | "UNAUTHORIZED"
    private String message;
    private JobPostingEntitlementDto entitlements;

    public Integer getRemainingPostingCredits() {
        return entitlements != null ? entitlements.getRemainingPostingCredits() : null;
    }

    public Integer getRemainingActiveJobCapacity() {
        return entitlements != null ? entitlements.getRemainingActiveJobCapacity() : null;
    }

    public String getBlockedReasonCode() {
        return reasonCode;
    }

    public String getBlockedReasonMessage() {
        return message;
    }
}
