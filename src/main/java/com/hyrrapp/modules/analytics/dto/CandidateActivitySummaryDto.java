package com.hyrrapp.modules.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateActivitySummaryDto {
    private Long candidateId;
    private long totalApplicationsSubmitted;
    private long activeApplicationsCount;
    private long interviewsScheduled;
    private long interviewsCompleted;
    private long offersReceived;
    private long rejectionsReceived;
    private List<StatusAnalyticsResponse> statusBreakdown;
    private List<CandidateUpcomingInterviewDto> upcomingInterviews;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CandidateUpcomingInterviewDto {
        private Long interviewId;
        private Long applicationId;
        private String companyName;
        private String jobTitle;
        private String round;
        private String interviewType;
        private LocalDateTime scheduledAt;
        private Integer durationMinutes;
    }
}
