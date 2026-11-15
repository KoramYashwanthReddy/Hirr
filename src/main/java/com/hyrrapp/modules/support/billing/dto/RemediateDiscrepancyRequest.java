package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RemediateDiscrepancyRequest {
    @NotBlank(message = "Remediation action is required")
    private String remediationAction;

    private String remediationNotes;
}
