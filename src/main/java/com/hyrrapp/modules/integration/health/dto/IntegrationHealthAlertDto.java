package com.hyrrapp.modules.integration.health.dto;

import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import com.hyrrapp.modules.integration.health.model.AlertStatus;
import com.hyrrapp.modules.integration.health.model.HealthComponentType;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record IntegrationHealthAlertDto(
        String alertId,
        String alertKey,
        HealthComponentType componentType,
        Long componentId,
        String componentName,
        AlertSeverity severity,
        AlertStatus status,
        String title,
        String description,
        LocalDateTime detectedAt,
        LocalDateTime acknowledgedAt,
        String acknowledgedBy
) {}
