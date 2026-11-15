package com.hyrrapp.modules.support.security.operations.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransitionIncidentStatusRequest {

    @NotBlank(message = "Target status cannot be blank")
    private String targetStatus;

    private String reason; // Mandatory if targetStatus is FALSE_POSITIVE or CLOSED
    private String resolutionSummary;
    private String rootCauseSummary;
}

