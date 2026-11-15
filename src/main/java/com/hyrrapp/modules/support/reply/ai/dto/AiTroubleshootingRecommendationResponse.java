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
public class AiTroubleshootingRecommendationResponse {
    private String recommendationId;
    private String ticketReference;
    private String title;
    private String description;
    private String rationale;
    private String stepsToPerform;
    private String expectedObservation;
    private String evidenceToCollect;
    private String referencedArticleId;
    private boolean isPreviouslyAttempted;
    private boolean isDestructive;
    private String decisionStatus;
    private String reviewedByUserId;
    private LocalDateTime reviewedAt;
    private String reviewNotes;
    private LocalDateTime createdAt;
}

