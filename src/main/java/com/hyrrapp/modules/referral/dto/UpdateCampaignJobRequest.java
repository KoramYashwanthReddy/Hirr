package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ReferralCampaignJobStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateCampaignJobRequest {

    private ReferralCampaignJobStatus status;

    private Integer displayPriority;

    private String customNotes;
}

