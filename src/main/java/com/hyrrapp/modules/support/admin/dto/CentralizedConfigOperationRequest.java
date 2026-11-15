package com.hyrrapp.modules.support.admin.dto;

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
public class CentralizedConfigOperationRequest {

    @NotNull(message = "Domain is required")
    private SupportConfigurationDomain domain;

    @NotBlank(message = "Operation is required")
    private String operation; // "ACTIVATE", "DEACTIVATE", "VALIDATE"

    @NotBlank(message = "Config ID is required")
    private String configId;

    private String reason;
}

