package com.hyrrapp.recommendation.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LearningProgressSummaryDto {

    private long totalObjectives;
    private long plannedCount;
    private long inProgressCount;
    private long completedCount;
    private long dismissedCount;
    private double completionRate;
}
