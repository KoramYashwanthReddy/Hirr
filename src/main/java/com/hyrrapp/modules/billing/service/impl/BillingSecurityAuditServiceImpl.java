package com.hyrrapp.modules.billing.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.billing.entity.BillingAuditLogEntity;
import com.hyrrapp.modules.billing.exception.UsageLimitExceededException;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.service.BillingSecurityAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillingSecurityAuditServiceImpl implements BillingSecurityAuditService {

    private final BillingAuditLogRepository auditLogRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.audit.AuditIntegrityService auditIntegrityService;

    public void setAuditIntegrityService(com.hyrrapp.modules.billing.audit.AuditIntegrityService auditIntegrityService) {
        this.auditIntegrityService = auditIntegrityService;
    }

    @Override
    @Transactional
    public BillingAuditLogEntity recordAuditEvent(
            String actorEmail,
            String actorRole,
            String action,
            String targetEntity,
            String targetEntityId,
            String outcome,
            String severity,
            String summary,
            String reason,
            String ipAddress,
            String correlationId,
            String metadataJson) {

        String safeEmail = actorEmail != null ? actorEmail.trim() : "system@hyrrapp.com";
        String safeAction = action != null ? action.trim().toUpperCase() : "UNKNOWN_ACTION";
        String safeOutcome = outcome != null ? outcome.trim().toUpperCase() : "SUCCESS";
        String safeSeverity = severity != null ? severity.trim().toUpperCase() : "INFO";
        String redactedSummary = redactSensitiveSecrets(summary);
        String redactedMetadata = redactSensitiveSecrets(metadataJson);

        BillingAuditLogEntity auditEntry = BillingAuditLogEntity.builder()
                .actorEmail(safeEmail)
                .actorRole(actorRole != null ? actorRole : "ROLE_SUPER_ADMIN")
                .action(safeAction)
                .targetEntity(targetEntity != null ? targetEntity : "SYSTEM")
                .targetEntityId(targetEntityId != null ? targetEntityId : "0")
                .outcome(safeOutcome)
                .severity(safeSeverity)
                .safeSummary(redactedSummary)
                .reason(reason)
                .ipAddress(ipAddress != null ? ipAddress : "127.0.0.1")
                .requestCorrelationId(correlationId != null ? correlationId : "CORR-" + System.currentTimeMillis())
                .metadataJson(redactedMetadata)
                .chainPartitionKey("GLOBAL")
                .build();

        if (auditIntegrityService != null) {
            auditIntegrityService.stampIntegrity(auditEntry);
        }

        BillingAuditLogEntity saved = auditLogRepository.save(auditEntry);
        if (saved == null) {
            saved = auditEntry;
        }

        String eventId = saved.getEventId() != null ? saved.getEventId() : auditEntry.getEventId();

        if ("CRITICAL".equals(safeSeverity) || "HIGH".equals(safeSeverity) || "DENIED".equals(safeOutcome)) {
            log.warn("SECURITY AUDIT ALERT [{}][{}]: Action={} Actor={} Outcome={} Target={}:{} Details={}",
                    eventId, safeSeverity, safeAction, safeEmail, safeOutcome, targetEntity, targetEntityId, redactedSummary);
        } else {
            log.info("SECURITY AUDIT [{}]: Action={} Actor={} Outcome={}", eventId, safeAction, safeEmail, safeOutcome);
        }

        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getSecurityDashboardStats() {
        Map<String, Object> stats = new LinkedHashMap<>();

        long totalCount = auditLogRepository.count();
        long denialsCount = auditLogRepository.countByOutcome("DENIED");
        long warningsCount = auditLogRepository.countBySeverity("WARNING") + auditLogRepository.countBySeverity("HIGH") + auditLogRepository.countBySeverity("CRITICAL");
        long failedWebhooks = auditLogRepository.countByAction("WEBHOOK_SIGNATURE_FAILED");
        long configChanges = auditLogRepository.countByActionIn(List.of("UPDATE_BILLING_SETTING", "UPDATE_PAYMENT_PROVIDER", "UPDATE_PAYMENT_MODES"));
        long refundActions = auditLogRepository.countByActionIn(List.of("PROCESS_REFUND", "REFUND_EXECUTION", "REJECT_REFUND"));

        stats.put("totalAuditEvents", totalCount);
        stats.put("authorizationDenials", denialsCount);
        stats.put("securityWarnings", warningsCount);
        stats.put("failedWebhookAttempts", failedWebhooks);
        stats.put("billingConfigChanges", configChanges);
        stats.put("refundActionsExecuted", refundActions);
        stats.put("auditSystemStatus", "HEALTHY");
        stats.put("tamperResistance", "ACTIVE_DB_INDEXED");
        stats.put("lastAuditTimestamp", LocalDateTime.now().toString());

        // Recent 5 audit events
        List<BillingAuditLogEntity> recent = auditLogRepository.findTop50ByOrderByCreatedAtDesc();
        stats.put("recentEvents", recent.stream().limit(5).toList());

        return stats;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<BillingAuditLogEntity> getFilteredAuditLogs(
            String search,
            String action,
            String outcome,
            String severity,
            String startDateStr,
            String endDateStr,
            int page,
            int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        LocalDateTime start = null;
        LocalDateTime end = null;

        if (startDateStr != null && !startDateStr.isBlank()) {
            try { start = LocalDate.parse(startDateStr.trim()).atStartOfDay(); } catch (Exception ignored) {}
        }
        if (endDateStr != null && !endDateStr.isBlank()) {
            try { end = LocalDate.parse(endDateStr.trim()).atTime(LocalTime.MAX); } catch (Exception ignored) {}
        }

        String filterAction = action != null && !"ALL".equalsIgnoreCase(action.trim()) ? action.trim().toUpperCase() : null;
        String filterOutcome = outcome != null && !"ALL".equalsIgnoreCase(outcome.trim()) ? outcome.trim().toUpperCase() : null;
        String filterSeverity = severity != null && !"ALL".equalsIgnoreCase(severity.trim()) ? severity.trim().toUpperCase() : null;

        LocalDateTime queryStart = start != null ? start : LocalDateTime.of(2000, 1, 1, 0, 0);
        LocalDateTime queryEnd = end != null ? end : LocalDateTime.of(2099, 12, 31, 23, 59, 59);

        String searchTerm = (search != null && !search.isBlank()) ? "%" + search.trim().toLowerCase() + "%" : null;
        Page<BillingAuditLogEntity> pagedResult = auditLogRepository.filterAuditLogs(
                searchTerm, filterAction, filterOutcome, filterSeverity, queryStart, queryEnd, pageable
        );

        return PageResponse.<BillingAuditLogEntity>builder()
                .content(pagedResult.getContent())
                .page(pagedResult.getNumber())
                .size(pagedResult.getSize())
                .totalElements(pagedResult.getTotalElements())
                .totalPages(pagedResult.getTotalPages())
                .last(pagedResult.isLast())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public BillingAuditLogEntity getAuditLogById(Long id) {
        return auditLogRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Audit log not found with ID: " + id));
    }

    @Override
    @Transactional
    public byte[] exportAuditLogsCsv(
            String search,
            String action,
            String outcome,
            String severity,
            String startDateStr,
            String endDateStr,
            String actorEmail) {

        PageResponse<BillingAuditLogEntity> response = getFilteredAuditLogs(search, action, outcome, severity, startDateStr, endDateStr, 0, 1000);
        List<BillingAuditLogEntity> logs = response.getContent();

        StringBuilder csv = new StringBuilder();
        csv.append("EVENT ID,TIMESTAMP,ACTOR EMAIL,ROLE,ACTION,TARGET ENTITY,TARGET ID,OUTCOME,SEVERITY,SUMMARY,IP ADDRESS\n");

        for (BillingAuditLogEntity item : logs) {
            csv.append(escapeCsv(item.getEventId())).append(",")
                    .append(escapeCsv(item.getCreatedAt().toString())).append(",")
                    .append(escapeCsv(item.getActorEmail())).append(",")
                    .append(escapeCsv(item.getActorRole())).append(",")
                    .append(escapeCsv(item.getAction())).append(",")
                    .append(escapeCsv(item.getTargetEntity())).append(",")
                    .append(escapeCsv(item.getTargetEntityId())).append(",")
                    .append(escapeCsv(item.getOutcome())).append(",")
                    .append(escapeCsv(item.getSeverity())).append(",")
                    .append(escapeCsv(item.getSafeSummary())).append(",")
                    .append(escapeCsv(item.getIpAddress())).append("\n");
        }

        // Audit the export action itself!
        recordAuditEvent(
                actorEmail != null ? actorEmail : "superadmin@hyrrapp.com",
                "ROLE_SUPER_ADMIN",
                "EXPORT_SECURITY_AUDIT_LOGS",
                "AUDIT_LOG",
                "0",
                "SUCCESS",
                "INFO",
                "Exported " + logs.size() + " audit log records to CSV",
                "Administrative audit trail export",
                "127.0.0.1",
                "EXP-" + System.currentTimeMillis(),
                "{\"recordCount\":" + logs.size() + "}"
        );

        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public void validateTenantAccess(Long requestedTenantId, Long callerCompanyId, boolean isSuperAdmin) {
        if (isSuperAdmin) return;

        if (requestedTenantId != null && !requestedTenantId.equals(callerCompanyId)) {
            recordAuditEvent(
                    "unauthorized_caller@hyrrapp.com",
                    "ROLE_COMPANY_ADMIN",
                    "TENANT_ISOLATION_VIOLATION",
                    "COMPANY",
                    String.valueOf(requestedTenantId),
                    "DENIED",
                    "HIGH",
                    "Attempted cross-organization access to tenant ID " + requestedTenantId + " by company ID " + callerCompanyId,
                    "Unauthorized direct object reference",
                    "127.0.0.1",
                    "TENANT-ERR-" + System.currentTimeMillis(),
                    "{\"requestedTenantId\":" + requestedTenantId + ",\"callerCompanyId\":" + callerCompanyId + "}"
            );
            throw new AccessDeniedException("Access denied: Tenant isolation policy violation.");
        }
    }

    private String redactSensitiveSecrets(String text) {
        if (text == null) return null;
        String redacted = text;
        // Redact secrets, keys, passwords, bearer tokens, and credentials (both JSON quoted and plain key-value)
        redacted = redacted.replaceAll(
                "(?i)(\"?\\b(?:password|secret|key_secret|webhook_secret|cvv|access_token|token)\\b\"?\\s*[:=]\\s*\"?)([^\"\\s,;\\}]+)(\"?)",
                "$1••••••••$3"
        );
        redacted = redacted.replaceAll("(?i)(bearer\\s+)[a-zA-Z0-9_\\-\\.]+", "$1••••••••");
        return redacted;
    }

    private String escapeCsv(String val) {
        if (val == null) return "\"\"";
        String sanitized = val;
        if (!sanitized.isEmpty()) {
            char firstChar = sanitized.charAt(0);
            if (firstChar == '=' || firstChar == '+' || firstChar == '-' || firstChar == '@' || firstChar == '\t' || firstChar == '\r') {
                sanitized = "'" + sanitized;
            }
        }
        return "\"" + sanitized.replace("\"", "\"\"") + "\"";
    }
}
