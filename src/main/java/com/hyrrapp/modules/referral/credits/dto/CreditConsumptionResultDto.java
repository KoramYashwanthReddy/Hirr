package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditReservationState;
import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Result DTO for a credit consumption event.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditConsumptionResultDto {

    private String reservationReference;
    private String walletReference;
    private Long ownerUserId;
    private Long companyId;

    private BigDecimal consumedCreditAmount;
    private BigDecimal releasedRemainingAmount;
    private BigDecimal walletAvailableCreditsAfter;
    private BigDecimal walletReservedCreditsAfter;
    private BigDecimal walletRedeemedCreditsAfter;

    private CreditReservationState reservationState;
    private RedeemableFeatureType featureType;
    private String businessOperationReference;

    private String consumptionLedgerTxReference;
    private String releaseLedgerTxReference;

    private boolean idempotentReplay;
    private LocalDateTime consumedAt;
}

