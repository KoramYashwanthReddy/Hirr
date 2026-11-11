package com.hyrrapp.modules.referral.credits.model;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Reusable domain contract specification for Hirr Credits redemption across supported HirrApp features (Module 56 Section 12).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureRedemptionContractSpec {
    private RedeemableFeatureType featureType;
    private String featureCode;
    private String featureName;
    private List<HirrCreditAccountType> allowedAccountTypes;
    private BigDecimal defaultCreditsRequired;
    private String entitlementOrQuotaActivated;
    private String authoritativeActivationService;
    private List<String> authorizationRequirements;
    private String idempotencyKeyStrategy;
    private String successConfirmationContract;
    private String failureRecoveryProcess;
    private String refundOrCompensatingPolicy;
    private List<String> retainedAuditFields;
}

