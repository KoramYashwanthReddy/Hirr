package com.hyrrapp.modules.support.monitoring.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolveInvestigationRequest {

    @NotBlank(message = "resolutionSummary is required")
    private String resolutionSummary;

    private String confirmedRootCause;
    private String remediationSummary;
}

