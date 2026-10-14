package com.hyrrapp.modules.integration.alerts.dto;

import com.hyrrapp.modules.integration.alerts.model.AlertConditionType;
import com.hyrrapp.modules.integration.alerts.model.NotificationChannel;
import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateAlertRuleRequest(
        @NotBlank(message = "Rule name is required")
        @Size(max = 150, message = "Rule name must not exceed 150 characters")
        String ruleName,

        @NotNull(message = "Condition type is required")
        AlertConditionType conditionType,

        @NotNull(message = "Severity is required")
        AlertSeverity severity,

        @NotNull(message = "Threshold value is required")
        @DecimalMin(value = "0.0", message = "Threshold value must be greater than or equal to 0")
        Double thresholdValue,

        @Min(value = 1, message = "Window minutes must be at least 1")
        Integer windowMinutes,

        @Min(value = 1, message = "Cooldown minutes must be at least 1")
        Integer cooldownMinutes,

        NotificationChannel notificationChannel,

        Boolean enabled
) {}
