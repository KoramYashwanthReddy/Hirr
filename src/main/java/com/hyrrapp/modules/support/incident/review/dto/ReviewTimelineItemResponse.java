package com.hyrrapp.modules.support.incident.review.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewTimelineItemResponse {

    private Long id;
    private Long reviewId;
    private LocalDateTime timestamp;
    private String eventSource; // INCIDENT_TIMELINE, CUSTOMER_IMPACT, ESCALATION, COMMUNICATION, MANUAL_OBSERVATION
    private String sourceReferenceId;
    private String annotationType; // SYSTEM_FACT, OBSERVATION, CORRECTION, HYPOTHESIS, DISCREPANCY
    private String title;
    private String description;
    private Boolean isMilestone;
    private String createdByUserId;
    private LocalDateTime createdAt;
}

