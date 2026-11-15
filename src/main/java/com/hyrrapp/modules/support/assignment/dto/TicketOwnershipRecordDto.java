package com.hyrrapp.modules.support.assignment.dto;

import java.time.Instant;

public class TicketOwnershipRecordDto {
    private String historyId;
    private Long ticketId;
    private String ticketReference;
    private Long previousAgentId;
    private String previousAgentEmail;
    private String previousAgentName;
    private Long newAgentId;
    private String newAgentEmail;
    private String newAgentName;
    private String previousQueueId;
    private String newQueueId;
    private String previousTeamId;
    private String newTeamId;
    private String operationType; // ASSIGN, REASSIGN, UNASSIGN, TRANSFER_SAME_QUEUE, TRANSFER_CROSS_QUEUE, TRANSFER_TEAM
    private Long actorUserId;
    private String actorEmail;
    private String reason;
    private String handoffNotes;
    private Instant createdAt;

    public TicketOwnershipRecordDto() {}

    public TicketOwnershipRecordDto(String historyId, Long ticketId, String ticketReference,
                                   Long previousAgentId, String previousAgentEmail, String previousAgentName,
                                   Long newAgentId, String newAgentEmail, String newAgentName,
                                   String previousQueueId, String newQueueId, String operationType,
                                   Long actorUserId, String actorEmail, String reason,
                                   String handoffNotes, Instant createdAt) {
        this.historyId = historyId;
        this.ticketId = ticketId;
        this.ticketReference = ticketReference;
        this.previousAgentId = previousAgentId;
        this.previousAgentEmail = previousAgentEmail;
        this.previousAgentName = previousAgentName;
        this.newAgentId = newAgentId;
        this.newAgentEmail = newAgentEmail;
        this.newAgentName = newAgentName;
        this.previousQueueId = previousQueueId;
        this.newQueueId = newQueueId;
        this.operationType = operationType;
        this.actorUserId = actorUserId;
        this.actorEmail = actorEmail;
        this.reason = reason;
        this.handoffNotes = handoffNotes;
        this.createdAt = createdAt;
    }

    public TicketOwnershipRecordDto(String historyId, Long ticketId, String ticketReference,
                                   Long previousAgentId, String previousAgentEmail, String previousAgentName,
                                   Long newAgentId, String newAgentEmail, String newAgentName,
                                   String previousQueueId, String newQueueId,
                                   String previousTeamId, String newTeamId,
                                   String operationType, Long actorUserId, String actorEmail,
                                   String reason, String handoffNotes, Instant createdAt) {
        this.historyId = historyId;
        this.ticketId = ticketId;
        this.ticketReference = ticketReference;
        this.previousAgentId = previousAgentId;
        this.previousAgentEmail = previousAgentEmail;
        this.previousAgentName = previousAgentName;
        this.newAgentId = newAgentId;
        this.newAgentEmail = newAgentEmail;
        this.newAgentName = newAgentName;
        this.previousQueueId = previousQueueId;
        this.newQueueId = newQueueId;
        this.previousTeamId = previousTeamId;
        this.newTeamId = newTeamId;
        this.operationType = operationType;
        this.actorUserId = actorUserId;
        this.actorEmail = actorEmail;
        this.reason = reason;
        this.handoffNotes = handoffNotes;
        this.createdAt = createdAt;
    }

    public String getPreviousTeamId() { return previousTeamId; }
    public void setPreviousTeamId(String previousTeamId) { this.previousTeamId = previousTeamId; }

    public String getNewTeamId() { return newTeamId; }
    public void setNewTeamId(String newTeamId) { this.newTeamId = newTeamId; }

    public String getHistoryId() { return historyId; }
    public void setHistoryId(String historyId) { this.historyId = historyId; }

    public Long getTicketId() { return ticketId; }
    public void setTicketId(Long ticketId) { this.ticketId = ticketId; }

    public String getTicketReference() { return ticketReference; }
    public void setTicketReference(String ticketReference) { this.ticketReference = ticketReference; }

    public Long getPreviousAgentId() { return previousAgentId; }
    public void setPreviousAgentId(Long previousAgentId) { this.previousAgentId = previousAgentId; }

    public String getPreviousAgentEmail() { return previousAgentEmail; }
    public void setPreviousAgentEmail(String previousAgentEmail) { this.previousAgentEmail = previousAgentEmail; }

    public String getPreviousAgentName() { return previousAgentName; }
    public void setPreviousAgentName(String previousAgentName) { this.previousAgentName = previousAgentName; }

    public Long getNewAgentId() { return newAgentId; }
    public void setNewAgentId(Long newAgentId) { this.newAgentId = newAgentId; }

    public String getNewAgentEmail() { return newAgentEmail; }
    public void setNewAgentEmail(String newAgentEmail) { this.newAgentEmail = newAgentEmail; }

    public String getNewAgentName() { return newAgentName; }
    public void setNewAgentName(String newAgentName) { this.newAgentName = newAgentName; }

    public String getPreviousQueueId() { return previousQueueId; }
    public void setPreviousQueueId(String previousQueueId) { this.previousQueueId = previousQueueId; }

    public String getNewQueueId() { return newQueueId; }
    public void setNewQueueId(String newQueueId) { this.newQueueId = newQueueId; }

    public String getOperationType() { return operationType; }
    public void setOperationType(String operationType) { this.operationType = operationType; }

    public Long getActorUserId() { return actorUserId; }
    public void setActorUserId(Long actorUserId) { this.actorUserId = actorUserId; }

    public String getActorEmail() { return actorEmail; }
    public void setActorEmail(String actorEmail) { this.actorEmail = actorEmail; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getHandoffNotes() { return handoffNotes; }
    public void setHandoffNotes(String handoffNotes) { this.handoffNotes = handoffNotes; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}

