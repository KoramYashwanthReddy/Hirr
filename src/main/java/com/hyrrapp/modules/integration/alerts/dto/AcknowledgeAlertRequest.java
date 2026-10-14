package com.hyrrapp.modules.integration.alerts.dto;

import jakarta.validation.constraints.Size;

public record AcknowledgeAlertRequest(
        @Size(max = 500, message = "Notes must not exceed 500 characters")
        String notes
) {}
