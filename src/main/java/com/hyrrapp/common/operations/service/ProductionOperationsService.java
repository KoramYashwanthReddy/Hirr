package com.hyrrapp.common.operations.service;

import com.hyrrapp.common.operations.dto.*;

import java.util.List;

public interface ProductionOperationsService {
    OpsCatalogDto getCatalog();

    OpsSummaryDto getSummary();

    List<OpsChecklistItemDto> getChecklistItems(String category, String verificationMethod, Boolean isRequired);

    OpsChecklistItemDto getChecklistItem(String itemId);

    List<OpsReadinessAssessmentDto> listAssessments(String lifecycleStatus);

    OpsReadinessAssessmentDto getAssessment(String assessmentId);

    OpsReadinessAssessmentDto createAssessment(CreateAssessmentRequest request, String actorEmail, String actorRole);

    OpsReadinessAssessmentDto evaluateAssessment(String assessmentId, String actorEmail, String actorRole);

    OpsReadinessItemResultDto submitItemResult(String assessmentId, String itemId, SubmitItemResultRequest request, String actorEmail, String actorRole);

    List<OpsReadinessItemResultDto> getAssessmentItemResults(String assessmentId);

    OpsReadinessAssessmentDto approveAssessment(String assessmentId, ApproveAssessmentRequest request, String actorEmail, String actorRole);

    List<OpsRunbookDto> listRunbooks(String category, String severity, String status);

    OpsRunbookDto getRunbook(String runbookId);

    OpsRunbookDto createRunbook(CreateRunbookRequest request, String actorEmail, String actorRole);

    OpsRunbookDto updateRunbook(String runbookId, UpdateRunbookRequest request, String actorEmail, String actorRole);

    OpsRunbookDto approveRunbook(String runbookId, String actorEmail, String actorRole);

    List<OpsRunbookDrillDto> listDrills(String runbookId, String drillType, String outcome);

    OpsRunbookDrillDto getDrill(String drillId);

    OpsRunbookDrillDto executeDrill(ExecuteDrillRequest request, String actorEmail, String actorRole);

    List<OpsExceptionDto> listExceptions(String assessmentId, String status);

    OpsExceptionDto createException(CreateExceptionRequest request, String actorEmail, String actorRole);

    OpsExceptionDto revokeException(String exceptionId, String actorEmail, String actorRole);

    List<OpsRiskDto> listRisks(String severity, String status);

    OpsRiskDto createRisk(CreateRiskRequest request, String actorEmail, String actorRole);

    OpsRiskDto updateRiskStatus(String riskId, String status, String actorEmail, String actorRole);
}
