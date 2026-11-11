package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditReservationState;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Result DTO for a credit reservation release event.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditReservationReleaseResultDto {

    private String reservationReference;
    private String walletReference;
    private Long ownerUserId;
    private Long companyId;

    private BigDecimal releasedAmount;
    private BigDecimal remainingReservedAmount;
    private BigDecimal walletAvailableCreditsAfter;
    private BigDecimal walletReservedCreditsAfter;

    private CreditReservationState reservationState;
    private String releaseLedgerTxReference;
    private String releaseReason;

    private boolean idempotentReplay;
    private LocalDateTime releasedAt;
}

