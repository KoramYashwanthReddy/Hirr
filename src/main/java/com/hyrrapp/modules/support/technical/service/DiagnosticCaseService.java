package com.hyrrapp.modules.support.technical.service;

import com.hyrrapp.modules.support.technical.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface DiagnosticCaseService {

    TechnicalWorkspaceMetricsDto getWorkspaceMetrics(String engineerId);

    Page<DiagnosticCaseDto> searchCases(
            String status,
            String severity,
            String priority,
            String category,
            String assignedEngineerId,
            String owningTeamId,
            String search,
            Pageable pageable
    );

    Page<DiagnosticCaseDto> getMyCases(String engineerId, Pageable pageable);

    Page<DiagnosticCaseDto> getUnassignedCases(Pageable pageable);

    DiagnosticCaseDto getCaseById(String caseId);

    DiagnosticCaseDto getCaseByReference(String caseReference);

    DiagnosticCaseDto createCase(CreateDiagnosticCaseRequest request, String createdBy);

    DiagnosticCaseDto updateCase(String caseId, UpdateDiagnosticCaseRequest request, String updatedBy);

    DiagnosticCaseDto assignCase(String caseId, AssignDiagnosticCaseRequest request, String actorId, String actorName, String actorRole);

    DiagnosticCaseDto transitionStatus(String caseId, String targetStatus, String reason, String actorId, String actorName, String actorRole);

    InvestigationEntryDto addInvestigationEntry(String caseId, CreateInvestigationEntryRequest request, String authorId, String authorName);

    List<InvestigationEntryDto> getInvestigationEntries(String caseId, boolean customerFacingOnly);

    EvidenceReferenceDto addEvidence(String caseId, AddEvidenceReferenceRequest request, String authorId, String authorName);

    List<EvidenceReferenceDto> getEvidence(String caseId, boolean customerFacingOnly);

    CaseRelationshipDto addRelationship(String caseId, CreateCaseRelationshipRequest request, String createdBy);

    void removeRelationship(String relationshipId, String actorId, String actorName);

    List<CaseRelationshipDto> getRelationships(String caseId);

    HandoffRecordDto initiateHandoff(String caseId, InitiateHandoffRequest request, String actorId, String actorName);

    HandoffRecordDto completeHandoff(String handoffId, CompleteHandoffRequest request, String actorId, String actorName);

    List<HandoffRecordDto> getHandoffs(String caseId);

    DiagnosticCaseDto resolveCase(String caseId, ResolveDiagnosticCaseRequest request, String resolvedBy);

    DiagnosticCaseDto reopenCase(String caseId, ReopenDiagnosticCaseRequest request, String reopenedBy);

    List<DiagnosticCaseActivityDto> getActivities(String caseId);
}

