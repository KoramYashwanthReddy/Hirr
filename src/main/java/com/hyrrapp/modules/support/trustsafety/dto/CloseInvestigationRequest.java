package com.hyrrapp.modules.support.trustsafety.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CloseInvestigationRequest {

    @NotBlank(message = "Closure reason is required")
    private String closureReason; // POLICY_ENFORCED, NO_VIOLATION_FOUND, INSUFFICIENT_EVIDENCE, DUPLICATE_REPORT, REFERRED_TO_LEGAL, ADMINISTRATIVELY_RESOLVED

    @NotBlank(message = "Resolution summary is required")
    private String resolutionSummary;
}

