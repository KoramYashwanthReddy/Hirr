package com.hyrrapp.notification.recovery.region;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FailoverPreflightCheckDto {

    private boolean readyForFailover;
    private String targetRegionId;
    private boolean targetDatabaseWritable;
    private boolean replicationLagAcceptable;
    private long measuredLagMs;
    private boolean secretsValidated;
    private boolean consumerCapacitySufficient;
    private Instant evaluatedAt;

    @Builder.Default
    private List<String> passedChecks = new ArrayList<>();

    @Builder.Default
    private List<String> failedChecks = new ArrayList<>();

    @Builder.Default
    private List<String> warnings = new ArrayList<>();
}

