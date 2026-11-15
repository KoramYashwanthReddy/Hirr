package com.hyrrapp.common.sso.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateSsoConfigRequest {
    private String displayName;
    private String issuerUrl;
    private String clientId;
    private String clientSecret;
    private String authorizationEndpoint;
    private String tokenEndpoint;
    private String userinfoEndpoint;
    private String jwksUri;
    private String corporateDomain;
    private String enforcementMode;
    private String provisioningMode;
    private String defaultCompanyRole;
}

