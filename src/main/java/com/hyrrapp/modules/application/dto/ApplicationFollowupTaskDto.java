package com.hyrrapp.modules.application.dto;

import com.hyrrapp.modules.application.enums.FollowupTaskStatus;
import com.hyrrapp.modules.application.enums.TaskPriority;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationFollowupTaskDto {
    private Long id;
    private Long applicationId;
    private Long companyId;
    private Long jobId;
    private String title;
    private String description;
    private Long assignedUserId;
    private String assignedUserName;
    private String assignedUserRole;
    private TaskPriority priority;
    private FollowupTaskStatus status;
    private LocalDateTime dueAt;
    private LocalDateTime completedAt;
    private Long completedByUserId;
    private Long createdByUserId;
    private LocalDateTime createdAt;
    private boolean isOverdue;
}

