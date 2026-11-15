package com.hyrrapp.modules.support.assignment.dto;

import java.time.Instant;

public class CurrentAssignmentDto {
    private String ticketReference;
    private Long assignedAgentId;
    private String assignedAgentName;
    private String assignedAgentEmail;
    private String assignedQueueId;
    private String assignedQueueName;
    private String assignedTeamId;
    private String assignedTeamName;
    private Instant assignedAt;
    private Long version;

    public CurrentAssignmentDto() {}

    public CurrentAssignmentDto(String ticketReference, Long assignedAgentId, String assignedAgentName,
                                String assignedAgentEmail, String assignedQueueId, String assignedQueueName,
                                Instant assignedAt, Long version) {
        this.ticketReference = ticketReference;
        this.assignedAgentId = assignedAgentId;
        this.assignedAgentName = assignedAgentName;
        this.assignedAgentEmail = assignedAgentEmail;
        this.assignedQueueId = assignedQueueId;
        this.assignedQueueName = assignedQueueName;
        this.assignedAt = assignedAt;
        this.version = version;
    }

    public CurrentAssignmentDto(String ticketReference, Long assignedAgentId, String assignedAgentName,
                                String assignedAgentEmail, String assignedQueueId, String assignedQueueName,
                                String assignedTeamId, String assignedTeamName,
                                Instant assignedAt, Long version) {
        this.ticketReference = ticketReference;
        this.assignedAgentId = assignedAgentId;
        this.assignedAgentName = assignedAgentName;
        this.assignedAgentEmail = assignedAgentEmail;
        this.assignedQueueId = assignedQueueId;
        this.assignedQueueName = assignedQueueName;
        this.assignedTeamId = assignedTeamId;
        this.assignedTeamName = assignedTeamName;
        this.assignedAt = assignedAt;
        this.version = version;
    }

    public String getTicketReference() { return ticketReference; }
    public void setTicketReference(String ticketReference) { this.ticketReference = ticketReference; }

    public Long getAssignedAgentId() { return assignedAgentId; }
    public void setAssignedAgentId(Long assignedAgentId) { this.assignedAgentId = assignedAgentId; }

    public String getAssignedAgentName() { return assignedAgentName; }
    public void setAssignedAgentName(String assignedAgentName) { this.assignedAgentName = assignedAgentName; }

    public String getAssignedAgentEmail() { return assignedAgentEmail; }
    public void setAssignedAgentEmail(String assignedAgentEmail) { this.assignedAgentEmail = assignedAgentEmail; }

    public String getAssignedQueueId() { return assignedQueueId; }
    public void setAssignedQueueId(String assignedQueueId) { this.assignedQueueId = assignedQueueId; }

    public String getAssignedQueueName() { return assignedQueueName; }
    public void setAssignedQueueName(String assignedQueueName) { this.assignedQueueName = assignedQueueName; }

    public String getAssignedTeamId() { return assignedTeamId; }
    public void setAssignedTeamId(String assignedTeamId) { this.assignedTeamId = assignedTeamId; }

    public String getAssignedTeamName() { return assignedTeamName; }
    public void setAssignedTeamName(String assignedTeamName) { this.assignedTeamName = assignedTeamName; }

    public Instant getAssignedAt() { return assignedAt; }
    public void setAssignedAt(Instant assignedAt) { this.assignedAt = assignedAt; }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}

