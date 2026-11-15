package com.hyrrapp.modules.support.trustsafety.evidence.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateEnforcementRecommendationRequest {

    @NotBlank(message = "Target type is required")
    private String targetType; // JOB_POSTING, COMPANY, USER, RECRUITER

    @NotNull(message = "Target ID is required")
    private Long targetId;

    private String targetName;

    @NotBlank(message = "Action type is required")
    private String actionType; // REMOVE_JOB_POSTING, RESTRICT_COMPANY_POSTING, SUSPEND_USER_MESSAGING, REQUIRE_ADDITIONAL_VERIFICATION, FLAG_ACCOUNT_FOR_MONITORING, CLOSE_WITHOUT_ACTION

    @NotBlank(message = "Policy reason code is required")
    private String policyReasonCode; // RECRUITMENT_SCAM_CONFIRMED, HARASSMENT_POLICY_VIOLATION, IMPERSONATION_CONFIRMED, FRAUDULENT_LISTING, TERMS_VIOLATION

    @NotBlank(message = "Factual rationale is required")
    private String factualRationale;

    private String evidenceReferences;
    private String scopeDescription;

    @Builder.Default
    private Integer proposedDurationDays = 0;
}

