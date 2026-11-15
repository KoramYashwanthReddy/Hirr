package com.hyrrapp.modules.support.incident.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CloseMajorIncidentRequest {

    @NotBlank(message = "Closure notes are required")
    private String closureNotes;

    private Long expectedVersion;
}

