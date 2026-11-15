package com.hyrrapp.common.incident.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentPostReviewDto {
    private Long id;
    private String reviewId;
    private String incidentReference;
    private String rootCauseAnalysis;
    private String detectionEffectiveness;
    private String responseEffectiveness;
    private String preventiveActions;
    private String lessonsLearned;
    private String leadReviewer;
    private Instant completedAt;
}

