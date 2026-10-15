package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.company.dto.*;

import java.util.List;
import java.util.Map;

public interface VerificationStateMachineService {

    ActiveWorkflowCaseDto getActiveWorkflowForCompany(Long companyId, String userEmail);

    ActiveWorkflowCaseDto getActiveWorkflowForUser(String userEmail);

    StageExecutionDto getStageDetails(Long companyId, String stageKey, String userEmail);

    StageExecutionDto startStage(Long companyId, String stageKey, String userEmail);

    StageExecutionDto saveStageData(Long companyId, String stageKey, String stageData, String userEmail);

    StageExecutionDto saveStageData(Long companyId, String stageKey, String stageData, Long expectedVersion, String userEmail);

    StageExecutionDto submitStage(Long companyId, String stageKey, String submissionNotes, String userEmail);

    StageExecutionDto reviewStage(Long caseId, String stageKey, StageReviewDecisionRequest decision, String reviewerEmail);

    ActiveWorkflowCaseDto reopenWorkflow(Long caseId, ReopenWorkflowRequest request, String reviewerEmail);

    List<Map<String, Object>> getWorkflowHistory(Long companyId, String userEmail);
}
