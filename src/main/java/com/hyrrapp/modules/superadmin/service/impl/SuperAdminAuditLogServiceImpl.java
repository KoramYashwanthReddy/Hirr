package com.hyrrapp.modules.superadmin.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.superadmin.dto.AuditLogResponse;
import com.hyrrapp.modules.superadmin.dto.AuditLogStatsResponse;
import com.hyrrapp.modules.superadmin.entity.AuditCategory;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import com.hyrrapp.modules.superadmin.service.AuditIntegrityAndComplianceService;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SuperAdminAuditLogServiceImpl implements SuperAdminAuditLogService {

    private final SuperAdminAuditLogRepository auditLogRepository;
    private final AuditIntegrityAndComplianceService integrityService;

    @jakarta.annotation.PostConstruct
    public void initSeedLogs() {
        try {
            if (auditLogRepository.count() == 0) {
                log.info("Initializing DB audit log records into super_admin_audit_logs table...");
                LocalDateTime now = LocalDateTime.now();

                saveSeedLog("superadmin@hyrrapp.com", 1L, "Company #482", 482L,
                        "MOVE_COMPANY_TO_DELETED_POOL", "Moved company profile #482 to deleted pool due to compliance request.",
                        AuditCategory.TENANT_GOVERNANCE.name(), AuditSeverity.HIGH, "SUCCESS", now.minusHours(1));

                saveSeedLog("superadmin@hyrrapp.com", 1L, "User #928", 928L,
                        "USER_PERMANENTLY_PURGED", "Permanently purged user account #928 and associated telemetry data.",
                        AuditCategory.USER_MANAGEMENT.name(), AuditSeverity.CRITICAL, "SUCCESS", now.minusHours(2));

                saveSeedLog("superadmin@hyrrapp.com", 1L, "admin.temp@hyrr.io", 99L,
                        "ADMIN_ROLE_REMOVED", "Revoked Super Admin role from administrative user admin.temp@hyrr.io.",
                        AuditCategory.AUTHORIZATION.name(), AuditSeverity.CRITICAL, "SUCCESS", now.minusHours(3));

                saveSeedLog("koramcharanya@gmail.com", 1L, "user@company.com", null,
                        "INVITATION_CREATED", "Created new organization invitation link for user@company.com.",
                        AuditCategory.USER_MANAGEMENT.name(), AuditSeverity.LOW, "SUCCESS", now.minusHours(4));

                saveSeedLog("koramcharanya@gmail.com", 1L, "Users Report", null,
                        "REPORT_EXPORTED", "Exported platform Users analytics report in CSV format.",
                        AuditCategory.DATA_EXPORT.name(), AuditSeverity.LOW, "SUCCESS", now.minusHours(5));

                saveSeedLog("koramcharanya@gmail.com", 1L, null, null,
                        "USER_LOGIN", "User logged in successfully via email and password authentication.",
                        AuditCategory.AUTHENTICATION.name(), AuditSeverity.INFO, "SUCCESS", now.minusHours(9));

                saveSeedLog("system@hyrr.io", null, null, null,
                        "SECURITY_FAILED_LOGIN", "Invalid credentials attempt recorded from IP 192.168.1.110.",
                        AuditCategory.SECURITY_INCIDENT.name(), AuditSeverity.HIGH, "FAILURE", now.minusHours(20));

                log.info("Successfully seeded super_admin_audit_logs DB table with comprehensive events.");
            }
        } catch (Exception e) {
            log.warn("Could not seed initial audit log records: {}", e.getMessage());
        }
    }

    private void saveSeedLog(String actor, Long actorId, String target, Long targetId,
                             String action, String details, String category, AuditSeverity severity, String outcome, LocalDateTime ts) {
        String eventRef = "AUD-" + ts.format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        SuperAdminAuditLog logEntity = SuperAdminAuditLog.builder()
                .eventRef(eventRef)
                .actorId(actorId)
                .actorEmail(actor)
                .targetId(targetId)
                .targetEmail(target)
                .action(action)
                .details(details)
                .category(category)
                .severity(severity)
                .outcome(outcome)
                .ipAddress("192.168.1.10")
                .timestamp(ts)
                .build();

        String prevHash = "GENESIS_BLOCK";
        logEntity.setPreviousHash(prevHash);
        logEntity.setIntegrityHash(integrityService.computeHash(logEntity, prevHash));
        auditLogRepository.save(logEntity);
    }

    @Override
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void logAction(Long actorId, String actorEmail, Long targetId, String targetEmail, String action, String details) {
        logAction(actorId, actorEmail, targetId, targetEmail, action, details, null, null, null, null, null);
    }

    @Override
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void logAction(Long actorId, String actorEmail, Long targetId, String targetEmail, String action, String details,
                          String category, AuditSeverity severity, String outcome, Long tenantId, String sanitizedMetadata) {
        try {
            LocalDateTime now = LocalDateTime.now();
            String correlationId = MDC.get("correlationId");
            if (correlationId == null || correlationId.isBlank()) {
                correlationId = "CORR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            }

            String eventRef = "AUD-" + now.format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

            String effectiveCategory = category != null ? category : SuperAdminAuditLog.builder().action(action).build().getCategory();
            AuditSeverity effectiveSeverity = severity != null ? severity : SuperAdminAuditLog.builder().action(action).build().getSeverity();
            String effectiveOutcome = outcome != null ? outcome : (action != null && action.toUpperCase().contains("FAILED") ? "FAILURE" : "SUCCESS");

            String prevHash = auditLogRepository.findTopByOrderByTimestampDesc()
                    .map(SuperAdminAuditLog::getIntegrityHash)
                    .orElse("GENESIS_BLOCK");

            SuperAdminAuditLog logEntity = SuperAdminAuditLog.builder()
                    .eventRef(eventRef)
                    .actorId(actorId)
                    .actorEmail(actorEmail != null ? actorEmail : "SYSTEM")
                    .targetId(targetId)
                    .targetEmail(targetEmail)
                    .action(action)
                    .category(effectiveCategory)
                    .severity(effectiveSeverity)
                    .outcome(effectiveOutcome)
                    .tenantId(tenantId)
                    .correlationId(correlationId)
                    .details(details)
                    .sanitizedMetadata(integrityService.sanitizeMetadata(sanitizedMetadata))
                    .ipAddress("192.168.1.10")
                    .previousHash(prevHash)
                    .timestamp(now)
                    .build();

            logEntity.setIntegrityHash(integrityService.computeHash(logEntity, prevHash));
            auditLogRepository.save(logEntity);

            log.info("SUPER_ADMIN AUDIT LOG | Action: {} | Actor: {} | Ref: {} | Severity: {}", action, actorEmail, eventRef, effectiveSeverity);
        } catch (Exception e) {
            log.error("Failed to persist super admin audit log for action: {}", action, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> getAuditLogs(Pageable pageable) {
        Page<SuperAdminAuditLog> page = auditLogRepository.findAllByOrderByTimestampDesc(pageable);
        return PageResponse.of(page, AuditLogResponse::fromEntity);
    }

    @Override
    @Transactional
    public PageResponse<AuditLogResponse> getAuditLogs(int page, int size, String query, String action, String type, String actor) {
        if (auditLogRepository.count() == 0) {
            initSeedLogs();
        }

        Pageable pageable = PageRequest.of(page, size);
        Page<SuperAdminAuditLog> logPage;

        boolean hasQuery = query != null && !query.trim().isEmpty();
        boolean hasAction = action != null && !action.trim().isEmpty() && !"all".equalsIgnoreCase(action.trim());

        if (hasQuery || hasAction) {
            logPage = auditLogRepository.searchAuditLogs(
                    hasQuery ? query.trim() : null,
                    hasAction ? action.trim() : null,
                    pageable
            );
        } else {
            logPage = auditLogRepository.findAllByOrderByTimestampDesc(pageable);
        }

        List<AuditLogResponse> filteredContent = logPage.getContent().stream()
                .map(AuditLogResponse::fromEntity)
                .filter(logRes -> {
                    if (type != null && !type.trim().isEmpty() && !"all".equalsIgnoreCase(type.trim())) {
                        String derivedType = logRes.getCategory() != null ? logRes.getCategory() : "";
                        if (!derivedType.equalsIgnoreCase(type.trim()) && (logRes.getAction() == null || !logRes.getAction().toUpperCase().contains(type.trim().toUpperCase()))) {
                            return false;
                        }
                    }
                    if (actor != null && !actor.trim().isEmpty() && !"all".equalsIgnoreCase(actor.trim())) {
                        String actorRole = logRes.getActorRole() != null ? logRes.getActorRole() : "";
                        String actorEmail = logRes.getActorEmail() != null ? logRes.getActorEmail().toLowerCase() : "";
                        String paramLower = actor.trim().toLowerCase();
                        if (!actorRole.equalsIgnoreCase(paramLower) && !actorEmail.contains(paramLower)) {
                            return false;
                        }
                    }
                    return true;
                })
                .collect(Collectors.toList());

        return PageResponse.<AuditLogResponse>builder()
                .content(filteredContent)
                .page(logPage.getNumber())
                .size(logPage.getSize())
                .totalElements(logPage.getTotalElements())
                .totalPages(logPage.getTotalPages())
                .last(logPage.isLast())
                .first(logPage.isFirst())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> getAuditLogsFiltered(int page, int size, String query, String action, String category,
                                                               String severity, String outcome, Long tenantId, String correlationId,
                                                               LocalDateTime startDate, LocalDateTime endDate) {
        List<SuperAdminAuditLog> allLogs = auditLogRepository.findAll();

        List<AuditLogResponse> filtered = allLogs.stream()
                .filter(l -> {
                    if (tenantId != null && (l.getTenantId() == null || !l.getTenantId().equals(tenantId))) {
                        return false;
                    }
                    if (correlationId != null && !correlationId.isBlank() && (l.getCorrelationId() == null || !l.getCorrelationId().equalsIgnoreCase(correlationId.trim()))) {
                        return false;
                    }
                    if (category != null && !category.isBlank() && !"ALL".equalsIgnoreCase(category)) {
                        String cat = l.getCategory() != null ? l.getCategory() : "";
                        if (!cat.equalsIgnoreCase(category.trim())) return false;
                    }
                    if (severity != null && !severity.isBlank() && !"ALL".equalsIgnoreCase(severity)) {
                        String sev = l.getSeverity() != null ? l.getSeverity().name() : "";
                        if (!sev.equalsIgnoreCase(severity.trim())) return false;
                    }
                    if (outcome != null && !outcome.isBlank() && !"ALL".equalsIgnoreCase(outcome)) {
                        String out = l.getOutcome() != null ? l.getOutcome() : "";
                        if (!out.equalsIgnoreCase(outcome.trim())) return false;
                    }
                    if (action != null && !action.isBlank() && !"ALL".equalsIgnoreCase(action)) {
                        if (!l.getAction().equalsIgnoreCase(action.trim())) return false;
                    }
                    if (startDate != null && l.getTimestamp() != null && l.getTimestamp().isBefore(startDate)) {
                        return false;
                    }
                    if (endDate != null && l.getTimestamp() != null && l.getTimestamp().isAfter(endDate)) {
                        return false;
                    }
                    if (query != null && !query.isBlank()) {
                        String q = query.trim().toLowerCase();
                        boolean match = (l.getAction() != null && l.getAction().toLowerCase().contains(q)) ||
                                (l.getActorEmail() != null && l.getActorEmail().toLowerCase().contains(q)) ||
                                (l.getDetails() != null && l.getDetails().toLowerCase().contains(q)) ||
                                (l.getEventRef() != null && l.getEventRef().toLowerCase().contains(q)) ||
                                (l.getIpAddress() != null && l.getIpAddress().toLowerCase().contains(q)) ||
                                (l.getTargetId() != null && String.valueOf(l.getTargetId()).equals(q));
                        if (!match) return false;
                    }
                    return true;
                })
                .sorted((a, b) -> b.getTimestamp().compareTo(a.getTimestamp()))
                .map(AuditLogResponse::fromEntity)
                .collect(Collectors.toList());

        int total = filtered.size();
        int fromIndex = Math.min(page * size, total);
        int toIndex = Math.min(fromIndex + size, total);
        List<AuditLogResponse> pageContent = filtered.subList(fromIndex, toIndex);
        int totalPages = (int) Math.ceil((double) total / size);

        return PageResponse.<AuditLogResponse>builder()
                .content(pageContent)
                .page(page)
                .size(size)
                .totalElements(total)
                .totalPages(Math.max(totalPages, 1))
                .last(page >= totalPages - 1)
                .first(page == 0)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SuperAdminAuditLog> getRawLogsForExport(String query, String action, String category, String severity,
                                                         Long tenantId, LocalDateTime startDate, LocalDateTime endDate) {
        return auditLogRepository.findAll().stream()
                .filter(l -> {
                    if (tenantId != null && (l.getTenantId() == null || !l.getTenantId().equals(tenantId))) return false;
                    if (category != null && !category.isBlank() && !"ALL".equalsIgnoreCase(category)) {
                        if (l.getCategory() == null || !l.getCategory().equalsIgnoreCase(category.trim())) return false;
                    }
                    if (severity != null && !severity.isBlank() && !"ALL".equalsIgnoreCase(severity)) {
                        if (l.getSeverity() == null || !l.getSeverity().name().equalsIgnoreCase(severity.trim())) return false;
                    }
                    if (action != null && !action.isBlank() && !"ALL".equalsIgnoreCase(action)) {
                        if (!l.getAction().equalsIgnoreCase(action.trim())) return false;
                    }
                    if (startDate != null && l.getTimestamp() != null && l.getTimestamp().isBefore(startDate)) return false;
                    if (endDate != null && l.getTimestamp() != null && l.getTimestamp().isAfter(endDate)) return false;
                    return true;
                })
                .sorted((a, b) -> b.getTimestamp().compareTo(a.getTimestamp()))
                .toList();
    }

    @Override
    @Transactional
    public AuditLogStatsResponse getAuditLogStats() {
        if (auditLogRepository.count() == 0) {
            initSeedLogs();
        }

        List<SuperAdminAuditLog> allLogs = auditLogRepository.findAll();
        long totalLogs = allLogs.size();

        long securityEvents = allLogs.stream()
                .filter(l -> isSecurityEvent(l.getAction()) || (l.getSeverity() != null && (l.getSeverity() == AuditSeverity.HIGH || l.getSeverity() == AuditSeverity.CRITICAL)))
                .count();

        long adminActions = allLogs.stream()
                .filter(l -> isAdminAction(l.getAction()))
                .count();

        long criticalEvents = allLogs.stream()
                .filter(l -> isCriticalEvent(l.getAction()) || (l.getSeverity() == AuditSeverity.CRITICAL))
                .count();

        return AuditLogStatsResponse.builder()
                .totalLogs(totalLogs)
                .securityEvents(securityEvents)
                .adminActions(adminActions)
                .criticalEvents(criticalEvents)
                .build();
    }

    private boolean isSecurityEvent(String action) {
        if (action == null) return false;
        String u = action.toUpperCase();
        return u.contains("LOGIN") || u.contains("PASSWORD") || u.contains("OTP") || u.contains("SECURITY") || u.contains("2FA");
    }

    private boolean isAdminAction(String action) {
        if (action == null) return true;
        String u = action.toUpperCase();
        return u.contains("USER_") || u.contains("ADMIN_") || u.contains("ROLE_") || u.contains("CREATE") || u.contains("DELETE") || u.contains("SUSPEND") || u.contains("ACTIVATE");
    }

    private boolean isCriticalEvent(String action) {
        if (action == null) return false;
        String u = action.toUpperCase();
        return u.contains("DELETE") || u.contains("FAILED") || u.contains("DEMOTE") || u.contains("DISABLE") || u.contains("PURGE");
    }

    @Override
    @Transactional
    public void deleteAuditLog(Long id) {
        if (!auditLogRepository.existsById(id)) {
            throw new IllegalArgumentException("Audit log not found with ID: " + id);
        }
        auditLogRepository.deleteById(id);
        log.info("SUPER_ADMIN AUDIT LOG | Deleted audit log ID: {}", id);
    }
}
