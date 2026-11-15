package com.hyrrapp.common.orchestration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NetworkPolicyDto {
    private String policyId;
    private String name;
    private String targetServiceId;
    private String policyType;
    private String allowedIngressSources;
    private String allowedEgressDestinations;
    private String allowedPorts;
    private Boolean tlsRequired;
    private Boolean isPublicExposure;
    private String status;
    private String description;
    private String createdAt;
}

