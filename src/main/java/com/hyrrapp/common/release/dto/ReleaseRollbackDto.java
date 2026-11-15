package com.hyrrapp.common.release.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReleaseRollbackDto {
    private Long id;
    private String rollbackId;
    private String sourceReleaseId;
    private String targetReleaseId;
    private String targetEnvironment;
    private String rollbackReason;
    private String eligibilityStatus;
    private String executionStatus;
    private String authorizedBy;
    private String twoPersonAuthorizer;
    private Long durationMs;
    private String healthPostRollback;
    private OffsetDateTime executedAt;
    private String notes;
}

