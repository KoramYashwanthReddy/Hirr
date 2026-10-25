package com.hyrrapp.applications.dto;

import com.hyrrapp.applications.model.ApplicationStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApplicationStatusTransitionRequest {
    @NotNull(message = "Target status is required")
    private ApplicationStatus status;
    private String reason;
    private String notes;
}
