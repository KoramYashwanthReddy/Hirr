package com.hyrrapp.modules.integration.alerts.dto;

import lombok.Builder;

import java.util.List;

@Builder
public record AlertIncidentDetailResponse(
        AlertIncidentDto incident,
        AlertRuleDto rule,
        List<AlertNotificationLogDto> notificationHistory,
        String activityExplorerUrl
) {}
