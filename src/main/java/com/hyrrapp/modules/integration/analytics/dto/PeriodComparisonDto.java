package com.hyrrapp.modules.integration.analytics.dto;

import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record PeriodComparisonDto(
        LocalDateTime previousPeriodFrom,
        LocalDateTime previousPeriodTo,
        long previousTotalOperations,
        double previousSuccessRate,
        Double operationsDeltaPercentage,
        Double successRateDeltaPercentage
) {
}
