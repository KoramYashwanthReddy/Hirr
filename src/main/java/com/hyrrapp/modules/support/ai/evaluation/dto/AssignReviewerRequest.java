package com.hyrrapp.modules.support.ai.evaluation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignReviewerRequest {

    @NotBlank(message = "reviewerId is required")
    private String reviewerId;

    private String reviewerName;
}

