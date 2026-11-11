package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditReservationState;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Representation of a credit reservation hold.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditReservationDto {

    private Long id;
    private String reservationReference;
    private Long accountPositionId;
    private String walletReference;
    private HirrCreditAccountType accountType;
    private Long ownerUserId;
    private Long companyId;

    private BigDecimal reservedCreditAmount;
    private BigDecimal consumedCreditAmount;
    private BigDecimal releasedCreditAmount;
    private BigDecimal remainingReservedAmount;

    private CreditReservationState reservationState;
    private RedeemableFeatureType featureType;
    private String businessOperationType;
    private String businessOperationReference;
    private String reservationNotes;

    private LocalDateTime expiresAt;
    private LocalDateTime consumedAt;
    private LocalDateTime releasedAt;

    private String reservationTxReference;
    private String consumptionTxReference;
    private String releaseTxReference;

    private String pricingDecisionReference;
    private String pricingPolicyCode;
    private Integer pricingPolicyVersion;

    private String idempotencyKey;
    private boolean idempotentReplay;
    private String correlationId;

    private BigDecimal walletAvailableCreditsAfter;
    private BigDecimal walletReservedCreditsAfter;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

