package com.hyrrapp.notification.capacity.service;

import com.hyrrapp.notification.capacity.model.AutoscalingPolicyDto;
import com.hyrrapp.notification.capacity.model.ScalingRecommendationDto;

public interface AutoscalingPolicyCoordinator {

    AutoscalingPolicyDto evaluateScalingPolicy();

    int calculateSafeMaxReplicas(int totalAllowedDbConnections, int poolSizePerInstance, int administrativeReserve);

    ScalingRecommendationDto getScalingRecommendation();
}

