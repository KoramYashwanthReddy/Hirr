package com.hyrrapp.modules.support.analytics.performance.service;

import com.hyrrapp.modules.support.analytics.dto.AnalyticsFilterRequest;
import com.hyrrapp.modules.support.analytics.performance.dto.*;

import java.util.List;

public interface SupportPerformanceAnalyticsService {

    List<AgentPerformanceDto> getAgentPerformance(AnalyticsFilterRequest filter, String search, String authorizedCompanyScope);

    AgentDetailPerformanceDto getAgentDetail(Long agentId, AnalyticsFilterRequest filter, String authorizedCompanyScope);

    List<TeamPerformanceDto> getTeamPerformance(AnalyticsFilterRequest filter, String authorizedCompanyScope);

    TeamDetailPerformanceDto getTeamDetail(String teamId, AnalyticsFilterRequest filter, String authorizedCompanyScope);

    List<QueuePerformanceDto> getQueuePerformance(AnalyticsFilterRequest filter, String authorizedCompanyScope);

    QueueDetailPerformanceDto getQueueDetail(String queueId, AnalyticsFilterRequest filter, String authorizedCompanyScope);

    List<DepartmentPerformanceDto> getDepartmentPerformance(AnalyticsFilterRequest filter, String authorizedCompanyScope);

    DepartmentDetailPerformanceDto getDepartmentDetail(String departmentId, AnalyticsFilterRequest filter, String authorizedCompanyScope);

    PerformanceComparisonResponse comparePerformance(PerformanceComparisonRequest request, String authorizedCompanyScope);

    List<PerformanceMetricDefinitionDto> getPerformanceMetricDefinitions();
}

