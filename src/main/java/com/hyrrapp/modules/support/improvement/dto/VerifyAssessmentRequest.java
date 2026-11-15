package com.hyrrapp.modules.support.improvement.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerifyAssessmentRequest {

    @NotBlank(message = "verificationDecision is required")
    private String verificationDecision; // VERIFIED, REJECTED

    private String notes;
}

