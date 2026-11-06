package com.hyrrapp.modules.resumeintelligence.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ResumeIntelligenceReadinessSummaryDto {
    private String overallStatus;
    private int verifiedExistingCount;
    private int partiallyImplementedCount;
    private int missingCount;
    private int blockedCount;
    private int totalComponents;
    private int totalModules;
    private int completedModules;
    private int readyModules;
    private int blockedModules;
    private int totalRisks;
    private int criticalRisks;
    private int highRisks;
    private LocalDateTime lastVerificationTimestamp;
    private String environment;
    private String activeProfile;
    private boolean deterministicEngineConstrained;
}

