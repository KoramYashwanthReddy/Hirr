package com.hyrrapp.modules.integration.dto;

import com.hyrrapp.modules.integration.model.IntegrationAuthType;
import com.hyrrapp.modules.integration.model.IntegrationCategory;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request payload to update an existing provider definition in the registry (Admin only).
 * Note: Provider Key (ID) is immutable to protect persistent instances and references.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProviderRequest {

    @NotBlank(message = "Provider display name is required")
    @Size(min = 2, max = 100, message = "Provider display name must be between 2 and 100 characters")
    private String name;

    @Size(max = 1000, message = "Short description must not exceed 1000 characters")
    private String description;

    @Size(max = 2000, message = "Detailed description must not exceed 2000 characters")
    private String detailedDescription;

    @NotNull(message = "Category is required")
    private IntegrationCategory category;

    @NotNull(message = "Authentication type is required")
    private IntegrationAuthType authType;

    private String providerType;

    @NotEmpty(message = "At least one supported scope must be specified")
    private List<IntegrationScope> supportedScopes;

    private List<String> supportedCapabilities;

    @Size(max = 300, message = "Documentation URL must not exceed 300 characters")
    private String docsUrl;

    @Size(max = 300, message = "Website URL must not exceed 300 characters")
    private String websiteUrl;

    @Size(max = 50, message = "Icon key must not exceed 50 characters")
    private String iconKey;

    private Boolean adapterImplemented;
}
