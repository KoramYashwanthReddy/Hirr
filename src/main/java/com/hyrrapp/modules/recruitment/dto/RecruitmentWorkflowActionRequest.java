package com.hyrrapp.modules.recruitment.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruitmentWorkflowActionRequest {

    @NotNull(message = "Application ID is required")
    private Long applicationId;

    private Long defaultAssigneeId;

    private String defaultAssigneeRole;

    private String triggerEvent; // e.g. "SCREENING_EVALUATED", "APPLICATION_SUBMITTED"

    private String overrideNotes;
}

