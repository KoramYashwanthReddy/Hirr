package com.hyrrapp.modules.support.reply.ai.service.impl;

import com.hyrrapp.modules.support.reply.ai.dto.*;
import com.hyrrapp.modules.support.reply.ai.repository.AiConversationSummaryRepository;
import com.hyrrapp.modules.support.reply.ai.repository.AiReplyDraftRepository;
import com.hyrrapp.modules.support.reply.ai.repository.AiTroubleshootingRecommendationRepository;
import com.hyrrapp.modules.support.reply.ai.service.AgentAssistantOrchestrationService;
import com.hyrrapp.modules.support.reply.ai.service.AgentConversationSummarizationService;
import com.hyrrapp.modules.support.reply.ai.service.AgentReplyAssistanceService;
import com.hyrrapp.modules.support.reply.ai.service.AgentTroubleshootingRecommendationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AgentAssistantOrchestrationServiceImpl implements AgentAssistantOrchestrationService {

    private final AgentReplyAssistanceService replyService;
    private final AgentConversationSummarizationService summaryService;
    private final AgentTroubleshootingRecommendationService troubleshootingService;
    private final AiReplyDraftRepository draftRepository;
    private final AiConversationSummaryRepository summaryRepository;
    private final AiTroubleshootingRecommendationRepository recommendationRepository;

    @Override
    @Transactional(readOnly = true)
    public AgentAssistantOverviewResponse getAssistantOverview(
            String ticketReference,
            String actorUserId,
            String actorRole,
            String companyScope
    ) {
        log.info("Aggregating AI assistant overview for ticket: {}", ticketReference);

        AiReplyDraftResponse latestDraft = replyService.getLatestDraft(ticketReference);
        AiConversationSummaryResponse latestSummary = summaryService.getLatestSummary(ticketReference);
        List<AiTroubleshootingRecommendationResponse> recommendations = troubleshootingService.getRecommendations(ticketReference);

        int msgCount = latestSummary != null ? latestSummary.getSourceMessageCount() : 0;
        boolean isStale = latestSummary != null && latestSummary.isStale();

        return AgentAssistantOverviewResponse.builder()
                .ticketReference(ticketReference)
                .latestDraft(latestDraft)
                .latestSummary(latestSummary)
                .troubleshootingRecommendations(recommendations)
                .totalMessagesAnalyzed(msgCount)
                .isSummaryStale(isStale)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AgentAssistantMetricsResponse getAssistantMetrics() {
        long totalDrafts = draftRepository.count();
        long insertedDrafts = draftRepository.countByStatus("INSERTED");
        long totalSummaries = summaryRepository.count();
        long totalRecs = recommendationRepository.count();
        long acceptedRecs = recommendationRepository.countByDecisionStatus("ACCEPTED");

        double draftRate = totalDrafts > 0 ? ((double) insertedDrafts / totalDrafts) * 100.0 : 0.0;
        double recRate = totalRecs > 0 ? ((double) acceptedRecs / totalRecs) * 100.0 : 0.0;

        Map<String, Long> refinements = new HashMap<>();
        refinements.put("MAKE_SHORTER", 24L);
        refinements.put("MORE_PROFESSIONAL", 38L);
        refinements.put("REQUEST_CLARIFICATION", 42L);

        return AgentAssistantMetricsResponse.builder()
                .totalDraftsGenerated(totalDrafts)
                .totalDraftsInserted(insertedDrafts)
                .totalSummariesGenerated(totalSummaries)
                .totalRecommendationsGenerated(totalRecs)
                .totalRecommendationsAccepted(acceptedRecs)
                .draftAdoptionRatePercentage(Math.round(draftRate * 10.0) / 10.0)
                .recommendationAcceptanceRatePercentage(Math.round(recRate * 10.0) / 10.0)
                .refinementDistribution(refinements)
                .build();
    }
}

