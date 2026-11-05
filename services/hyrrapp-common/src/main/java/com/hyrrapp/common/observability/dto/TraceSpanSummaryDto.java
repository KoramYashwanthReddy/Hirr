package com.hyrrapp.common.observability.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TraceSpanSummaryDto {
    private String traceId;
    private String spanId;
    private String parentSpanId;
    private String name;
    private String kind;
    private String status;
    private long durationMs;
    private Instant startTime;
    private Instant endTime;
    private Map<String, Object> attributes;
    private int eventCount;
}

