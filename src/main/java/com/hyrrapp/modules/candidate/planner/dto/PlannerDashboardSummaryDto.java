package com.hyrrapp.modules.candidate.planner.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlannerDashboardSummaryDto {
    private long totalApplications;
    private long applicationsRequiringFollowUp;
    private long upcomingInterviewsCount;
    private long upcomingDeadlinesCount;
    private long overdueTasksCount;
    private long completedTasksCount;
    private long highPriorityApplicationsCount;
    private long upcomingRemindersCount;

    @Builder.Default
    private List<PlannerApplicationContextDto> highPriorityApplications = new ArrayList<>();

    @Builder.Default
    private List<PlannerInterviewContextDto> upcomingInterviews = new ArrayList<>();

    @Builder.Default
    private List<CandidatePlannerTaskDto> upcomingTasks = new ArrayList<>();

    @Builder.Default
    private List<CandidatePlannerTaskDto> overdueTasks = new ArrayList<>();

    private PlannerEntitlementDto entitlements;
}

