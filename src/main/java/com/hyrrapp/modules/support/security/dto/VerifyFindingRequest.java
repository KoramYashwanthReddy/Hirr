package com.hyrrapp.modules.support.security.dto;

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

    @NotBlank(message = "Verification status is required")
    @Builder.Default
    private String verificationStatus = "VERIFIED"; // VERIFIED, FALSE_POSITIVE

    private String testReference;
    private String verificationNotes;
}

