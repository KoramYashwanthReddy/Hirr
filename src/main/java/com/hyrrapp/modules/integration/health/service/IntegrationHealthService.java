package com.hyrrapp.modules.integration.health.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.health.dto.*;

import java.util.List;

public interface IntegrationHealthService {

    IntegrationHealthDashboardResponse getDashboard(UserPrincipal principal, int windowMinutes);

    InstanceHealthDetailResponse getInstanceHealth(UserPrincipal principal, Long instanceId, int windowMinutes);

    InstanceHealthDetailResponse checkInstanceHealth(UserPrincipal principal, Long instanceId);

    WebhookHealthDetailResponse getWebhookHealth(UserPrincipal principal, Long endpointId, int windowMinutes);

    WorkflowHealthDetailResponse getWorkflowHealth(UserPrincipal principal, int windowMinutes);

    EventBusHealthDetailResponse getEventBusHealth(UserPrincipal principal, int windowMinutes);

    List<IntegrationHealthAlertDto> getAlerts(UserPrincipal principal);

    IntegrationHealthAlertDto acknowledgeAlert(UserPrincipal principal, String alertId, AcknowledgeAlertRequest request);
}
