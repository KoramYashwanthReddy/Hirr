package com.hyrrapp.modules.support.assignment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class TransferTicketRequest {
    @NotNull(message = "Target agent userId is required")
    private Long targetAgentId;

    @Size(max = 64, message = "Target queue ID cannot exceed 64 characters")
    private String targetQueueId;

    @Size(max = 64, message = "Target team ID cannot exceed 64 characters")
    private String targetTeamId;

    @NotBlank(message = "Transfer reason is required")
    @Size(max = 500, message = "Transfer reason cannot exceed 500 characters")
    private String reason;

    @Size(max = 1000, message = "Handoff notes cannot exceed 1000 characters")
    private String handoffNotes;

    private Long expectedVersion;

    public TransferTicketRequest() {}

    public TransferTicketRequest(Long targetAgentId, String targetQueueId, String reason, String handoffNotes, Long expectedVersion) {
        this.targetAgentId = targetAgentId;
        this.targetQueueId = targetQueueId;
        this.reason = reason;
        this.handoffNotes = handoffNotes;
        this.expectedVersion = expectedVersion;
    }

    public TransferTicketRequest(Long targetAgentId, String targetQueueId, String targetTeamId, String reason, String handoffNotes, Long expectedVersion) {
        this.targetAgentId = targetAgentId;
        this.targetQueueId = targetQueueId;
        this.targetTeamId = targetTeamId;
        this.reason = reason;
        this.handoffNotes = handoffNotes;
        this.expectedVersion = expectedVersion;
    }

    public Long getTargetAgentId() { return targetAgentId; }
    public void setTargetAgentId(Long targetAgentId) { this.targetAgentId = targetAgentId; }

    public String getTargetQueueId() { return targetQueueId; }
    public void setTargetQueueId(String targetQueueId) { this.targetQueueId = targetQueueId; }

    public String getTargetTeamId() { return targetTeamId; }
    public void setTargetTeamId(String targetTeamId) { this.targetTeamId = targetTeamId; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getHandoffNotes() { return handoffNotes; }
    public void setHandoffNotes(String handoffNotes) { this.handoffNotes = handoffNotes; }

    public Long getExpectedVersion() { return expectedVersion; }
    public void setExpectedVersion(Long expectedVersion) { this.expectedVersion = expectedVersion; }
}

