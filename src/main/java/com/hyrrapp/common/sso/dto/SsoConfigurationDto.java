package com.hyrrapp.common.sso.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SsoConfigurationDto {
    private Long id;
    private String configId;
    private Long companyId;
    private String idpType;
    private String displayName;
    private String issuerUrl;
    private String clientId;
    private String clientSecretMasked;
    private String authorizationEndpoint;
    private String tokenEndpoint;
    private String userinfoEndpoint;
    private String jwksUri;
    private String corporateDomain;
    private String enforcementMode;
    private String provisioningMode;
    private String defaultCompanyRole;
    private String status;
    private Instant lastValidatedAt;
    private Instant lastAuthAt;
    private Integer version;
    private String createdBy;
    private String updatedBy;
    private Instant createdAt;
    private Instant updatedAt;
}

