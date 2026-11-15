package com.hyrrapp.modules.support.triage.service;

import com.hyrrapp.modules.support.triage.dto.DecisionRoutingRecommendationRequest;
import com.hyrrapp.modules.support.triage.dto.TicketRoutingRecommendationResponse;

import java.util.List;

public interface TicketRoutingRecommendationService {
    List<TicketRoutingRecommendationResponse> generateRecommendations(String ticketReference, String actorUserId, String actorRole);
    List<TicketRoutingRecommendationResponse> getRecommendations(String ticketReference);
    TicketRoutingRecommendationResponse decideRecommendation(String ticketReference, Long recommendationId, DecisionRoutingRecommendationRequest request, String actorUserId, String actorRole);
}

