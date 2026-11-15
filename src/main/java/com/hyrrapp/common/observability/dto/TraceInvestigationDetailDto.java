package com.hyrrapp.common.observability.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TraceInvestigationDetailDto {

    private String traceId;
    private String correlationId;
    private String rootSpanName;
    private String overallStatus;
    private long totalDurationMs;
    private int totalSpansCount;
    private List<TraceSpanSummaryDto> spans;
    private List<String> correlatedLogSummary;
}

