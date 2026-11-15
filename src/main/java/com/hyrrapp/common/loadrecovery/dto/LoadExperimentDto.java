package com.hyrrapp.common.loadrecovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoadExperimentDto {
    private String experimentId;
    private String name;
    private String experimentType;
    private String status;
    private String workloadProfile;
    private Integer virtualUsers;
    private Integer durationSeconds;
    private Long totalRequests;
    private Long successfulRequests;
    private Long failedRequests;
    private Double throughputRps;
    private Double p50LatencyMs;
    private Double p95LatencyMs;
    private Double p99LatencyMs;
    private Double errorRate;
    private String executedBy;
    private String startedAt;
    private String completedAt;
    private String summary;
    private List<ChaosInjectionDto> chaosInjections;
    private List<DisasterRecoveryDrillDto> drDrills;
}

