package com.hyrrapp.modules.candidate.planner.dto;

import com.hyrrapp.modules.candidate.planner.entity.ApplicationPriorityLevel;
import com.hyrrapp.modules.candidate.planner.entity.PlannerTaskCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdatePlannerTaskRequest {

    @NotBlank(message = "Task title is required")
    @Size(max = 200, message = "Task title cannot exceed 200 characters")
    private String title;

    @Size(max = 2000, message = "Task description cannot exceed 2000 characters")
    private String description;

    private Long applicationId;

    private Long interviewId;

    private PlannerTaskCategory category;

    private ApplicationPriorityLevel priority;

    private LocalDateTime dueDate;

    private Boolean isCompleted;
}

