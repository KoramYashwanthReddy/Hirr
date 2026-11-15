package com.hyrrapp.common.observability.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceHealthProbeResultDto {
    private String serviceId;
    private String overallStatus;
    private String readinessStatus;
    private String livenessStatus;
    private Long latencyMs;
    private Map<String, Object> checks;
    private OffsetDateTime timestamp;
}

