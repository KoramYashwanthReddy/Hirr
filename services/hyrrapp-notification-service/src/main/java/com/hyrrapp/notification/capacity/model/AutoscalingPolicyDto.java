package com.hyrrapp.notification.capacity.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutoscalingPolicyDto {

    private String workloadName;
    private int currentReplicas;
    private int minReplicas;
    private int maxReplicas;
    private int targetCpuUtilizationPercent;
    private int targetMemoryUtilizationPercent;
    private int targetQueueDepthPerPod;
    private int scaleUpCooldownSeconds;
    private int scaleDownCooldownSeconds;
    private int maxAllowedDbConnectionsTotal;
    private int dbPoolSizePerPod;
    private int maxSafeReplicasCappedByDb;
    private int recommendedReplicas;
    private ScaleDirection recommendedAction;
    private String scalingJustification;
    private Instant evaluatedAt;
}

