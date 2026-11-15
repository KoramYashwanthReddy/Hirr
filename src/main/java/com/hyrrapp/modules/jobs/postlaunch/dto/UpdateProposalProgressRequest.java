package com.hyrrapp.modules.jobs.postlaunch.dto;

import com.hyrrapp.modules.jobs.postlaunch.enums.ProposalStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProposalProgressRequest {

    @NotNull(message = "Target status is required")
    private ProposalStatus targetStatus; // IN_PROGRESS, IMPLEMENTED, VALIDATION_PENDING, COMPLETED

    @Size(max = 500, message = "Implementation reference cannot exceed 500 characters")
    private String implementationReference;

    @Size(max = 2000, message = "Validation outcome cannot exceed 2000 characters")
    private String validationOutcome;
}

