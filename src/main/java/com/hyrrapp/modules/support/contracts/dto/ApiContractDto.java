package com.hyrrapp.modules.support.contracts.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiContractDto {
    private String contractId;
    private String name;
    private String producer;
    private String consumer;
    private String classification;
    private String basePath;
    private String version;
    private String status;
    private List<String> httpMethods;
    private String authRequirement;
    private List<String> authorizationRoles;
    private boolean tenantContextRequired;
    private boolean paginationSupported;
    private String requestSchema;
    private String responseSchema;
    private String errorSchema;
    private String contractOwner;
    private String description;
}

