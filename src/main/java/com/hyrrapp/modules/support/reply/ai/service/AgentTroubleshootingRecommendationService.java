package com.hyrrapp.modules.support.reply.ai.service;

import com.hyrrapp.modules.support.reply.ai.dto.AiTroubleshootingRecommendationResponse;
import com.hyrrapp.modules.support.reply.ai.dto.DecisionTroubleshootingRecommendationRequest;

import java.util.List;

public interface AgentTroubleshootingRecommendationService {

    List<AiTroubleshootingRecommendationResponse> generateTroubleshootingRecommendations(
            String ticketReference,
            String actorUserId,
            String actorRole,
            String companyScope
    );

    List<AiTroubleshootingRecommendationResponse> getRecommendations(String ticketReference);

    AiTroubleshootingRecommendationResponse decideRecommendation(
            String ticketReference,
            String recommendationId,
            DecisionTroubleshootingRecommendationRequest request,
            String actorUserId,
            String actorRole
    );
}

