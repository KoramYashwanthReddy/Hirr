package com.hyrrapp.modules.support.selfservice.portal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SelfServiceEscalationResponseDto {
    private String escalationId;
    private String idempotencyKey;
    private boolean deduplicated;
    private String ticketReference;
    private String ticketStatus;
    private String ticketPriority;
    private String companyId;
    private String selectedCategory;
    private String featureContext;
    private List<String> viewedArticleIds;
    private String troubleshootingSessionId;
    private String flowId;
    private Integer flowVersion;
    private String userConfirmedOutcome;
    private String conciseProblemSummary;
    private Instant createdAt;
}

