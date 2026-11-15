package com.hyrrapp.modules.support.incident.impact.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerifyImpactAssessmentRequest {

    private String verificationNotes;

    @Builder.Default
    private String confidenceLevel = "CONFIRMED";

    @NotNull(message = "Expected version is required for concurrency control")
    private Long expectedVersion;
}

