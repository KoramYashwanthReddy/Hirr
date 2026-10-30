package com.hyrrapp.modules.candidate.planner.dto;

import com.hyrrapp.modules.candidate.planner.entity.ApplicationPriorityLevel;
import com.hyrrapp.modules.candidate.planner.entity.PlannerTaskCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidatePlannerTaskDto {
    private Long id;
    private Long userId;
    private Long applicationId;
    private String companyName;
    private String jobTitle;
    private String applicationStatus;
    private Long interviewId;
    private String interviewRound;
    private String title;
    private String description;
    private PlannerTaskCategory category;
    private ApplicationPriorityLevel priority;
    private LocalDateTime dueDate;
    private boolean isCompleted;
    private LocalDateTime completedAt;
    private boolean isOverdue;

    @Builder.Default
    private List<CandidatePlannerReminderDto> reminders = new ArrayList<>();

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

