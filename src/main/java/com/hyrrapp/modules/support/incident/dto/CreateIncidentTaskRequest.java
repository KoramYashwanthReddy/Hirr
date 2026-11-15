package com.hyrrapp.modules.support.incident.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateIncidentTaskRequest {

    @NotBlank(message = "Task title is required")
    @Size(max = 255, message = "Task title must not exceed 255 characters")
    private String title;

    private String description;

    @Builder.Default
    private String priority = "MEDIUM";

    private String assignedToId;
    private String assignedToName;
    private String assignedTeam;
    private LocalDateTime dueAt;
}

