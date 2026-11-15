package com.hyrrapp.modules.support.selfservice.portal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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
public class SelfServiceEscalationRequest {

    @NotBlank(message = "Idempotency key is required to prevent duplicate ticket creation")
    private String idempotencyKey;

    @NotBlank(message = "Issue category is required")
    private String selectedCategory;

    private String featureContext;

    @NotBlank(message = "Concise problem summary is required")
    @Size(min = 5, max = 500, message = "Problem summary must be between 5 and 500 characters")
    private String conciseProblemSummary;

    @Size(max = 4000, message = "Steps attempted cannot exceed 4000 characters")
    private String stepsAttempted;

    @Size(max = 2000, message = "Confirmed observations cannot exceed 2000 characters")
    private String confirmedObservations;

    private String sourceType; // ARTICLE_DETAIL, KNOWLEDGE_SEARCH, TROUBLESHOOTING_SESSION, CONTEXTUAL_HELP
    private List<String> viewedArticleIds;
    private String troubleshootingSessionId;
    private Map<String, String> troubleshootingAnswers;
    private String userConfirmedOutcome; // UNRESOLVED, PARTIALLY_RESOLVED
    private String customerReportedUrgency; // LOW, NORMAL, HIGH
}

