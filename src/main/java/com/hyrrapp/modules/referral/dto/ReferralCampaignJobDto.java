package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ReferralCampaignJobStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralCampaignJobDto {
    private Long id;
    private Long campaignId;
    private Long jobId;
    private Long companyId;
    private String jobTitle;
    private String jobDepartment;
    private String jobLocation;
    private String jobStatus;
    private String employmentType;
    private Integer openingsCount;
    private ReferralCampaignJobStatus associationStatus;
    private Integer displayPriority;
    private String customNotes;
    private boolean eligibleForReferral;
    private String eligibilityReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

