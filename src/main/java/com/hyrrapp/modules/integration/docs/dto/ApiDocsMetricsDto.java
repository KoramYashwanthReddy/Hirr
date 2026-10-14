package com.hyrrapp.modules.integration.docs.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiDocsMetricsDto {
    private int totalEndpoints;
    private int totalDomains;
    private int mutatingEndpointsCount;
    private int readEndpointsCount;
    private int totalWebhookEvents;
    private String openApiVersion;
    private String platformApiVersion;
    private Map<String, Integer> endpointsByDomain;
    private Map<String, Integer> endpointsByMethod;
}
