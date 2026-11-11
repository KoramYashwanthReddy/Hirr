package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralMigrationHistoryDto {
    private Integer versionRank;
    private String versionScript;
    private Integer moduleNumber;
    private String description;
    private String checksum;
    private String installedBy;
    private Long executionTimeMs;
    private Boolean success;
    private LocalDateTime installedOn;
    private String status;
}

