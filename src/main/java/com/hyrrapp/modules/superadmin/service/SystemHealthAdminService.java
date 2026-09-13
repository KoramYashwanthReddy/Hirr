package com.hyrrapp.modules.superadmin.service;

import com.hyrrapp.modules.superadmin.dto.systemhealth.*;

import java.util.List;

public interface SystemHealthAdminService {
    SystemHealthOverviewDto getSystemHealthOverview();
    SystemLogViewerResponseDto getServiceLogs(String serviceName);
    String executeServiceAction(String serviceName, String actionType);
    DiagnosticSuiteResponseDto runDiagnosticPingSuite();
    SystemAlertSettingsDto getAlertSettings();
    SystemAlertSettingsDto updateAlertSettings(SystemAlertSettingsDto request);
    List<SystemHealthIncidentDto> getIncidentAuditTrail(String severityFilter);
}
