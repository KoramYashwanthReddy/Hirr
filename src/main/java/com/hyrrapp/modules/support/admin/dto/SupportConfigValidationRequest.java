package com.hyrrapp.modules.support.admin.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportConfigValidationRequest {

    @NotNull(message = "Configuration domain is required")
    private SupportConfigurationDomain domain;

    private ConfigScopeType scopeType;
    private String scopeId;
    private String configIdentifier;
    private String payloadJson;
}

