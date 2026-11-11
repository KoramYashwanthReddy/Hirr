package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ConflictClassification;
import com.hyrrapp.modules.referral.model.ConflictResolutionDecision;
import com.hyrrapp.modules.referral.model.ConflictStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AttributionConflictDto {

    private Long id;
    private Long companyId;
    private Long attributionId;
    private Long campaignId;
    private String campaignName;
    private Long jobId;
    private String jobTitle;
    private Long candidateUserId;
    private String candidateEmail;

    // Existing credited referrer
    private Long existingReferrerUserId;
    private String existingReferrerName;
    private String existingReferrerEmail;

    // Competing claimant
    private Long competingReferrerUserId;
    private String competingReferrerName;
    private String competingReferrerEmail;
    private Long competingTokenId;
    private String competingMaskedToken;
    private Long competingReferralLinkId;

    // Classification & state
    private ConflictClassification conflictClassification;
    private ConflictStatus status;
    private ConflictResolutionDecision resolutionDecision;
    private String resolutionReasonCode;
    private String resolutionNotes;
    private Long resolvedByUserId;
    private String resolvedByName;
    private LocalDateTime resolvedAt;
    private String policyVersion;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

