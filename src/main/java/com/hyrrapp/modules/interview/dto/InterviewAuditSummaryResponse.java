package com.hyrrapp.modules.interview.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewAuditSummaryResponse {
    private long totalInterviews;
    private long completed;
    private long upcoming;
    private long cancelled;
    private double averageRating;
}
