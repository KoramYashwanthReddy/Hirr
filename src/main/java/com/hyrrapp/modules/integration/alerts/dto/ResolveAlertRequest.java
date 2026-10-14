package com.hyrrapp.modules.integration.alerts.dto;

import jakarta.validation.constraints.Size;

public record ResolveAlertRequest(
        @Size(max = 1000, message = "Resolution notes must not exceed 1000 characters")
        String resolutionNotes
) {}
