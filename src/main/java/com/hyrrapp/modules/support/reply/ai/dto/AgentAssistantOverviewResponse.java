package com.hyrrapp.modules.support.reply.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentAssistantOverviewResponse {
    private String ticketReference;
    private AiReplyDraftResponse latestDraft;
    private AiConversationSummaryResponse latestSummary;
    private List<AiTroubleshootingRecommendationResponse> troubleshootingRecommendations;
    private int totalMessagesAnalyzed;
    private boolean isSummaryStale;
}

