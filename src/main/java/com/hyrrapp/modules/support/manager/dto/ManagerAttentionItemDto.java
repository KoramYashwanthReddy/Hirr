package com.hyrrapp.modules.support.manager.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ManagerAttentionItemDto {
    private String itemId;
    private AttentionItemType itemType;
    private String ticketReference;
    private String ticketSubject;
    private String priority;
    private String status;
    private String queueId;
    private String queueName;
    private String departmentId;
    private String departmentName;
    private String assignedTeamId;
    private String assignedTeamName;
    private Long assignedAgentId;
    private String assignedAgentName;
    private String assignedAgentEmail;
    private Instant deadline;
    private Long timeRemainingMinutes;
    private String reason;
    private String severity; // CRITICAL, HIGH, MEDIUM
    private Instant detectedAt;
}

