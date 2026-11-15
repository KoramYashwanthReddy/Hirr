package com.hyrrapp.modules.support.workload.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteRoutingResultDto {
    private boolean success;
    private String decisionId;
    private String ticketReference;
    private String outcome; // ASSIGNED, NO_ELIGIBLE_AGENT, ALL_AGENTS_AT_CAPACITY, REQUIRED_SKILL_UNAVAILABLE, MANUAL_INTERVENTION_REQUIRED
    private Long assignedAgentId;
    private String assignedAgentEmail;
    private String assignedAgentName;
    private String assignedQueueId;
    private String assignedQueueName;
    private String policyId;
    private String policyName;
    private String reason;
    private LocalDateTime timestamp;
}

