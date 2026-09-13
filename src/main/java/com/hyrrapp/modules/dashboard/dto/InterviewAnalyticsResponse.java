package com.hyrrapp.modules.dashboard.dto;

import com.hyrrapp.modules.interview.entity.InterviewStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewAnalyticsResponse {

    private long totalInterviews;
    private long upcomingInterviews;
    private long completedInterviews;
    private long cancelledInterviews;
    private long rescheduledInterviews;
    private long noShowInterviews;
    private Map<InterviewStatus, Long> statusDistribution;
}
