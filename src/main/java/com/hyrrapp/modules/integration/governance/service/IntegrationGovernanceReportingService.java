package com.hyrrapp.modules.integration.governance.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.alerts.repository.IntegrationAlertIncidentRepository;
import com.hyrrapp.modules.integration.governance.dto.EvidenceExportRequest;
import com.hyrrapp.modules.integration.governance.dto.GovernanceAuditLogDto;
import com.hyrrapp.modules.integration.governance.dto.GovernanceSummaryDto;
import com.hyrrapp.modules.integration.governance.dto.RecordAuditEventRequest;
import com.hyrrapp.modules.integration.governance.entity.IntegrationGovernanceAuditLog;
import com.hyrrapp.modules.integration.governance.entity.IntegrationIntegrityVerificationRun;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventSeverity;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventType;
import com.hyrrapp.modules.integration.governance.model.GovernanceOutcome;
import com.hyrrapp.modules.integration.governance.model.IntegrityVerificationStatus;
import com.hyrrapp.modules.integration.governance.repository.IntegrationCompliancePolicyRepository;
import com.hyrrapp.modules.integration.governance.repository.IntegrationGovernanceAuditLogRepository;
import com.hyrrapp.modules.integration.governance.repository.IntegrationIntegrityVerificationRunRepository;
import com.hyrrapp.modules.integration.logs.util.IntegrationLogSanitizer;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class IntegrationGovernanceReportingService {

    private final IntegrationGovernanceAuditLogRepository auditLogRepository;
    private final IntegrationCompliancePolicyRepository policyRepository;
    private final IntegrationIntegrityVerificationRunRepository verificationRunRepository;
    private final IntegrationAlertIncidentRepository alertIncidentRepository;
    private final IntegrationGovernanceAuditService auditService;
    private final IntegrationAuthorizationService authorizationService;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public GovernanceSummaryDto getGovernanceSummary(UserPrincipal principal, Long companyId) {
        boolean isSuperAdmin = isSuperAdmin(principal);
        Long targetCompanyId = resolveCompanyId(principal, companyId);

        long totalAudits = auditLogRepository.countAccessibleRecords(isSuperAdmin, targetCompanyId);
        long criticalCount = auditLogRepository.countBySeverity(isSuperAdmin, targetCompanyId, GovernanceEventSeverity.CRITICAL);
        long failureCount = auditLogRepository.countByOutcome(isSuperAdmin, targetCompanyId, GovernanceOutcome.FAILURE)
                + auditLogRepository.countByOutcome(isSuperAdmin, targetCompanyId, GovernanceOutcome.DENIED);
        long legalHoldCount = auditLogRepository.countLegalHold(isSuperAdmin, targetCompanyId);

        int activePolicies = policyRepository.findAccessiblePolicies(isSuperAdmin, targetCompanyId).size();

        Optional<IntegrationIntegrityVerificationRun> lastRunOpt = targetCompanyId != null
                ? verificationRunRepository.findFirstByCompanyIdOrderByCreatedAtDesc(targetCompanyId)
                : verificationRunRepository.findFirstByCompanyIdIsNullOrderByCreatedAtDesc();

        IntegrityVerificationStatus chainStatus = lastRunOpt.map(IntegrationIntegrityVerificationRun::getStatus)
                .orElse(IntegrityVerificationStatus.NO_RECORDS);
        LocalDateTime lastVerifiedAt = lastRunOpt.map(IntegrationIntegrityVerificationRun::getCreatedAt).orElse(null);

        long securityEventsCount = alertIncidentRepository.searchIncidents(
                isSuperAdmin,
                principal != null ? principal.getId() : null,
                null,
                null,
                "INTEGRATION_GOVERNANCE",
                null,
                null,
                PageRequest.of(0, 1)
        ).getTotalElements();

        LocalDateTime cutoff = LocalDateTime.now().minusDays(365);
        long eligibleRetention = auditLogRepository.countEligibleForRetention(isSuperAdmin, targetCompanyId, cutoff);

        return GovernanceSummaryDto.builder()
                .totalAuditRecords(totalAudits)
                .totalSecurityEvents(securityEventsCount)
                .activePoliciesCount(activePolicies)
                .legalHoldCount(legalHoldCount)
                .criticalSeverityCount(criticalCount)
                .failureOutcomeCount(failureCount)
                .chainIntegrityStatus(chainStatus)
                .lastIntegrityVerifiedAt(lastVerifiedAt)
                .eligibleForRetentionCount(eligibleRetention)
                .build();
    }

    @Transactional
    public byte[] exportEvidence(UserPrincipal principal, Long companyId, EvidenceExportRequest req) {
        boolean isSuperAdmin = isSuperAdmin(principal);
        Long targetCompanyId = resolveCompanyId(principal, companyId);
        String actor = principal != null ? principal.getUsername() : "SYSTEM";

        int maxRows = req.getMaxRows() != null && req.getMaxRows() > 0 ? Math.min(req.getMaxRows(), 5000) : 2000;
        Pageable pageable = PageRequest.of(0, maxRows, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<IntegrationGovernanceAuditLog> page = auditLogRepository.searchAuditLogs(
                isSuperAdmin,
                targetCompanyId,
                req.getEventType(),
                req.getSeverity(),
                req.getOutcome(),
                req.getResourceType(),
                req.getFrom(),
                req.getTo(),
                req.getQuery(),
                pageable
        );

        List<IntegrationGovernanceAuditLog> records = page.getContent();

        byte[] resultBytes;
        String format = req.getFormat() != null ? req.getFormat().trim().toUpperCase() : "CSV";

        if ("JSON".equals(format)) {
            resultBytes = exportJson(records);
        } else {
            resultBytes = exportCsv(records);
        }

        // Record audit event for evidence export
        auditService.recordEvent(RecordAuditEventRequest.builder()
                .eventType(GovernanceEventType.EVIDENCE_EXPORTED)
                .severity(GovernanceEventSeverity.INFO)
                .actorUserId(principal != null ? principal.getId() : null)
                .actorEmail(actor)
                .companyId(targetCompanyId)
                .resourceType("EVIDENCE_EXPORT")
                .actionSummary(String.format("Exported %d governance audit records in %s format", records.size(), format))
                .justification(req.getReason())
                .build());

        return resultBytes;
    }

    private byte[] exportCsv(List<IntegrationGovernanceAuditLog> records) {
        StringBuilder sb = new StringBuilder();
        // CSV Header
        sb.append("Sequence,Timestamp,Event_Type,Severity,Outcome,Actor_Email,Role,Scope,Resource_Type,Resource_ID,Action_Summary,Record_Hash,Previous_Hash,Legal_Hold\n");

        for (IntegrationGovernanceAuditLog rec : records) {
            sb.append(rec.getSequenceNumber()).append(",");
            sb.append(escapeCsv(rec.getCreatedAt() != null ? rec.getCreatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) : "")).append(",");
            sb.append(escapeCsv(rec.getEventType() != null ? rec.getEventType().name() : "")).append(",");
            sb.append(escapeCsv(rec.getSeverity() != null ? rec.getSeverity().name() : "")).append(",");
            sb.append(escapeCsv(rec.getOutcome() != null ? rec.getOutcome().name() : "")).append(",");
            sb.append(escapeCsv(rec.getActorEmail())).append(",");
            sb.append(escapeCsv(rec.getActorRole())).append(",");
            sb.append(escapeCsv(rec.getScope() != null ? rec.getScope().name() : "")).append(",");
            sb.append(escapeCsv(rec.getResourceType())).append(",");
            sb.append(escapeCsv(rec.getResourceId())).append(",");
            sb.append(escapeCsv(IntegrationLogSanitizer.sanitize(rec.getActionSummary()))).append(",");
            sb.append(escapeCsv(rec.getRecordHash())).append(",");
            sb.append(escapeCsv(rec.getPreviousHash())).append(",");
            sb.append(rec.getLegalHold() != null && rec.getLegalHold() ? "TRUE" : "FALSE");
            sb.append("\n");
        }

        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private byte[] exportJson(List<IntegrationGovernanceAuditLog> records) {
        try {
            List<GovernanceAuditLogDto> dtos = records.stream().map(auditService::toDto).toList();
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(dtos);
        } catch (Exception e) {
            log.error("Failed to serialize evidence export to JSON", e);
            throw new IllegalStateException("Failed to export JSON evidence", e);
        }
    }

    /**
     * Neutralize spreadsheet formula injection and format CSV fields.
     */
    public static String escapeCsv(String value) {
        if (value == null || value.isBlank()) {
            return "\"\"";
        }

        String sanitized = value;

        // Neutralize spreadsheet formula injection (=, +, -, @, tab, cr)
        char firstChar = sanitized.charAt(0);
        if (firstChar == '=' || firstChar == '+' || firstChar == '-' || firstChar == '@' || firstChar == '\t' || firstChar == '\r') {
            sanitized = "'" + sanitized;
        }

        // Escape double quotes
        sanitized = sanitized.replace("\"", "\"\"");

        return "\"" + sanitized + "\"";
    }

    private boolean isSuperAdmin(UserPrincipal principal) {
        return principal != null && principal.getAuthorities() != null &&
                principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN"));
    }

    private Long resolveCompanyId(UserPrincipal principal, Long requestedCompanyId) {
        if (isSuperAdmin(principal)) {
            return requestedCompanyId;
        }
        return principal != null && authorizationService != null ? authorizationService.resolvePrimaryCompanyId(principal) : null;
    }
}
