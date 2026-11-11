package com.hyrrapp.modules.referral.recovery.dto;

import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.recovery.enums.CampaignRecoveryStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CampaignCancellationStatusDto {

    private Long campaignId;
    private String campaignCode;
    private String campaignName;
    private Long companyId;
    private ReferralCampaignStatus status;
    private LocalDateTime cancelledAt;
    private String cancellationReason;

    private String currency;
    private BigDecimal totalAllocatedBudget;
    private BigDecimal reservedAmount;
    private BigDecimal consumedAmount;
    private BigDecimal availableBudget;
    private BigDecimal recoveredAmount;
    private BigDecimal recoverableBudgetAmount;

    private int activeReservationCount;
    private int preservedReservationCount;
    private int releasedReservationCount;

    private CampaignRecoveryStatus recoveryStatus;
}

