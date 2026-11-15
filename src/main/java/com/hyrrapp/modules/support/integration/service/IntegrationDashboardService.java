package com.hyrrapp.modules.support.integration.service;

import com.hyrrapp.modules.support.integration.dto.IntegrationDashboardDto;

public interface IntegrationDashboardService {
    IntegrationDashboardDto getDashboardMetrics(Long tenantId);
}

