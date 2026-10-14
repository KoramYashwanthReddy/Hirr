package com.hyrrapp.modules.integration.versioning.dto;

import com.hyrrapp.modules.integration.environment.model.ConfigLifecycleStatus;
import com.hyrrapp.modules.integration.environment.model.ConfigValidationStatus;
import com.hyrrapp.modules.integration.versioning.model.ChangeApprovalStatus;
import com.hyrrapp.modules.integration.versioning.model.ChangeClassification;
import com.hyrrapp.modules.integration.versioning.model.ChangeRiskLevel;
import com.hyrrapp.modules.integration.versioning.model.CompatibilityAssessmentStatus;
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
public class VersionDetailDto {
    private Long id;
    private Long environmentId;
    private String environmentKey;
    private String environmentName;
    private Long instanceId;
    private String instanceName;
    private String providerId;
    private Integer configVersion;
    private Long parentConfigId;
    private Integer parentConfigVersion;
    private ConfigLifecycleStatus configStatus;
    private ConfigValidationStatus validationStatus;
    private ChangeApprovalStatus approvalStatus;
    private ChangeClassification changeClassification;
    private ChangeRiskLevel riskLevel;
    private String changeSummary;
    private String configChecksum;
    private CompatibilityAssessmentStatus compatibilityStatus;
    private Map<String, Object> sanitizedConfigData;
    private String credentialReference;
    private boolean isActive;
    private LocalDateTime activatedAt;
    private String activatedBy;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Long version;
    private boolean requiresApproval;
}
