package com.hyrrapp.modules.referral.dispute.dto;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.dispute.enums.CreditAdjustmentStatus;
import com.hyrrapp.modules.referral.dispute.enums.CreditAdjustmentType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditAdjustmentDto {

    private Long id;
    private String adjustmentReference;
    private Long disputeId;
    private String disputeReference;
    private Long targetAccountPositionId;
    private String targetWalletReference;
    private HirrCreditAccountType targetAccountType;
    private Long targetUserId;
    private Long targetCompanyId;
    private CreditAdjustmentType adjustmentType;
    private BigDecimal creditDelta;
    private Boolean increaseBalance;
    private CreditAdjustmentStatus status;
    private String reason;
    private String idempotencyKey;
    private Long requestedByUserId;
    private String requestedByRole;
    private Long authorizedByUserId;
    private LocalDateTime authorizedAt;
    private Long executedByUserId;
    private LocalDateTime executedAt;
    private String ledgerTransactionReference;
    private String failureReason;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

