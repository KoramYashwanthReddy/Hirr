package com.hyrrapp.modules.messaging.reliability.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BackpressureStatusDto {
    private boolean systemThrottled;
    private int activeInFlightMessages;
    private int maxConcurrencyLimit;
    private double currentLoadFactor;
    private boolean databaseHealthy;
    private boolean redisHealthy;
    private Set<String> pausedConsumers;
    private Map<String, Integer> consumerInFlightCounts;
}

