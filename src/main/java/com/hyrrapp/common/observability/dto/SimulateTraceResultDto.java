package com.hyrrapp.common.observability.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SimulateTraceResultDto {

    private String traceId;
    private String rootSpanId;
    private String correlationId;
    private String scenario;
    private String status;
    private long totalDurationMs;
    private int spansCreated;
    private Instant executedAt;
    private List<TraceSpanSummaryDto> spans;
}

