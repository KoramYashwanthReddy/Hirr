package com.hyrrapp.modules.support.experience.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerExperienceDashboardDto {
    private Double averageCsatScore; // Normalized 0-100 or scale based
    private Double csatPositivePercentage; // % scoring 4 or 5 on 5pt scale
    private Double averageCesScore; // Normalized 0-100
    private String cesDirectionLabel; // "Higher is Easier"
    private Double feedbackResponseRate; // % of eligible sent invitations responded
    private Long totalInvitationsSent;
    private Long totalResponsesCompleted;
    private Double repeatContactRate; // % of contacts that were repeat contacts
    private Long totalRepeatContactsDetected;
    private Long totalContactsEvaluated;
    private Long activeSurveysCount;

    private List<SatisfactionTrendDto> satisfactionTrends;
    private List<CategoryBreakdownDto> categoryBreakdowns;
    private Map<String, Long> sentimentDistribution; // POSITIVE, NEUTRAL, NEGATIVE
    private Map<String, Long> repeatContactReasons;
    private LocalDateTime generatedAt;
}

