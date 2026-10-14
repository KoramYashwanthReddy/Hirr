package com.hyrrapp.modules.integration.alerts.dto;

import lombok.Builder;

@Builder
public record AlertEvaluationResultDto(
        int evaluatedRulesCount,
        int newIncidentsCount,
        int updatedIncidentsCount,
        int resolvedIncidentsCount,
        int notificationsDispatchedCount
) {}
