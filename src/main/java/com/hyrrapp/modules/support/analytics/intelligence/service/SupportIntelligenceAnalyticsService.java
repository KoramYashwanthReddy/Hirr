package com.hyrrapp.modules.support.analytics.intelligence.service;

import com.hyrrapp.modules.support.analytics.dto.AnalyticsFilterRequest;
import com.hyrrapp.modules.support.analytics.intelligence.dto.*;

import java.util.List;

public interface SupportIntelligenceAnalyticsService {

    SlaIntelligenceOverviewDto getSlaOverview(AnalyticsFilterRequest filter, String authorizedCompanyScope);

    SlaTrendsResponse getSlaTrends(AnalyticsFilterRequest filter, String interval, String authorizedCompanyScope);

    SlaBreakdownResponse getSlaBreakdown(AnalyticsFilterRequest filter, String authorizedCompanyScope);

    ResolutionIntelligenceDto getResolutionIntelligence(AnalyticsFilterRequest filter, String authorizedCompanyScope);

    EscalationIntelligenceDto getEscalationIntelligence(AnalyticsFilterRequest filter, String authorizedCompanyScope);

    CustomerExperienceOverviewDto getCustomerExperienceOverview(AnalyticsFilterRequest filter, String authorizedCompanyScope);

    CustomerExperienceTrendsResponse getCustomerExperienceTrends(AnalyticsFilterRequest filter, String interval, String authorizedCompanyScope);

    CrossDomainIntelligenceDto getCrossDomainAnalysis(AnalyticsFilterRequest filter, String authorizedCompanyScope);

    List<IntelligenceMetricDefinitionDto> getMetricDefinitions();
}

