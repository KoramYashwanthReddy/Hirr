package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.IdentityEvaluationStatus;
import com.hyrrapp.modules.referral.model.IdentityRelationshipType;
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
public class ReferralIdentityEvaluationDto {

    private Long id;
    private String evaluationReference;
    private Long referralId;
    private Long companyId;
    private Long referrerUserId;
    private Long candidateUserId;
    private IdentityRelationshipType primaryRelationship;
    private IdentityEvaluationStatus evaluationStatus;
    private Boolean isSelfReferral;
    private Boolean requiresHumanReview;
    private String detectionPolicyVersion;
    private String evaluationSummary;
    private String idempotencyKey;
    private Long evaluatedByUserId;
    private LocalDateTime evaluatedAt;
    private List<ReferralIdentityFindingDto> findings;
}

