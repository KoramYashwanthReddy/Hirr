package com.hyrrapp.modules.application.dto;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload for transitioning an application status.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationStatusTransitionRequest {

    @NotNull(message = "New status is required")
    private ApplicationStatus status;

    /**
     * Optional reason (e.g. rejection reason, interview stage notes, offer justification).
     */
    private String reason;

    /**
     * Optional internal notes or feedback.
     */
    private String notes;

    /**
     * Optional expected version for optimistic concurrency control.
     */
    private Long expectedVersion;
}
