package com.hyrrapp.modules.referral.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralIntegrityOverviewDto {
    private String moduleId;
    private String moduleName;
    private String status;
    private long totalSubmissionsAudited;
    private long totalCampaignsAudited;
    private long totalRewardEligibilitiesAudited;
    private long totalLinksAudited;
    private long quarantinedRecordsCount;
    private long unresolvedQuarantineCount;
    private long remediatedQuarantineCount;
    private Map<String, Long> defectsByCategory;
    private List<String> activeDatabaseConstraints;
    private List<String> temporalInvariants;
    private List<String> businessUniquenessRules;
    private List<String> migrationSafetyGuarantees;
    private LocalDateTime evaluatedAt;
}

