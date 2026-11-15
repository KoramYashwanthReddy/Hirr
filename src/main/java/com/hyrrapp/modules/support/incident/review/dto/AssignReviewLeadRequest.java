package com.hyrrapp.modules.support.incident.review.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignReviewLeadRequest {

    @NotBlank(message = "Review lead user ID is required")
    private String reviewLeadUserId;

    @NotBlank(message = "Review lead name is required")
    private String reviewLeadName;

    private String reviewLeadEmail;

    private String assignmentReason;
}

