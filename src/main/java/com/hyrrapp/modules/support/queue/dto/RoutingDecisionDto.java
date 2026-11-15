package com.hyrrapp.modules.support.queue.dto;

import java.time.Instant;

public class RoutingDecisionDto {
    private String historyId;
    private String ticketReference;
    private String sourceQueueId;
    private String destinationQueueId;
    private String appliedRuleId;
    private String routingType; // AUTOMATIC, MANUAL
    private String reason;
    private Long routedByUserId;
    private String routedByEmail;
    private Instant createdAt;

    public RoutingDecisionDto() {}

    public RoutingDecisionDto(String historyId, String ticketReference, String sourceQueueId,
                              String destinationQueueId, String appliedRuleId, String routingType,
                              String reason, Long routedByUserId, String routedByEmail, Instant createdAt) {
        this.historyId = historyId;
        this.ticketReference = ticketReference;
        this.sourceQueueId = sourceQueueId;
        this.destinationQueueId = destinationQueueId;
        this.appliedRuleId = appliedRuleId;
        this.routingType = routingType;
        this.reason = reason;
        this.routedByUserId = routedByUserId;
        this.routedByEmail = routedByEmail;
        this.createdAt = createdAt;
    }

    public String getHistoryId() { return historyId; }
    public void setHistoryId(String historyId) { this.historyId = historyId; }

    public String getTicketReference() { return ticketReference; }
    public void setTicketReference(String ticketReference) { this.ticketReference = ticketReference; }

    public String getSourceQueueId() { return sourceQueueId; }
    public void setSourceQueueId(String sourceQueueId) { this.sourceQueueId = sourceQueueId; }

    public String getDestinationQueueId() { return destinationQueueId; }
    public void setDestinationQueueId(String destinationQueueId) { this.destinationQueueId = destinationQueueId; }

    public String getAppliedRuleId() { return appliedRuleId; }
    public void setAppliedRuleId(String appliedRuleId) { this.appliedRuleId = appliedRuleId; }

    public String getRoutingType() { return routingType; }
    public void setRoutingType(String routingType) { this.routingType = routingType; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public Long getRoutedByUserId() { return routedByUserId; }
    public void setRoutedByUserId(Long routedByUserId) { this.routedByUserId = routedByUserId; }

    public String getRoutedByEmail() { return routedByEmail; }
    public void setRoutedByEmail(String routedByEmail) { this.routedByEmail = routedByEmail; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}

