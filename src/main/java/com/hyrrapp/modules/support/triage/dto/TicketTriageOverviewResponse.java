package com.hyrrapp.modules.support.triage.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketTriageOverviewResponse {
    private String ticketReference;
    private TicketClassificationResponse latestClassification;
    private List<TicketDuplicateCandidateResponse> duplicateCandidates;
    private List<TicketRoutingRecommendationResponse> routingRecommendations;
}

