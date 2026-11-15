package com.hyrrapp.modules.support.analytics.service;

import com.hyrrapp.modules.support.analytics.dto.*;

import java.util.List;

public interface SupportAnalyticsService {

    OperationalOverviewDto getOperationalOverview(AnalyticsFilterRequest filter, String authorizedCompanyScope);

    TicketVolumeTrendDto getTicketVolumeTrends(AnalyticsFilterRequest filter, String interval, String authorizedCompanyScope);

    BacklogAnalyticsDto getBacklogAnalytics(AnalyticsFilterRequest filter, String authorizedCompanyScope);

    ResolutionAnalyticsDto getResolutionAnalytics(AnalyticsFilterRequest filter, String authorizedCompanyScope);

    DistributionBreakdownDto getDistributions(AnalyticsFilterRequest filter, String authorizedCompanyScope);

    TicketReportPageResponse getDetailedTicketReport(AnalyticsFilterRequest filter, String authorizedCompanyScope);

    List<MetricDefinitionDto> getMetricDefinitions();

    AnalyticsMetadataDto getReportingMetadata(AnalyticsFilterRequest filter, String authorizedCompanyScope);

    byte[] exportOperationalReportCsv(AnalyticsFilterRequest filter, String authorizedCompanyScope, Long actorUserId, String actorEmail, String clientIp);
}

