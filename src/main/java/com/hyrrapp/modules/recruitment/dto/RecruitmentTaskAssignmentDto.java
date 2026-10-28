package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.RecruitmentTaskType;
import com.hyrrapp.modules.recruitment.enums.TaskAssignmentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruitmentTaskAssignmentDto {

    private Long id;
    private Long applicationId;
    private Long jobId;
    private Long companyId;
    private Long assigneeId;
    private String assigneeName;
    private String assigneeRole;
    private RecruitmentTaskType taskType;
    private TaskAssignmentStatus status;
    private LocalDateTime dueAt;
    private LocalDateTime completedAt;
    private Long assignedByUserId;
    private String notes;
    private Boolean isOverdue;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
