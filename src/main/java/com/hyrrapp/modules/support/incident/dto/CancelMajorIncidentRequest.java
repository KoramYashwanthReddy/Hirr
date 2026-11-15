package com.hyrrapp.modules.support.incident.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancelMajorIncidentRequest {

    @NotBlank(message = "Cancellation reason is required")
    private String cancellationReason;

    private Long expectedVersion;
}

