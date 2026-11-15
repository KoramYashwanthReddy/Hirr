package com.hyrrapp.modules.support.discovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceDiscoverySummaryDto {
    private String selectedStrategy;
    private int totalServices;
    private int inProcessServices;
    private int directConfigServices;
    private int totalRelationships;
    private int defaultConnectTimeoutMs;
    private int defaultReadTimeoutMs;
    private boolean discoveryHealthy;
    private Map<String, Long> servicesByStrategy;
}

