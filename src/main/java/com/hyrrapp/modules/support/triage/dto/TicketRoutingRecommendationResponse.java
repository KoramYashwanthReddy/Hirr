package com.hyrrapp.modules.support.triage.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketRoutingRecommendationResponse {
    private Long id;
    private Long ticketId;
    private String ticketReference;
    private String companyId;
    private String recommendedQueueId;
    private String recommendedQueueName;
    private String recommendedTeamId;
    private String recommendedTeamName;
    private String recommendedSpecialistId;
    private String recommendedSpecialistName;
    private BigDecimal routingScore;
    private String recommendationBasis; // CATEGORY_MATCH, SKILL_MATCH, WORKLOAD_BALANCED
    private String rationale;
    private String status; // GENERATED, ACCEPTED, REJECTED, SUPERSEDED
    private String decisionByUserId;
    private LocalDateTime decisionAt;
    private String decisionNotes;
    private String resultingAssignmentId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

