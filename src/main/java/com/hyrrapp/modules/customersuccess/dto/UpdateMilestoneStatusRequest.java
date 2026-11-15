package com.hyrrapp.modules.customersuccess.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateMilestoneStatusRequest {

    @NotBlank(message = "status is required")
    private String status; // NOT_STARTED, IN_PROGRESS, BLOCKED, COMPLETED, SKIPPED

    private String completionNotes;

    private String blockerDetails;

    private String exceptionReason; // Mandatory if skipping a required milestone
}

