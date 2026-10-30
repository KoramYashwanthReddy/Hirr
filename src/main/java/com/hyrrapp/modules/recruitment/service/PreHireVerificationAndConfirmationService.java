package com.hyrrapp.modules.recruitment.service;

import com.hyrrapp.modules.recruitment.dto.*;

import java.util.List;

public interface PreHireVerificationAndConfirmationService {

    PreHireWorkflowDto createPreHireWorkflow(Long companyId, PreHireWorkflowCreateRequest request, String username);

    PreHireWorkflowDto getWorkflowById(Long companyId, Long workflowId, String username);

    PreHireWorkflowDto getWorkflowByApplicationId(Long companyId, Long applicationId, String username);

    PreHireWorkflowDto getCandidateWorkflow(String candidateEmail);

    PreHireEvidenceSubmissionDto submitEvidence(Long caseId, PreHireEvidenceSubmissionRequest request, String candidateEmail);

    List<PreHireEvidenceSubmissionDto> getCaseEvidenceSubmissions(Long caseId, String candidateEmail);

    PreHireVerificationCaseDto reviewVerificationCase(Long companyId, Long caseId, VerificationCaseReviewRequest request, String username);

    PreHireVerificationCaseDto waiveVerificationCase(Long companyId, Long caseId, VerificationCaseWaiverRequest request, String username);

    PreHireReadinessEvaluationDto evaluateReadiness(Long companyId, Long workflowId, String username);

    FinalHiringConfirmationDto confirmFinalHiring(Long companyId, Long workflowId, FinalHiringConfirmationRequest request, String username);
}

