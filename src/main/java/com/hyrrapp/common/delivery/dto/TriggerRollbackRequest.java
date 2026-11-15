package com.hyrrapp.common.delivery.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerRollbackRequest {

    @NotBlank(message = "targetEnvironment is required")
    private String targetEnvironment; // STAGING, PRODUCTION

    private String targetArtifactId; // Optional: If null, auto-resolves to previous successful deployment

    private String reason;
}

