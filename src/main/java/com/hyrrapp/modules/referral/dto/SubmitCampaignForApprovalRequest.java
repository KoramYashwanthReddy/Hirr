package com.hyrrapp.modules.referral.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubmitCampaignForApprovalRequest {

    private Long policyVersionId;
    private String submissionNotes;
}

