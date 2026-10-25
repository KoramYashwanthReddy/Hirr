package com.hyrrapp.recommendation.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationMetricWindowDto {

    private String reportingWindow;
    private String algorithmVersion;
    private long totalGenerated;
    private long totalDelivered;
    private long uniqueViewed;
    private long savedCount;
    private long applyStarts;
    private long applicationsSubmitted;
    private Double deliveryRate;
    private Double viewRate;
    private Double saveRate;
    private Double applicationConversionRate;
    private LocalDateTime calculatedAt;
}
