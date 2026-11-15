package com.hyrrapp.common.release.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReleaseReadinessEvaluationDto {
    private String releaseId;
    private String version;
    private String targetEnvironment;
    private boolean overallReady;
    private boolean buildIntegrityValid;
    private boolean automatedTestsPassed;
    private boolean contractCompatible;
    private boolean dbMigrationCompatible;
    private boolean twoPersonApprovalRequired;
    private boolean approvalSatisfied;
    private List<ReadinessCheckDto> checks;
    private List<String> blockingReasons;
}

