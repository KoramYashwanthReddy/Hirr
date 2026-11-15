package com.hyrrapp.modules.support.assignment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignTicketRequest {
    @NotNull(message = "Target agent userId is required")
    private Long agentUserId;

    @Size(max = 64, message = "Target team ID cannot exceed 64 characters")
    private String targetTeamId;

    @Size(max = 64, message = "Target queue ID cannot exceed 64 characters")
    private String queueId;

    @Size(max = 500, message = "Assignment reason cannot exceed 500 characters")
    private String reason;

    private Long expectedVersion;

    public AssignTicketRequest(Long agentUserId, String reason, Long expectedVersion) {
        this.agentUserId = agentUserId;
        this.reason = reason;
        this.expectedVersion = expectedVersion;
    }

    public AssignTicketRequest(Long agentUserId, String targetTeamId, String reason, Long expectedVersion) {
        this.agentUserId = agentUserId;
        this.targetTeamId = targetTeamId;
        this.reason = reason;
        this.expectedVersion = expectedVersion;
    }
}

