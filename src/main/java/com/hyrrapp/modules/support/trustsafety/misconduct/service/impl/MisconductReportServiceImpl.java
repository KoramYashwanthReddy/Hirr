package com.hyrrapp.modules.support.trustsafety.misconduct.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.trustsafety.misconduct.dto.*;
import com.hyrrapp.modules.support.trustsafety.misconduct.entity.TrustSafetyMisconductReportEntity;
import com.hyrrapp.modules.support.trustsafety.misconduct.entity.TrustSafetyReportInfoRequestEntity;
import com.hyrrapp.modules.support.trustsafety.misconduct.repository.TrustSafetyMisconductReportRepository;
import com.hyrrapp.modules.support.trustsafety.misconduct.repository.TrustSafetyReportInfoRequestRepository;
import com.hyrrapp.modules.support.trustsafety.misconduct.service.MisconductReportService;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class MisconductReportServiceImpl implements MisconductReportService {

    private final TrustSafetyMisconductReportRepository reportRepository;
    private final TrustSafetyReportInfoRequestRepository infoRequestRepository;
    private final TrustSafetyAuditService auditService;
    private final SupportSecurityEvaluator securityEvaluator;

    @Override
    @Transactional
    public UserVisibleReportResponse submitReport(SubmitMisconductReportRequest request, UserPrincipal principal) {
        if (principal == null || !securityEvaluator.canSubmitMisconductReport()) {
            throw new AccessDeniedException("Authentication required to submit a misconduct report");
        }

        String reference = generateReportReference();

        // 1. Evaluate Urgency & Reporter Safety Indicators (Honest System Invariant:
        // Indicators are preliminary signals for expedited human review, not proof of guilt)
        UrgencyAssessment urgency = evaluateUrgency(request.getDescription(), request.getIncidentContext());

        // 2. Duplicate Detection (Review aid, never auto-dismisses)
        LocalDateTime sevenDaysAgo = LocalDateTime.now().minusDays(7);
        List<TrustSafetyMisconductReportEntity> existingDuplicates = reportRepository.findPotentialDuplicates(
                principal.getId(),
                request.getTargetType(),
                request.getTargetId(),
                request.getReportCategory(),
                sevenDaysAgo
        );

        boolean isDuplicate = !existingDuplicates.isEmpty();
        Long duplicateOfId = isDuplicate ? existingDuplicates.get(0).getId() : null;

        String reporterRole = "USER";
        if (principal.getAuthorities() != null && !principal.getAuthorities().isEmpty()) {
            reporterRole = principal.getAuthorities().iterator().next().getAuthority();
        }

        TrustSafetyMisconductReportEntity entity = TrustSafetyMisconductReportEntity.builder()
                .reportReference(reference)
                .reporterUserId(principal.getId())
                .reporterEmail(principal.getEmail())
                .reporterRole(reporterRole)
                .reportType(request.getReportType())
                .reportCategory(request.getReportCategory())
                .targetType(request.getTargetType())
                .targetId(request.getTargetId())
                .targetName(request.getTargetName())
                .description(request.getDescription())
                .incidentDate(request.getIncidentDate())
                .incidentContext(request.getIncidentContext())
                .status("SUBMITTED")
                .userVisibleStatus("RECEIVED")
                .priority(urgency.priority)
                .urgencyIndicator(urgency.indicator)
                .urgencyRationale(urgency.rationale)
                .requiresConfidentialityHandling(urgency.requiresConfidentiality)
                .goodFaithConfirmed(Boolean.TRUE.equals(request.getGoodFaithConfirmed()))
                .evidenceReferenceUrl(request.getEvidenceReferenceUrl())
                .evidenceNotes(request.getEvidenceNotes())
                .isDuplicate(isDuplicate)
                .duplicateOfReportId(duplicateOfId)
                .build();

        TrustSafetyMisconductReportEntity saved = reportRepository.save(entity);

        // Audit Event
        try {
            auditService.recordAuditEvent(
                    null,
                    saved.getReportReference(),
                    "MISCONDUCT_REPORT_SUBMITTED",
                    null,
                    "SUBMITTED",
                    String.valueOf(principal.getId()),
                    principal.getUsername() != null ? principal.getUsername() : principal.getEmail(),
                    "Report submitted for category " + saved.getReportCategory() + " (Urgency: " + saved.getUrgencyIndicator() + ")",
                    "{}"
            );
        } catch (Exception e) {
            log.warn("Could not log audit event for report submission {}: {}", saved.getReportReference(), e.getMessage());
        }

        return mapToUserVisible(saved, Collections.emptyList());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UserVisibleReportResponse> getMyReports(UserPrincipal principal, Pageable pageable) {
        if (principal == null || !securityEvaluator.canViewOwnMisconductReports()) {
            throw new AccessDeniedException("Authentication required to view reports");
        }

        return reportRepository.findByReporterUserId(principal.getId(), pageable)
                .map(report -> {
                    List<TrustSafetyReportInfoRequestEntity> pending = infoRequestRepository
                            .findByReportIdAndIsRespondedFalse(report.getId());
                    return mapToUserVisible(report, pending.stream()
                            .map(this::mapInfoRequest)
                            .collect(Collectors.toList()));
                });
    }

    @Override
    @Transactional(readOnly = true)
    public UserVisibleReportResponse getMyReportByReference(String reportReference, UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required");
        }

        TrustSafetyMisconductReportEntity entity = reportRepository.findByReportReference(reportReference)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + reportReference));

        if (!securityEvaluator.canViewMisconductReport(entity.getId(), entity.getReporterUserId())) {
            throw new AccessDeniedException("Access denied to report: " + reportReference);
        }

        List<TrustSafetyReportInfoRequestEntity> infoRequests = infoRequestRepository
                .findByReportIdOrderByCreatedAtAsc(entity.getId());

        return mapToUserVisible(entity, infoRequests.stream()
                .map(this::mapInfoRequest)
                .collect(Collectors.toList()));
    }

    @Override
    @Transactional(readOnly = true)
    public UserVisibleReportResponse getMyReportById(Long reportId, UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required");
        }

        TrustSafetyMisconductReportEntity entity = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found with id: " + reportId));

        if (!securityEvaluator.canViewMisconductReport(entity.getId(), entity.getReporterUserId())) {
            throw new AccessDeniedException("Access denied to report id: " + reportId);
        }

        List<TrustSafetyReportInfoRequestEntity> infoRequests = infoRequestRepository
                .findByReportIdOrderByCreatedAtAsc(entity.getId());

        return mapToUserVisible(entity, infoRequests.stream()
                .map(this::mapInfoRequest)
                .collect(Collectors.toList()));
    }

    @Override
    @Transactional
    public ReportInfoRequestResponse respondToInfoRequest(Long reportId, Long requestId, RespondToInfoRequest request, UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required");
        }

        TrustSafetyMisconductReportEntity report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found with id: " + reportId));

        if (!securityEvaluator.canRespondToAdditionalReportInfo(report.getReporterUserId())) {
            throw new AccessDeniedException("Only the original reporter can respond to information requests");
        }

        TrustSafetyReportInfoRequestEntity infoRequest = infoRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Information request not found: " + requestId));

        if (!infoRequest.getReportId().equals(reportId)) {
            throw new IllegalArgumentException("Information request does not belong to the specified report");
        }

        infoRequest.setResponseText(request.getResponseText());
        infoRequest.setRespondedAt(LocalDateTime.now());
        infoRequest.setIsResponded(true);
        TrustSafetyReportInfoRequestEntity saved = infoRequestRepository.save(infoRequest);

        // Advance report lifecycle
        report.setUserVisibleStatus("UNDER_REVIEW");
        if ("ADDITIONAL_INFO_REQUESTED".equalsIgnoreCase(report.getStatus())) {
            report.setStatus("UNDER_REVIEW");
        }
        reportRepository.save(report);

        // Audit log
        try {
            auditService.recordAuditEvent(
                    report.getInvestigationId(),
                    report.getReportReference(),
                    "REPORT_INFO_RESPONDED",
                    "ADDITIONAL_INFO_REQUESTED",
                    "UNDER_REVIEW",
                    String.valueOf(principal.getId()),
                    principal.getUsername() != null ? principal.getUsername() : principal.getEmail(),
                    "Reporter supplied requested additional information",
                    "{}"
            );
        } catch (Exception e) {
            log.warn("Could not log audit event for info response: {}", e.getMessage());
        }

        return mapInfoRequest(saved);
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private String generateReportReference() {
        int year = Year.now().getValue();
        int seq = ThreadLocalRandom.current().nextInt(1000, 9999);
        return "MCR-" + year + "-" + seq;
    }

    private UrgencyAssessment evaluateUrgency(String description, String context) {
        String combined = (description != null ? description.toLowerCase() : "") + " "
                + (context != null ? context.toLowerCase() : "");

        if (combined.contains("threat") || combined.contains("kill") || combined.contains("violence")
                || combined.contains("assault") || combined.contains("stalk")) {
            return new UrgencyAssessment(
                    "CREDIBLE_THREAT_ALLEGED",
                    "URGENT",
                    "Automated analysis flagged potential credible threat or physical safety concern requiring expedited human review.",
                    true
            );
        }

        if (combined.contains("retaliat") || combined.contains("blackmail") || combined.contains("fired")
                || combined.contains("intimidat")) {
            return new UrgencyAssessment(
                    "INTIMIDATION_OR_RETALIATION",
                    "HIGH",
                    "Automated analysis flagged potential workplace or reporting retaliation.",
                    true
            );
        }

        if (combined.contains("password") || combined.contains("ssn") || combined.contains("social security")
                || combined.contains("passport") || combined.contains("bank account")
                || combined.contains("credit card") || combined.contains("wire money")) {
            return new UrgencyAssessment(
                    "SENSITIVE_INFO_HARVESTING",
                    "HIGH",
                    "Automated analysis flagged solicitation of sensitive credentials or financial instruments.",
                    false
            );
        }

        if (combined.contains("repeated") || combined.contains("unwanted") || combined.contains("harass")
                || combined.contains("stop contacting") || combined.contains("unsolicited")) {
            return new UrgencyAssessment(
                    "REPEATED_UNWANTED_CONTACT",
                    "ELEVATED",
                    "Automated analysis flagged reported pattern of unwanted contact.",
                    false
            );
        }

        return new UrgencyAssessment("NONE", "STANDARD", null, false);
    }

    private UserVisibleReportResponse mapToUserVisible(TrustSafetyMisconductReportEntity entity, List<ReportInfoRequestResponse> infoRequests) {
        return UserVisibleReportResponse.builder()
                .id(entity.getId())
                .reportReference(entity.getReportReference())
                .reportType(entity.getReportType())
                .reportCategory(entity.getReportCategory())
                .targetType(entity.getTargetType())
                .targetId(entity.getTargetId())
                .targetName(entity.getTargetName())
                .description(entity.getDescription())
                .incidentDate(entity.getIncidentDate())
                .incidentContext(entity.getIncidentContext())
                .userVisibleStatus(entity.getUserVisibleStatus())
                .safeClosureSummary(entity.getSafeClosureSummary())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .pendingInfoRequests(infoRequests)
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

    private record UrgencyAssessment(String indicator, String priority, String rationale, boolean requiresConfidentiality) {}
}
