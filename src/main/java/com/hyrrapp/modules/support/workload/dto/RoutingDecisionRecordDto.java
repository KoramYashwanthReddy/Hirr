package com.hyrrapp.modules.support.workload.dto;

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
public class RoutingDecisionRecordDto {
    private String decisionId;
    private String ticketReference;
    private String policyId;
    private String policyName;
    private Long selectedAgentId;
    private String selectedAgentEmail;
    private Long previousAgentId;
    private String assignedQueueId;
    private String assignedDepartmentId;
    private String outcome; // ASSIGNED, NO_ELIGIBLE_AGENT, ALL_AGENTS_AT_CAPACITY, REQUIRED_SKILL_UNAVAILABLE, MANUAL_INTERVENTION_REQUIRED
    private String reason;
    private int candidateCount;
    private BigDecimal topCandidateScore;
    private String scoreSummary;
    private String actor;
    private String correlationId;
    private LocalDateTime createdAt;
}

