package com.hyrrapp.modules.support.copilot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CopilotSummaryDto {
    private String summaryId;
    private String ticketReference;
    private String companyId;
    private String reportedProblem;
    private String affectedFunctionality;
    private List<Map<String, String>> chronology;
    private String attemptedTroubleshooting;
    private String observedErrors;
    private String currentStatus;
    private String confirmedFindings;
    private String unresolvedQuestions;
    private String authorizedInternalNotesSummary;
    private String suggestedNextSteps;
    private int sourceMessageCount;
    private int currentMessageCount;
    private String latestSourceMessageId;
    private List<String> sourceReferences;
    private boolean stale;
    private String stalenessReason;
    private String providerId;
    private String modelId;
    private String generationMode;
    private boolean redactionApplied;
    private String generatedBy;
    private Instant createdAt;
    private Instant updatedAt;
}

