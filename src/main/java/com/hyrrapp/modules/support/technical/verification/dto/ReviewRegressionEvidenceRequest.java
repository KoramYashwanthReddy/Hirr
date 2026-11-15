package com.hyrrapp.modules.support.technical.verification.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewRegressionEvidenceRequest {

    @NotBlank(message = "Review status is required (e.g. ACCEPTED, REJECTED, CHANGES_REQUESTED)")
    private String reviewStatus;

    private String reviewNotes;
}

