package com.hyrrapp.modules.integration.governance.dto;

import com.hyrrapp.modules.integration.governance.model.CompliancePolicyStatus;
import lombok.Data;

@Data
public class UpdateCompliancePolicyRequest {
    private String policyName;
    private String description;
    private String rulesJson;
    private CompliancePolicyStatus status;
}
