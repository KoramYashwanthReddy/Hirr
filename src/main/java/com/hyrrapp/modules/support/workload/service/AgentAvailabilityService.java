package com.hyrrapp.modules.support.workload.service;

import com.hyrrapp.modules.support.workload.dto.AgentAvailabilityDto;
import com.hyrrapp.modules.support.workload.dto.UpdateAvailabilityRequest;
import com.hyrrapp.modules.support.workload.dto.UpdateCapacityRequest;

import java.util.List;

public interface AgentAvailabilityService {

    AgentAvailabilityDto getAgentAvailability(Long agentUserId);

    List<AgentAvailabilityDto> getAllAgentAvailabilities(String companyScope);

    AgentAvailabilityDto updateMyAvailability(Long agentUserId, UpdateAvailabilityRequest request);

    AgentAvailabilityDto updateAgentAvailability(Long agentUserId, UpdateAvailabilityRequest request, Long managerUserId);

    AgentAvailabilityDto updateAgentCapacity(Long agentUserId, UpdateCapacityRequest request, Long managerUserId);
}

