package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.FeatureAuditLog;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

public interface FeatureAuditService {

    FeatureAuditLog recordEvent(
            AuditCategory category,
            String action,
            AuditResourceType resourceType,
            String resourceId,
            String featureKey,
            String environmentKey,
            Long companyId,
            Long actorId,
            String actorEmail,
            String actorRole,
            AuditOutcome outcome,
            String reasonCode,
            String changeSummary,
            Object beforeState,
            Object afterState
    );

    FeatureAuditLog recordSecurityEvent(
            String action,
            AuditResourceType resourceType,
            String resourceId,
            String featureKey,
            String actorEmail,
            String ipAddress,
            String correlationId,
            String reasonCode,
            String details
    );

    PageResponse<FeatureAuditResponse> searchLogs(
            int page,
            int size,
            String query,
            AuditCategory category,
            String action,
            AuditOutcome outcome,
            AuditResourceType resourceType,
            String featureKey,
            String environmentKey,
            String actorEmail,
            String correlationId,
            Long companyId,
            Instant startDate,
            Instant endDate
    );

    PageResponse<FeatureAuditEventResponse> getAuditEvents(
            int page,
            int size,
            String featureKey,
            String environmentKey,
            String action,
            AuditCategory category,
            AuditOutcome outcome,
            AuditResourceType resourceType,
            String actorEmail,
            String correlationId,
            Long companyId,
            LocalDateTime from,
            LocalDateTime to
    );

    FeatureAuditDetailResponse getLogDetail(Long id);

    FeatureAuditStatsResponse getStats();

    AuditIntegrityReportResponse verifyIntegrity(Instant since);

    byte[] exportCsv(
            String query,
            AuditCategory category,
            String action,
            AuditOutcome outcome,
            AuditResourceType resourceType,
            String featureKey,
            String environmentKey,
            String actorEmail,
            Instant startDate,
            Instant endDate,
            int limit
    );

    PageResponse<FeatureAuditResponse> getFeatureAuditHistory(String featureKey, Pageable pageable);

    List<FeatureAuditResponse> getFeatureHistory(Long featureId);
}
