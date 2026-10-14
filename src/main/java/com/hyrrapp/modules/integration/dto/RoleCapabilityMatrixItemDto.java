package com.hyrrapp.modules.integration.dto;

import com.hyrrapp.modules.integration.model.IntegrationCapability;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoleCapabilityMatrixItemDto {
    private String role;
    private IntegrationCapability capability;
    private IntegrationScope scope;
    private boolean permitted;
    private boolean readOnly;
    private boolean requiresCompanyMembership;
    private boolean requiresAuditLogging;
    private Integer inScopeModule;
    private String rationale;
}
