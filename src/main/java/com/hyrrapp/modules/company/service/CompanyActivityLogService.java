package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.dto.CompanyActivityLogResponse;
import com.hyrrapp.modules.company.entity.CompanyActivityLog;

import com.hyrrapp.modules.company.dto.CompanyAuditStatsResponse;

import java.util.List;

public interface CompanyActivityLogService {

    void logActivity(Long companyId, User actor, String actionType, String description, String details, String targetEmail, String targetRole);

    void logActivity(Long companyId, User actor, String actionType, String category, String status, String description, String details, String targetEmail, String targetRole, String ipAddress, String userAgent);

    List<CompanyActivityLogResponse> getActivityLogs(Long companyId, int page, int size, User currentUser);

    CompanyAuditStatsResponse getActivityStats(Long companyId, User currentUser);

    byte[] exportAuditLogsCsv(Long companyId, User currentUser);
}
