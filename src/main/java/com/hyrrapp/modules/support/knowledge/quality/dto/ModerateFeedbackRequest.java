package com.hyrrapp.modules.support.knowledge.quality.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ModerateFeedbackRequest {

    @NotBlank(message = "Review status is required")
    @Size(max = 32, message = "Status must not exceed 32 characters")
    private String reviewStatus; // UNDER_REVIEW, ACTION_REQUIRED, RESOLVED, DISMISSED

    @Size(max = 2000, message = "Moderation notes must not exceed 2000 characters")
    private String moderationNotes;

    private Boolean createFinding;
    private String findingSeverity; // LOW, MEDIUM, HIGH, CRITICAL
    private String recommendedAction;
}

