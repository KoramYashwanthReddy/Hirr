package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Authoritative submission request to activate or extend a recruitment feature using
 * included entitlements or Hirr Credits (Module 69).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubmitRecruitmentFeatureCreditRequest {

    @NotBlank(message = "operationType is required")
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
    private Boolean payWithCredits;

    private String pricingDecisionReference;
    private BigDecimal clientAssertedCredits;

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;

    private String correlationId;
}

