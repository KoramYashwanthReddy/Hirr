package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.VerificationCaseStatus;
import com.hyrrapp.modules.company.entity.VerificationStageType;

import java.util.List;

public interface CompanyVerificationContractService {

    VerificationOverviewResponse getVerificationOverview(Long companyId, String userEmail);

    List<StageExecutionDto> getVerificationStages(Long companyId, String userEmail);

    StageExecutionDto getVerificationStage(Long companyId, String stageKey, String userEmail);

    VerificationStageRequirementResponse getStageRequirements(Long companyId, String stageKey, String userEmail);

    CompanyInformationResponse getCompanyInformation(Long companyId, String userEmail);

    CompanyInformationResponse updateCompanyInformation(Long companyId, CompanyInformationUpdateRequest request, String userEmail);

    StageSubmissionResponse submitVerificationStage(Long companyId, String stageKey, StageSubmissionRequest request, String userEmail);

    List<CorrectionRequirementsResponse> getCorrectionRequirements(Long companyId, String userEmail);

    CorrectionRequirementsResponse respondToCorrection(Long companyId, Long changeRequestId, CorrectionResponseRequest request, String userEmail);

    List<EvidenceMetadataResponse> getPermittedEvidenceMetadata(Long companyId, String stageKey, String userEmail);

    List<VerificationHistoryResponse> getVerificationHistory(Long companyId, String userEmail);

    StageExecutionDto recordReviewerDecision(Long caseId, String stageKey, StageDecisionRequest request, String reviewerEmail);

    void requestReviewerClarification(Long caseId, ClarificationRequest request, String reviewerEmail);

    PageResponse<VerificationCaseResponse> getReviewerCases(
            VerificationCaseStatus status,
            VerificationStageType stage,
            String search,
            int page,
            int size,
            String sortBy,
            String sortDir,
            String reviewerEmail
    );
}
