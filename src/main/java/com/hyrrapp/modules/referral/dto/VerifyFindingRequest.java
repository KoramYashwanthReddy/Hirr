package com.hyrrapp.modules.referral.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerifyFindingRequest {

    @NotBlank(message = "Verification outcome is required")
    private String verificationOutcome;

    private String verificationNotes;
}

