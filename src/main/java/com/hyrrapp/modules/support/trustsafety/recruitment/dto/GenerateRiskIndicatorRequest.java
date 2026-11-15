package com.hyrrapp.modules.support.trustsafety.recruitment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GenerateRiskIndicatorRequest {

    @NotBlank(message = "Indicator type is required")
    private String indicatorType; // MULTIPLE_JOB_REPORTS, MULTIPLE_SUSPICIOUS_COMPANY_JOBS, PAYMENT_REQUEST_ALLEGED, CONFLICTING_COMPANY_INFO, SUSPICIOUS_APPLICATION_DESTINATION, UNVERIFIED_RECRUITMENT_DOMAIN, FREQUENT_JOB_DATA_MUTATIONS, RELATED_INVESTIGATION_CONCERNS

    @NotBlank(message = "Indicator description is required")
    private String indicatorDescription;

    @NotBlank(message = "Plain language explanation is required")
    private String plainLanguageExplanation;

    private String severity; // LOW, MEDIUM, HIGH, CRITICAL

    private String originatingRecordRef;
}

