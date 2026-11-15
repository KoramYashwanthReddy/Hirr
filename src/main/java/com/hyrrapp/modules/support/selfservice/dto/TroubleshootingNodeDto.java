package com.hyrrapp.modules.support.selfservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TroubleshootingNodeDto {
    private String nodeId;
    private String nodeType; // QUESTION, ACTION_GUIDANCE, ARTICLE_REFERENCE, RESOLUTION_CHECK, RESOLVED, ESCALATION, INFORMATION
    private String title;
    private String instructionContent;
    private String diagnosticQuestion;

    @Builder.Default
    private List<TroubleshootingOptionDto> options = new ArrayList<>();

    private String articleId; // For ARTICLE_REFERENCE
    private boolean isTerminal;
    private String terminalOutcome; // RESOLVED, NOT_RESOLVED, ESCALATED
}

