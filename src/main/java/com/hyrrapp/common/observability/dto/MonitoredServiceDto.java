package com.hyrrapp.common.observability.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MonitoredServiceDto {
    private String serviceId;
    private String serviceName;
    private String serviceType;
    private String environment;
    private String version;
    private String healthStatus;
    private String readinessStatus;
    private String livenessStatus;
    private Integer consecutiveFailures;
    private String dependencySummary;
    private OffsetDateTime lastCheckAt;
    private OffsetDateTime lastFailureAt;
}

