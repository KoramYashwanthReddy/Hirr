package com.hyrrapp.modules.integration.analytics.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.integration.analytics.dto.*;
import com.hyrrapp.modules.integration.analytics.model.AnalyticsTimeInterval;

import java.time.LocalDateTime;

public interface IntegrationAnalyticsService {

    AnalyticsOverviewResponse getOverview(UserPrincipal principal, LocalDateTime from, LocalDateTime to, AnalyticsTimeInterval interval);

    TimeseriesAnalyticsResponse getTimeseries(UserPrincipal principal, LocalDateTime from, LocalDateTime to, AnalyticsTimeInterval interval);

    WebhookAnalyticsResponse getWebhookAnalytics(UserPrincipal principal, LocalDateTime from, LocalDateTime to, Long endpointId);

    WorkflowAnalyticsResponse getWorkflowAnalytics(UserPrincipal principal, LocalDateTime from, LocalDateTime to, Long ruleId);

    EventBusAnalyticsResponse getEventBusAnalytics(UserPrincipal principal, LocalDateTime from, LocalDateTime to, EventType eventType);

    ProviderUsageAnalyticsResponse getProviderUsage(UserPrincipal principal, LocalDateTime from, LocalDateTime to);

    byte[] exportCsv(UserPrincipal principal, LocalDateTime from, LocalDateTime to);
}
