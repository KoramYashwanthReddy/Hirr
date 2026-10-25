package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuperAdminDashboardResponse {

    private long totalUsers;
    private long activeUsers;
    private long suspendedUsers;
    private long deletedUsers;
    private long totalAdmins;
    private long activeAdmins;
    private long totalSuperAdmins;
    private long pendingVerifications;
    private long pendingDeletions;
    private long pendingCorrections;
    private Integer averageProfileCompletion;
    private List<UserGrowthTrendDto> userGrowthTrend;
    private List<UserGrowthTrendDto> userGrowthTrend6m;
    private List<UserGrowthTrendDto> userGrowthTrend9m;
    private List<AuditLogResponse> recentAuditLogs;
}
