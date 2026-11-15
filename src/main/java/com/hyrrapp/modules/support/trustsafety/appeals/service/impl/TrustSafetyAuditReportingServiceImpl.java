package com.hyrrapp.modules.support.trustsafety.appeals.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.AuditReportExportResponse;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.CreateAuditReportExportRequest;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.TrustSafetyAuditOverviewDto;
import com.hyrrapp.modules.support.trustsafety.appeals.entity.TrustSafetyAppealEntity;
import com.hyrrapp.modules.support.trustsafety.appeals.entity.TrustSafetyAuditReportExportEntity;
import com.hyrrapp.modules.support.trustsafety.appeals.repository.TrustSafetyAppealRepository;
import com.hyrrapp.modules.support.trustsafety.appeals.repository.TrustSafetyAuditReportExportRepository;
import com.hyrrapp.modules.support.trustsafety.appeals.service.TrustSafetyAuditReportingService;
import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyInvestigationEntity;
import com.hyrrapp.modules.support.trustsafety.evidence.repository.*;
import com.hyrrapp.modules.support.trustsafety.repository.TrustSafetyInvestigationRepository;
import com.hyrrapp.modules.support.trustsafety.sanitizer.TrustSafetySecretSanitizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class TrustSafetyAuditReportingServiceImpl implements TrustSafetyAuditReportingService {

    private final TrustSafetyAppealRepository appealRepository;
    private final TrustSafetyAuditReportExportRepository exportRepository;
    private final TrustSafetyInvestigationRepository investigationRepository;
    private final TrustSafetyEnforcementActionRepository enforcementActionRepository;
    private final TrustSafetyEvidenceItemRepository evidenceItemRepository;
    private final TrustSafetyEvidenceIntegrityLogRepository integrityLogRepository;
    private final TrustSafetyAccessGrantRepository accessGrantRepository;
    private final SupportSecurityEvaluator securityEvaluator;
    private final TrustSafetySecretSanitizer secretSanitizer;

    @Override
    @Transactional(readOnly = true)
    public TrustSafetyAuditOverviewDto getOperationalOverview(LocalDateTime startDate, LocalDateTime endDate, UserPrincipal principal) {
        if (!securityEvaluator.canViewTrustSafetyAuditReports()) {
            throw new AccessDeniedException("Access denied: cannot view Trust and Safety audit reports");
        }

        LocalDateTime effectiveStart = startDate != null ? startDate : LocalDateTime.now().minusDays(30);
        LocalDateTime effectiveEnd = endDate != null ? endDate : LocalDateTime.now();

        List<TrustSafetyAppealEntity> appeals = appealRepository.findByDateRange(effectiveStart, effectiveEnd);
        if (appeals.isEmpty()) {
            appeals = appealRepository.findAll();
        }

        long totalAppeals = appeals.size();
        long activeBacklog = 0;
        long upheld = 0;
        long partiallyUpheld = 0;
        long overturned = 0;
        long closedNoDecision = 0;
        long awaitingFollowUp = 0;
        double totalDurationHours = 0;
        int durationCount = 0;

        for (TrustSafetyAppealEntity appeal : appeals) {
            String status = appeal.getStatus();
            String outcome = appeal.getFinalOutcome();

            if ("SUBMITTED".equalsIgnoreCase(status) || "AWAITING_REVIEW".equalsIgnoreCase(status) || "UNDER_REVIEW".equalsIgnoreCase(status)) {
                activeBacklog++;
            }
            if ("PENDING_EXECUTION".equalsIgnoreCase(appeal.getFollowUpStatus())) {
                awaitingFollowUp++;
            }

            if ("UPHELD".equalsIgnoreCase(outcome)) upheld++;
            else if ("PARTIALLY_UPHELD".equalsIgnoreCase(outcome)) partiallyUpheld++;
            else if ("OVERTURNED".equalsIgnoreCase(outcome)) overturned++;
            else if ("CLOSED_WITHOUT_DECISION".equalsIgnoreCase(outcome)) closedNoDecision++;

            if (appeal.getReviewStartedAt() != null && appeal.getDecidedAt() != null) {
                Duration d = Duration.between(appeal.getReviewStartedAt(), appeal.getDecidedAt());
                totalDurationHours += (d.toMinutes() / 60.0);
                durationCount++;
            }
        }

        long substantiveDecisions = upheld + partiallyUpheld + overturned;
        double overturnRate = substantiveDecisions > 0 ? (double) overturned / substantiveDecisions : 0.0;
        double avgDuration = durationCount > 0 ? totalDurationHours / durationCount : 0.0;

        // Investigations Metrics
        List<TrustSafetyInvestigationEntity> investigations = investigationRepository.findAll();
        long totalInv = investigations.size();
        long openInv = investigations.stream().filter(i -> "OPEN".equalsIgnoreCase(i.getStatus()) || "IN_PROGRESS".equalsIgnoreCase(i.getStatus())).count();
        long closedInv = investigations.stream().filter(i -> "CLOSED".equalsIgnoreCase(i.getStatus()) || "RESOLVED".equalsIgnoreCase(i.getStatus())).count();

        Map<String, Long> byCategory = investigations.stream()
                .filter(i -> i.getCategory() != null)
                .collect(Collectors.groupingBy(TrustSafetyInvestigationEntity::getCategory, Collectors.counting()));

        Map<String, Long> bySeverity = investigations.stream()
                .filter(i -> i.getSeverity() != null)
                .collect(Collectors.groupingBy(TrustSafetyInvestigationEntity::getSeverity, Collectors.counting()));

        // Enforcement Metrics
        long totalEnf = enforcementActionRepository.count();
        long approvedEnf = enforcementActionRepository.countByStatus("APPROVED");
        long executedEnf = enforcementActionRepository.countByStatus("EXECUTED");
        long failedEnf = enforcementActionRepository.countByStatus("EXECUTION_FAILED");
        double failureRate = (executedEnf + failedEnf) > 0 ? (double) failedEnf / (executedEnf + failedEnf) : 0.0;

        // Evidence Metrics
        long evidenceCount = evidenceItemRepository.count();
        long integrityChecks = integrityLogRepository.count();
        long mismatches = integrityLogRepository.countByVerificationStatus("INTEGRITY_MISMATCH");
        long activeGrants = accessGrantRepository.countByIsRevokedFalseAndExpiresAtAfter(LocalDateTime.now());

        return TrustSafetyAuditOverviewDto.builder()
                .totalAppealsSubmitted(totalAppeals)
                .activeAppealsBacklog(activeBacklog)
                .appealsUpheldCount(upheld)
                .appealsPartiallyUpheldCount(partiallyUpheld)
                .appealsOverturnedCount(overturned)
                .appealsClosedWithoutDecisionCount(closedNoDecision)
                .appealOverturnRate(Math.round(overturnRate * 1000.0) / 1000.0)
                .avgAppealReviewDurationHours(Math.round(avgDuration * 10.0) / 10.0)
                .appealsAwaitingFollowUpExecution(awaitingFollowUp)
                .totalInvestigations(totalInv)
                .openInvestigations(openInv)
                .closedInvestigations(closedInv)
                .investigationsByCategory(byCategory)
                .investigationsBySeverity(bySeverity)
                .totalEnforcementRecommendations(totalEnf)
                .approvedEnforcementActions(approvedEnf)
                .executedEnforcementActions(executedEnf)
                .failedExecutionAttempts(failedEnf)
                .enforcementExecutionFailureRate(Math.round(failureRate * 1000.0) / 1000.0)
                .registeredEvidenceCount(evidenceCount)
                .integrityVerificationChecks(integrityChecks)
                .integrityMismatchesFlagged(mismatches)
                .activeAccessGrantsCount(activeGrants)
                .generatedAt(LocalDateTime.now())
                .reportingScope("ENTERPRISE_TRUST_AND_SAFETY")
                .build();
    }

    @Override
    @Transactional
    public AuditReportExportResponse generateReportExport(CreateAuditReportExportRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canExportTrustSafetyAuditReports()) {
            throw new AccessDeniedException("Access denied: only Trust & Safety Managers and Administrators can export audit reports");
        }

        String exportRef = "EXP-" + Year.now().getValue() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "1";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Admin";

        StringBuilder csv = new StringBuilder();
        int recordCount = 0;

        if ("APPEALS_SUMMARY".equalsIgnoreCase(request.getReportType())) {
            csv.append("Appeal Reference,Enforcement Reference,Category,Status,Final Outcome,Appellant Email,Submitted At,Decided At\n");
            List<TrustSafetyAppealEntity> appeals = appealRepository.findAll();
            recordCount = appeals.size();
            for (TrustSafetyAppealEntity a : appeals) {
                csv.append(escapeCsv(a.getAppealReference())).append(",")
                   .append(escapeCsv(a.getEnforcementReference())).append(",")
                   .append(escapeCsv(a.getAppealCategory())).append(",")
                   .append(escapeCsv(a.getStatus())).append(",")
                   .append(escapeCsv(a.getFinalOutcome() != null ? a.getFinalOutcome() : "PENDING")).append(",")
                   .append(escapeCsv(a.getAppellantEmail())).append(",")
                   .append(escapeCsv(String.valueOf(a.getCreatedAt()))).append(",")
                   .append(escapeCsv(String.valueOf(a.getDecidedAt()))).append("\n");
            }
        } else {
            // General Operational Summary Export
            csv.append("Metric,Value,Scope,Timestamp\n");
            TrustSafetyAuditOverviewDto overview = getOperationalOverview(request.getDateRangeStart(), request.getDateRangeEnd(), principal);
            csv.append(escapeCsv("Total Appeals Submitted")).append(",").append(overview.getTotalAppealsSubmitted()).append(",ENTERPRISE,").append(LocalDateTime.now()).append("\n");
            csv.append(escapeCsv("Active Appeals Backlog")).append(",").append(overview.getActiveAppealsBacklog()).append(",ENTERPRISE,").append(LocalDateTime.now()).append("\n");
            csv.append(escapeCsv("Appeal Overturn Rate")).append(",").append(overview.getAppealOverturnRate()).append(",ENTERPRISE,").append(LocalDateTime.now()).append("\n");
            csv.append(escapeCsv("Total Investigations")).append(",").append(overview.getTotalInvestigations()).append(",ENTERPRISE,").append(LocalDateTime.now()).append("\n");
            csv.append(escapeCsv("Executed Enforcements")).append(",").append(overview.getExecutedEnforcementActions()).append(",ENTERPRISE,").append(LocalDateTime.now()).append("\n");
            recordCount = 5;
        }

        TrustSafetyAuditReportExportEntity exportEntity = TrustSafetyAuditReportExportEntity.builder()
                .exportReference(exportRef)
                .reportType(request.getReportType())
                .requestedById(actorId)
                .requestedByName(actorName)
                .dateRangeStart(request.getDateRangeStart())
                .dateRangeEnd(request.getDateRangeEnd())
                .filtersAppliedJson(request.getFiltersAppliedJson())
                .recordCount(recordCount)
                .fileFormat("CSV")
                .downloadStatus("GENERATED")
                .createdAt(LocalDateTime.now())
                .build();

        TrustSafetyAuditReportExportEntity saved = exportRepository.save(exportEntity);

        return AuditReportExportResponse.builder()
                .id(saved.getId())
                .exportReference(saved.getExportReference())
                .reportType(saved.getReportType())
                .requestedById(saved.getRequestedById())
                .requestedByName(saved.getRequestedByName())
                .dateRangeStart(saved.getDateRangeStart())
                .dateRangeEnd(saved.getDateRangeEnd())
                .filtersAppliedJson(saved.getFiltersAppliedJson())
                .recordCount(saved.getRecordCount())
                .fileFormat(saved.getFileFormat())
                .downloadStatus(saved.getDownloadStatus())
                .csvContent(csv.toString())
                .createdAt(saved.getCreatedAt())
                .build();
    }

    private String escapeCsv(String value) {
        if (value == null) return "";
        // Prevent formula injection using sanitizer
        String sanitized = secretSanitizer.sanitizeCsvField(value);
        if (sanitized.contains(",") || sanitized.contains("\"") || sanitized.contains("\n")) {
            return "\"" + sanitized.replace("\"", "\"\"") + "\"";
        }
        return sanitized;
    }
}
