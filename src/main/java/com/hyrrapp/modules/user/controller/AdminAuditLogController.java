package com.hyrrapp.modules.user.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.superadmin.dto.AuditLogResponse;
import com.hyrrapp.modules.superadmin.dto.AuditLogStatsResponse;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/admin/audit-logs", "/api/app/admin/audit-logs"})
@RequiredArgsConstructor
public class AdminAuditLogController {

    private final SuperAdminAuditLogService auditLogService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AuditLogResponse>>> getAuditLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String actor) {
        PageResponse<AuditLogResponse> response = auditLogService.getAuditLogs(page, size, query, action, type, actor);
        return ResponseEntity.ok(ApiResponse.success("Audit logs retrieved successfully", response));
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<AuditLogStatsResponse>> getAuditLogStats() {
        AuditLogStatsResponse stats = auditLogService.getAuditLogStats();
        return ResponseEntity.ok(ApiResponse.success("Audit log stats retrieved successfully", stats));
    }
}
