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
public class ScalingRecommendationDto {

    private String workload;
    private int currentReplicas;
    private int desiredReplicas;
    private ScaleDirection direction;
    private String triggerMetric;
    private double triggerValue;
    private String rationale;
    private boolean constrainedByDownstreamDb;
    private Instant calculatedAt;
}

