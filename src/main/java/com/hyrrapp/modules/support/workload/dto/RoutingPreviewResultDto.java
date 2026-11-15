package com.hyrrapp.modules.support.workload.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoutingPreviewResultDto {
    private String ticketReference;
    private String ticketSubject;
    private String ticketPriority;
    private String categoryName;
    private String currentQueueId;
    private String currentQueueName;
    private Long currentAssigneeId;
    private String currentAssigneeName;

    private String applicablePolicyId;
    private String applicablePolicyName;
    private List<String> requiredSkills;
    private String minimumProficiency;

    private String recommendedOutcome; // ASSIGNED, NO_ELIGIBLE_AGENT, ALL_AGENTS_AT_CAPACITY, REQUIRED_SKILL_UNAVAILABLE
    private RoutingCandidateEvaluationDto topCandidate;
    private List<RoutingCandidateEvaluationDto> rankedCandidates;
    private String summaryRationale;
}

