package com.hyrrapp.common.observability.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SimulateTraceRequest {

    /**
     * Scenario: "HEALTH_CHECK", "INTERNAL_SERVICE_CALL", "ASYNC_BACKGROUND_JOB", "DOWNSTREAM_ERROR"
     */
    @Builder.Default
    private String scenario = "INTERNAL_SERVICE_CALL";

    @Builder.Default
    private boolean simulateChildSpans = true;

    private String customCorrelationId;

    @Builder.Default
    private int latencyMs = 15;
}

