package com.hyrrapp.modules.support.workload.service;

import com.hyrrapp.modules.support.workload.dto.AddAgentSkillRequest;
import com.hyrrapp.modules.support.workload.dto.AgentSkillDto;
import com.hyrrapp.modules.support.workload.dto.SupportSkillDto;
import com.hyrrapp.modules.support.workload.dto.VerifySkillRequest;

import java.util.List;

public interface AgentSkillService {

    List<SupportSkillDto> getAllSkills(String companyScope);

    List<AgentSkillDto> getAgentSkills(Long agentUserId);

    AgentSkillDto addAgentSkill(Long agentUserId, AddAgentSkillRequest request);

    AgentSkillDto verifyAgentSkill(Long agentUserId, String skillCode, VerifySkillRequest request, Long managerUserId);

    void removeAgentSkill(Long agentUserId, String skillCode);
}

