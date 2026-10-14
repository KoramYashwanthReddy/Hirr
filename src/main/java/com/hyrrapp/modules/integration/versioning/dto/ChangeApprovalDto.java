package com.hyrrapp.modules.integration.versioning.dto;

import com.hyrrapp.modules.integration.versioning.model.ChangeApprovalStatus;
import com.hyrrapp.modules.integration.versioning.model.ChangeClassification;
import com.hyrrapp.modules.integration.versioning.model.ChangeRiskLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChangeApprovalDto {
    private Long id;
    private Long configId;
    private Integer configVersion;
    private Long environmentId;
    private String environmentName;
    private Long instanceId;
    private String instanceName;
    private ChangeApprovalStatus approvalStatus;
    private String requestedBy;
    private LocalDateTime requestedAt;
    private String reviewedBy;
    private LocalDateTime reviewedAt;
    private String reviewComments;
    private String configChecksum;
    private ChangeRiskLevel riskLevel;
    private ChangeClassification changeClassification;
    private boolean canApprove;
}
