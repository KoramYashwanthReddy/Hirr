package com.hyrrapp.common.contract.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateApiContractRequest {
    @NotBlank
    private String contractId;
    @NotBlank
    private String name;
    @NotBlank
    private String apiPath;
    @NotBlank
    private String httpMethod;
    private String contractVersion;
    private String providerService;
    private String consumerServices;
    private String classification;
    @NotBlank
    private String schemaDefinition;
    private String requestSchema;
    private String responseSchema;
    private String status;
    private String authRequirement;
    private String requiredRoles;
    private Boolean tenantIsolationRequired;
}

