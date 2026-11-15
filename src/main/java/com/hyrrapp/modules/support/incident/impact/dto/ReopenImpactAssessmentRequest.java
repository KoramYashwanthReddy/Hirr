package com.hyrrapp.modules.support.incident.impact.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReopenImpactAssessmentRequest {

    @NotBlank(message = "Reassessment reason is required to reopen an impact assessment")
    private String reassessmentReason;

    @NotNull(message = "Expected version is required for concurrency control")
    private Long expectedVersion;
}

