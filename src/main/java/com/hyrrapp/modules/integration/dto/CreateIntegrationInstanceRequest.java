package com.hyrrapp.modules.integration.dto;

import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateIntegrationInstanceRequest {

    @NotBlank(message = "Provider ID is required")
    @Size(max = 64, message = "Provider ID must not exceed 64 characters")
    private String providerId;

    @NotBlank(message = "Integration instance name is required")
    @Size(max = 150, message = "Integration instance name must not exceed 150 characters")
    private String name;

    @NotNull(message = "Ownership scope is required")
    private IntegrationScope scope;

    /**
     * Optional companyId. For COMPANY scope, non-admins are validated against their authenticated company membership.
     */
    private Long companyId;

    /**
     * Non-secret JSON configuration parameters (e.g. channel names, intervals).
     * Secrets and tokens MUST NOT be placed here.
     */
    private String configMetadata;
}
