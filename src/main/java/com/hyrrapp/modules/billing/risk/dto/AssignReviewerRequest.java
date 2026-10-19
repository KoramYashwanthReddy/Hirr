package com.hyrrapp.modules.billing.risk.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssignReviewerRequest {

    @NotBlank(message = "assignedReviewer is required")
    private String assignedReviewer;

    private String notes;
}
