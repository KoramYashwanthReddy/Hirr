package com.hyrrapp.modules.user.dto.analytics;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminProfileHealthAnalyticsDto {
    private long totalProfiles;
    private long completeProfilesCount; // >= 80%
    private long incompleteProfilesCount; // < 80%
    private double averageCompletionPercentage;

    private Map<String, Long> completionDistribution; // 80_100, 60_79, 40_59, 0_39
    private double resumeAttachmentRate; // percentage
    private long totalProfilesWithResume;
    private double averageSkillsPerProfile;

    private long totalCompanies;
    private long verifiedCompaniesCount;
    private double averageCompanyProfileScore;
    private Map<String, Long> companyReadinessDistribution; // READY, PARTIAL, INCOMPLETE

    private long profilesMissingNameCount;
    private String dataIntegrityStatus; // OPTIMAL, GOOD, ATTENTION_REQUIRED
}
