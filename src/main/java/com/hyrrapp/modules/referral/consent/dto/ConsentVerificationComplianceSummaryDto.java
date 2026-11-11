package com.hyrrapp.modules.referral.consent.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConsentVerificationComplianceSummaryDto {

    private Long jobApplicationId;
    private Long candidateUserId;
    private Long referralSubmissionId;
    private boolean isReferredApplication;

    // Consent compliance
    private boolean recruitmentApplicationConsentActive;
    private boolean referralAttributionConsentActive;
    private boolean verificationEvidenceProcessingConsentActive;
    private boolean consentCompliant;

    // Disclosure compliance
    private boolean referralDisclosureAcknowledged;
    private boolean disclosureCompliant;

    // Evidence summary
    private int totalEvidenceCount;
    private int pendingReviewEvidenceCount;
    private int acceptedEvidenceCount;
    private int rejectedEvidenceCount;
    private boolean evidenceCompliant;

    // Overall
    private boolean overallCompliant;
    private List<String> complianceIssues;
}

