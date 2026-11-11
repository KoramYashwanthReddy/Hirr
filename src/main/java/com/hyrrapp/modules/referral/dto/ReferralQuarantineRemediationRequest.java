package com.hyrrapp.modules.referral.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralQuarantineRemediationRequest {

    @NotBlank(message = "remediationAction is required")
    private String remediationAction; // e.g. "MANUAL_REPAIRED", "FALSE_POSITIVE", "PERMANENT_QUARANTINE"

    @NotBlank(message = "remediationNotes are required for audit traceability")
    private String remediationNotes;
}

