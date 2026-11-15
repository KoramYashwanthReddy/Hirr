package com.hyrrapp.modules.support.reply.ai.service;

import com.hyrrapp.modules.support.reply.ai.dto.AgentAssistantMetricsResponse;
import com.hyrrapp.modules.support.reply.ai.dto.AgentAssistantOverviewResponse;

public interface AgentAssistantOrchestrationService {

    AgentAssistantOverviewResponse getAssistantOverview(
            String ticketReference,
            String actorUserId,
            String actorRole,
            String companyScope
    );

    AgentAssistantMetricsResponse getAssistantMetrics();
}

