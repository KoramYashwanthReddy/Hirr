package com.hyrrapp.modules.integration.environment.dto;

import com.hyrrapp.modules.integration.environment.model.ConfigLifecycleStatus;
import com.hyrrapp.modules.integration.environment.model.ConfigValidationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationEnvironmentConfigDto {
    private Long id;
    private Long environmentId;
    private String environmentKey;
    private String environmentName;
    private Long instanceId;
    private String instanceName;
    private String providerId;
    private ConfigLifecycleStatus configStatus;
    private ConfigValidationStatus validationStatus;
    private Integer configVersion;
    private Map<String, Object> configData;
    private String credentialReference;
    private boolean hasCredentialConfigured;
    private LocalDateTime lastValidatedAt;
    private String validationSummary;
    private boolean active;
    private LocalDateTime activatedAt;
    private String activatedBy;
    private Long version;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long parentConfigId;
    private String changeSummary;
    private com.hyrrapp.modules.integration.versioning.model.ChangeClassification changeClassification;
    private com.hyrrapp.modules.integration.versioning.model.ChangeRiskLevel riskLevel;
    private com.hyrrapp.modules.integration.versioning.model.ChangeApprovalStatus approvalStatus;
    private String configChecksum;
    private com.hyrrapp.modules.integration.versioning.model.CompatibilityAssessmentStatus compatibilityStatus;
}
