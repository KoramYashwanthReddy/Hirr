package com.hyrrapp.modules.support.trustsafety.appeals.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignReviewerRequest {

    @NotBlank(message = "Reviewer ID is required")
    private String reviewerId;

    private String reviewerName;

    private String assignmentNotes;
}

