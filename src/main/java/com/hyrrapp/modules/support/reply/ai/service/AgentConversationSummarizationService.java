package com.hyrrapp.modules.support.reply.ai.service;

import com.hyrrapp.modules.support.reply.ai.dto.AiConversationSummaryResponse;

public interface AgentConversationSummarizationService {

    AiConversationSummaryResponse generateSummary(
            String ticketReference,
            String actorUserId,
            String actorRole,
            String companyScope
    );

    AiConversationSummaryResponse getLatestSummary(String ticketReference);
}

