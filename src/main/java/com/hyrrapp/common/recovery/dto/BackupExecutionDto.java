package com.hyrrapp.common.recovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BackupExecutionDto {
    private String jobId;
    private String policyId;
    private String dataCategory;
    private String backupType;
    private String status;
    private String startedAt;
    private String completedAt;
    private Long durationMs;
    private String artifactPath;
    private Long artifactSizeBytes;
    private String checksumSha256;
    private String encryptionStatus;
    private String verificationStatus;
    private String failureReason;
    private String triggerSource;
    private String executedBy;
    private String correlationId;
}

