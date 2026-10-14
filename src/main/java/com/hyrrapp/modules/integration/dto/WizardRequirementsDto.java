package com.hyrrapp.modules.integration.dto;

import com.hyrrapp.modules.integration.model.IntegrationAuthType;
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
public class WizardRequirementsDto {
    private String providerId;
    private String providerName;
    private IntegrationAuthType authType;
    private List<IntegrationScope> supportedScopes;
    private List<String> requiredPermissions;
    private List<ConfigFieldSchemaDto> configFields;
    private String callbackUrl;
    private String externalConsoleUrl;
    private String instructions;
    private boolean adapterImplemented;
    private boolean connectionSupported;
}
