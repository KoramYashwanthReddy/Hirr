package com.hyrrapp.modules.support.incident.review.dto;

import lombok.*;

import java.util.Map;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PostIncidentReviewWorkspaceMetricsResponse {

    private Long totalReviews;
    private Long activeReviews;
    private Long reviewsPendingApproval;
    private Long completedReviews;
    private Long totalFindings;
    private Long totalRootCauses;
    private Long totalActions;
    private Long openActions;
    private Long overdueActions;
    private Long verifiedEffectiveActions;
    private Double actionEffectivenessRatePercent;
    private Map<String, Long> reviewsByStatus;
    private Map<String, Long> actionsByStatus;
    private Map<String, Long> actionsByType;
    private Map<String, Long> findingsByCategory;
}

