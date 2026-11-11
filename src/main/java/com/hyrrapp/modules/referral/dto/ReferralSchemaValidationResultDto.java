package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralSchemaValidationResultDto {
    private boolean valid;
    private String overallStatus;
    private LocalDateTime validationTimestamp;
    private int tablesChecked;
    private int tablesPassed;
    private List<String> verifiedTables;
    private List<String> issuesFound;
    private boolean referentialIntegrityPassed;
    private boolean tenantIsolationPassed;
    private boolean decoupledRewardPassed;
    private String operationalGuidance;
}

