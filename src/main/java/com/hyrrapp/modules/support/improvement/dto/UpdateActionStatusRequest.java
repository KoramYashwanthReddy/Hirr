package com.hyrrapp.modules.support.improvement.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateActionStatusRequest {

    @NotBlank(message = "newStatus is required")
    private String newStatus; // OPEN, IN_PROGRESS, BLOCKED, COMPLETED, CANCELLED

    private String blockReason;

    private String completionNotes;

    private String completionEvidence;
}

