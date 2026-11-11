package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditAwardIssuanceStatus;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardApprovalStatus;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import lombok.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditAwardFilterRequest {

    private Long companyId;
    private Long campaignId;
    private Long referrerUserId;
    private Long referralSubmissionId;
    private RewardMilestone qualifyingMilestone;
    private CreditAwardIssuanceStatus issuanceStatus;
    private CreditRewardApprovalStatus approvalStatus;
    private CreditRewardLifecycleState lifecycleState;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime fromDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime toDate;
}

