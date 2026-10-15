package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.CompanyVerificationCase;
import com.hyrrapp.modules.company.entity.VerificationAuditEvent;
import com.hyrrapp.modules.company.entity.VerificationDocument;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface VerificationAuditService {

    VerificationAuditEvent recordEvent(VerificationAuditEvent event);

    VerificationAuditEvent recordLifecycleEvent(
            CompanyVerificationCase vCase,
            String action,
            String stage,
            String previousStatus,
            String newStatus,
            String details,
            String reason,
            User actor);

    VerificationAuditEvent recordFieldChange(
            CompanyVerificationCase vCase,
            String fieldName,
            String previousValue,
            String newValue,
            User actor,
            String reason,
            boolean isCompanyFacing);

    VerificationAuditEvent recordDecisionWithSnapshot(
            CompanyVerificationCase vCase,
            String decisionType,
            String stage,
            String reason,
            User actor,
            String outcome,
            String notes);

    VerificationAuditEvent recordEvidenceEvent(
            CompanyVerificationCase vCase,
            VerificationDocument document,
            String action,
            String details,
            User actor,
            String previousStatus,
            String newStatus);

    VerificationAuditEvent recordSecurityAudit(
            CompanyVerificationCase vCase,
            String action,
            String details,
            String outcome,
            String reason,
            String actorEmail,
            Long actorId);

    PageResponse<AuditTimelineEventDto> getTimelineForCase(
            Long caseId,
            String category,
            String stage,
            Pageable pageable,
            boolean internalView);

    List<DecisionSnapshotDto> getDecisionHistory(Long caseId);

    PageResponse<FieldChangeHistoryDto> getFieldChangeHistory(Long caseId, Pageable pageable);

    DocumentEvidenceHistoryDto getEvidenceHistory(Long caseId, Long documentId);

    PageResponse<AuditTimelineEventDto> searchAuditEvents(
            AuditSearchCriteria criteria,
            Pageable pageable,
            boolean internalView);

    String exportAuditTrail(Long caseId, String format, boolean internalView);
}
