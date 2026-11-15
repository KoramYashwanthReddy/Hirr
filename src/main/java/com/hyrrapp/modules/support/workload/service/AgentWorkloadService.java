package com.hyrrapp.modules.support.workload.service;

import com.hyrrapp.modules.support.workload.dto.AgentWorkloadDto;
import com.hyrrapp.modules.support.workload.dto.AssignmentRecommendationDto;
import com.hyrrapp.modules.support.workload.dto.TeamWorkloadSummaryDto;

public interface AgentWorkloadService {

    AgentWorkloadDto getAgentWorkload(Long agentUserId);

    TeamWorkloadSummaryDto getTeamWorkloadSummary(String companyScope);

    AssignmentRecommendationDto getAssignmentRecommendations(String ticketReference);
}

