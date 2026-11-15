package com.hyrrapp.common.orchestration.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateNetworkPolicyRequest {

    @NotBlank(message = "policyId is required")
    private String policyId;

    @NotBlank(message = "name is required")
    private String name;

    @NotBlank(message = "targetServiceId is required")
    private String targetServiceId;

    private String policyType;
    private String allowedIngressSources;
    private String allowedEgressDestinations;
    private String allowedPorts;
    private Boolean tlsRequired;

    @NotNull(message = "isPublicExposure flag is required")
    private Boolean isPublicExposure;

    private String description;
}

