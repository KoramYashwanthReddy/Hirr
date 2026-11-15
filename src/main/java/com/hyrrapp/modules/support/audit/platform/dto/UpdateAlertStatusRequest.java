package com.hyrrapp.modules.support.audit.platform.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateAlertStatusRequest {

    @NotBlank(message = "New status is required (ACKNOWLEDGED, INVESTIGATING, RESOLVED, FALSE_POSITIVE)")
    private String status;

    private String assignedInvestigator;

    private String resolutionSummary;
}

