package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.EvidenceVerificationStatus;
import com.hyrrapp.modules.referral.model.IdentityDetectionMethod;
import com.hyrrapp.modules.referral.model.IdentityFindingStatus;
import com.hyrrapp.modules.referral.model.IdentityMatchConfidence;
import com.hyrrapp.modules.referral.model.IdentityRelationshipType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralIdentityFindingDto {

    private Long id;
    private Long evaluationId;
    private Long referralId;
    private Long companyId;
    private IdentityRelationshipType relationshipType;
    private IdentityDetectionMethod detectionMethod;
    private String reasonCode;
    private String title;
    private String explanation;
    private String evidenceSource;
    private String evidenceReference;
    private EvidenceVerificationStatus verificationStatus;
    private IdentityMatchConfidence matchConfidence;
    private IdentityFindingStatus findingStatus;
    private String evidenceMetadata;
    private LocalDateTime detectedAt;
}

