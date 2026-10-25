package com.hyrrapp.modules.user.dto;

import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.superadmin.dto.UserGrowthTrendDto;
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
public class AdminDashboardStatsResponse {

    private long totalUsers;
    private long activeUsers;
    private long suspendedUsers;
    private long deletedUsers;
    private long systemApplications;
    private long systemInterviews;
    private long automationRules;
    private long pendingVerifications;
    private long pendingDeletions;
    private long pendingCorrections;
    private Integer averageProfileCompletion;

    private Map<String, Long> roleDistribution;
    private List<UserGrowthTrendDto> userGrowthTrend;

    private SystemActivityDto systemActivity;
    private List<UserResponse> recentRegistrations;
    private List<SystemEventDto> recentSystemEvents;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SystemActivityDto {
        private long userLogins;
        private long applicationsCreated;
        private long interviewsScheduled;
        private long automationRulesExecuted;
        private long systemEvents;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SystemEventDto {
        private Long id;
        private String action;
        private String details;
        private String actor;
        private String timeAgo;
        private String createdAt;
    }
}
