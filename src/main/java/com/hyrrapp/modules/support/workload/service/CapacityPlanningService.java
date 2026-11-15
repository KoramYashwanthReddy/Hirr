package com.hyrrapp.modules.support.workload.service;

import com.hyrrapp.modules.support.workload.dto.*;

import java.util.List;

public interface CapacityPlanningService {

    CapacityPlanningSummaryDto getCapacityOverview(String companyScope);

    List<AgentCapacityDetailDto> getAgentCapacities(String teamId, String departmentId, Boolean overloadedOnly, String companyScope);

    List<TeamCapacityOverviewDto> getTeamCapacities(String departmentId, String companyScope);

    List<QueueCapacityOverviewDto> getQueueCapacities(String departmentId, String companyScope);

    List<QueueCapacityOverviewDto> getCapacityShortages(String companyScope);
}

