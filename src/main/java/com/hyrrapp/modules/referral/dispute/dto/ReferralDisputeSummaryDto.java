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

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralDisputeSummaryDto {

    private Long id;
    private String disputeReference;
    private Long referralSubmissionId;
    private Long companyId;
    private String companyName;
    private Long submitterUserId;
    private String submitterEmail;
    private DisputeCategory disputeCategory;
    private DisputeStatus status;
    private String disputeReason;
    private BigDecimal expectedCredits;
    private BigDecimal actualCredits;
    private Long assignedToUserId;
    private String assignedToEmail;
    private DisputeResolutionOutcome resolutionOutcome;
    private Boolean adjustmentRequired;
    private String adjustmentReference;
    private CreditAdjustmentStatus adjustmentStatus;
    private Long ageInDays;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

