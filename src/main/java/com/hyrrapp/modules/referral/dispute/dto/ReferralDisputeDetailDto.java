package com.hyrrapp.modules.referral.dispute.dto;

import com.hyrrapp.modules.referral.dispute.enums.CreditAdjustmentStatus;
import com.hyrrapp.modules.referral.dispute.enums.DisputeCategory;
import com.hyrrapp.modules.referral.dispute.enums.DisputeResolutionOutcome;
import com.hyrrapp.modules.referral.dispute.enums.DisputeStatus;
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
public class ReferralDisputeDetailDto {

    private Long id;
    private String disputeReference;
    private Long referralSubmissionId;
    private Long creditAwardId;
    private String creditAwardReference;
    private String walletReference;
    private Long accountPositionId;
    private Long companyId;
    private String companyName;
    private Long submitterUserId;
    private String submitterEmail;
    private String submitterRole;
    private DisputeCategory disputeCategory;
    private DisputeStatus status;
    private String disputeReason;
    private BigDecimal expectedCredits;
    private BigDecimal actualCredits;
    private Long assignedToUserId;
    private String assignedToEmail;
    private LocalDateTime assignedAt;
    private DisputeResolutionOutcome resolutionOutcome;
    private String resolutionRationale;
    private Long resolvedByUserId;
    private LocalDateTime resolvedAt;
    private Long closedByUserId;
    private LocalDateTime closedAt;
    private Integer reopenedCount;
    private LocalDateTime lastReopenedAt;
    private Boolean adjustmentRequired;
    private Long adjustmentId;
    private String adjustmentReference;
    private CreditAdjustmentStatus adjustmentStatus;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private List<DisputeMessageDto> messages;
    private List<DisputeAuditDto> audits;
    private List<CreditAdjustmentDto> adjustments;
}

