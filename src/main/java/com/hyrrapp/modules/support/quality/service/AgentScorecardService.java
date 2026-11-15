package com.hyrrapp.modules.support.quality.service;

import com.hyrrapp.modules.support.quality.dto.AgentScorecardDto;

import java.time.LocalDateTime;

public interface AgentScorecardService {

    AgentScorecardDto getAgentScorecard(Long agentId, String reportingPeriod, LocalDateTime customStart, LocalDateTime customEnd);
}

