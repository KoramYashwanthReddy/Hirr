package com.hyrrapp.modules.superadmin.service;

import com.hyrrapp.modules.superadmin.dto.SuperAdminAnalyticsOverviewResponse;

public interface SuperAdminAnalyticsService {
    SuperAdminAnalyticsOverviewResponse getAnalyticsOverview(String subtab, String timeRange, String company, String jobType, String location);
}
