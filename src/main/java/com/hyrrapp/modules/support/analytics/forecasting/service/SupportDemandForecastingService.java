package com.hyrrapp.modules.support.analytics.forecasting.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.analytics.forecasting.dto.*;

import java.util.List;

public interface SupportDemandForecastingService {

    DemandForecastResponse generateDemandForecast(DemandForecastRequest request, String authorizedCompanyScope);

    ForecastEvaluationResponse evaluateForecast(String method, int horizonDays, String companyId, String authorizedCompanyScope);

    CapacityOverviewResponse getCapacityOverview(String companyId, int horizonDays, String authorizedCompanyScope);

    CapacityScenarioResponse simulateCapacityScenario(CapacityScenarioRequest request, String authorizedCompanyScope);

    WorkloadImbalanceDto getWorkloadImbalance(String companyId, String authorizedCompanyScope);

    RecurringProblemAnalyticsDto getRecurringProblemAnalytics(String companyId, String authorizedCompanyScope);

    CandidateGroupReviewResponse reviewCandidateGroup(CandidateGroupReviewRequest request, UserPrincipal principal, String authorizedCompanyScope);

    List<ForecastingMetricDefinitionDto> getMetricDefinitions();
}

