package com.hyrrapp.modules.integration.alerts.dto;

import com.hyrrapp.modules.integration.alerts.model.AlertConditionType;
import com.hyrrapp.modules.integration.alerts.model.NotificationChannel;
import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record UpdateAlertRuleRequest(
        @Size(max = 150, message = "Rule name must not exceed 150 characters")
        String ruleName,

        AlertConditionType conditionType,

        AlertSeverity severity,

        @DecimalMin(value = "0.0", message = "Threshold value must be greater than or equal to 0")
        Double thresholdValue,

        @Min(value = 1, message = "Window minutes must be at least 1")
        Integer windowMinutes,

        @Min(value = 1, message = "Cooldown minutes must be at least 1")
        Integer cooldownMinutes,

        NotificationChannel notificationChannel,

        Boolean enabled
) {}
