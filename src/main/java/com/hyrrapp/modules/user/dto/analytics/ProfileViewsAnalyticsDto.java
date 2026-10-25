package com.hyrrapp.modules.user.dto.analytics;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileViewsAnalyticsDto {

    private Long userId;
    private String entitlementTier; // FREE, PRO, PREMIUM
    private int timeframeDays; // 7 for Free, 30 for Pro, 90 for Premium
    private long totalViewsAllTime;
    private long viewsLast7Days;
    private long viewsLast30Days;
    private long viewsLast90Days;
    private long uniqueViewersCount;
    private List<DailyViewTrendDto> dailyTrends;
    private List<ViewerCompanyDto> topViewerCompanies;
    private Map<String, Long> viewerRoleDistribution;
    private boolean isCompanyIdentitiesMasked; // true for Free tier
    private String upgradePrompt; // guidance if Pro or Premium unlocks extended historical view data

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DailyViewTrendDto {
        private LocalDate date;
        private int totalViews;
        private int recruiterViews;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ViewerCompanyDto {
        private String companyName;
        private long viewCount;
        private LocalDateTime lastViewedAt;
        private boolean isMasked;
    }
}
