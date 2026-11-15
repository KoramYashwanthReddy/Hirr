package com.hyrrapp.modules.support.trustsafety.misconduct.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateMisconductRecommendationRequest {

    @NotBlank(message = "Recommendation type is required")
    private String recommendationType; // REQUEST_ADDITIONAL_VERIFICATION, REFER_PROFILE_FOR_REVIEW, REFER_COMPANY_FOR_VERIFICATION, REFER_JOB_FOR_MODERATION, RECOMMEND_CONTACT_RESTRICTION, RECOMMEND_ACCOUNT_RESTRICTION, REFER_TO_TRUST_SAFETY_WORKFLOW, CLOSE_WITHOUT_ENFORCEMENT

    @NotBlank(message = "Justification is required")
    private String justification;

    @NotBlank(message = "Target type is required")
    private String targetType;

    @NotNull(message = "Target ID is required")
    private Long targetId;
}

