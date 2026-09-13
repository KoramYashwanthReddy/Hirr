package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.dto.CompanyActivityLogResponse;
import com.hyrrapp.modules.company.entity.CompanyActivityLog;

import java.util.List;

public interface CompanyActivityLogService {

    void logActivity(Long companyId, User actor, String actionType, String description, String details, String targetEmail, String targetRole);

    List<CompanyActivityLogResponse> getActivityLogs(Long companyId, int page, int size, User currentUser);
}
