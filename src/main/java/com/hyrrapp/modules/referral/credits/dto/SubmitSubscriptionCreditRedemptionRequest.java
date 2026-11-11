package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.SubscriptionRedemptionOperationType;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitSubscriptionCreditRedemptionRequest {

    private HirrCreditAccountType accountType;
    private Long ownerUserId;
    private Long companyId;
    private Long planId;
    private String planCode;
    private SubscriptionRedemptionOperationType operationType;
    private String pricingDecisionReference;

    /**
     * Optional client-asserted credit amount; if supplied, must match the authoritative
     * Module 65 pricing decision amount or the request is rejected as tampering.
     */
    private BigDecimal clientAssertedCredits;

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;

    private String correlationId;
}

