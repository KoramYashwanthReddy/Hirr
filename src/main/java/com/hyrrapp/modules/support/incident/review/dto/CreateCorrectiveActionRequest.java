package com.hyrrapp.modules.support.incident.review.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCorrectiveActionRequest {

    private Long findingId;

    @NotBlank(message = "Action type is required")
    private String actionType; // CORRECTIVE, PREVENTIVE, DETECTION_IMPROVEMENT, MITIGATION_IMPROVEMENT, PROCESS_IMPROVEMENT

    @NotBlank(message = "Title is required")
    private String title;

    private String description;

    private String rationale;

    private String priority; // LOW, MEDIUM, HIGH, CRITICAL

    private Boolean isMandatoryForReviewClosure;

    private String targetDepartment;

    private String ownerUserId;

    private String ownerName;

    private String ownerEmail;

    private LocalDateTime dueDate;

    private String trackingTicketUrl;
}

