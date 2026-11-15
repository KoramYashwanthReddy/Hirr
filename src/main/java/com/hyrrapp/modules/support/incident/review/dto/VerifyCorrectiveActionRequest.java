package com.hyrrapp.modules.support.incident.review.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerifyCorrectiveActionRequest {

    @NotBlank(message = "Effectiveness rating is required")
    private String effectiveness; // EFFECTIVE, PARTIALLY_EFFECTIVE, INEFFECTIVE, NOT_YET_VERIFIED, NOT_APPLICABLE

    @NotBlank(message = "Verification notes are required")
    private String verificationNotes;

    private Boolean requiresRework;

    private String reworkGuidance;
}

