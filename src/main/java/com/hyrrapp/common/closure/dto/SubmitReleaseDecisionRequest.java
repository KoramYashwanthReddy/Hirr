package com.hyrrapp.common.closure.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubmitReleaseDecisionRequest {
    @NotBlank(message = "Release version is required")
    private String releaseVersion;

    @NotBlank(message = "Outcome is required")
    private String outcome; // APPROVED_FOR_PRODUCTION_RELEASE, CONDITIONALLY_ACCEPTABLE, NOT_APPROVED, INSUFFICIENT_EVIDENCE

    @NotBlank(message = "Rationale is required")
    private String rationale;

    private String releaseDigestSha256;

    private Boolean forceOverride;
}

