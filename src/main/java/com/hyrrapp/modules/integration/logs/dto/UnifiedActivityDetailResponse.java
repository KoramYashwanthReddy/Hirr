package com.hyrrapp.modules.integration.logs.dto;

import lombok.Builder;

@Builder
public record UnifiedActivityDetailResponse(
        UnifiedActivityItemDto item,
        String failureCode,
        String failureReason,
        String details,
        boolean hasCorrelationTrace,
        int relatedDeliveriesCount,
        int relatedExecutionsCount
) {
}
