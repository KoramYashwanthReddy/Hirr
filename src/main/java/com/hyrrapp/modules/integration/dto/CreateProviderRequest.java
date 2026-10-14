package com.hyrrapp.modules.integration.dto;

import com.hyrrapp.modules.integration.model.IntegrationAuthType;
import com.hyrrapp.modules.integration.model.IntegrationCategory;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request payload to create a new provider definition in the registry (Admin only).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateProviderRequest {

    @NotBlank(message = "Provider key is required")
    @Size(min = 2, max = 64, message = "Provider key must be between 2 and 64 characters")
    @Pattern(regexp = "^[a-z0-9-]+$", message = "Provider key must contain only lowercase alphanumeric characters and hyphens")
    private String providerKey;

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

    @Builder.Default
    private String providerType = "EXTERNAL_SERVICE";

    @NotEmpty(message = "At least one supported scope must be specified")
    private List<IntegrationScope> supportedScopes;

    private List<String> supportedCapabilities;

    @Size(max = 300, message = "Documentation URL must not exceed 300 characters")
    private String docsUrl;

    @Size(max = 300, message = "Website URL must not exceed 300 characters")
    private String websiteUrl;

    @Size(max = 50, message = "Icon key must not exceed 50 characters")
    private String iconKey;

    @Builder.Default
    private String status = "DRAFT"; // Default to DRAFT until reviewed and activated

    @Builder.Default
    private Boolean adapterImplemented = false;

    public com.hyrrapp.modules.integration.model.ProviderLifecycleStatus getLifecycleStatus() {
        if (status == null) return com.hyrrapp.modules.integration.model.ProviderLifecycleStatus.DRAFT;
        try {
            return com.hyrrapp.modules.integration.model.ProviderLifecycleStatus.valueOf(status.toUpperCase());
        } catch (IllegalArgumentException e) {
            return com.hyrrapp.modules.integration.model.ProviderLifecycleStatus.DRAFT;
        }
    }

    public void setLifecycleStatus(com.hyrrapp.modules.integration.model.ProviderLifecycleStatus lifecycleStatus) {
        this.status = lifecycleStatus != null ? lifecycleStatus.name() : "DRAFT";
    }

    public static class CreateProviderRequestBuilder {
        public CreateProviderRequestBuilder lifecycleStatus(com.hyrrapp.modules.integration.model.ProviderLifecycleStatus lifecycleStatus) {
            this.status$value = lifecycleStatus != null ? lifecycleStatus.name() : "DRAFT";
            this.status$set = true;
            return this;
        }
    }
}
