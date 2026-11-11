package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import jakarta.validation.constraints.Min;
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
public class SubmitAddonCreditRedemptionRequest {

    private HirrCreditAccountType accountType;
    private Long ownerUserId;
    private Long companyId;
    private Long addonId;
    private String addonCode;

    @Min(value = 1, message = "quantity must be at least 1")
    @Builder.Default
    private Integer quantity = 1;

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

