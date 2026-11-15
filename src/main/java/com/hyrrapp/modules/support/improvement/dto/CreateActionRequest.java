package com.hyrrapp.modules.support.improvement.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateActionRequest {

    private String objectiveId;

    @NotBlank(message = "title is required")
    private String title;

    private String description;

    @NotNull(message = "assignedOwnerId is required")
    private Long assignedOwnerId;

    private LocalDate dueDate;

    private String priority; // LOW, MEDIUM, HIGH, URGENT
}

