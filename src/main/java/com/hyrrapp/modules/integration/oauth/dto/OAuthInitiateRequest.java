package com.hyrrapp.modules.integration.oauth.dto;

import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OAuthInitiateRequest {

    @NotBlank(message = "providerId is required")
    private String providerId;

    private Long instanceId;

    private String wizardSessionId;

    private IntegrationScope scope;

    private Long companyId;

    private List<String> customScopes;

    private String redirectUri;
}
