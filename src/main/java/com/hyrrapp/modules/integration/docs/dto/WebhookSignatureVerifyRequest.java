package com.hyrrapp.modules.integration.docs.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WebhookSignatureVerifyRequest {
    @NotBlank(message = "Secret is required")
    private String secret;

    @NotBlank(message = "Payload is required")
    private String payload;

    private String signatureHeader; // optional, e.g. "v1=3a7b..."
}
