package com.hyrrapp.modules.support.tenant.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantSecurityPolicyDto {
    private String policyId;
    private String name;
    private String domain;
    private String enforcementMode;
    private String description;
    private boolean enabled;
}

