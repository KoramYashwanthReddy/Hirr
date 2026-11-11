package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditReservationState;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditRedemptionEvaluationDto {
    private boolean approved;
    private CreditReservationState reservationState;
    private RedeemableFeatureType featureType;
    private String featureCode;
    private HirrCreditAccountType accountType;
    private BigDecimal creditsRequired;
    private BigDecimal remainingAvailableCredits;
    private Integer appliedPolicyVersion;
    private Integer entitlementQuantityGranted;
    private String authoritativeActivationService;
    private String recoveryActionRequired;
    private String decisionCode;
    private String message;
    private List<String> violations;
}

