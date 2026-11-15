package com.hyrrapp.modules.customersuccess.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateOnboardingStatusRequest {

    @NotBlank(message = "status is required")
    private String status; // NOT_STARTED, IN_PROGRESS, BLOCKED, COMPLETED, CANCELLED

    private String reason;
}

