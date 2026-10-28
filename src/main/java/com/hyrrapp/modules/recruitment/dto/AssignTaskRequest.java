package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.RecruitmentTaskType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignTaskRequest {

    @NotNull(message = "Application ID is required")
    private Long applicationId;

    @NotNull(message = "Job ID is required")
    private Long jobId;

    @NotNull(message = "Assignee ID is required")
    private Long assigneeId;

    @NotBlank(message = "Assignee role is required")
    private String assigneeRole;

    @NotNull(message = "Task type is required")
    private RecruitmentTaskType taskType;

    private LocalDateTime dueAt;

    private String notes;
}
