package com.hyrrapp.modules.integration.governance.dto;

import com.hyrrapp.modules.integration.governance.model.CompliancePolicyCategory;
import com.hyrrapp.modules.integration.governance.model.CompliancePolicyStatus;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompliancePolicyDto {
    private Long id;
    private Long companyId;
    private IntegrationScope scope;
    private CompliancePolicyCategory category;
    private String policyName;
    private String description;
    private String rulesJson;
    private Integer version;
    private CompliancePolicyStatus status;
    private String createdBy;
    private String activatedBy;
    private LocalDateTime activatedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
