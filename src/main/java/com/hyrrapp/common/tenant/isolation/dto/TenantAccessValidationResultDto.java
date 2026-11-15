package com.hyrrapp.common.tenant.isolation.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class TenantAccessValidationResultDto {
    private Boolean allowed;
    private Long authorizedTenantId;
    private Long requestedResourceTenantId;
    private String resourceType;
    private String resourceId;
    private String decisionReason;
    private Boolean crossCompanyAuthorized;
    private String crossCompanyAuthId;
    private String securityAuditId;
}

