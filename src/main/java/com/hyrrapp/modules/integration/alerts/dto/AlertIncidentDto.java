package com.hyrrapp.modules.integration.alerts.dto;

import com.hyrrapp.modules.integration.alerts.model.AlertConditionType;
import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import com.hyrrapp.modules.integration.health.model.AlertStatus;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record AlertIncidentDto(
        Long id,
        Long ruleId,
        Long userId,
        String fingerprint,
        String componentType,
        Long componentId,
        String componentName,
        AlertConditionType conditionType,
        AlertSeverity severity,
        AlertStatus status,
        String title,
        String summary,
        Double currentValue,
        Double thresholdValue,
        Integer occurrenceCount,
        LocalDateTime firstDetectedAt,
        LocalDateTime lastDetectedAt,
        LocalDateTime acknowledgedAt,
        String acknowledgedBy,
        LocalDateTime resolvedAt,
        String resolvedBy,
        String resolutionNotes,
        LocalDateTime lastNotifiedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
