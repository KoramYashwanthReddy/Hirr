package com.hyrrapp.common.continuity.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContinuityRecoveryObjectiveDto {
    private Long id;
    private String objectiveId;
    private String functionKey;
    private String category;
    private Integer targetRtoSeconds;
    private Integer targetRpoSeconds;
    private String approvalStatus;
    private String approver;
    private Instant approvedAt;
    private Integer lastTestedRtoSeconds;
    private Integer lastTestedRpoSeconds;
    private String complianceStatus;
    private String justification;
    private Instant updatedAt;
}
