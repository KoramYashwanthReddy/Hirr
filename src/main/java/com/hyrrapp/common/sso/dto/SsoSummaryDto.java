package com.hyrrapp.common.sso.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SsoSummaryDto {
    private Long companyId;
    private Long totalConfigurationsCount;
    private Long activeConfigurationsCount;
    private Long totalFederatedIdentitiesCount;
    private Long totalRoleMappingsCount;
    private Long totalScimCredentialsCount;
    private String enforcementMode;
    private String primaryCorporateDomain;
    private Map<String, Long> identitiesByIdpType;
    private Map<String, Long> roleDistribution;
    private String governanceFramework;
}

