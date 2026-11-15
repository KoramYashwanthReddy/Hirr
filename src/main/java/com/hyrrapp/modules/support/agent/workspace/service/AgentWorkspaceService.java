package com.hyrrapp.modules.support.agent.workspace.service;

import com.hyrrapp.modules.support.agent.workspace.dto.AgentInboxCountsDto;
import com.hyrrapp.modules.support.agent.workspace.dto.AgentInboxSearchCriteria;
import com.hyrrapp.modules.support.agent.workspace.dto.AgentInboxTicketDto;
import com.hyrrapp.modules.support.ticket.dto.TicketPageResponse;
import com.hyrrapp.modules.support.ticket.history.dto.TicketHistoryRecordDto;

import java.util.List;

public interface AgentWorkspaceService {

    TicketPageResponse<AgentInboxTicketDto> searchAgentInbox(
            Long agentUserId,
            String agentCompanyScope,
            AgentInboxSearchCriteria criteria,
            boolean isGlobalAdmin);

    AgentInboxCountsDto getInboxCounts(
            Long agentUserId,
            String agentCompanyScope,
            String companyId,
            boolean isGlobalAdmin);

    AgentInboxTicketDto getTicketDetail(
            String publicReference,
            Long agentUserId,
            String agentCompanyScope,
            boolean isGlobalAdmin,
            String clientIp);

    List<TicketHistoryRecordDto> getTicketHistory(
            String publicReference,
            Long agentUserId,
            String agentCompanyScope,
            boolean isGlobalAdmin);
}

