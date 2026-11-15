package com.hyrrapp.modules.support.incident.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransitionIncidentStatusRequest {

    @NotBlank(message = "Target status is required")
    private String targetStatus;

    @NotBlank(message = "Transition reason is required")
    private String transitionReason;

    private Long expectedVersion;
}

