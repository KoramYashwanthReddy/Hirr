package com.hyrrapp.modules.support.reply.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiConversationSummaryResponse {
    private String summaryId;
    private String ticketReference;
    private String issueOverview;
    private String customerObjective;
    private String importantFacts;
    private String attemptedActions;
    private String currentStatus;
    private String outstandingQuestions;
    private String unresolvedIssues;
    private String suggestedNextSteps;
    private int sourceMessageCount;
    private String latestSourceMessageId;
    private boolean isStale;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

