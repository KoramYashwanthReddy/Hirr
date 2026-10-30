package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.VerificationCaseStatus;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationCaseReviewRequest {

    @NotNull(message = "Review status is required")
    private VerificationCaseStatus status;

    private String reviewNotes;

    private String failureReason;
}

