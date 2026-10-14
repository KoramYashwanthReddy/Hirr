package com.hyrrapp.modules.integration.alerts.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.alerts.dto.*;
import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import com.hyrrapp.modules.integration.health.model.AlertStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

public interface IntegrationAlertService {

    AlertSummaryMetricsResponse getSummaryMetrics(UserPrincipal principal);

    Page<AlertIncidentDto> searchIncidents(
            UserPrincipal principal,
            AlertStatus status,
            AlertSeverity severity,
            String componentType,
            LocalDateTime from,
            LocalDateTime to,
            Pageable pageable
    );

    AlertIncidentDetailResponse getIncidentDetail(UserPrincipal principal, Long incidentId);

    AlertIncidentDto acknowledgeAlert(UserPrincipal principal, Long incidentId, AcknowledgeAlertRequest request);

    AlertIncidentDto resolveAlert(UserPrincipal principal, Long incidentId, ResolveAlertRequest request);

    List<AlertRuleDto> getRules(UserPrincipal principal);

    AlertRuleDto createRule(UserPrincipal principal, CreateAlertRuleRequest request);

    AlertRuleDto updateRule(UserPrincipal principal, Long ruleId, UpdateAlertRuleRequest request);

    AlertRuleDto toggleRule(UserPrincipal principal, Long ruleId);

    void deleteRule(UserPrincipal principal, Long ruleId);

    Page<AlertNotificationLogDto> getNotificationLogs(UserPrincipal principal, Pageable pageable);
}
