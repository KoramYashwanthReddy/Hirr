package com.hyrrapp.modules.referral.budget.dto;

import com.hyrrapp.modules.referral.budget.enums.BountyReservationStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CampaignBountyReservationDto {

    private Long id;
    private String reservationReference;
    private Long budgetId;
    private Long companyId;
    private Long campaignId;
    private Long referralId;
    private Long applicationId;
    private String rewardObligationReference;
    private BigDecimal reservedAmount;
    private BigDecimal consumedAmount;
    private BigDecimal remainingReservedAmount;
    private Boolean isPartiallyConsumed;
    private String lastConsumptionReference;
    private String currency;
    private BountyReservationStatus status;
    private String idempotencyKey;
    private LocalDateTime holdExpiresAt;
    private LocalDateTime releasedAt;
    private String releaseReason;
    private LocalDateTime consumedAt;
    private LocalDateTime cancelledAt;
    private String cancellationReason;
    private Long createdByUserId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public boolean isPartiallyConsumed() {
        return Boolean.TRUE.equals(isPartiallyConsumed);
    }
}

