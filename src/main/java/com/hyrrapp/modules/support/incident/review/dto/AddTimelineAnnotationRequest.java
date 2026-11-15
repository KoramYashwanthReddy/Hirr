package com.hyrrapp.modules.support.incident.review.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddTimelineAnnotationRequest {

    @NotNull(message = "Timestamp is required")
    private LocalDateTime timestamp;

    @NotBlank(message = "Event source is required")
    private String eventSource; // INCIDENT_TIMELINE, CUSTOMER_IMPACT, ESCALATION, COMMUNICATION, MANUAL_OBSERVATION

    private String sourceReferenceId;

    @NotBlank(message = "Annotation type is required")
    private String annotationType; // SYSTEM_FACT, OBSERVATION, CORRECTION, HYPOTHESIS, DISCREPANCY

    @NotBlank(message = "Title is required")
    private String title;

    private String description;

    private Boolean isMilestone;
}

