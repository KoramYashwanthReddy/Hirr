package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruiterReferralPipelineSummaryDto {
    private Long companyId;
    private long totalReferrals;
    private long awaitingReviewCount;
    private long inEvaluationCount;
    private long hiredCount;
    private long terminalInactiveCount;
    private long attentionRequiredCount;
    private long recentUpdatesCount;
    private LocalDateTime generatedAt;
}

