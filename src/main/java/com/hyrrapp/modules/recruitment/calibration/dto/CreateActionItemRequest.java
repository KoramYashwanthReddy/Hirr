package com.hyrrapp.modules.recruitment.calibration.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateActionItemRequest {

    @NotBlank(message = "Action item title is required")
    private String title;

    @NotNull(message = "Assigned user ID is required")
    private Long assignedToUserId;

    private LocalDateTime dueDate;

    private Long topicId;
}
