package com.hyrrapp.modules.user.dto.analytics;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyProfileHealthDto {
    private Long companyId;
    private String companyName;
    private int overallHealthScore; // 0 - 100
    private String healthStatus; // EXCELLENT, GOOD, NEEDS_ATTENTION, INCOMPLETE
    private String verificationStatus; // VERIFIED, PENDING, UNVERIFIED, REJECTED
    private int publicReadinessScore; // 0 - 100
    private boolean publicCareersPageReady;

    private int profileCompletenessPercentage;
    private Map<String, Boolean> profileFieldsChecklist;

    private int brandingCompletenessPercentage;
    private Map<String, Boolean> brandingChecklist;

    private int teamWorkProfileCompletionRate; // 0 - 100%
    private long totalMembers;
    private long completedWorkProfilesCount;

    private long activeJobPostingsCount;
    private List<CompanyHealthActionItem> actionItems;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CompanyHealthActionItem {
        private String category; // PROFILE, BRANDING, TEAM, VERIFICATION
        private String title;
        private String description;
        private String priority; // HIGH, MEDIUM, LOW
        private String actionUrl;
        private int impactScore;
    }
}
