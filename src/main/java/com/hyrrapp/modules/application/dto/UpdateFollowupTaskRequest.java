package com.hyrrapp.modules.application.dto;

import com.hyrrapp.modules.application.enums.FollowupTaskStatus;
import com.hyrrapp.modules.application.enums.TaskPriority;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateFollowupTaskRequest {
    private String title;
    private String description;
    private Long assignedUserId;
    private TaskPriority priority;
    private FollowupTaskStatus status;
    private LocalDateTime dueAt;
}

