package com.hyrrapp.interview.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewSummaryResponse {

    private long totalScheduled;
    private long totalCompleted;
    private long totalCancelled;
    private long totalNoShow;
    private long totalUpcoming;
}
