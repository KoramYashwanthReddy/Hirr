package com.hyrrapp.modules.integration.dto;

import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

public class WizardRequests {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SelectProviderRequest {
        @NotBlank(message = "Provider ID is required")
        private String providerId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SelectScopeRequest {
        @NotNull(message = "Scope is required")
        private IntegrationScope scope;
        private Long companyId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SubmitConfigurationRequest {
        @NotNull(message = "Configuration payload is required")
        private Map<String, Object> configuration;
        private String instanceName;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AuthorizeRequest {
        private String callbackUrl;
        private Map<String, String> credentials; // for API_KEY / BASIC_AUTH flows (processed securely)
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CompleteSetupRequest {
        private String instanceName;
        private boolean confirmed;
    }
}
