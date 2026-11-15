package com.hyrrapp.modules.support.audit.dto;

import com.hyrrapp.modules.support.audit.entity.FindingCategory;
import com.hyrrapp.modules.support.audit.entity.FindingSeverity;
import com.hyrrapp.modules.support.audit.entity.FindingVerificationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportAuditFindingDto {
    private String findingId;
    private String auditRunId;
    private FindingCategory category;
    private FindingSeverity severity;
    private FindingVerificationStatus verificationStatus;
    private String summary;
    private String explanation;
    private String evidenceReferences;
    private String affectedComponent;
    private String recommendedAction;
    private String resolutionStatus;
    private LocalDateTime detectionTimestamp;
}

