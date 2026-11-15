package com.hyrrapp.modules.support.trustsafety.misconduct.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyInvestigationEntity;
import com.hyrrapp.modules.support.trustsafety.misconduct.dto.*;
import com.hyrrapp.modules.support.trustsafety.misconduct.entity.*;
import com.hyrrapp.modules.support.trustsafety.misconduct.repository.*;
import com.hyrrapp.modules.support.trustsafety.misconduct.service.MisconductTriageService;
import com.hyrrapp.modules.support.trustsafety.repository.TrustSafetyInvestigationRepository;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class MisconductTriageServiceImpl implements MisconductTriageService {

    private final TrustSafetyMisconductReportRepository reportRepository;
    private final TrustSafetyReportTriageDecisionRepository triageDecisionRepository;
    private final TrustSafetyReportInfoRequestRepository infoRequestRepository;
    private final TrustSafetyMisconductRecommendationRepository recommendationRepository;
    private final TrustSafetyReportNoteRepository noteRepository;
    private final TrustSafetyInvestigationRepository investigationRepository;
    private final TrustSafetyAuditService auditService;
    private final SupportSecurityEvaluator securityEvaluator;

    @Override
    @Transactional(readOnly = true)
    public MisconductDashboardStatsDto getDashboardStats() {
        return MisconductDashboardStatsDto.builder()
                .totalReports(reportRepository.count())
                .awaitingTriage(reportRepository.countAwaitingTriage())
                .urgentActive(reportRepository.countUrgentActive())
                .underReview(reportRepository.countByStatus("UNDER_REVIEW"))
                .infoRequested(reportRepository.countByStatus("ADDITIONAL_INFO_REQUESTED"))
                .closedReports(reportRepository.countByStatus("CLOSED") + reportRepository.countByStatus("RESOLVED"))
                .harassmentCount(reportRepository.countByReportType("HARASSMENT"))
                .abuseCount(reportRepository.countByReportType("ABUSE"))
                .impersonationCount(reportRepository.countByReportType("IMPERSONATION"))
                .misconductCount(reportRepository.countByReportType("MISCONDUCT"))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MisconductReportTriageResponse> getQueueReports(String queue, Pageable pageable) {
        Page<TrustSafetyMisconductReportEntity> page;

        if (queue == null || "ALL_REPORTS".equalsIgnoreCase(queue)) {
            page = reportRepository.findAll(pageable);
        } else if ("AWAITING_TRIAGE".equalsIgnoreCase(queue)) {
            page = reportRepository.findAwaitingTriage(pageable);
        } else if ("URGENT_PRIORITY".equalsIgnoreCase(queue)) {
            page = reportRepository.findUrgentQueue(pageable);
        } else if ("UNDER_REVIEW".equalsIgnoreCase(queue)) {
            page = reportRepository.findUnderReview(pageable);
        } else if ("INFO_REQUESTED".equalsIgnoreCase(queue)) {
            page = reportRepository.findInfoRequested(pageable);
        } else if ("CLOSED_REPORTS".equalsIgnoreCase(queue)) {
            page = reportRepository.findClosedQueue(pageable);
        } else {
            page = reportRepository.findAll(pageable);
        }

        return page.map(r -> mapToTriageResponse(r, false));
    }

    @Override
    @Transactional(readOnly = true)
    public MisconductReportTriageResponse getReportDetails(Long reportId, UserPrincipal principal) {
        TrustSafetyMisconductReportEntity entity = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found with id: " + reportId));

        if (!securityEvaluator.canViewMisconductReport(entity.getId(), entity.getReporterUserId())) {
            throw new AccessDeniedException("Access denied to report: " + entity.getReportReference());
        }

        boolean canViewNotes = securityEvaluator.canViewReportInternalNotes();
        return mapToTriageResponse(entity, canViewNotes);
    }

    @Override
    @Transactional
    public MisconductReportTriageResponse recordTriageDecision(Long reportId, RecordTriageDecisionRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canTriageMisconductReport()) {
            throw new AccessDeniedException("Unauthorized to record triage decisions");
        }

        TrustSafetyMisconductReportEntity report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found with id: " + reportId));

        String prevStatus = report.getStatus();
        String prevPriority = report.getPriority();
        String newStatus = request.getNewStatus() != null ? request.getNewStatus() : prevStatus;
        String newPriority = request.getNewPriority() != null ? request.getNewPriority() : prevPriority;

        // Apply decision semantics
        String decision = request.getDecision();
        if ("ACCEPT_FOR_REVIEW".equalsIgnoreCase(decision)) {
            newStatus = "UNDER_REVIEW";
            report.setUserVisibleStatus("UNDER_REVIEW");
        } else if ("REQUEST_ADDITIONAL_INFO".equalsIgnoreCase(decision)) {
            newStatus = "ADDITIONAL_INFO_REQUESTED";
            report.setUserVisibleStatus("INFORMATION_REQUESTED");
        } else if ("LINK_TO_INVESTIGATION".equalsIgnoreCase(decision)) {
            newStatus = "LINKED_TO_INVESTIGATION";
            report.setUserVisibleStatus("UNDER_REVIEW");
        } else if ("ESCALATE_TO_SENIOR".equalsIgnoreCase(decision)) {
            newPriority = "URGENT";
            newStatus = "UNDER_REVIEW";
            report.setUserVisibleStatus("UNDER_REVIEW");
        } else if ("CLOSE_AFTER_REVIEW".equalsIgnoreCase(decision) ||
                   "CLOSE_OUT_OF_SCOPE".equalsIgnoreCase(decision) ||
                   "CLOSE_DUPLICATE".equalsIgnoreCase(decision)) {
            newStatus = "CLOSED";
            report.setUserVisibleStatus("CLOSED");
            report.setClosedAt(LocalDateTime.now());
            if (request.getSafeClosureSummary() != null && !request.getSafeClosureSummary().isBlank()) {
                report.setSafeClosureSummary(request.getSafeClosureSummary());
            } else {
                report.setSafeClosureSummary("This report has been reviewed and concluded by Trust & Safety.");
            }
        }

        report.setStatus(newStatus);
        report.setPriority(newPriority);
        reportRepository.save(report);

        // Record triage decision
        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "system";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Trust & Safety Specialist";

        TrustSafetyReportTriageDecisionEntity decisionEntity = TrustSafetyReportTriageDecisionEntity.builder()
                .reportId(report.getId())
                .reportReference(report.getReportReference())
                .decision(decision)
                .decisionReason(request.getDecisionReason())
                .decidedById(actorId)
                .decidedByName(actorName)
                .previousStatus(prevStatus)
                .newStatus(newStatus)
                .previousPriority(prevPriority)
                .newPriority(newPriority)
                .build();
        triageDecisionRepository.save(decisionEntity);

        // Audit log
        try {
            auditService.recordAuditEvent(
                    report.getInvestigationId(),
                    report.getReportReference(),
                    "TRIAGE_DECISION_RECORDED",
                    prevStatus,
                    newStatus,
                    actorId,
                    actorName,
                    "Decision " + decision + ": " + request.getDecisionReason(),
                    "{}"
            );
        } catch (Exception e) {
            log.warn("Could not log audit event for triage decision: {}", e.getMessage());
        }

        return mapToTriageResponse(report, true);
    }

    @Override
    @Transactional
    public MisconductReportTriageResponse assignReport(Long reportId, AssignReportRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canAssignMisconductReport()) {
            throw new AccessDeniedException("Unauthorized to assign misconduct reports");
        }

        TrustSafetyMisconductReportEntity report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found with id: " + reportId));

        report.setAssignedInvestigatorId(request.getAssignedInvestigatorId());
        report.setAssignedInvestigatorName(request.getAssignedInvestigatorName());
        if ("SUBMITTED".equalsIgnoreCase(report.getStatus())) {
            report.setStatus("UNDER_REVIEW");
            report.setUserVisibleStatus("UNDER_REVIEW");
        }
        reportRepository.save(report);

        try {
            auditService.recordAuditEvent(
                    report.getInvestigationId(),
                    report.getReportReference(),
                    "REPORT_ASSIGNED",
                    report.getStatus(),
                    report.getStatus(),
                    String.valueOf(principal.getId()),
                    principal.getUsername(),
                    "Assigned report to " + request.getAssignedInvestigatorName(),
                    "{}"
            );
        } catch (Exception e) {
            log.warn("Could not log audit for report assignment: {}", e.getMessage());
        }

        return mapToTriageResponse(report, true);
    }

    @Override
    @Transactional
    public MisconductReportTriageResponse escalateReport(Long reportId, EscalateReportRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canEscalateMisconductReport()) {
            throw new AccessDeniedException("Unauthorized to escalate misconduct reports");
        }

        TrustSafetyMisconductReportEntity report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found with id: " + reportId));

        report.setPriority("URGENT");
        report.setUrgencyIndicator("ONGOING_IMMINENT_HARM");
        report.setUrgencyRationale(request.getEscalationReason());
        report.setRequiresConfidentialityHandling(true);
        reportRepository.save(report);

        try {
            auditService.recordAuditEvent(
                    report.getInvestigationId(),
                    report.getReportReference(),
                    "REPORT_ESCALATED",
                    report.getStatus(),
                    report.getStatus(),
                    String.valueOf(principal.getId()),
                    principal.getUsername(),
                    "Escalated report: " + request.getEscalationReason(),
                    "{}"
            );
        } catch (Exception e) {
            log.warn("Could not log audit for report escalation: {}", e.getMessage());
        }

        return mapToTriageResponse(report, true);
    }

    @Override
    @Transactional
    public MisconductReportTriageResponse linkInvestigation(Long reportId, LinkInvestigationRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canLinkMisconductReport()) {
            throw new AccessDeniedException("Unauthorized to link investigations to misconduct reports");
        }

        TrustSafetyMisconductReportEntity report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found with id: " + reportId));

        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(request.getInvestigationId())
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + request.getInvestigationId()));

        report.setInvestigationId(investigation.getId());
        report.setInvestigationReference(investigation.getInvestigationReference());
        if (request.getModule72InvestigationId() != null) {
            report.setModule72InvestigationId(request.getModule72InvestigationId());
        }

        report.setStatus("LINKED_TO_INVESTIGATION");
        report.setUserVisibleStatus("UNDER_REVIEW");
        reportRepository.save(report);

        try {
            auditService.recordAuditEvent(
                    investigation.getId(),
                    investigation.getInvestigationReference(),
                    "REPORT_LINKED_TO_INVESTIGATION",
                    "UNDER_REVIEW",
                    "LINKED_TO_INVESTIGATION",
                    String.valueOf(principal.getId()),
                    principal.getUsername(),
                    "Linked misconduct report " + report.getReportReference() + " to investigation " + investigation.getInvestigationReference(),
                    "{}"
            );
        } catch (Exception e) {
            log.warn("Could not log audit for linking investigation: {}", e.getMessage());
        }

        return mapToTriageResponse(report, true);
    }

    @Override
    @Transactional
    public MisconductReportTriageResponse closeReport(Long reportId, CloseReportRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canCloseMisconductReport()) {
            throw new AccessDeniedException("Unauthorized to close misconduct reports");
        }

        TrustSafetyMisconductReportEntity report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found with id: " + reportId));

        report.setStatus("CLOSED");
        report.setUserVisibleStatus("CLOSED");
        report.setClosedAt(LocalDateTime.now());
        if (request.getSafeClosureSummary() != null && !request.getSafeClosureSummary().isBlank()) {
            report.setSafeClosureSummary(request.getSafeClosureSummary());
        } else {
            report.setSafeClosureSummary("This report has been reviewed and closed in accordance with platform trust and safety policy.");
        }
        reportRepository.save(report);

        try {
            auditService.recordAuditEvent(
                    report.getInvestigationId(),
                    report.getReportReference(),
                    "REPORT_CLOSED",
                    "UNDER_REVIEW",
                    "CLOSED",
                    String.valueOf(principal.getId()),
                    principal.getUsername(),
                    "Closed report with reason: " + request.getClosureReason(),
                    "{}"
            );
        } catch (Exception e) {
            log.warn("Could not log audit for closing report: {}", e.getMessage());
        }

        return mapToTriageResponse(report, true);
    }

    @Override
    @Transactional
    public ReportInfoRequestResponse requestAdditionalInfo(Long reportId, CreateReportInfoRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canRequestAdditionalReportInfo()) {
            throw new AccessDeniedException("Unauthorized to request additional report information");
        }

        TrustSafetyMisconductReportEntity report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found with id: " + reportId));

        String actorId = String.valueOf(principal.getId());
        String actorName = principal.getUsername() != null ? principal.getUsername() : "Trust & Safety Specialist";

        TrustSafetyReportInfoRequestEntity infoRequest = TrustSafetyReportInfoRequestEntity.builder()
                .reportId(report.getId())
                .reportReference(report.getReportReference())
                .requestedById(actorId)
                .requestedByName(actorName)
                .questionText(request.getQuestionText())
                .isResponded(false)
                .build();
        TrustSafetyReportInfoRequestEntity saved = infoRequestRepository.save(infoRequest);

        report.setStatus("ADDITIONAL_INFO_REQUESTED");
        report.setUserVisibleStatus("INFORMATION_REQUESTED");
        reportRepository.save(report);

        try {
            auditService.recordAuditEvent(
                    report.getInvestigationId(),
                    report.getReportReference(),
                    "REPORT_ADDITIONAL_INFO_REQUESTED",
                    "UNDER_REVIEW",
                    "ADDITIONAL_INFO_REQUESTED",
                    actorId,
                    actorName,
                    "Requested additional information from reporter: " + request.getQuestionText(),
                    "{}"
            );
        } catch (Exception e) {
            log.warn("Could not log audit for additional info request: {}", e.getMessage());
        }

        return mapInfoRequest(saved);
    }

    @Override
    @Transactional
    public ReportNoteResponse addInternalNote(Long reportId, AddReportNoteRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canAddReportInternalNote()) {
            throw new AccessDeniedException("Unauthorized to add internal report notes");
        }

        TrustSafetyMisconductReportEntity report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found with id: " + reportId));

        String actorId = String.valueOf(principal.getId());
        String actorName = principal.getUsername() != null ? principal.getUsername() : "Trust & Safety Specialist";
        String authorRole = principal.getAuthorities() != null && !principal.getAuthorities().isEmpty()
                ? principal.getAuthorities().iterator().next().getAuthority()
                : "ROLE_TRUST_SAFETY_SPECIALIST";

        TrustSafetyReportNoteEntity note = TrustSafetyReportNoteEntity.builder()
                .reportId(report.getId())
                .reportReference(report.getReportReference())
                .authorId(actorId)
                .authorName(actorName)
                .authorRole(authorRole)
                .noteText(request.getNoteText())
                .isConfidential(Boolean.TRUE.equals(request.getIsConfidential()))
                .build();
        TrustSafetyReportNoteEntity saved = noteRepository.save(note);

        try {
            auditService.recordAuditEvent(
                    report.getInvestigationId(),
                    report.getReportReference(),
                    "REPORT_INTERNAL_NOTE_ADDED",
                    report.getStatus(),
                    report.getStatus(),
                    actorId,
                    actorName,
                    "Added confidential internal note",
                    "{}"
            );
        } catch (Exception e) {
            log.warn("Could not log audit for internal note: {}", e.getMessage());
        }

        return mapNote(saved);
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private MisconductReportTriageResponse mapToTriageResponse(TrustSafetyMisconductReportEntity r, boolean includeDetails) {
        List<TriageDecisionResponse> decisions = Collections.emptyList();
        List<ReportInfoRequestResponse> infoRequests = Collections.emptyList();
        List<MisconductRecommendationResponse> recommendations = Collections.emptyList();
        List<ReportNoteResponse> notes = Collections.emptyList();

        if (includeDetails) {
            decisions = triageDecisionRepository.findByReportIdOrderByCreatedAtDesc(r.getId())
                    .stream().map(this::mapTriageDecision).collect(Collectors.toList());
            infoRequests = infoRequestRepository.findByReportIdOrderByCreatedAtAsc(r.getId())
                    .stream().map(this::mapInfoRequest).collect(Collectors.toList());
            recommendations = recommendationRepository.findByReportIdOrderByCreatedAtDesc(r.getId())
                    .stream().map(this::mapRecommendation).collect(Collectors.toList());
            notes = noteRepository.findByReportIdOrderByCreatedAtAsc(r.getId())
                    .stream().map(this::mapNote).collect(Collectors.toList());
        }

        return MisconductReportTriageResponse.builder()
                .id(r.getId())
                .reportReference(r.getReportReference())
                .reporterUserId(r.getReporterUserId())
                .reporterEmail(r.getReporterEmail())
                .reporterRole(r.getReporterRole())
                .reportType(r.getReportType())
                .reportCategory(r.getReportCategory())
                .targetType(r.getTargetType())
                .targetId(r.getTargetId())
                .targetName(r.getTargetName())
                .description(r.getDescription())
                .incidentDate(r.getIncidentDate())
                .incidentContext(r.getIncidentContext())
                .status(r.getStatus())
                .userVisibleStatus(r.getUserVisibleStatus())
                .priority(r.getPriority())
                .urgencyIndicator(r.getUrgencyIndicator())
                .urgencyRationale(r.getUrgencyRationale())
                .requiresConfidentialityHandling(r.getRequiresConfidentialityHandling())
                .goodFaithConfirmed(r.getGoodFaithConfirmed())
                .evidenceReferenceUrl(r.getEvidenceReferenceUrl())
                .evidenceNotes(r.getEvidenceNotes())
                .assignedInvestigatorId(r.getAssignedInvestigatorId())
                .assignedInvestigatorName(r.getAssignedInvestigatorName())
                .investigationId(r.getInvestigationId())
                .investigationReference(r.getInvestigationReference())
                .module72InvestigationId(r.getModule72InvestigationId())
                .isDuplicate(r.getIsDuplicate())
                .duplicateOfReportId(r.getDuplicateOfReportId())
                .safeClosureSummary(r.getSafeClosureSummary())
                .closedAt(r.getClosedAt())
                .createdAt(r.getCreatedAt())
                .updatedAt(r.getUpdatedAt())
                .triageDecisions(decisions)
                .infoRequests(infoRequests)
                .recommendations(recommendations)
                .notes(notes)
                .build();
    }

    private TriageDecisionResponse mapTriageDecision(TrustSafetyReportTriageDecisionEntity d) {
        return TriageDecisionResponse.builder()
                .id(d.getId())
                .reportId(d.getReportId())
                .reportReference(d.getReportReference())
                .decision(d.getDecision())
                .decisionReason(d.getDecisionReason())
                .decidedById(d.getDecidedById())
                .decidedByName(d.getDecidedByName())
                .previousStatus(d.getPreviousStatus())
                .newStatus(d.getNewStatus())
                .previousPriority(d.getPreviousPriority())
                .newPriority(d.getNewPriority())
                .createdAt(d.getCreatedAt())
                .build();
    }

    private ReportInfoRequestResponse mapInfoRequest(TrustSafetyReportInfoRequestEntity req) {
        return ReportInfoRequestResponse.builder()
                .id(req.getId())
                .reportId(req.getReportId())
                .reportReference(req.getReportReference())
                .requestedById(req.getRequestedById())
                .requestedByName(req.getRequestedByName())
                .questionText(req.getQuestionText())
                .isResponded(req.getIsResponded())
                .responseText(req.getResponseText())
                .respondedAt(req.getRespondedAt())
                .createdAt(req.getCreatedAt())
                .updatedAt(req.getUpdatedAt())
                .build();
    }

    private MisconductRecommendationResponse mapRecommendation(TrustSafetyMisconductRecommendationEntity rec) {
        return MisconductRecommendationResponse.builder()
                .id(rec.getId())
                .reportId(rec.getReportId())
                .reportReference(rec.getReportReference())
                .investigationId(rec.getInvestigationId())
                .recommendationType(rec.getRecommendationType())
                .justification(rec.getJustification())
                .targetType(rec.getTargetType())
                .targetId(rec.getTargetId())
                .status(rec.getStatus())
                .requestedById(rec.getRequestedById())
                .requestedByName(rec.getRequestedByName())
                .reviewedById(rec.getReviewedById())
                .reviewedByName(rec.getReviewedByName())
                .reviewNotes(rec.getReviewNotes())
                .reviewedAt(rec.getReviewedAt())
                .executedById(rec.getExecutedById())
                .executedByName(rec.getExecutedByName())
                .executionNotes(rec.getExecutionNotes())
                .executedAt(rec.getExecutedAt())
                .createdAt(rec.getCreatedAt())
                .updatedAt(rec.getUpdatedAt())
                .build();
    }

    private ReportNoteResponse mapNote(TrustSafetyReportNoteEntity n) {
        return ReportNoteResponse.builder()
                .id(n.getId())
                .reportId(n.getReportId())
                .reportReference(n.getReportReference())
                .authorId(n.getAuthorId())
                .authorName(n.getAuthorName())
                .authorRole(n.getAuthorRole())
                .noteText(n.getNoteText())
                .isConfidential(n.getIsConfidential())
                .createdAt(n.getCreatedAt())
                .build();
    }
}
