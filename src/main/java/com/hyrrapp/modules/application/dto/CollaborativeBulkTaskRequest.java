package com.hyrrapp.modules.application.dto;

import com.hyrrapp.modules.application.enums.TaskPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CollaborativeBulkTaskRequest {

    @NotEmpty(message = "At least one application ID must be provided")
    private List<Long> applicationIds;

    @NotBlank(message = "Task title is required")
    private String title;

    private String description;

    @NotNull(message = "Assigned user ID is required")
    private Long assignedUserId;

    private TaskPriority priority;

    private LocalDateTime dueAt;
}

