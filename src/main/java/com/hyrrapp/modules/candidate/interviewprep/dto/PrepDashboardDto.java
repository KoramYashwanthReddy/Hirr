package com.hyrrapp.modules.candidate.interviewprep.dto;

import com.hyrrapp.modules.candidate.planner.dto.PlannerInterviewContextDto;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrepDashboardDto {
    private long totalActivePlans;
    private long completedPlansCount;
    private long totalChecklistItems;
    private long completedChecklistItems;
    private long pendingChecklistItems;
    private int overallCompletionPercentage;
    private long totalPracticeMinutes;
    private double totalPracticeHours;
    private long totalPracticeSessionsCount;
    private long upcomingInterviewsRequiringPrepCount;
    @Builder.Default
    private List<PrepPlanDto> activePlans = new ArrayList<>();
    @Builder.Default
    private List<PlannerInterviewContextDto> upcomingInterviews = new ArrayList<>();
    @Builder.Default
    private List<PrepResourceDto> featuredResources = new ArrayList<>();
}

