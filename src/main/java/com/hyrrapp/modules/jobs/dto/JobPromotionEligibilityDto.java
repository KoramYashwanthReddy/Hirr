package com.hyrrapp.modules.jobs.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Advisory Eligibility and Entitlement DTO for job promotions (Module 18).
 * Provides full transparency on user/company plan, promotion quotas, available tiers, and blockers.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobPromotionEligibilityDto {

    private Long jobId;
    private boolean eligible;
    private String ownerType; // "INDIVIDUAL" | "COMPANY"
    private Long userId;
    private Long companyId;
    private String planTier;
    private String planName;
    private String subscriptionStatus;
    private Integer activePromotionsCount;
    private Integer maxPromotionsAllowed;
    private Integer remainingPromotionSlots;
    private Integer maxDurationDays;
    private List<String> availableTiers;
    private String blockReasonCode;
    private String blockReasonMessage;
    private Boolean jobCurrentlyPromoted;
    private Long currentPromotionId;
}
