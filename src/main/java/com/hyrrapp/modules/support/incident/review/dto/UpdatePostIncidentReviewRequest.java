package com.hyrrapp.modules.support.incident.review.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdatePostIncidentReviewRequest {

    @NotBlank(message = "Review title is required")
    private String title;

    private String summary;

    private String scopeDescription;

    private String status;

    private LocalDateTime targetCompletionDate;

    private LocalDateTime meetingScheduledAt;

    private LocalDateTime meetingConductedAt;

    private String meetingNotes;

    private String executiveSummary;
}

