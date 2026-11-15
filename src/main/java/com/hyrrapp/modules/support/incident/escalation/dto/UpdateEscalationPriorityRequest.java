package com.hyrrapp.modules.support.incident.escalation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateEscalationPriorityRequest {

    @NotBlank(message = "Priority is required")
    private String priority;

    @NotBlank(message = "Justification for priority change is required")
    private String justification;
}

