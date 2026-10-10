package com.hyrrapp.modules.billing.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.billing.entity.BillingAuditLogEntity;

import java.util.Map;

public interface BillingSecurityAuditService {

    BillingAuditLogEntity recordAuditEvent(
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
            String metadataJson
    );

    Map<String, Object> getSecurityDashboardStats();

    PageResponse<BillingAuditLogEntity> getFilteredAuditLogs(
            String search,
            String action,
            String outcome,
            String severity,
            String startDateStr,
            String endDateStr,
            int page,
            int size
    );

    BillingAuditLogEntity getAuditLogById(Long id);

    byte[] exportAuditLogsCsv(
            String search,
            String action,
            String outcome,
            String severity,
            String startDateStr,
            String endDateStr,
            String actorEmail
    );

    void validateTenantAccess(Long requestedTenantId, Long callerCompanyId, boolean isSuperAdmin);
}
