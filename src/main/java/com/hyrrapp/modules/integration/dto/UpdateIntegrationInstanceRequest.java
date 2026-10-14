package com.hyrrapp.modules.integration.dto;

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
public class UpdateIntegrationInstanceRequest {

    @NotBlank(message = "Integration instance name is required")
    @Size(max = 150, message = "Integration instance name must not exceed 150 characters")
    private String name;

    /**
     * Non-secret JSON configuration parameters.
     */
    private String configMetadata;
}
