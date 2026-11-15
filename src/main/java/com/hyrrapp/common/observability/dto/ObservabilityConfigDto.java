package com.hyrrapp.common.observability.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ObservabilityConfigDto {

    private boolean tracingEnabled;
    private String serviceName;
    private String environment;
    private double sampleRate;
    private String exporterType;
    private String otlpEndpoint;
    private int inMemoryCapacity;
    private int inMemorySpansCount;
    private boolean sanitizeAttributes;
    private Map<String, String> activeLogLevels;
}

