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
public class ContinuityDrillDto {
    private Long id;
    private String drillId;
    private String scenarioCode;
    private String runbookId;
    private String targetEnvironment;
    private String backupReference;
    private String status;
    private Instant startedAt;
    private Instant completedAt;
    private Integer durationSeconds;
    private Integer rtoAchievedSeconds;
    private Integer rpoAchievedSeconds;
    private Boolean rtoMet;
    private Boolean rpoMet;
    private Boolean schemaVerified;
    private Boolean integrityVerified;
    private String operator;
    private String approver;
    private String evidenceChecksumSha256;
    private String notes;
}
