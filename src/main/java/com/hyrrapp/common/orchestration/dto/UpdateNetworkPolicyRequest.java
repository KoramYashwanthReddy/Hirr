package com.hyrrapp.common.orchestration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateNetworkPolicyRequest {
    private String name;
    private String policyType;
    private String allowedIngressSources;
    private String allowedEgressDestinations;
    private String allowedPorts;
    private Boolean tlsRequired;
    private Boolean isPublicExposure;
    private String status;
    private String description;
}

