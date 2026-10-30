package com.hyrrapp.modules.application.lifecycle;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Command object encapsulating all parameters for an authoritative application status transition.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationTransitionCommand {

    @NotNull(message = "Application ID is required")
    private Long applicationId;

    @NotNull(message = "Target status is required")
    private ApplicationStatus targetStatus;

    private String reason;

    private String notes;

    private Long expectedVersion;

    private String actorEmail;

    private String actorRole;

    private boolean candidateInitiated;
}

