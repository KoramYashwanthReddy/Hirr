package com.hyrrapp.modules.integration.governance.dto;

import com.hyrrapp.modules.integration.governance.model.CompliancePolicyCategory;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateCompliancePolicyRequest {
    private Long companyId;
    private IntegrationScope scope = IntegrationScope.PLATFORM;

    @NotNull(message = "Policy category is required")
    private CompliancePolicyCategory category;

    @NotBlank(message = "Policy name is required")
    private String policyName;

    private String description;

    @NotBlank(message = "Rules JSON is required")
    private String rulesJson;
}
