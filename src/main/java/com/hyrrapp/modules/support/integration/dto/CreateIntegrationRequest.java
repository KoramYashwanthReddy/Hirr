package com.hyrrapp.modules.support.integration.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateIntegrationRequest {

    @NotBlank(message = "integrationKey is required")
    @Size(max = 100, message = "integrationKey must not exceed 100 characters")
    private String integrationKey;

    @NotBlank(message = "name is required")
    @Size(max = 255, message = "name must not exceed 255 characters")
    private String name;

    private String description;

    private String integrationType; // OUTBOUND_WEBHOOK, INBOUND_WEBHOOK, BIDIRECTIONAL

    private String ownerType; // COMPANY, PLATFORM

    private Long tenantId;

    private Integer rateLimitPerMinute;
}

