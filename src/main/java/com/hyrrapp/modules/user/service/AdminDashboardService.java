package com.hyrrapp.modules.user.service;

import com.hyrrapp.modules.user.dto.AdminDashboardStatsResponse;

public interface AdminDashboardService {
    AdminDashboardStatsResponse getDashboardStats();
    AdminDashboardStatsResponse getDashboardStats(String range);
}
