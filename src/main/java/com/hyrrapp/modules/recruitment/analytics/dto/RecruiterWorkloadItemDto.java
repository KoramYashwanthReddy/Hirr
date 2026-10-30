package com.hyrrapp.modules.recruitment.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruiterWorkloadItemDto {
    private Long recruiterId;
    private String recruiterName;
    private String recruiterEmail;
    private int assignedJobsCount;
    private int activeApplicationsCount;
    private int pendingReviewsCount;
    private int scheduledInterviewsCount;
}

