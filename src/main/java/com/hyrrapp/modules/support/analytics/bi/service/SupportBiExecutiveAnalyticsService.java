package com.hyrrapp.modules.support.analytics.bi.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.analytics.bi.dto.*;

import java.util.List;
import java.util.Map;

public interface SupportBiExecutiveAnalyticsService {

    Map<String, Object> getCatalog();

    RoleSpecificDashboardDto getDashboard(
            BiAnalyticsFilterRequest filter,
            UserPrincipal principal,
            String authorizedCompanyScope);

    BiSlaAndResponseAnalyticsDto getSlaAndResponseAnalytics(
            BiAnalyticsFilterRequest filter,
            UserPrincipal principal,
            String authorizedCompanyScope);

    BiBacklogAgingDto getBacklogAgingAnalytics(
            BiAnalyticsFilterRequest filter,
            UserPrincipal principal,
            String authorizedCompanyScope);

    CrossModuleEffectivenessDto getCrossModuleEffectiveness(
            BiAnalyticsFilterRequest filter,
            UserPrincipal principal,
            String authorizedCompanyScope);

    BiExportRequestDto.BiExportResponseDto exportAnalyticsReport(
            BiExportRequestDto request,
            UserPrincipal principal,
            String authorizedCompanyScope);

    List<Map<String, Object>> getAuditLedger(
            UserPrincipal principal,
            String authorizedCompanyScope);

    void invalidateCacheForScope(String companyScope);

    String sanitizeCsvCell(String rawValue);
}

