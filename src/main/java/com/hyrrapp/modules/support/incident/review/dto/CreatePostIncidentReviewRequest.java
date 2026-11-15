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
public class CreatePostIncidentReviewRequest {

    @NotNull(message = "Incident ID is required")
    private Long incidentId;

    @NotBlank(message = "Incident reference is required")
    private String incidentReference;

    @NotBlank(message = "Review title is required")
    private String title;

    private String summary;

    private String scopeDescription;

    private LocalDateTime targetCompletionDate;

    private String reviewLeadUserId;

    private String reviewLeadName;

    private String reviewLeadEmail;
}

