package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.PricingDecisionQuoteStatus;
import com.hyrrapp.modules.referral.credits.enums.PricingPolicyScope;
import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditPricingDecisionDto {
    private Long id;
    private String decisionReference;
    private Long policyId;
    private String policyReference;
    private String policyCode;
    private Integer policyVersion;
    private String valuationPolicyCode;
    private Integer valuationPolicyVersion;
    private PricingPolicyScope scopeResolved;
    private Long companyId;
    private Long ownerUserId;
    private HirrCreditAccountType accountType;
    private RedeemableFeatureType featureType;
    private String featureCode;
    private String applicablePlanCode;
    private Integer quantity;
    private BigDecimal unitCreditPrice;
    private BigDecimal grossCreditAmount;
    private BigDecimal discountCreditAmount;
    private BigDecimal totalCreditRequirement;
    private Integer entitlementQuantityGranted;
    private Integer entitlementDurationDays;
    private boolean eligible;
    private String eligibilityDecisionCode;
    private List<String> rejectionReasons;
    private PricingDecisionQuoteStatus quoteStatus;
    private LocalDateTime expiresAt;
    private String boundReservationReference;
    private String idempotencyKey;
    private String correlationId;
    private LocalDateTime evaluatedAt;
}

