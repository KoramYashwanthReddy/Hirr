package com.hyrrapp.modules.support.copilot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CopilotWorkspaceOverviewDto {
    private String ticketReference;
    private String companyId;
    private String ticketSubject;
    private String ticketStatus;
    private String ticketPriority;
    private boolean canReadInternalNotes;
    private boolean readOnlyAuditor;
    private Map<String, Object> providerStatus;
    private CopilotSummaryDto latestSummary;
    private List<CopilotRecommendationDto> recommendations;
    private CopilotDraftDto latestDraft;
    private List<CopilotMissingInfoDto> missingInfoFindings;
    private CopilotClassificationDto latestClassification;
    private List<CopilotFeedbackDto> feedbackHistory;
}

