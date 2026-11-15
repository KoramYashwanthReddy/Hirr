package com.hyrrapp.modules.support.incident.review.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateCorrectiveActionRequest {

    private String title;
    private String description;
    private String rationale;
    private String priority;
    private Boolean isMandatoryForReviewClosure;
    private String targetDepartment;
    private String ownerUserId;
    private String ownerName;
    private String ownerEmail;
    private LocalDateTime dueDate;
    private String trackingTicketUrl;
    private String status;
    private String blockerReason;
    private String implementationNotes;
    private String evidenceOfCompletion;
}

