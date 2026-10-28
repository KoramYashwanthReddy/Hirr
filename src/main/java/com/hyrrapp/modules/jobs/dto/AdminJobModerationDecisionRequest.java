package com.hyrrapp.modules.jobs.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminJobModerationDecisionRequest {
    @NotBlank(message = "Decision is required")
    private String decision; // UNDER_REVIEW, RESOLVED, DISMISSED, SUSPEND_JOB, ESCALATE
    private String reason;
    private String notes;
}
