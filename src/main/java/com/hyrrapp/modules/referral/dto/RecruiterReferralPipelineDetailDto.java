package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruiterReferralPipelineDetailDto {
    private RecruiterReferralPipelineItemDto referral;

    // Additional Candidate/Referral Details
    private String notes;
    private String disqualificationReason;
    private String idempotencyKey;

    // Application Details (if linked)
    private Long assignedRecruiterId;
    private String assignedRecruiterName;
    private Long assignedHiringManagerId;
    private String assignedHiringManagerName;
    private String nextAction;
    private LocalDateTime nextActionDueAt;
    private String candidateTags;

    // Timeline
    private List<ReferralPipelineTimelineEventDto> timeline;
}

