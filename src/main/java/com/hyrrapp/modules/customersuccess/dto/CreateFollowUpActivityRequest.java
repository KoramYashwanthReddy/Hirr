package com.hyrrapp.modules.customersuccess.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateFollowUpActivityRequest {

    @NotBlank(message = "title is required")
    private String title;

    private String description;

    @NotNull(message = "assignedOwnerId is required")
    private Long assignedOwnerId;

    private String assignedOwnerName;

    @NotNull(message = "dueDate is required")
    private LocalDateTime dueDate;

    private String priority; // LOW, NORMAL, HIGH, CRITICAL

    private String relatedObjectiveId;

    private String relatedInteractionId;
}

