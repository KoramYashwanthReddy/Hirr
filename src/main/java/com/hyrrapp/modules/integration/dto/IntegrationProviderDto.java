package com.hyrrapp.modules.integration.dto;

import com.hyrrapp.modules.integration.model.IntegrationAuthType;
import com.hyrrapp.modules.integration.model.IntegrationCategory;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationProviderDto {
    private Long id;
    private String providerId;
    private String providerKey; // Alias for providerId
    private String name;
    private String description;
    private String detailedDescription;
    private IntegrationCategory category;
    private IntegrationAuthType authType;
    private String providerType;
    private List<IntegrationScope> supportedScopes;
    private List<String> supportedCapabilities;
    private String docsUrl;
    private String websiteUrl;
    private String iconKey;
    private String status;
    private Boolean adapterImplemented;
    private Boolean connectionSupported; // Computed: adapterImplemented && ACTIVE status
}
