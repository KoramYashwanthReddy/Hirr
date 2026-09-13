package com.hyrrapp.modules.superadmin.dto;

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
public class SuperAdminAnalyticsOverviewResponse {

    private String activeSubtab;

    private Long totalUsers;
    private String usersTrend;
    private Long activeUsers;
    private String activeUsersTrend;
    private Long totalCompanies;
    private String companiesTrend;
    private Long activeJobs;
    private String activeJobsTrend;
    private Long totalApplications;
    private String applicationsTrend;
    private Long totalHires;
    private String hiresTrend;

    private List<String> userGrowthLabels;
    private List<Integer> usersSeries;
    private List<Integer> companiesSeries;

    private List<Integer> jobOpeningsSeries;
    private List<Integer> applicationsSeries;

    private Integer funnelApplied;
    private Integer funnelUnderReview;
    private Integer funnelShortlisted;
    private Integer funnelInterview;
    private Integer funnelOffer;
    private Integer funnelHired;

    private List<Integer> hiresSeries;
    private List<Integer> avgTimeToHireSeries;

    private List<TopCompanyDto> topCompanies;
    private Map<String, Integer> jobStatusCounts;
    private List<AnalyticsInsightDto> insights;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TopCompanyDto {
        private Integer rank;
        private String name;
        private String logoBadge;
        private Integer jobs;
        private Integer applications;
        private Integer hires;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnalyticsInsightDto {
        private String id;
        private String title;
        private String subtitle;
        private String timeAgo;
        private String type;
    }
}
