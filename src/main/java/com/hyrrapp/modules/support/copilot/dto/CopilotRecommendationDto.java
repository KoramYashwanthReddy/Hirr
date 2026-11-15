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
public class CopilotRecommendationDto {
    private String recommendationId;
    private String ticketReference;
    private String companyId;
    private String suggestedAction;
    private String relevanceExplanation;
    private String evidenceType; // DOCUMENTED_PROCEDURE, SIMILAR_HISTORICAL_CASE, VERIFIED_FINDING, MODEL_HYPOTHESIS
    private String evidenceStrength; // HIGH, MEDIUM, LOW, INSUFFICIENT_EVIDENCE
    private List<Map<String, String>> sourceReferences;
    private String sourceVersion;
    private String applicableConditions;
    private String expectedResult;
    private String verificationSteps;
    private String knownLimitations;
    private boolean destructive;
    private String agentDecision; // PENDING, ACCEPTED, REJECTED
    private String reviewedBy;
    private Instant reviewedAt;
    private Instant createdAt;
}

