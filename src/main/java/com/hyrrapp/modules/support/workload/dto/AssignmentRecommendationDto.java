package com.hyrrapp.modules.support.workload.dto;

import java.time.Instant;
import java.util.List;

public class AssignmentRecommendationDto {
    private String ticketReference;
    private String queueId;
    private String ticketPriority;
    private String ticketCategory;
    private AgentCandidateDto recommendedAgent;
    private List<AgentCandidateDto> candidateAgents;
    private String recommendationReason;
    private Instant generatedAt;

    public AssignmentRecommendationDto() {}

    public AssignmentRecommendationDto(String ticketReference, String queueId, String ticketPriority,
                                       String ticketCategory, AgentCandidateDto recommendedAgent,
                                       List<AgentCandidateDto> candidateAgents,
                                       String recommendationReason, Instant generatedAt) {
        this.ticketReference = ticketReference;
        this.queueId = queueId;
        this.ticketPriority = ticketPriority;
        this.ticketCategory = ticketCategory;
        this.recommendedAgent = recommendedAgent;
        this.candidateAgents = candidateAgents;
        this.recommendationReason = recommendationReason;
        this.generatedAt = generatedAt;
    }

    public String getTicketReference() { return ticketReference; }
    public void setTicketReference(String ticketReference) { this.ticketReference = ticketReference; }

    public String getQueueId() { return queueId; }
    public void setQueueId(String queueId) { this.queueId = queueId; }

    public String getTicketPriority() { return ticketPriority; }
    public void setTicketPriority(String ticketPriority) { this.ticketPriority = ticketPriority; }

    public String getTicketCategory() { return ticketCategory; }
    public void setTicketCategory(String ticketCategory) { this.ticketCategory = ticketCategory; }

    public AgentCandidateDto getRecommendedAgent() { return recommendedAgent; }
    public void setRecommendedAgent(AgentCandidateDto recommendedAgent) { this.recommendedAgent = recommendedAgent; }

    public List<AgentCandidateDto> getCandidateAgents() { return candidateAgents; }
    public void setCandidateAgents(List<AgentCandidateDto> candidateAgents) { this.candidateAgents = candidateAgents; }

    public String getRecommendationReason() { return recommendationReason; }
    public void setRecommendationReason(String recommendationReason) { this.recommendationReason = recommendationReason; }

    public Instant getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(Instant generatedAt) { this.generatedAt = generatedAt; }
}

