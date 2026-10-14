package com.hyrrapp.modules.integration.alerts.dto;

import com.hyrrapp.modules.integration.alerts.model.AlertConditionType;
import com.hyrrapp.modules.integration.alerts.model.NotificationChannel;
import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record AlertRuleDto(
        Long id,
        Long userId,
        String ruleName,
        AlertConditionType conditionType,
        AlertSeverity severity,
        Double thresholdValue,
        Integer windowMinutes,
        Integer cooldownMinutes,
        NotificationChannel notificationChannel,
        Boolean enabled,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
