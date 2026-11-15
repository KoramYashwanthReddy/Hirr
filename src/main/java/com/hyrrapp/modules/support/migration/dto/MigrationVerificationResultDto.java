package com.hyrrapp.modules.support.migration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MigrationVerificationResultDto {
    private String verificationStatus;
    private int totalFilesScanned;
    private int nonDestructivePassedCount;
    private int namingConventionsPassedCount;
    private int immutabilityVerifiedCount;
    private boolean destructiveDetected;
    private List<String> flaggedIssues;
    private List<String> verifiedMigrationFiles;
    private String verifiedAt;
}

