package com.hyrrapp.modules.calendar.service;

public interface CalendarSecurityAuditService {

    void recordAuditEvent(
            String actorEmail,
            String actorRole,
            String action,
            String resourceType,
            String resourceId,
            String outcome,
            String severity,
            String message
    );

    void recordAccessDenied(
            String actorEmail,
            String actorRole,
            String action,
            String resourceType,
            String resourceId,
            String reason
    );

    void recordPermissionChange(
            String actorEmail,
            String action,
            Long calendarId,
            Long granteeUserId,
            String permissionLevel
    );

    void recordSecurityViolation(
            String actorEmail,
            String action,
            String resourceType,
            String resourceId,
            String details
    );

    void recordAuditEvent(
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
    );
}
