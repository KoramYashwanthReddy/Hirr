package com.hyrrapp.modules.support.trustsafety.recruitment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateRecommendationRequest {

    @NotBlank(message = "Recommendation type is required")
    private String recommendationType; // REQUEST_COMPANY_VERIFICATION, REQUEST_ADDITIONAL_INFO, REFER_MODERATION_REVIEW, RESTRICT_JOB_POSTING, REMOVE_JOB_POSTING, REVIEW_COMPANY_PROFILE, FURTHER_INVESTIGATION, CLOSE_WITHOUT_ACTION

    @NotBlank(message = "Target entity type is required")
    private String targetEntityType; // JOB_POSTING, COMPANY, RECRUITER

    @NotBlank(message = "Target entity ID is required")
    private String targetEntityId;

    private String targetEntityName;

    @NotBlank(message = "Rationale is required")
    private String rationale;
}

