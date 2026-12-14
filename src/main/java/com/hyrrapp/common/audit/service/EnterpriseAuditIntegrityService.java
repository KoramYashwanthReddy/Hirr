package com.hyrrapp.common.audit.service;

import com.hyrrapp.common.audit.dto.*;

import java.util.List;

public interface EnterpriseAuditIntegrityService {

    org.springframework.data.domain.Page<AuditEventDto> resourceEvents(String category, String targetType, String targetId, Long companyId, org.springframework.data.domain.Pageable pageable);

    AuditCatalogDto getCatalog();

    AuditSummaryDto getSummary(String companyScope);

    AuditEventDto recordEvent(RecordAuditEventRequest request, String actorEmail, String actorRole);

    AuditEventPageResponse searchEvents(SearchAuditEventsRequest request);

    AuditEventDto getEvent(String eventId);

    IntegrityVerificationResultDto verifyIntegrity(IntegrityVerificationRequest request, String actorEmail);

    CheckpointDto createCheckpoint(CreateCheckpointRequest request, String actorEmail, String actorRole);

    List<CheckpointDto> listCheckpoints(String partitionKey);

    EvidenceDto registerEvidence(RegisterEvidenceRequest request, String actorEmail, String actorRole);

    List<EvidenceDto> listEvidence(String companyScope);

    EvidenceDto getEvidence(String evidenceId);

    EvidenceVerificationResultDto verifyEvidenceContent(String evidenceId, String actorEmail);

    List<RetentionPolicyDto> listRetentionPolicies();

    RetentionPolicyDto createRetentionPolicy(CreateRetentionPolicyRequest request, String actorEmail, String actorRole);

    RetentionPolicyDto approveRetentionPolicy(String policyId, String actorEmail, String actorRole);

    RetentionRunDto executeRetention(ExecuteRetentionRequest request, String actorEmail, String actorRole);

    List<RetentionRunDto> listRetentionRuns();

    List<LegalHoldDto> listLegalHolds(String companyScope);

    LegalHoldDto createLegalHold(CreateLegalHoldRequest request, String actorEmail, String actorRole);

    LegalHoldDto releaseLegalHold(String holdId, ReleaseLegalHoldRequest request, String actorEmail, String actorRole);

    ComplianceReportDto generateComplianceReport(GenerateComplianceReportRequest request, String actorEmail, String actorRole);

    List<ComplianceReportDto> listComplianceReports(String companyScope);

    ComplianceReportDto getComplianceReport(String reportId);

    String exportComplianceReport(String reportId, String format);

    String sanitizeCsvCell(String value);
}

