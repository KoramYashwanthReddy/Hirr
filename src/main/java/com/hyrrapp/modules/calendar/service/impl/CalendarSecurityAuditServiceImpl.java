package com.hyrrapp.modules.calendar.service.impl;

import com.hyrrapp.modules.calendar.entity.CalendarAuditLog;
import com.hyrrapp.modules.calendar.repository.CalendarAuditLogRepository;
import com.hyrrapp.modules.calendar.service.CalendarSecurityAuditService;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;

@Service
@Slf4j
@RequiredArgsConstructor
public class CalendarSecurityAuditServiceImpl implements CalendarSecurityAuditService {

    private final CalendarAuditLogRepository calendarAuditLogRepository;

    private static final Pattern REDACT_PATTERNS = Pattern.compile(
            "(?i)(password|secret|token|refresh_token|access_token|api_?key|bearer)\\s*[:=]\\s*['\"]?([^'\"\\s,;]+)",
            Pattern.CASE_INSENSITIVE
    );

    @Data
    @Builder
    public static class SecurityAuditEvent {
        private String actorEmail;
        private String actorRole;
        private String action;
        private String resourceType;
        private String resourceId;
        private Long companyId;
        private String companyName;
        private String outcome;
        private String severity;
        private String message;
        private String changeSummary;
        private String errorCode;
        private LocalDateTime timestamp;
    }

    private final List<SecurityAuditEvent> auditLogBuffer = new CopyOnWriteArrayList<>();
    private static final int MAX_BUFFER_SIZE = 1000;

    @Override
    public void recordAuditEvent(
            String actorEmail,
            String actorRole,
            String action,
            String resourceType,
            String resourceId,
            String outcome,
            String severity,
            String message
    ) {
        recordAuditEvent(actorEmail, actorRole, action, resourceType, resourceId, null, null, outcome, severity, message, null, null);
    }

    @Override
    public void recordAuditEvent(
            String actorEmail,
            String actorRole,
            String action,
            String resourceType,
            String resourceId,
            Long companyId,
            String companyName,
            String outcome,
            String severity,
            String message,
            String changeSummary,
            String errorCode
    ) {
        String cleanEmail = actorEmail != null ? actorEmail.trim() : "ANONYMOUS";
        String cleanRole = actorRole != null ? actorRole.trim() : "UNKNOWN";
        String cleanResource = resourceId != null ? resourceId.trim() : "N/A";
        String cleanOutcome = outcome != null ? outcome.trim().toUpperCase() : "ALLOWED";
        String cleanSeverity = severity != null ? severity.trim().toUpperCase() : "LOW";
        String sanitizedMessage = sanitize(message);
        String sanitizedSummary = sanitize(changeSummary);

        // 1. Maintain in-memory buffer
        SecurityAuditEvent event = SecurityAuditEvent.builder()
                .actorEmail(cleanEmail)
                .actorRole(cleanRole)
                .action(action)
                .resourceType(resourceType)
                .resourceId(cleanResource)
                .companyId(companyId)
                .companyName(companyName)
                .outcome(cleanOutcome)
                .severity(cleanSeverity)
                .message(sanitizedMessage)
                .changeSummary(sanitizedSummary)
                .errorCode(errorCode)
                .timestamp(LocalDateTime.now())
                .build();

        if (auditLogBuffer.size() >= MAX_BUFFER_SIZE) {
            auditLogBuffer.remove(0);
        }
        auditLogBuffer.add(event);

        // 2. Persist to DB
        try {
            CalendarAuditLog auditLog = CalendarAuditLog.builder()
                    .actorEmail(cleanEmail)
                    .actorRole(cleanRole)
                    .action(action)
                    .resourceType(resourceType)
                    .resourceId(cleanResource)
                    .companyId(companyId)
                    .companyName(companyName)
                    .outcome(cleanOutcome)
                    .severity(cleanSeverity)
                    .message(truncate(sanitizedMessage, 1000))
                    .changeSummary(truncate(sanitizedSummary, 2000))
                    .errorCode(truncate(errorCode, 100))
                    .timestamp(LocalDateTime.now())
                    .build();
            calendarAuditLogRepository.save(auditLog);
        } catch (Exception ex) {
            log.error("[CALENDAR_SECURITY_AUDIT] Failed to persist audit log into database: {}", ex.getMessage());
        }

        // 3. Structured Logging
        if ("DENIED".equalsIgnoreCase(cleanOutcome) || "HIGH".equalsIgnoreCase(cleanSeverity) || "CRITICAL".equalsIgnoreCase(cleanSeverity) || "VIOLATION".equalsIgnoreCase(cleanOutcome)) {
            log.warn("[CALENDAR_SECURITY_AUDIT] action={} actor={} role={} company={} resource={}:{} outcome={} severity={} msg={}",
                    action, cleanEmail, cleanRole, companyId, resourceType, cleanResource, cleanOutcome, cleanSeverity, sanitizedMessage);
        } else {
            log.info("[CALENDAR_SECURITY_AUDIT] action={} actor={} role={} company={} resource={}:{} outcome={} msg={}",
                    action, cleanEmail, cleanRole, companyId, resourceType, cleanResource, cleanOutcome, sanitizedMessage);
        }
    }

    @Override
    public void recordAccessDenied(
            String actorEmail,
            String actorRole,
            String action,
            String resourceType,
            String resourceId,
            String reason
    ) {
        recordAuditEvent(actorEmail, actorRole, action, resourceType, resourceId, null, null, "DENIED", "HIGH", reason, null, "ACCESS_DENIED");
    }

    @Override
    public void recordPermissionChange(
            String actorEmail,
            String action,
            Long calendarId,
            Long granteeUserId,
            String permissionLevel
    ) {
        String msg = String.format("Permission change: calendar %d, grantee %d, level %s", calendarId, granteeUserId, permissionLevel);
        recordAuditEvent(actorEmail, "SYSTEM/OWNER", action, "CALENDAR_PERMISSION", String.valueOf(calendarId), null, null, "ALLOWED", "MEDIUM", msg, null, null);
    }

    @Override
    public void recordSecurityViolation(
            String actorEmail,
            String action,
            String resourceType,
            String resourceId,
            String details
    ) {
        recordAuditEvent(actorEmail, "UNKNOWN", action, resourceType, resourceId, null, null, "VIOLATION", "CRITICAL", details, null, "SECURITY_VIOLATION");
    }

    public List<SecurityAuditEvent> getRecentAuditEvents() {
        return Collections.unmodifiableList(new ArrayList<>(auditLogBuffer));
    }

    public void clearAuditLogs() {
        auditLogBuffer.clear();
    }

    private String sanitize(String input) {
        if (input == null) return null;
        return REDACT_PATTERNS.matcher(input).replaceAll("$1=[REDACTED]");
    }

    private String truncate(String input, int maxLen) {
        if (input == null || input.length() <= maxLen) return input;
        return input.substring(0, maxLen - 3) + "...";
    }
}
