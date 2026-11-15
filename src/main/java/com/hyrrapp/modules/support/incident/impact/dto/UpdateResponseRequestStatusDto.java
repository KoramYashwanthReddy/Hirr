package com.hyrrapp.modules.support.incident.impact.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateResponseRequestStatusDto {

    @NotBlank(message = "Status is required")
    private String status; // PENDING, ACKNOWLEDGED, IN_PROGRESS, BLOCKED, COMPLETED, CANCELLED

    private String notes;
    private Long expectedVersion;
}

