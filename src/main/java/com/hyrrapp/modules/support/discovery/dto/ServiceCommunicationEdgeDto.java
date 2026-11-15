package com.hyrrapp.modules.support.discovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceCommunicationEdgeDto {
    private String id;
    private String sourceService;
    private String targetService;
    private String purpose;
    private String communicationType;
    private String protocol;
    private String authRequirement;
    private int connectTimeoutMs;
    private int readTimeoutMs;
    private String retryPolicy;
    private String dataClassification;
    private String tenantScope;
    private String status;
}

