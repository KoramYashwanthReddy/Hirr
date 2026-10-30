package com.hyrrapp.modules.evaluation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruiterFeedbackDashboardResponse {
    @Builder.Default
    private List<RecruiterFeedbackItemDto> pending = new ArrayList<>();

    @Builder.Default
    private List<RecruiterFeedbackItemDto> completed = new ArrayList<>();

    private int totalPending;
    private int totalCompleted;
    private int totalOverdue;
    private Double averageScore;
    private Double completionRatePercentage;
}

