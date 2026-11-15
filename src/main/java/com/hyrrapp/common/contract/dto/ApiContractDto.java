package com.hyrrapp.common.contract.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiContractDto {
    private String contractId;
    private String name;
    private String apiPath;
    private String httpMethod;
    private String contractVersion;
    private String providerService;
    private String consumerServices;
    private String classification;
    private String schemaDefinition;
    private String requestSchema;
    private String responseSchema;
    private String status;
    private String authRequirement;
    private String requiredRoles;
    private Boolean tenantIsolationRequired;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}

