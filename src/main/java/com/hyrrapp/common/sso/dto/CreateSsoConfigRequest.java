package com.hyrrapp.common.sso.dto;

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
public class CreateSsoConfigRequest {

    @NotNull(message = "Company ID is required")
    private Long companyId;

    @NotBlank(message = "IDP Type is required (e.g. OKTA, MICROSOFT_ENTRA, GOOGLE_WORKSPACE, OIDC_GENERIC)")
    private String idpType;

    @NotBlank(message = "Display name is required")
    private String displayName;

    @NotBlank(message = "Issuer URL is required")
    private String issuerUrl;

    @NotBlank(message = "Client ID is required")
    private String clientId;

    private String clientSecret; // Optional or masked

    @NotBlank(message = "Authorization endpoint is required")
    private String authorizationEndpoint;

    @NotBlank(message = "Token endpoint is required")
    private String tokenEndpoint;

    private String userinfoEndpoint;

    @NotBlank(message = "JWKS URI is required")
    private String jwksUri;

    @NotBlank(message = "Corporate domain is required (e.g. acme.com)")
    private String corporateDomain;

    @Builder.Default
    private String enforcementMode = "OPTIONAL"; // OPTIONAL, REQUIRED_FOR_MEMBERS, DISABLED

    @Builder.Default
    private String provisioningMode = "JIT_AND_SCIM"; // JUST_IN_TIME, SCIM_ONLY, JIT_AND_SCIM, MANUAL

    @Builder.Default
    private String defaultCompanyRole = "INTERVIEWER";
}

