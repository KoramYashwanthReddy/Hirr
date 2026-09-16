package com.hyrrapp.modules.interview.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewSummaryResponse {
    private long totalInterviews;
    private double totalChangePercent;
    private long upcoming;
    private double upcomingChangePercent;
    private long completed;
    private double completedChangePercent;
    private long cancelled;
    private double cancelledChangePercent;
    private double averageRating;
}
