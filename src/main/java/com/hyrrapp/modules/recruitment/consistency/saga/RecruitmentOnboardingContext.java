package com.hyrrapp.modules.recruitment.consistency.saga;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * State context propagated across the Recruitment Onboarding Saga workflow (Module 31).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruitmentOnboardingContext {
    private Long companyId;
    private Long applicationId;
    private Long candidateId;
    private Long offerId;
    private Integer offerVersion;
    private Long preHireWorkflowId;
    private String candidateEmail;
    private boolean applicationStatusUpdated;
    private boolean communicationSent;
}

