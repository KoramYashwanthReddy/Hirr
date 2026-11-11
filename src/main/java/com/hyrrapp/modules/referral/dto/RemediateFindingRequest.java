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
public class RemediateFindingRequest {

    @NotBlank(message = "Remediation notes are required")
    private String remediationNotes;

    private String supportingEvidence;

    private String assignedOwner;
}

