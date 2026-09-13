package com.hyrrapp.modules.superadmin.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.superadmin.dto.AuditLogResponse;
import com.hyrrapp.modules.superadmin.dto.AuditLogStatsResponse;
import org.springframework.data.domain.Pageable;

public interface SuperAdminAuditLogService {

    void logAction(Long actorId, String actorEmail, Long targetId, String targetEmail, String action, String details);

    PageResponse<AuditLogResponse> getAuditLogs(Pageable pageable);

    PageResponse<AuditLogResponse> getAuditLogs(int page, int size, String query, String action, String type, String actor);

    AuditLogStatsResponse getAuditLogStats();

    void deleteAuditLog(Long id);
}
