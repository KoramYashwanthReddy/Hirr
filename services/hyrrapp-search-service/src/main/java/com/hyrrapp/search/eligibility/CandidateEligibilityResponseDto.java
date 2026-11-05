package com.hyrrapp.search.eligibility;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic eligibility assessment response (Module 67).
 * <p>
 * Contains complete disaggregated evidence across experience, qualification, certification,
 * and employment criteria.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateEligibilityResponseDto {
    private Long candidateId;
    private Long jobId;
    private String candidateName;
    private String jobTitle;
    private EligibilityStatus overallStatus;
    private LocalDateTime evaluationTimestamp;
    @Builder.Default
    private String requirementVersion = "1.0.0";

    // Disaggregated Dimensional Results
    private ExperienceEvaluationResultDto experienceEvaluation;
    private EducationEvaluationResultDto educationEvaluation;
    private CertificationEvaluationResultDto certificationEvaluation;

    // Granular Audit Evidence
    @Builder.Default
    private List<EligibilityEvidenceItemDto> evidenceItems = new ArrayList<>();

    // Gaps and Human Review Triggers
    @Builder.Default
    private List<String> missingInformationFields = new ArrayList<>();
    @Builder.Default
    private Boolean requiresManualReview = false;

    // Legal & Ethical Transparency
    @Builder.Default
    private String disclaimer = "Deterministic evaluation against configured job requirements. " +
            "Eligibility status is an algorithmic criteria check and does not constitute an automated hiring decision.";
}

