package com.hyrrapp.modules.support.incident.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChangeIncidentSeverityRequest {

    @NotBlank(message = "New severity is required")
    private String newSeverity;

    @NotBlank(message = "Severity change justification is required")
    private String justification;

    private Long expectedVersion;
}

