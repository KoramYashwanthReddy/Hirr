package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.AttributionScope;
import com.hyrrapp.modules.referral.model.AttributionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateAttributionSummaryDto {
    private Long attributionId;
    private Long companyId;
    private String companyName;
    private Long campaignId;
    private String campaignName;
    private Long jobId;
    private String jobTitle;
    private AttributionScope attributionScope;
    private AttributionStatus status;
    private LocalDateTime firstInteractionAt;
    private LocalDateTime attributedAt;
    private boolean applicationAssociated;
    private Long jobApplicationId;
}

