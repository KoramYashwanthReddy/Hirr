package com.hyrrapp.modules.superadmin.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.superadmin.dto.AuditLogResponse;
import com.hyrrapp.modules.superadmin.dto.AuditLogStatsResponse;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

public interface SuperAdminAuditLogService {

    void logAction(Long actorId, String actorEmail, Long targetId, String targetEmail, String action, String details);

    void logAction(Long actorId, String actorEmail, Long targetId, String targetEmail, String action, String details,
                   String category, AuditSeverity severity, String outcome, Long tenantId, String sanitizedMetadata);

    PageResponse<AuditLogResponse> getAuditLogs(Pageable pageable);

    PageResponse<AuditLogResponse> getAuditLogs(int page, int size, String query, String action, String type, String actor);

    PageResponse<AuditLogResponse> getAuditLogsFiltered(int page, int size, String query, String action, String category,
                                                       String severity, String outcome, Long tenantId, String correlationId,
                                                       LocalDateTime startDate, LocalDateTime endDate);

    List<SuperAdminAuditLog> getRawLogsForExport(String query, String action, String category, String severity,
                                                 Long tenantId, LocalDateTime startDate, LocalDateTime endDate);

    AuditLogStatsResponse getAuditLogStats();

    void deleteAuditLog(Long id);
}
