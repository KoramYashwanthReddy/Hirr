package com.hyrrapp.modules.superadmin.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuperAdminModerationDecisionRequest {

    @NotBlank(message = "Decision action is mandatory (e.g. RESOLVE, UNDER_REVIEW, DISMISS, ESCALATE, SUSPEND_JOB)")
    private String action;

    private String reason;

    private String assignedTo;

    private String notes;
}
