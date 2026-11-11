package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Request payload to preview a recruitment feature credit consumption or included entitlement activation (Module 69).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PreviewRecruitmentFeatureCreditRequest {

    private String operationType;
    private String featureCode;
    private Long companyId;
    private Long ownerUserId;
    private HirrCreditAccountType accountType;

    private Long targetJobId;
    private Long targetCampaignId;

    private Integer quantity;
    private Integer requestedDurationDays;
    private LocalDateTime scheduledStartAt;

    private Boolean allowExtensionIfAlreadyFeatured;
    private Boolean preferCreditsWhenEntitlementAvailable;
}

